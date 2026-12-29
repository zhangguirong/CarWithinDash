import Combine
import CoreBluetooth
import Foundation

/// 三阳 VAN 车机 BLE 只读连接（扫描 / 连接 / 订阅通知 / 下发 0x31 / 接收 0x32·0x33）。
/// 串行队列持有 CoreBluetooth 状态，对外通过主线程更新的 `state` 暴露。
final class SYMVanBLEConnection: NSObject, ObservableObject {
    struct Device: Equatable, Identifiable {
        let id: UUID
        let name: String
    }

    enum Phase {
        case idle, scan, connect, discover, streaming, reconnect, failed
    }

    struct State {
        var enabled = false
        var saved: Device?
        var devices: [Device] = []
        var phase: Phase = .idle
        var status = CWL("未连接")
        var reading: SYMVanReading?
        var fresh = false
        var updatedAt: Date?
        /// 蓝牙权限被拒绝：车况页提示条给「去授权」并在页面跳系统设置。
        var permissionNeeded = false
        /// 自动识别扫描到多台车机：不自动乱连，提示去设置选择。
        var multipleFound = false
    }

    private static let deviceIDKey = "symVanDeviceID"
    private static let deviceNameKey = "symVanDeviceName"
    private static let enabledKey = "symVanEnabled"
    private static let snapshotKey = "symVanSnapshot"

    @Published private(set) var state = State()

    private let queue = DispatchQueue(label: "CarWithin.symVan.ble")
    private let defaults = UserDefaults.standard
    private var central: CBCentralManager!
    private var peripheral: CBPeripheral?
    private var writeCharacteristic: CBCharacteristic?
    private var discovered: [UUID: CBPeripheral] = [:]
    private var pendingConnectID: UUID?
    private var mutableState = State()
    private var assembler = SYMVanProtocol.StreamAssembler()
    private var target: Device?

    private var generation = 0
    private var userStopped = true
    private var scanRequested = false
    private var autoScanning = false
    private var autoStartWhenReady = false
    private var autoScanAttempt = 0
    private var autoCandidates: [Device] = []
    private var persistAfterVerify: Device?
    private var requestStarted = false
    private var got33 = false
    private var reconnectAttempts = 0
    private var usingNoResponse = false
    private var pendingWrites: [Data] = []
    private var writing = false
    private var writingData: Data?

    private var connectWork: DispatchWorkItem?
    private var scanWork: DispatchWorkItem?
    private var f2Work: DispatchWorkItem?
    private var requestTimer: DispatchSourceTimer?
    private var freshTimer: DispatchSourceTimer?
    private var logRing: [String] = []

    override init() {
        super.init()
        mutableState.enabled = defaults.bool(forKey: Self.enabledKey)
        if let idString = defaults.string(forKey: Self.deviceIDKey), let id = UUID(uuidString: idString) {
            let name = defaults.string(forKey: Self.deviceNameKey) ?? "车机"
            mutableState.saved = Device(id: id, name: name)
        }
        if let snapshot = Self.loadSnapshot() {
            mutableState.reading = snapshot.reading
            mutableState.updatedAt = snapshot.updatedAt
        }
        mutableState.status = CWL("未连接")
        state = mutableState
        central = CBCentralManager(delegate: self, queue: queue)
    }

    deinit {
        freshTimer?.cancel()
        requestTimer?.cancel()
        connectWork?.cancel()
        scanWork?.cancel()
        f2Work?.cancel()
    }

    /// 设置页展示用：已保存车机名称。
    static func savedDeviceName() -> String? {
        UserDefaults.standard.string(forKey: deviceNameKey)
    }

    // MARK: 对外操作

    func startIfSaved() {
        queue.async {
            guard self.mutableState.enabled, let saved = self.mutableState.saved else { return }
            guard self.mutableState.phase == .idle || self.mutableState.phase == .failed else { return }
            self.connectInternal(saved)
        }
    }

