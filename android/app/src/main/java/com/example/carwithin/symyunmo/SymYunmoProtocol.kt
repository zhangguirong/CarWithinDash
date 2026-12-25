package com.example.carwithin.symyunmo

import java.io.DataInputStream
import java.io.IOException

/**
 * 三阳 Yunmo 仪表 TCP 8200 帧协议（独立实现，与通用 YunmoConnection 中的编解码互不共享）。
 * 帧头：FE FE FE FE | type | sizeHi | sizeLo | sumHi+Lo | payload | checksum
 * 0x1D 大帧：40 字节头（offset 8 长度、12 累加和、16 帧号，均小端）+ JPEG + 32 字节对齐填充。
 */
internal object SymYunmoProtocol {
    const val MAX_PAYLOAD_BYTES = 10240
    const val JPEG_HEADER_BYTES = 40
    const val MAX_FRAME_ID = 0xffffffffL

    class Frame(val type: Int, val data: ByteArray)

    private fun magic(h: ByteArray): Boolean =
        h[0] == 0xFE.toByte() && h[1] == 0xFE.toByte() && h[2] == 0xFE.toByte() &&
            h[3] == 0xFE.toByte() && h[4] != 0xFE.toByte()

    @Throws(IOException::class)
    fun read(input: DataInputStream): Frame {
        val h = ByteArray(8)
        input.readFully(h)
        var skip = 0
        while (!magic(h)) {
            if (skip == 4096) throw IOException("Yunmo 帧同步失败")
            System.arraycopy(h, 1, h, 0, 7)
            h[7] = input.readByte()
            skip++
        }
        val type = h[4].toInt() and 255
        val size = (h[5].toInt() and 255) * 256 + (h[6].toInt() and 255)
        if (size > MAX_PAYLOAD_BYTES || (h[5] + h[6]).toByte() != h[7]) {
            throw IOException("Yunmo 帧长度异常")
        }
        val data = ByteArray(size)
        input.readFully(data)
        val trailer = input.readUnsignedByte()
        var sum = type + (h[5].toInt() and 255) + (h[6].toInt() and 255) + (h[7].toInt() and 255)
        for (value in data) sum += value.toInt() and 255
        if ((sum and 255) != trailer && !(type == 0x41 && size == 513 && trailer == 0)) {
            throw IOException("Yunmo 帧校验失败")
        }
        return Frame(type, data)
    }

    fun jpegHeader(frameSizeBytes: Int, jpegLength: Int, checksum: Int, id: Long): ByteArray {
        val header = header(0x1D, frameSizeBytes, JPEG_HEADER_BYTES)
        little(header, 8, jpegLength.toLong(), 4)
        little(header, 12, checksum.toLong(), 2)
        little(header, 16, id, 4)
        return header
    }

    fun simple(tag: Int, vararg payload: Int): ByteArray {
        val result = header(tag, payload.size, 9 + payload.size)
        for (i in payload.indices) result[8 + i] = payload[i].toByte()
        for (i in 4 until result.size - 1) result[result.size - 1] = (result[result.size - 1] + result[i]).toByte()
        return result
    }

    fun header(tag: Int, size: Int, bytes: Int): ByteArray {
        val result = ByteArray(bytes)
        for (i in 0 until 4) result[i] = 0xFE.toByte()
        result[4] = tag.toByte()
        result[5] = (size shr 8).toByte()
        result[6] = size.toByte()
        result[7] = (result[5] + result[6]).toByte()
        return result
    }

    fun little(bytes: ByteArray, offset: Int, value: Long, count: Int) {
        for (i in 0 until count) bytes[offset + i] = (value shr (8 * i)).toByte()
    }
}
