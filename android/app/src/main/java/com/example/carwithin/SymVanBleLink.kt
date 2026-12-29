package com.example.carwithin

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

internal enum class SymVanPhase { IDLE, SCAN, CONNECT, DISCOVER, STREAMING, RECONNECT, FAILED }

internal data class SymVanState(
    val enabled: Boolean = false,
    val saved: SymVanDevice? = null,
    val devices: List<SymVanDevice> = emptyList(),
    val phase: SymVanPhase = SymVanPhase.IDLE,
    val status: String = "未连接",
    val reading: SymVanBleProtocol.SymVanReading? = null,
    val raw: Map<Int, ByteArray> = emptyMap(),
    val fresh: Boolean = false,
    val updatedAt: Long = 0L,
    /** 蓝牙/附近设备权限未授予：车况页提示条给出「去授权」。 */
    val permissionNeeded: Boolean = false,
    /** 自动识别扫描到多台车机蓝牙：不自动乱连，提示去设置选择。 */
    val multipleFound: Boolean = false,
    val log: List<String> = emptyList(),
)

/**
 * 三阳 VAN 车机 BLE 只读连接：扫描 → 连接 → 发现服务 → 订阅通知 → 下发 0x31 → 接收 0x32/0x33。
 * 事务状态由主线程 Looper 独占，所有 GATT 回调先 post 回主线程再处理。
 */