    /// 车况页打开时调用：已保存且启用 → 直连；未保存 → 自动扫描识别车机
    /// （候选按 b360 广播/名称线索筛，仅单一候选时自动连接，连上后仍以发现 b360 服务为最终判定并记住）。
    func autoStart() {
        queue.async {
            self.userStopped = false
            self.mutableState.multipleFound = false
            if self.central.state == .unknown || self.central.state == .resetting {
                // 首次创建 CBCentralManager 时状态异步就绪：等 poweredOn 回调再继续
                self.autoStartWhenReady = true
                return
            }
            self.startAutoInternal()
        }
    }

    private func startAutoInternal() {
        if let saved = mutableState.saved, mutableState.enabled {
            guard checkReady(scan: false) else { return }
            if mutableState.phase == .idle || mutableState.phase == .failed {
                reconnectAttempts = 0
                connectInternal(saved)
            }
            return
        }
        guard checkReady(scan: true) else { return }
        autoScanAttempt = 0
        beginAutoScan()
    }

    func setEnabled(_ enabled: Bool) {
        queue.async {
            self.defaults.set(enabled, forKey: Self.enabledKey)
            self.mutableState.enabled = enabled
            if !enabled { self.stopInternal(status: CWL("已关闭自动连接")) }
            self.publish()
        }
    }

    func scan() {
        queue.async {
            self.userStopped = false
            self.scanRequested = true
            self.autoScanning = false
            self.autoCandidates = []
            self.mutableState.multipleFound = false
            self.cancelRetry()
            self.closeLink()
            guard self.checkReady(scan: true) else { return }
            self.beginScan(auto: false)
        }
    }

    private func beginAutoScan() {
        userStopped = false
        scanRequested = true
        autoScanning = true
        autoCandidates = []
        mutableState.multipleFound = false
        cancelRetry()
        closeLink()
        guard checkReady(scan: true) else { autoScanning = false; return }
        beginScan(auto: true)
    }

    func connect(_ device: Device) {
        queue.async {
            self.userStopped = false
            self.scanRequested = false
            self.autoScanning = false
            self.reconnectAttempts = 0
            self.persistAfterVerify = nil
            self.mutableState.multipleFound = false
            self.saveDevice(device)
            self.mutableState.saved = device
            self.mutableState.enabled = true
            self.central.stopScan()
            self.scanWork = Self.cancelled(self.scanWork)
            self.connectInternal(device)
        }
    }

    func retry() {
        queue.async {
            self.mutableState.multipleFound = false
            if let saved = self.mutableState.saved, self.mutableState.enabled {
                self.reconnectAttempts = 0
                self.userStopped = false
                self.connectInternal(saved)
            } else {
                self.autoScanAttempt = 0
                self.userStopped = false
                guard self.checkReady(scan: true) else { return }
                self.beginAutoScan()
            }
        }
    }

    func disconnect() {
        queue.async {
            self.stopInternal(status: CWL("未连接"))
            self.publish()
        }
    }

    func stop() {
        queue.async {
            self.stopInternal(status: CWL("未连接"))
            self.publish()
        }
    }

    // MARK: 连接状态机

    private func checkReady(scan: Bool) -> Bool {
        switch central.state {
        case .poweredOn:
            if mutableState.permissionNeeded {
                mutableState.permissionNeeded = false
                mutableState.multipleFound = false
                publish()
            }
            return true
        case .unauthorized:
            autoScanning = false
            mutableState.phase = .failed
            mutableState.permissionNeeded = true
            mutableState.multipleFound = false
            mutableState.status = CWL("需要蓝牙权限，请到系统设置中允许 CarWithin 使用蓝牙")
            publish()
            return false
        case .unknown, .resetting:
            return false
        default:
            autoScanning = false
            mutableState.phase = .failed
            mutableState.permissionNeeded = false
            mutableState.multipleFound = false
            mutableState.status = CWL("请开启手机蓝牙后重试")
            publish()
            return false
        }
    }

