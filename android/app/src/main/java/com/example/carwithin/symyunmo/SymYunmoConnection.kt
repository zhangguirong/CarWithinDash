package com.example.carwithin.symyunmo

import android.os.SystemClock
import com.example.carwithin.P2pController
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * 三阳 26 款 Yunmo 仪表独立连接状态机（TCP 8200 + JPEG）。
 *
 * 与通用 `YunmoConnection`（凯越 625X / 摩托莫里尼 X-Cape 1200）完全分离：本类可以被单独演进，
 * 改动三阳握手时序/发送窗口/退出语义不会触及通用 Yunmo 路径。P0 行为与迁移前一致。
 */
class SymYunmoConnection(
    private val adaptive: SymYunmoAdaptiveLoad? = null,
) : AutoCloseable {
    private val socket = Socket()
    private val state = Object()
    private var input: DataInputStream? = null
    private var output: OutputStream? = null
    private var width = 0
    private var height = 0
    private var sent = -1L
    private var acknowledged = -1L
    private var confirmed = false
    @Volatile
    private var failure: IOException? = null
    private var writeStartedElapsed = 0L

    @Volatile
    private var closed = false

    @Throws(Exception::class)
    fun start(route: P2pController.Route, expectedWidth: Int, expectedHeight: Int) {
        route.network()?.bindSocket(socket)
        socket.bind(InetSocketAddress(route.local(), 0))
        socket.connect(InetSocketAddress(route.remote(), SymYunmoPolicy.PORT), SymYunmoPolicy.CONNECT_TIMEOUT_MS)
        socket.soTimeout = SymYunmoPolicy.READ_TIMEOUT_MS
        socket.tcpNoDelay = true
        input = DataInputStream(BufferedInputStream(socket.getInputStream()))
        output = socket.getOutputStream()
        Thread({ read() }, "CarWithin SymYunmo receiver").start()
        Thread({ watchdog() }, "CarWithin SymYunmo watchdog").apply {
            isDaemon = true
            start()
        }
        output!!.write(SymYunmoProtocol.simple(0xB0, 1, 0, 1))
        if (SymYunmoPolicy.WAIT_FOR_MODE_CONFIRM) {
            for (attempt in 0 until SymYunmoPolicy.HANDSHAKE_ATTEMPTS) {
                output!!.write(SymYunmoProtocol.simple(0xA0, 6))
                synchronized(state) {
                    await({ confirmed }, SymYunmoPolicy.HANDSHAKE_WAIT_MS)
                    if (confirmed) break
                }
            }
        } else {
            // A1：官方只发一次 A0{6} 且不等 A0/06 回执（仪表从不回 06）。
            output!!.write(SymYunmoProtocol.simple(0xA0, 6))
        }
        synchronized(state) {
            await({ width > 0 }, SymYunmoPolicy.DIMENSION_WAIT_MS)
            if (width == 0) {
                throw IOException("仪表未上报画面尺寸，请打开互联页面")
            }
            if (!confirmed && !SymYunmoPolicy.ALLOWS_UNCONFIRMED_MODE) {
                throw IOException("Yunmo 仪表未确认显示模式，请确认仪表处于互联页面")
            }
            if (width != expectedWidth || height != expectedHeight) {
                throw IOException("仪表尺寸为 ${width}×${height}，与此实验档不符")
            }
        }
    }

    private fun interface Condition {
        fun ready(): Boolean
    }

    /** 返回实际等待毫秒数，供自适应判定窗口满等待是否异常。 */
    @Throws(Exception::class)
    private fun await(condition: Condition, timeout: Long): Long {
        val started = SystemClock.elapsedRealtime()
        val deadline = started + timeout
        while (!condition.ready() && !closed && failure == null) {
            val remaining = deadline - SystemClock.elapsedRealtime()
            if (remaining <= 0) break
            state.wait(remaining)
        }
        val error = failure
        if (error != null) throw error
        if (closed) throw EOFException("会话已关闭")
        return SystemClock.elapsedRealtime() - started
    }

    @Throws(Exception::class)
    fun send(jpeg: ByteArray) {
        val id: Long
        synchronized(state) {
            val waited = await({ sent - acknowledged < SymYunmoPolicy.WINDOW }, SymYunmoPolicy.ACK_WAIT_MS)
            if (sent - acknowledged >= SymYunmoPolicy.WINDOW) {
                adaptive?.onCongestion(true)
                throw SocketTimeoutException("仪表未确认 JPEG")
            }
            adaptive?.onWindowWait(waited)
            if (sent == SymYunmoProtocol.MAX_FRAME_ID) throw IOException("帧序号已用尽")
            id = ++sent
        }
        val padded = (jpeg.size + 31) / 32 * 32
        if (jpeg.isEmpty() || padded > (65535 - 1) * 32) throw IOException("JPEG 长度无效")
        val header = SymYunmoProtocol.jpegHeader(padded / 32 + 1, jpeg.size, checksum(jpeg), id)
        val stream = output ?: throw IOException("会话已关闭")
        synchronized(state) { writeStartedElapsed = SystemClock.elapsedRealtime() }
        try {
            stream.write(header)
            stream.write(jpeg)
            stream.write(ByteArray(padded - jpeg.size))
        } finally {
            synchronized(state) { writeStartedElapsed = 0L }
        }
        adaptive?.onFrameSent(id)
        adaptive?.tick()
    }

    /** B1：写阻塞超过 8s 判死链，关闭 socket 唤醒阻塞写，由上层 2s 后重连。 */
    private fun watchdog() {
        while (!closed) {
            try {
                Thread.sleep(250)
            } catch (_: InterruptedException) {
                return
            }
            var abort = false
            synchronized(state) {
                val started = writeStartedElapsed
                if (started != 0L && SystemClock.elapsedRealtime() - started > SymYunmoPolicy.WRITE_TIMEOUT_MS) {
                    if (failure == null) failure = SocketTimeoutException("仪表写入超时")
                    adaptive?.onCongestion(true)
                    abort = true
                }
            }
            if (abort) {
                runCatching { socket.close() }
                synchronized(state) { state.notifyAll() }
                return
            }
        }
    }

    private fun checksum(jpeg: ByteArray): Int {
        var sum = 0
        for (value in jpeg) sum += value.toInt() and 255
        return sum
    }

    private fun read() {
        try {
            while (!closed) {
                val frame = SymYunmoProtocol.read(input ?: break)
                synchronized(state) {
                    when {
                        (frame.type == 0x32 || frame.type == 0x33) && frame.data.size >= 8 -> {
                            val w = (((frame.data[4].toInt() and 255) * 256) + (frame.data[5].toInt() and 255)) and 1.inv()
                            val h = (((frame.data[6].toInt() and 255) * 256) + (frame.data[7].toInt() and 255)) and 1.inv()
                            if (w in 16..1920 && h in 16..1080) {
                                if (width > 0 && (w != width || h != height)) {
                                    throw IOException("仪表尺寸发生变化")
                                }
                                width = w
                                height = h
                            }
                        }
                        frame.type == 0x34 -> throw IOException("仪表拒绝显示请求")
                        frame.type == 0xA0 && frame.data.isNotEmpty() -> {
                            when (frame.data[0].toInt() and 255) {
                                6 -> confirmed = true
                                2 -> throw IOException("仪表已退出互联")
                                // C1：A0{5}=简单导航模式（可逆），不再视为退出。
                                5 -> if (SymYunmoPolicy.A0_05_MEANS_EXIT) throw IOException("仪表已退出互联")
                                0 -> if (frame.data.size >= 5) {
                                    var id = 0L
                                    for (j in 0 until 4) {
                                        id = id or ((frame.data[j + 1].toLong() and 255L) shl (j * 8))
                                    }
                                    if (id <= sent && id > acknowledged) {
                                        acknowledged = id
                                        adaptive?.onAck(id)
                                    }
                                }
                            }
                        }
                    }
                    state.notifyAll()
                }
            }
        } catch (error: IOException) {
            synchronized(state) {
                if (!closed) failure = error
                state.notifyAll()
            }
        }
    }

    override fun close() {
        synchronized(state) {
            if (closed) return
            closed = true
        }
        // B2：与官方/iOS 一致，正常退出先发 A0{2}（退出导航）+ A0{5}（简单导航/退出画面）。
        if (failure == null) {
            runCatching {
                output?.write(SymYunmoProtocol.simple(0xA0, 2))
                output?.write(SymYunmoProtocol.simple(0xA0, 5))
            }
        }
        runCatching { socket.close() }
        synchronized(state) { state.notifyAll() }
    }
}