@SuppressLint("MissingPermission")
internal class SymVanBleLink(
    private val context: Context,
    private val log: (String) -> Unit = {},
) {
    companion object {
        const val SERVICE_UUID = "0000b360-d6d8-c7ec-bdf0-eab1bfc6bcbc"
        const val CHAR_NOTIFY_1 = "0000b362-d6d8-c7ec-bdf0-eab1bfc6bcbc"
        const val CHAR_NOTIFY_2 = "0000b363-d6d8-c7ec-bdf0-eab1bfc6bcbc"
        const val CHAR_WRITE = "0000b364-d6d8-c7ec-bdf0-eab1bfc6bcbc"
        const val CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"
        private const val REQUESTED_MTU = 247
        private const val ATT_HEADER = 3
        private const val SCAN_MS = 7_000L
        private const val CONNECT_TIMEOUT_MS = 15_000L
        private const val STALE_MS = 30_000L
        private const val MAX_RECONNECT = 3
        private val AUTO_NAME_HINTS = listOf("SYM", "VAN", "HUD", "MOTOFUN", "EASYCONN", "YUNMO")

        fun permissions(scan: Boolean): Array<String> = when {
            Build.VERSION.SDK_INT >= 31 -> if (scan)
                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            else arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
            Build.VERSION.SDK_INT < 31 && scan -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            else -> emptyArray()
        }
    }

    private val main = Handler(Looper.getMainLooper())
    /** BLE binder 调用专用后台线程：华为等厂商栈上 connectGatt/startScan/writeDescriptor 可能阻塞数秒，放主线程会 ANR。 */
    private val workerThread = HandlerThread("SymVanBleWorker").also { it.start() }
    private val worker = Handler(workerThread.looper)
    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val store = SymVanStore(context)
    private val serviceUuid = UUID.fromString(SERVICE_UUID)
    private val notifyUuids = listOf(UUID.fromString(CHAR_NOTIFY_1), UUID.fromString(CHAR_NOTIFY_2))
    private val writeUuid = UUID.fromString(CHAR_WRITE)
    private val cccdUuid = UUID.fromString(CCCD_UUID)

    private val initial = store.snapshot()
    private val mutableState = MutableStateFlow(
        SymVanState(
            enabled = store.enabled,
            saved = store.device(),
            reading = initial?.first,
            updatedAt = initial?.second ?: 0L,
            fresh = false,
            status = "未连接",
        )
    )
    val state = mutableState.asStateFlow()

    private var scanCallback: ScanCallback? = null
    @Volatile private var gatt: BluetoothGatt? = null
    @Volatile private var target: SymVanDevice? = null
    private var assembler = SymVanBleProtocol.StreamAssembler()
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var writeLimit = 20
    private var usingNoResponse = false
    private var pendingWrites = ArrayDeque<ByteArray>()
    private var writing = false
    private var timedOut = false
    private var notifyDescriptorsLeft = 0
    private var subscribedOk = 0
    private var requestStarted = false
    private var got33 = false
    private var reconnectAttempts = 0
    private var userStopped = true
    private var retryTimer: Runnable? = null
    private var requestTimer: Runnable? = null
    private var f2Timer: Runnable? = null
    private var freshTimer: Runnable? = null
    private var connectTimer: Runnable? = null
    private var scanTimer: Runnable? = null
    private var discoverTimer: Runnable? = null
    private var logRing = ArrayDeque<String>()
    private var autoScanning = false
    private var autoScanAttempt = 0
    private var autoCandidates = mutableListOf<SymVanDevice>()
    private var persistAfterVerify: SymVanDevice? = null

    // MARK: 对外操作

    /** 已有保存设备且启用时直连（设置页打开时使用）。 */
    fun startIfSaved() {
        val saved = state.value.saved ?: return
        if (!state.value.enabled) return
        if (state.value.phase == SymVanPhase.IDLE || state.value.phase == SymVanPhase.FAILED) {
            connect(saved, auto = true)
        }
    }

    /**
     * 车况页打开时调用：已保存车机且启用 → 直接连接；
     * 未保存 → 自动扫描并按广播特征（服务 b360 / 车机名称线索）筛候选，仅单一候选时自动连接，
     * 连接后仍以 GATT 发现 b360 服务为最终判定并记住设备。
     */
    fun autoStart() {
        val s = state.value
        if (s.saved != null && s.enabled) {
            if (!checkBluetooth(scan = false)) return
            if (s.phase == SymVanPhase.IDLE || s.phase == SymVanPhase.FAILED) {
                reconnectAttempts = 0
                connect(s.saved, auto = true)
            }
            return
        }
        if (!checkBluetooth(scan = true)) return
        autoScanAttempt = 0
        beginAutoScan()
    }

    fun setEnabled(enabled: Boolean) {
        store.enabled = enabled
        mutableState.value = state.value.copy(enabled = enabled)
        if (!enabled) stop("已关闭自动连接")
    }

    fun scan() {
        autoScanning = false
        autoCandidates.clear()
        if (!checkBluetooth(scan = true)) return
        if (state.value.phase !in listOf(SymVanPhase.IDLE, SymVanPhase.SCAN, SymVanPhase.FAILED, SymVanPhase.RECONNECT)) {
            disconnectLink()
        }
        startScan(auto = false)
    }

    private fun beginAutoScan() {
        autoScanning = true
        autoCandidates.clear()
        if (!checkBluetooth(scan = true)) { autoScanning = false; return }
        if (state.value.phase !in listOf(SymVanPhase.IDLE, SymVanPhase.SCAN, SymVanPhase.FAILED, SymVanPhase.RECONNECT)) {
            disconnectLink()
        }
        startScan(auto = true)
    }

    private fun startScan(auto: Boolean) {
        stopScan()
        cancelRetry()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                main.post {
                    if (scanCallback !== this) return@post
                    val device = result.device ?: return@post
                    val name = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                        ?: runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "未知设备"
                    val found = SymVanDevice(device.address, name)
                    addFoundDevice(found)
                    if (auto && isVehicleCandidate(result, name)) addAutoCandidate(found)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                main.post {
                    if (scanCallback !== this) return@post
                    stopScan()
                    autoScanning = false
                    update(SymVanPhase.FAILED, "蓝牙扫描失败（$errorCode）")
                }
            }
        }
        scanCallback = callback
        mutableState.value = state.value.copy(devices = emptyList(), multipleFound = false)
        update(SymVanPhase.SCAN, if (auto) "正在识别车机蓝牙…" else "正在扫描车辆蓝牙…请先退出手机上的 MotoFUN")
        scanTimer?.let(main::removeCallbacks)
        scanTimer = Runnable {
            if (scanCallback === callback) {
                stopScan()
                if (state.value.phase == SymVanPhase.SCAN) {
                    if (auto) finishAutoScan() else update(SymVanPhase.IDLE, "扫描结束，请选择车辆")
                }
            }
        }.also { main.postDelayed(it, SCAN_MS) }
        // startScan 放后台线程：部分厂商蓝牙栈该调用可能阻塞主线程
        worker.post {
            runCatching {
                val scanner = adapter?.bluetoothLeScanner ?: error("scanner unavailable")
                scanner.startScan(callback)
            }.onFailure {
                main.post {
                    if (scanCallback !== callback) return@post
                    stopScan()
                    autoScanning = false
                    update(SymVanPhase.IDLE, "无法开始蓝牙扫描，请检查蓝牙与权限")
                }
            }
        }
    }

    /** 车机候选：广播含 b360 服务，或名称带车机/三阳线索；最终仍以连上后发现 b360 服务为准。 */
    private fun isVehicleCandidate(result: ScanResult, name: String): Boolean {
        val target = serviceUuid.toString().lowercase(Locale.US)
        val uuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString().lowercase(Locale.US) }.orEmpty()
        if (uuids.any { it == target || it.contains("b360") }) return true
        if (name.isBlank() || name == "未知设备") return false
        val upper = name.uppercase(Locale.US)
        return AUTO_NAME_HINTS.any { upper.contains(it) }
    }

    private fun addAutoCandidate(device: SymVanDevice) {
        if (autoCandidates.none { it.address == device.address } && autoCandidates.size < 12) {
            autoCandidates.add(device)
        }
    }

    private fun finishAutoScan() {
        when {
            autoCandidates.size == 1 -> {
                autoScanning = false
                connect(autoCandidates.first(), auto = true, persist = false)
            }
            autoCandidates.size > 1 -> {
                autoScanning = false
                mutableState.value = state.value.copy(multipleFound = true)
                update(SymVanPhase.IDLE, "发现多台车机蓝牙，请去设置选择")
            }
            else -> {
                autoScanAttempt++
                if (autoScanAttempt > MAX_RECONNECT) {
                    autoScanning = false
                    update(SymVanPhase.FAILED, "未发现车机蓝牙，请确认车机通电并退出 MotoFUN")
                } else {
                    val delay = when (autoScanAttempt) {
                        1 -> 2_000L
                        2 -> 4_000L
                        else -> 8_000L
                    }
                    update(SymVanPhase.RECONNECT, "正在识别车机蓝牙…")
                    cancelRetry()
                    retryTimer = Runnable {
                        if (!userStopped && autoScanning) startScan(auto = true)
                    }.also { main.postDelayed(it, delay) }
                }
            }
        }
    }

    private fun addFoundDevice(device: SymVanDevice) {
        val old = state.value.devices
        val pos = old.indexOfFirst { it.address == device.address }
        if (pos >= 0) {
            if (old[pos] == device) return
            mutableState.value = state.value.copy(devices = old.toMutableList().apply { set(pos, device) })
        } else if (old.size < 120) {
            mutableState.value = state.value.copy(devices = old + device)
        }
    }

    fun connect(device: SymVanDevice, auto: Boolean = false, persist: Boolean = true) {
        if (!checkBluetooth(scan = false)) return
        stopScan()
        cancelRetry()
        autoScanning = false
        if (persist) {
            store.saveDevice(device)
            persistAfterVerify = null
            mutableState.value = state.value.copy(saved = device, enabled = true, multipleFound = false)
        } else {
            // 自动识别的候选先不落盘，等发现 b360 服务确认是车机后再记住
            persistAfterVerify = device
            mutableState.value = state.value.copy(multipleFound = false)
        }
        target = device
        if (!auto) reconnectAttempts = 0
        connectInternal()
    }

    fun retry() {
        mutableState.value = state.value.copy(multipleFound = false)
        val device = state.value.saved
        if (device != null && state.value.enabled) {
            reconnectAttempts = 0
            connect(device)
        } else {
            autoScanAttempt = 0
            autoStart()
        }
    }

    fun disconnect() {
        userStopped = true
        autoScanning = false
        persistAfterVerify = null
        cancelRetry()
        disconnectLink()
        mutableState.value = state.value.copy(permissionNeeded = false, multipleFound = false)
        update(SymVanPhase.IDLE, "未连接")
    }

    fun close() {
        stop("未连接")
        workerThread.quitSafely()
    }

    private fun stop(status: String) {
        userStopped = true
        autoScanning = false
        persistAfterVerify = null
        cancelRetry()
        stopScan()
        disconnectLink()
        update(SymVanPhase.IDLE, status)
    }

    // MARK: 权限与连接

    private fun checkBluetooth(scan: Boolean): Boolean {
        if (!permissions(scan).all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            mutableState.value = state.value.copy(permissionNeeded = true, multipleFound = false)
            update(SymVanPhase.IDLE, "需要蓝牙权限，请授予后重试")
            return false
        }
        if (state.value.permissionNeeded) mutableState.value = state.value.copy(permissionNeeded = false)
        if (adapter?.isEnabled != true) {
            mutableState.value = state.value.copy(multipleFound = false)
            update(SymVanPhase.IDLE, "请先开启手机蓝牙")
            return false
        }
        return true
    }

    private fun connectInternal() {
        val device = target ?: return
        disconnectLink()
        assembler = SymVanBleProtocol.StreamAssembler()
        requestStarted = false
        got33 = false
        userStopped = false
        timedOut = false
        update(SymVanPhase.CONNECT, "正在连接 ${device.name}…")
        // connectGatt 放后台线程并让 GATT 回调也走该线程：厂商栈上该调用可能阻塞数秒造成 ANR
        worker.post {
            val g = runCatching {
                adapter?.getRemoteDevice(device.address)?.connectGatt(
                    context, false, callback, BluetoothDevice.TRANSPORT_LE,
                    BluetoothDevice.PHY_LE_1M, worker,
                )
            }.getOrNull()
            main.post {
                if (target !== device || gatt != null || userStopped) {
                    runCatching { g?.disconnect() }
                    runCatching { g?.close() }
                    return@post
                }
                if (g == null) {
                    scheduleReconnectOrFail("无法连接车辆蓝牙")
                    return@post
                }
                gatt = g
                scheduleConnectTimeout()
            }
        }
    }

    private fun scheduleConnectTimeout() {
        connectTimer?.let(main::removeCallbacks)
        val link = gatt
        connectTimer = Runnable {
            if (gatt === link && state.value.phase in listOf(SymVanPhase.CONNECT, SymVanPhase.DISCOVER)) {
                scheduleReconnectOrFail("连接车机超时，请确认车机已通电并退出 MotoFUN")
            }
        }.also { main.postDelayed(it, CONNECT_TIMEOUT_MS) }
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(link: BluetoothGatt, status: Int, newState: Int) {
            current(link) {
                if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                    if (state.value.phase != SymVanPhase.CONNECT && state.value.phase != SymVanPhase.RECONNECT) return@current
                    log("车机蓝牙已连接，协商 MTU…")
                    worker.post { if (gatt === link) runCatching { link.requestMtu(REQUESTED_MTU) } }
                    // MTU 协商失败/超时不阻塞：1.2s 后无论结果都开始服务发现
                    discoverTimer?.let(main::removeCallbacks)
                    discoverTimer = Runnable {
                        if (gatt === link && state.value.phase == SymVanPhase.CONNECT) discover(link)
                    }.also { main.postDelayed(it, 1_200) }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                    if (userStopped) return@current
                    scheduleReconnectOrFail("车机蓝牙连接已断开（$status）")
                }
            }
        }

        override fun onMtuChanged(link: BluetoothGatt, mtu: Int, status: Int) {
            current(link) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    writeLimit = minOf(mtu - ATT_HEADER, 512)
                    log("MTU 协商成功：$mtu")
                } else {
                    writeLimit = 20
                    log("MTU 协商失败（$status），使用默认 20 字节")
                }
                if (state.value.phase == SymVanPhase.CONNECT) {
                    discoverTimer?.let(main::removeCallbacks)
                    discover(link)
                }
            }
        }

        override fun onServicesDiscovered(link: BluetoothGatt, status: Int) {
            current(link) {
                if (state.value.phase != SymVanPhase.CONNECT) return@current
                val service = link.getService(serviceUuid)
                if (status != BluetoothGatt.GATT_SUCCESS || service == null) {
                    fail("该设备没有 VAN 服务")
                    return@current
                }
                persistAfterVerify?.let { verified ->
                    persistAfterVerify = null
                    store.saveDevice(verified)
                    mutableState.value = state.value.copy(saved = verified, enabled = true)
                }
                val chars = service.characteristics.orEmpty()
                val notifyChars = chars.filter {
                    it.uuid in notifyUuids && it.properties and
                        (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                }
                val writable = chars.firstOrNull { it.uuid == writeUuid && it.isWritable() }
                    ?: chars.firstOrNull { it.isWritable() }
                if (notifyChars.isEmpty() || writable == null) {
                    fail("该设备没有 VAN 通知通道")
                    return@current
                }
                writeCharacteristic = writable
                // 主线程先定好订阅计数：成功入队的 CCCD 由 onDescriptorWrite 回调减数，
                // 后台线程里订阅失败/未入队的由 worker 侧直接减数，两者之和清零即订阅完成
                val cccdTargets = notifyChars.mapNotNull { char ->
                    char.getDescriptor(cccdUuid)?.let { char to it }
                }
                notifyDescriptorsLeft = cccdTargets.size
                update(SymVanPhase.DISCOVER, "已找到 VAN 服务，正在订阅通知…")
                if (cccdTargets.isEmpty()) {
                    fail("该设备没有 VAN 通知通道")
                    return@current
                }
                // CCCD 订阅的 binder 调用放后台线程，避免厂商栈阻塞主线程
                worker.post {
                    for ((char, descriptor) in cccdTargets) {
                        if (gatt !== link) return@post
                        val enabled = runCatching { link.setCharacteristicNotification(char, true) }.getOrDefault(false)
                        val value = if (char.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0)
                            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                        @Suppress("DEPRECATION")
                        val ok = enabled && if (Build.VERSION.SDK_INT >= 33) {
                            runCatching { link.writeDescriptor(descriptor, value) }.getOrDefault(-1) == BluetoothStatusCodes.SUCCESS
                        } else {
                            descriptor.value = value
                            runCatching { link.writeDescriptor(descriptor) }.getOrDefault(false)
                        }
                        if (!ok) {
                            log("订阅 ${char.uuid} 失败")
                            main.post {
                                if (gatt !== link || state.value.phase != SymVanPhase.DISCOVER) return@post
                                notifyDescriptorsLeft = (notifyDescriptorsLeft - 1).coerceAtLeast(0)
                                if (notifyDescriptorsLeft == 0) {
                                    if (subscribedOk == 0) fail("无法订阅车机通知") else beginRequest(link)
                                }
                            }
                        }
                    }
                }
            }
        }

        override fun onDescriptorWrite(link: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            current(link) {
                if (state.value.phase != SymVanPhase.DISCOVER) return@current
                if (status != BluetoothGatt.GATT_SUCCESS) log("订阅通知失败（$status）") else subscribedOk++
                notifyDescriptorsLeft = (notifyDescriptorsLeft - 1).coerceAtLeast(0)
                if (notifyDescriptorsLeft == 0) {
                    if (subscribedOk == 0) fail("车机拒绝订阅通知")
                    else beginRequest(link)
                }
            }
        }

        override fun onCharacteristicChanged(
            link: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid in notifyUuids) received(link, value.copyOf())
        }

        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicChanged(link: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33 && characteristic.uuid in notifyUuids) {
                characteristic.value?.let { received(link, it.copyOf()) }
            }
        }

        override fun onCharacteristicWrite(link: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            current(link) {
                if (!writing) return@current
                writing = false
                if (status != BluetoothGatt.GATT_SUCCESS && !usingNoResponse) {
                    // 有响应写入被拒绝：降级为无响应重试一次
                    log("写入失败（$status），降级为无响应写入")
                    usingNoResponse = true
                    pump(link)
                } else {
                    pump(link)
                }
            }
        }
    }

    private fun BluetoothGattCharacteristic.isWritable(): Boolean =
        properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or
            BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0

    private fun current(link: BluetoothGatt, action: () -> Unit) {
        main.post {
            if (gatt !== link) return@post
            try {
                action()
            } catch (_: SecurityException) {
                fail("蓝牙权限已撤销")
            }
        }
    }

    private fun discover(link: BluetoothGatt) {
        update(SymVanPhase.DISCOVER, "正在查找 VAN 服务…")
        worker.post {
            if (gatt === link && !runCatching { link.discoverServices() }.getOrDefault(false)) {
                main.post { if (gatt === link) fail("无法发现车机服务") }
            }
        }
    }

    // MARK: 0x31 请求与数据接收

    private fun beginRequest(link: BluetoothGatt) {
        if (requestStarted) return
        requestStarted = true
        update(SymVanPhase.DISCOVER, "正在请求车况数据…")
        enqueue(SymVanBleProtocol.supportFrame(SymVanBleProtocol.SUPPORT_KEYS_F1), link)
        // 1s 内没有 0x33 再补 F2（加 0x0E），之后每 15s 重发 F2 直到收到 0x33
        f2Timer?.let(main::removeCallbacks)
        f2Timer = Runnable {
            if (gatt !== link || got33) return@Runnable
            log("下发 F2 支持列表")
            enqueue(SymVanBleProtocol.supportFrame(SymVanBleProtocol.SUPPORT_KEYS_F2), link)
            requestTimer?.let(main::removeCallbacks)
            requestTimer = object : Runnable {
                override fun run() {
                    if (gatt !== link || got33) return
                    enqueue(SymVanBleProtocol.supportFrame(SymVanBleProtocol.SUPPORT_KEYS_F2), link)
                    main.postDelayed(this, 15_000)
                }
            }.also { main.postDelayed(it, 15_000) }
        }.also { main.postDelayed(it, 1_000) }
        startFreshMonitor(link)
    }

    private fun enqueue(data: ByteArray, link: BluetoothGatt) {
        if (pendingWrites.size >= 16) {
            log("写入队列已满，丢弃最早一帧")
            pendingWrites.removeFirst()
        }
        pendingWrites.addLast(data)
        pump(link)
    }

    private fun pump(link: BluetoothGatt) {
        if (writing || pendingWrites.isEmpty()) return
        val char = writeCharacteristic ?: return
        val data = pendingWrites.removeFirst()
        if (data.size > writeLimit) {
            log("写入长度 ${data.size} 超过当前 MTU 限制 $writeLimit")
        }
        val writeType = if (usingNoResponse || char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE == 0)
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        writing = true // 主线程先占位，防止上一帧完成回调到来前重复下发下一帧
        // GATT 写入放后台线程，避免厂商栈阻塞主线程
        worker.post {
            @Suppress("DEPRECATION")
            val ok = if (gatt !== link) false else if (Build.VERSION.SDK_INT >= 33) {
                runCatching { link.writeCharacteristic(char, data, writeType) }.getOrDefault(-1) ==
                    BluetoothStatusCodes.SUCCESS
            } else {
                runCatching {
                    char.value = data
                    char.writeType = writeType
                    link.writeCharacteristic(char)
                }.getOrDefault(false)
            }
            main.post {
                if (gatt !== link) return@post
                if (!ok) {
                    writing = false
                    log("写入请求未接受")
                    return@post
                }
                writing = writeType == BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                if (!writing) pump(link)
            }
        }
    }

    private fun received(link: BluetoothGatt, bytes: ByteArray) = current(link) {
        log("通知 ${bytes.size}B：${hex(bytes)}")
        assembler.feed(bytes).forEach { frame -> handle(frame) }
    }

    private fun handle(frame: SymVanBleProtocol.Frame) {
        when (frame.cmd) {
            SymVanBleProtocol.Cmd.HANDSHAKE -> log("0x30 握手/型号：${String(frame.payload)}")
            SymVanBleProtocol.Cmd.SUPPORT -> log("设备支持列表 0x31：${hex(frame.payload)}")
            SymVanBleProtocol.Cmd.REALTIME, SymVanBleProtocol.Cmd.NON_REALTIME -> {
                val result = SymVanBleProtocol.parseTlv(frame.payload)
                result.unknownKey?.let { log("未知 key 0x${it.toString(16)}，停止解析本帧") }
                if (result.truncated) log("TLV 截断，忽略剩余字节")
                val partial = result.reading
                if (!partial.hasAny()) return
                val merged = state.value.reading?.merge(partial) ?: partial
                val now = System.currentTimeMillis()
                val rawMap = state.value.raw.toMutableMap()
                rawMap[frame.cmd] = frame.payload
                if (frame.cmd == SymVanBleProtocol.Cmd.NON_REALTIME) got33 = true
                mutableState.value = state.value.copy(
                    reading = merged,
                    raw = rawMap,
                    fresh = true,
                    updatedAt = now,
                    phase = SymVanPhase.STREAMING,
                    status = "已连接 · 车况实时",
                )
                reconnectAttempts = 0
                runCatching { store.saveSnapshot(merged, now) }
                if (got33) {
                    f2Timer?.let(main::removeCallbacks)
                    requestTimer?.let(main::removeCallbacks)
                    f2Timer = null
                    requestTimer = null
                }
            }
            SymVanBleProtocol.Cmd.OIL_HISTORY -> log("收到 0x35 油耗历史（本期未使用）")
            else -> log("未处理命令 0x${frame.cmd.toString(16)}：${hex(frame.payload)}")
        }
    }

    private fun startFreshMonitor(link: BluetoothGatt) {
        freshTimer?.let(main::removeCallbacks)
        freshTimer = object : Runnable {
            override fun run() {
                if (gatt !== link) return
                val s = state.value
                if (s.phase == SymVanPhase.STREAMING && s.fresh && s.updatedAt > 0 &&
                    SystemClock.elapsedRealtime() > 0 && System.currentTimeMillis() - s.updatedAt > STALE_MS
                ) {
                    mutableState.value = s.copy(fresh = false, status = "数据已过期 · 仍显示上次读数")
                    log("超过 30s 未收到 0x32/0x33，判定数据过期")
                }
                main.postDelayed(this, 5_000)
            }
        }.also { main.postDelayed(it, 5_000) }
    }

    // MARK: 断线重连

    private fun scheduleReconnectOrFail(reason: String) {
        disconnectLink()
        val device = target ?: run { update(SymVanPhase.FAILED, reason); return }
        if (userStopped) return
        reconnectAttempts++
        if (reconnectAttempts > MAX_RECONNECT) {
            persistAfterVerify = null
            update(SymVanPhase.FAILED, "重连失败，点击重试")
            log("重连失败：$reason")
            return
        }
        val delay = when (reconnectAttempts) {
            1 -> 2_000L
            2 -> 4_000L
            else -> 8_000L
        }.coerceAtMost(30_000L)
        update(SymVanPhase.RECONNECT, "连接断开（$reason），${delay / 1000} 秒后重连…")
        cancelRetry()
        retryTimer = Runnable {
            if (!userStopped && target == device) connectInternal()
        }.also { main.postDelayed(it, delay) }
    }

    private fun fail(message: String) {
        persistAfterVerify = null
        disconnectLink()
        update(SymVanPhase.FAILED, message)
        log(message)
    }

    private fun cancelRetry() {
        retryTimer?.let(main::removeCallbacks)
        retryTimer = null
    }

    private fun stopScan() {
        scanTimer?.let(main::removeCallbacks)
        scanTimer = null
        val cb = scanCallback ?: return
        scanCallback = null
        worker.post { runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) } }
    }

    private fun disconnectLink() {
        connectTimer?.let(main::removeCallbacks)
        discoverTimer?.let(main::removeCallbacks)
        f2Timer?.let(main::removeCallbacks)
        requestTimer?.let(main::removeCallbacks)
        freshTimer?.let(main::removeCallbacks)
        connectTimer = null
        discoverTimer = null
        f2Timer = null
        requestTimer = null
        freshTimer = null
        pendingWrites.clear()
        writing = false
        requestStarted = false
        notifyDescriptorsLeft = 0
        subscribedOk = 0
        writeCharacteristic = null
        usingNoResponse = false
        writeLimit = 20
        val link = gatt
        gatt = null
        if (link != null) {
            // disconnect/close 也是 binder 调用，放后台线程执行
            worker.post {
                runCatching { link.disconnect() }
                runCatching { link.close() }
            }
        }
    }

    private fun update(phase: SymVanPhase, status: String) {
        mutableState.value = state.value.copy(phase = phase, status = status)
    }

    private fun log(message: String) {
        val stamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        val line = "$stamp $message"
        logRing.addLast(line)
        while (logRing.size > 100) logRing.removeFirst()
        mutableState.value = state.value.copy(log = logRing.toList())
        runCatching { android.util.Log.d("SymVanBle", line) }
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
}