    private func beginScan(auto: Bool) {
        guard scanRequested, !userStopped else { return }
        guard central.state == .poweredOn else {
            autoScanning = false
            if central.state != .unknown && central.state != .resetting {
                mutableState.phase = .failed
                mutableState.permissionNeeded = central.state == .unauthorized
                mutableState.status = mutableState.permissionNeeded
                    ? CWL("需要蓝牙权限，请到系统设置中允许 CarWithin 使用蓝牙")
                    : CWL("请开启手机蓝牙后重试")
                publish()
            }
            return
        }
        central.stopScan()
        mutableState.devices = []
        mutableState.phase = .scan
        mutableState.status = auto ? CWL("正在识别车机蓝牙…") : CWL("正在扫描车辆蓝牙…请先退出手机上的 MotoFUN")
        publish()
        central.scanForPeripherals(withServices: nil, options: [CBCentralManagerScanOptionAllowDuplicatesKey: false])
        let token = generation
        let work = DispatchWorkItem { [weak self] in
            guard let self, token == self.generation else { return }
            self.central.stopScan()
            if self.mutableState.phase == .scan {
                if auto {
                    self.finishAutoScan()
                } else {
                    self.mutableState.phase = .idle
                    self.mutableState.status = CWL("扫描结束，请选择车辆")
                    self.publish()
                }
            }
        }
        scanWork = Self.cancelled(scanWork)
        scanWork = work
        queue.asyncAfter(deadline: .now() + 7, execute: work)
    }

    /// 车机候选：广播含 b360 服务，或名称带车机/三阳线索；最终仍以连上后发现 b360 服务为准。
    private func isVehicleCandidate(_ p: CBPeripheral, advertisementData: [String: Any]) -> Bool {
        if let uuids = advertisementData[CBAdvertisementDataServiceUUIDsKey] as? [CBUUID],
           uuids.contains(where: { $0.uuidString.lowercased().contains("b360") }) {
            return true
        }
        let name = p.name ?? (advertisementData[CBAdvertisementDataLocalNameKey] as? String) ?? ""
        guard !name.isEmpty else { return false }
        let upper = name.uppercased()
        return ["SYM", "VAN", "HUD", "MOTOFUN", "EASYCONN", "YUNMO"].contains(where: { upper.contains($0) })
    }

    private func finishAutoScan() {
        if autoCandidates.count == 1 {
            autoScanning = false
            connectInternal(autoCandidates[0], persist: false)
        } else if autoCandidates.count > 1 {
            autoScanning = false
            mutableState.multipleFound = true
            mutableState.phase = .idle
            mutableState.status = CWL("发现多台车机蓝牙，请去设置选择")
            publish()
        } else {
            autoScanAttempt += 1
            if autoScanAttempt > 3 {
                autoScanning = false
                mutableState.phase = .failed
                mutableState.status = CWL("未发现车机蓝牙，请确认车机通电并退出 MotoFUN")
                publish()
            } else {
                let delay: TimeInterval = autoScanAttempt == 1 ? 2 : (autoScanAttempt == 2 ? 4 : 8)
                mutableState.phase = .reconnect
                mutableState.status = CWL("正在识别车机蓝牙…")
                publish()
                let token = generation
                queue.asyncAfter(deadline: .now() + delay) { [weak self] in
                    guard let self, token == self.generation, !self.userStopped, self.autoScanning else { return }
                    self.beginAutoScan()
                }
            }
        }
    }

    private func connectInternal(_ device: Device, persist: Bool = true) {
        userStopped = false
        scanRequested = false
        autoScanning = false
        closeLink()
        generation += 1
        let token = generation
        target = device
        if persist {
            persistAfterVerify = nil
            saveDevice(device)
            mutableState.saved = device
            mutableState.enabled = true
        } else {
            // 自动识别的候选先不落盘，等发现 b360 服务确认是车机后再记住
            persistAfterVerify = device
        }
        pendingConnectID = nil
        mutableState.multipleFound = false
        mutableState.devices = []
        mutableState.phase = .connect
        mutableState.status = CWL("正在连接 ") + device.name + "…"
        publish()
        if let known = discovered[device.id] ?? central.retrievePeripherals(withIdentifiers: [device.id]).first {
            attachAndConnect(known)
        } else {
            pendingConnectID = device.id
            // 车机未在系统缓存中：先扫描再按标识连接
            scanRequested = true
            if central.state == .poweredOn {
                central.scanForPeripherals(withServices: nil, options: nil)
                let work = DispatchWorkItem { [weak self] in
                    guard let self, token == self.generation, self.peripheral == nil else { return }
                    self.fail(CWL("未找到车机，请确认车机已通电并重新扫描"))
                }
                connectWork = Self.cancelled(connectWork)
                connectWork = work
                queue.asyncAfter(deadline: .now() + 15, execute: work)
            }
        }
    }

    private func attachAndConnect(_ p: CBPeripheral) {
        peripheral = p
        p.delegate = self
        central.connect(p, options: nil)
        let token = generation
        let work = DispatchWorkItem { [weak self] in
            guard let self, token == self.generation, self.peripheral === p else { return }
            if self.mutableState.phase == .connect || self.mutableState.phase == .discover {
                self.scheduleReconnectOrFail(CWL("连接车机超时，请确认车机已通电并退出 MotoFUN"))
            }
        }
        connectWork = Self.cancelled(connectWork)
        connectWork = work
        queue.asyncAfter(deadline: .now() + 15, execute: work)
    }

    private func beginRequest() {
        guard !requestStarted, let p = peripheral, writeCharacteristic != nil else { return }
        requestStarted = true
        mutableState.phase = .discover
        mutableState.status = CWL("正在请求车况数据…")
        publish()
        enqueue(Data(SYMVanProtocol.supportFrame(SYMVanProtocol.supportKeysF1)), peripheral: p)
        let token = generation
        let f2 = DispatchWorkItem { [weak self] in
            guard let self, token == self.generation, !self.got33, self.peripheral === p else { return }
            self.enqueue(Data(SYMVanProtocol.supportFrame(SYMVanProtocol.supportKeysF2)), peripheral: p)
            self.startF2Timer(token: token, peripheral: p)
        }
        f2Work = Self.cancelled(f2Work)
        f2Work = f2
        queue.asyncAfter(deadline: .now() + 1, execute: f2)
        startFreshMonitor(token: token, peripheral: p)
    }

    private func startF2Timer(token: Int, peripheral p: CBPeripheral) {
        requestTimer?.cancel()
        let timer = DispatchSource.makeTimerSource(queue: queue)
        timer.schedule(deadline: .now() + 15, repeating: 15)
        timer.setEventHandler { [weak self] in
            guard let self, token == self.generation, !self.got33, self.peripheral === p else { return }
            self.enqueue(Data(SYMVanProtocol.supportFrame(SYMVanProtocol.supportKeysF2)), peripheral: p)
        }
        requestTimer = timer
        timer.resume()
    }

    private func startFreshMonitor(token: Int, peripheral p: CBPeripheral) {
        freshTimer?.cancel()
        let timer = DispatchSource.makeTimerSource(queue: queue)
        timer.schedule(deadline: .now() + 5, repeating: 5)
        timer.setEventHandler { [weak self] in
            guard let self, token == self.generation, self.peripheral === p else { return }
            guard self.mutableState.phase == .streaming, self.mutableState.fresh, let updated = self.mutableState.updatedAt else { return }
            if Date().timeIntervalSince(updated) > 30 {
                self.mutableState.fresh = false
                self.mutableState.status = CWL("数据已过期 · 仍显示上次读数")
                self.log(CWL("超过 30s 未收到 0x32/0x33，判定数据过期"))
                self.publish()
            }
        }
        freshTimer = timer
        timer.resume()
    }

    // MARK: 写入队列

    private func enqueue(_ data: Data, peripheral p: CBPeripheral) {
        pendingWrites.append(data)
        pump(p)
    }

    private func pump(_ p: CBPeripheral) {
        guard !writing, !pendingWrites.isEmpty, let ch = writeCharacteristic else { return }
        let data = pendingWrites.removeFirst()
        let canWriteWithResponse = ch.properties.contains(.write)
        if usingNoResponse || !canWriteWithResponse {
            guard ch.properties.contains(.writeWithoutResponse), p.canSendWriteWithoutResponse else {
                pendingWrites.insert(data, at: 0)
                return
            }
            p.writeValue(data, for: ch, type: .withoutResponse)
            queue.asyncAfter(deadline: .now() + 0.08) { [weak self] in self?.pump(p) }
        } else {
            writing = true
            writingData = data
            p.writeValue(data, for: ch, type: .withResponse)
        }
    }

    // MARK: 数据处理

    private func handle(_ frame: SYMVanProtocol.Frame) {
        switch frame.cmd {
        case SYMVanCommand.handshake:
            log(CWL("0x30 握手/型号：") + (String(data: Data(frame.payload), encoding: .utf8) ?? ""))
        case SYMVanCommand.support:
            log(CWL("设备支持列表 0x31：") + frame.payload.map { String(format: "%02X", $0) }.joined(separator: " "))
        case SYMVanCommand.realtime, SYMVanCommand.nonRealtime:
            let result = SYMVanProtocol.parseTLV(frame.payload)
            if let unknown = result.unknownKey {
                log(CWL("未知 key 0x") + String(format: "%02X", unknown) + CWL("，停止解析本帧"))
            }
            guard result.reading.hasAny else { return }
            let merged = mutableState.reading?.merge(result.reading) ?? result.reading
            mutableState.reading = merged
            mutableState.fresh = true
            mutableState.updatedAt = Date()
            mutableState.phase = .streaming
            mutableState.status = CWL("已连接 · 车况实时")
            if frame.cmd == SYMVanCommand.nonRealtime { got33 = true }
            reconnectAttempts = 0
            if got33 {
                f2Work = Self.cancelled(f2Work)
                requestTimer?.cancel()
                requestTimer = nil
            }
            Self.saveSnapshot(merged, at: Date())
            publish()
        case SYMVanCommand.oilHistory:
            log(CWL("收到 0x35 油耗历史（本期未使用）"))
        default:
            log(CWL("未处理命令 0x") + String(format: "%02X", frame.cmd))
        }
    }

    // MARK: 重连与清理

    private func scheduleReconnectOrFail(_ reason: String) {
        let device = target
        closePeripheralOnly()
        guard !userStopped, let device else {
            mutableState.phase = .failed
            mutableState.status = reason
            publish()
            return
        }
        reconnectAttempts += 1
        if reconnectAttempts > 3 {
            persistAfterVerify = nil
            mutableState.phase = .failed
            mutableState.status = CWL("重连失败，点击重试")
            log(CWL("重连失败：") + reason)
            publish()
            return
        }
        let delay: TimeInterval = reconnectAttempts == 1 ? 2 : (reconnectAttempts == 2 ? 4 : 8)
        mutableState.phase = .reconnect
        mutableState.status = reason + CWL("，") + String(format: "%.0f", delay) + CWL(" 秒后重连…")
        publish()
        let token = generation
        queue.asyncAfter(deadline: .now() + delay) { [weak self] in
            guard let self, token == self.generation, !self.userStopped, self.target == device else { return }
            self.connectInternal(device)
        }
    }

    private func fail(_ message: String) {
        persistAfterVerify = nil
        closePeripheralOnly()
        mutableState.phase = .failed
        mutableState.status = message
        log(message)
        publish()
    }

    private func stopInternal(status: String) {
        userStopped = true
        scanRequested = false
        autoScanning = false
        persistAfterVerify = nil
        pendingConnectID = nil
        cancelRetry()
        closeLink()
        mutableState.phase = .idle
        mutableState.status = status
        mutableState.fresh = false
        mutableState.devices = []
        mutableState.permissionNeeded = false
        mutableState.multipleFound = false
    }

    private func cancelRetry() {
        connectWork = Self.cancelled(connectWork)
        scanWork = Self.cancelled(scanWork)
    }

    private static func cancelled(_ work: DispatchWorkItem?) -> DispatchWorkItem? {
        work?.cancel()
        return nil
    }

    private func closePeripheralOnly() {
        connectWork = Self.cancelled(connectWork)
        f2Work = Self.cancelled(f2Work)
        requestTimer?.cancel(); requestTimer = nil
        freshTimer?.cancel(); freshTimer = nil
        pendingWrites.removeAll()
        writing = false
        writingData = nil
        requestStarted = false
        usingNoResponse = false
        got33 = false
        writeCharacteristic = nil
        assembler.reset()
        if let p = peripheral {
            p.delegate = nil
            central.cancelPeripheralConnection(p)
        }
        peripheral = nil
    }

    private func closeLink() {
        generation += 1
        central.stopScan()
        closePeripheralOnly()
    }

    // MARK: 存储与发布

    private func saveDevice(_ device: Device) {
        defaults.set(device.id.uuidString, forKey: Self.deviceIDKey)
        defaults.set(device.name, forKey: Self.deviceNameKey)
        defaults.set(true, forKey: Self.enabledKey)
    }

    private static func saveSnapshot(_ reading: SYMVanReading, at date: Date) {
        var obj: [String: Any] = ["updatedAt": date.timeIntervalSince1970]
        if let v = reading.oilPercent { obj["oilPercent"] = v }
        if let v = reading.coolantC { obj["coolantC"] = v }
        if let v = reading.gear { obj["gear"] = v }
        if let v = reading.oilTempC { obj["oilTempC"] = v }
        if let v = reading.tirePressureKpa { obj["tirePressureKpa"] = [v.0, v.1] }
        if let v = reading.tireTempC { obj["tireTempC"] = [v.0, v.1] }
        if let v = reading.rangeKm { obj["rangeKm"] = v }
        if let v = reading.tripKm { obj["tripKm"] = v }
        if let v = reading.odometerKm { obj["odometerKm"] = v }
        if let v = reading.avgFuelL100 { obj["avgFuelL100"] = v }
        if let v = reading.voltageV { obj["voltageV"] = v }
        if let v = reading.maxSpeedKph { obj["maxSpeedKph"] = v }
        if let v = reading.maintenanceRemainKm { obj["maintenanceRemainKm"] = v }
        if let v = reading.fault { obj["fault"] = v }
        if let v = reading.speedKph { obj["speedKph"] = v }
        if let v = reading.rpm { obj["rpm"] = v }
        if let data = try? JSONSerialization.data(withJSONObject: obj),
           let raw = String(data: data, encoding: .utf8) {
            UserDefaults.standard.set(raw, forKey: snapshotKey)
        }
    }

    private static func loadSnapshot() -> (reading: SYMVanReading, updatedAt: Date)? {
        guard let raw = UserDefaults.standard.string(forKey: snapshotKey),
              let data = raw.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
        var r = SYMVanReading()
        r.oilPercent = (obj["oilPercent"] as? NSNumber)?.intValue
        r.coolantC = (obj["coolantC"] as? NSNumber)?.intValue
        r.gear = (obj["gear"] as? NSNumber)?.intValue
        r.oilTempC = (obj["oilTempC"] as? NSNumber)?.intValue
        if let a = obj["tirePressureKpa"] as? [NSNumber], a.count == 2 { r.tirePressureKpa = (a[0].intValue, a[1].intValue) }
        if let a = obj["tireTempC"] as? [NSNumber], a.count == 2 { r.tireTempC = (a[0].intValue, a[1].intValue) }
        r.rangeKm = (obj["rangeKm"] as? NSNumber)?.intValue
        r.tripKm = (obj["tripKm"] as? NSNumber)?.intValue
        r.odometerKm = (obj["odometerKm"] as? NSNumber)?.intValue
        r.avgFuelL100 = (obj["avgFuelL100"] as? NSNumber)?.floatValue
        r.voltageV = (obj["voltageV"] as? NSNumber)?.floatValue
        r.maxSpeedKph = (obj["maxSpeedKph"] as? NSNumber)?.floatValue
        r.maintenanceRemainKm = (obj["maintenanceRemainKm"] as? NSNumber)?.intValue
        r.fault = (obj["fault"] as? NSNumber)?.intValue
        r.speedKph = (obj["speedKph"] as? NSNumber)?.intValue
        r.rpm = (obj["rpm"] as? NSNumber)?.intValue
        let ts = (obj["updatedAt"] as? NSNumber)?.doubleValue ?? 0
        return (r, Date(timeIntervalSince1970: ts))
    }

    private func publish() {
        let snapshot = mutableState
        DispatchQueue.main.async { [weak self] in
            self?.state = snapshot
        }
    }

    private func log(_ message: String) {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "HH:mm:ss"
        logRing.append(df.string(from: Date()) + " " + message)
        if logRing.count > 100 { logRing.removeFirst(logRing.count - 100) }
    }
}

// MARK: - CoreBluetooth

extension SYMVanBLEConnection: CBCentralManagerDelegate, CBPeripheralDelegate {
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        if central.state == .poweredOn {
            if mutableState.permissionNeeded {
                mutableState.permissionNeeded = false
                publish()
            }
            if autoStartWhenReady {
                autoStartWhenReady = false
                startAutoInternal()
                return
            }
            if let pending = pendingConnectID, mutableState.phase == .connect {
                if let p = discovered[pending] ?? central.retrievePeripherals(withIdentifiers: [pending]).first {
                    attachAndConnect(p)
                } else {
                    central.scanForPeripherals(withServices: nil, options: nil)
                }
            } else if scanRequested && !userStopped {
                beginScan(auto: autoScanning)
            }
        } else if central.state != .unknown && central.state != .resetting {
            autoScanning = false
            if autoStartWhenReady {
                autoStartWhenReady = false
                startAutoInternal()
                return
            }
            if mutableState.phase != .idle || scanRequested {
                mutableState.phase = .failed
                mutableState.permissionNeeded = central.state == .unauthorized
                mutableState.multipleFound = false
                mutableState.status = mutableState.permissionNeeded
                    ? CWL("需要蓝牙权限，请到系统设置中允许 CarWithin 使用蓝牙")
                    : CWL("请开启手机蓝牙后重试")
                publish()
            }
        }
    }

    func centralManager(_ central: CBCentralManager, didDiscover p: CBPeripheral,
                        advertisementData: [String: Any], rssi RSSI: NSNumber) {
        let name = p.name ?? (advertisementData[CBAdvertisementDataLocalNameKey] as? String) ?? CWL("未知设备")
        discovered[p.identifier] = p
        if autoScanning && isVehicleCandidate(p, advertisementData: advertisementData) {
            let device = Device(id: p.identifier, name: name)
            if autoCandidates.count < 12, !autoCandidates.contains(where: { $0.id == device.id }) {
                autoCandidates.append(device)
            }
        }
        var devices = mutableState.devices
        if let index = devices.firstIndex(where: { $0.id == p.identifier }) {
            let updated = Device(id: p.identifier, name: name)
            if devices[index] != updated {
                devices[index] = updated
                mutableState.devices = devices
                publish()
            }
        } else if devices.count < 120 {
            devices.append(Device(id: p.identifier, name: name))
            mutableState.devices = devices
            publish()
        }
        if pendingConnectID == p.identifier && peripheral == nil {
            pendingConnectID = nil
            central.stopScan()
            attachAndConnect(p)
        } else if let saved = mutableState.saved, saved.id == p.identifier, mutableState.phase == .connect, peripheral == nil,
                  pendingConnectID == nil {
            attachAndConnect(p)
        }
    }

    func centralManager(_ central: CBCentralManager, didConnect p: CBPeripheral) {
        guard p === peripheral else { return }
        connectWork = Self.cancelled(connectWork)
        p.discoverServices([CBUUID(string: SYMVanProtocol.serviceUUID)])
    }

    func centralManager(_ central: CBCentralManager, didFailToConnect p: CBPeripheral, error: Error?) {
        guard p === peripheral else { return }
        if !userStopped { scheduleReconnectOrFail(CWL("车机蓝牙连接失败")) }
    }

    func centralManager(_ central: CBCentralManager, didDisconnectPeripheral p: CBPeripheral, error: Error?) {
        guard p === peripheral else { return }
        if !userStopped { scheduleReconnectOrFail(CWL("车机蓝牙连接已断开")) }
    }

    func peripheral(_ p: CBPeripheral, didDiscoverServices error: Error?) {
        guard p === peripheral else { return }
        guard error == nil,
              let service = p.services?.first(where: { $0.uuid == CBUUID(string: SYMVanProtocol.serviceUUID) }) else {
            fail(CWL("该设备没有 VAN 服务"))
            return
        }
        // 已确认 b360 服务：自动识别的候选设备此时才记住
        if let verified = persistAfterVerify {
            persistAfterVerify = nil
            saveDevice(verified)
            mutableState.saved = verified
            mutableState.enabled = true
            publish()
        }
        p.discoverCharacteristics(nil, for: service)
    }

    func peripheral(_ p: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        guard p === peripheral else { return }
        guard error == nil else {
            fail(CWL("无法发现 VAN 服务特征"))
            return
        }
        let chars = service.characteristics ?? []
        let notifyUUIDs = SYMVanProtocol.notifyUUIDs.map { CBUUID(string: $0) }
        let notifies = chars.filter { c in
            notifyUUIDs.contains(c.uuid) && (c.properties.contains(.notify) || c.properties.contains(.indicate))
        }
        let writable = chars.first(where: {
            $0.uuid == CBUUID(string: SYMVanProtocol.writeUUID) &&
                ($0.properties.contains(.write) || $0.properties.contains(.writeWithoutResponse))
        }) ?? chars.first(where: { $0.properties.contains(.write) || $0.properties.contains(.writeWithoutResponse) })
        guard !notifies.isEmpty, let write = writable else {
            fail(CWL("该设备没有 VAN 通知通道"))
            return
        }
        writeCharacteristic = write
        mutableState.phase = .discover
        mutableState.status = CWL("已找到 VAN 服务，正在订阅通知…")
        publish()
        for c in notifies { p.setNotifyValue(true, for: c) }
    }

    func peripheral(_ p: CBPeripheral, didUpdateNotificationStateFor characteristic: CBCharacteristic, error: Error?) {
        guard p === peripheral else { return }
        if let error {
            log(CWL("订阅通知失败：") + error.localizedDescription)
            return
        }
        guard characteristic.isNotifying, !requestStarted else { return }
        beginRequest()
    }

    func peripheral(_ p: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        guard p === peripheral, error == nil, let data = characteristic.value else { return }
        let bytes = [UInt8](data)
        for frame in assembler.feed(bytes) { handle(frame) }
    }

    func peripheral(_ p: CBPeripheral, didWriteValueFor characteristic: CBCharacteristic, error: Error?) {
        guard p === peripheral, writing else { return }
        writing = false
        let sent = writingData
        writingData = nil
        if let error, !usingNoResponse {
            // 有响应写入被拒绝：降级为无响应重试一次
            log(CWL("写入失败，降级为无响应写入：") + error.localizedDescription)
            usingNoResponse = true
            if let sent { pendingWrites.insert(sent, at: 0) }
        }
        pump(p)
    }

    func peripheralIsReady(toSendWriteWithoutResponse peripheral: CBPeripheral) {
        guard peripheral === self.peripheral else { return }
        pump(peripheral)
    }
}
