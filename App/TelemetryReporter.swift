// SPDX-License-Identifier: AGPL-3.0-only
// CarWithinDash 关键报错自动上报（P1 · iOS，对齐 Android Telemetry.kt）。
// 报错落盘 JSONL 队列，冷启动/手动/重新开启时批量 POST 到腾讯云函数网关；投屏流式进行中不发起网络请求。
import CryptoKit
import Darwin
import Foundation
import Network
import UIKit

private var telemetryCrashMarkerPath: UnsafeMutablePointer<CChar>?

/// 顶层无捕获函数，可转成 C 函数指针交给 `NSSetUncaughtExceptionHandler`。
private func telemetryUncaughtExceptionHandler(_ exception: NSException) {
    TelemetryReporter.recordUncaughtException(exception)
}

/// 信号处理器内只做 async-signal-safe 的标记文件写入（不分配 Swift 对象），下次启动补建 crash 事件。
private let telemetryCrashSignalHandler: @convention(c) (Int32) -> Void = { sig in
    guard let path = telemetryCrashMarkerPath else { return }
    let fd = open(path, O_WRONLY | O_CREAT | O_APPEND, 0o600)
    if fd >= 0 {
        var code: UInt8
        switch sig {
        case SIGABRT: code = 0x41
        case SIGSEGV: code = 0x53
        case SIGBUS: code = 0x42
        case SIGILL: code = 0x49
        case SIGFPE: code = 0x46
        case SIGTRAP: code = 0x54
        default: code = 0x3F
        }
        var first = code
        _ = write(fd, &first, 1)
        var newline: UInt8 = 0x0A
        _ = write(fd, &newline, 1)
        close(fd)
    }
    signal(sig, SIG_DFL)
    raise(sig)
}

private final class TelemetryNetworkState: @unchecked Sendable {
    private let lock = NSLock()
    private var value = "none"

    func attach(_ monitor: NWPathMonitor) {
        monitor.pathUpdateHandler = { [weak self] path in
            let next: String
            if path.status == .satisfied {
                if path.usesInterfaceType(.wifi) { next = "wifi" }
                else if path.usesInterfaceType(.cellular) { next = "cellular" }
                else { next = "other" }
            } else {
                next = "none"
            }
            guard let self else { return }
            self.lock.lock()
            self.value = next
            self.lock.unlock()
            // 网络可用或切换网络（热点→蜂窝、热点→另一 Wi-Fi 等）：立即补传队列（投屏中由 autoFlush 拦截），无需等下次冷启动。
            if next != "none" { TelemetryReporter.autoFlush() }
        }
    }

    var current: String {
        lock.lock(); defer { lock.unlock() }
        return value
    }
}

enum TelemetryReporter {
    private static let endpoint = URL(string: "https://1256175089-323sojpkyl.ap-guangzhou.tencentscf.com")!
    private static let reportKey = "17bc4e146d01e02330e15bd7aa638bb3"
    private static let maxBatch = 10
    private static let maxQueue = 50
    private static let maxEventBytes = 64 * 1024
    private static let maxLogLines = 200
    private static let maxLogBytes = 32 * 1024
    private static let maxStackBytes = 8 * 1024
    private static let dailyLimit = 10
    private static let dedupWindow: TimeInterval = 10 * 60
    private static let keyEnabled = "telemetry.enabled"
    private static let keyDay = "telemetry.day"
    private static let keyDayCount = "telemetry.count"
    private static let keyLastProfile = "telemetry.lastProfile"

    private static let queue = DispatchQueue(label: "CarWithin.telemetry", qos: .utility)
    private static let stateLock = NSLock()
    private static var installed = false
    private static var seen: [String: TimeInterval] = [:]
    private static var lastProfileValue: String?
    /// 投屏中（由 ReceiverViewController 的 running 同步）：自动补传必须跳过，避免干扰流式投屏。
    private static var projecting = false
    /// 手动上报在离线/失败时置 true：即使自动上报开关关闭，网络恢复后也允许补传这条手动事件。
    private static var pendingManualUpload = false

    private static let directory: URL = {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        let dir = base.appendingPathComponent("telemetry", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        var mutable = dir
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? mutable.setResourceValues(values)
        return dir
    }()
    private static var queueURL: URL { directory.appendingPathComponent("queue.jsonl") }
    private static var crashMarkerURL: URL { directory.appendingPathComponent("crash_pending.txt") }

    private static let networkState = TelemetryNetworkState()
    private static let monitor = NWPathMonitor()
    private static let redactMAC = try! NSRegularExpression(pattern: #"(?i)\b(?:[a-f0-9]{2}[:-]){5}[a-f0-9]{2}\b"#)
    private static let redactSecret = try! NSRegularExpression(
        pattern: #"(?i)(?:password|passphrase|psk|token|密码|密钥|WIFI:S:|authorization)\s*[:=：]?.*"#)

    // MARK: - Settings & last profile

    static var isEnabled: Bool {
        get {
            let defaults = UserDefaults.standard
            return defaults.object(forKey: keyEnabled) == nil ? true : defaults.bool(forKey: keyEnabled)
        }
        set { UserDefaults.standard.set(newValue, forKey: keyEnabled) }
    }

    static var lastProfile: String? {
        stateLock.lock(); defer { stateLock.unlock() }
        return lastProfileValue ?? UserDefaults.standard.string(forKey: keyLastProfile)
    }

    static func noteProfile(_ title: String) {
        stateLock.lock()
        lastProfileValue = title
        stateLock.unlock()
        UserDefaults.standard.set(title, forKey: keyLastProfile)
    }

    // MARK: - Install / report / flush

    static func install() {
        stateLock.lock()
        if installed { stateLock.unlock(); return }
        installed = true
        stateLock.unlock()
        installCrashHandlers()
        networkState.attach(monitor)
        monitor.start(queue: DispatchQueue(label: "CarWithin.telemetry.network"))
        // 回到前台（例如从控制中心切回 Wi-Fi/蜂窝）立即尝试补传，不需要重新启动 App。
        _ = NotificationCenter.default.addObserver(forName: UIApplication.didBecomeActiveNotification,
                                                   object: nil, queue: .main) { _ in
            TelemetryReporter.autoFlush()
        }
        flush()
    }

    /// 投屏状态变化（ReceiverViewController.running）；离开投屏时补传之前积压的事件。
    static func setProjecting(_ active: Bool) {
        stateLock.lock(); projecting = active; stateLock.unlock()
        if !active { autoFlush() }
    }

    private static var isProjecting: Bool {
        stateLock.lock(); defer { stateLock.unlock() }
        return projecting
    }

    /// 自动上报（不立即联网，等冷启动/手动/重新开启时 flush）。
    static func report(errType: String, msg: String, profile: String? = nil, stack: String? = nil) {
        guard isEnabled else { return }
        let clippedMsg = String(msg.prefix(200))
        queue.async {
            let signature = "\(errType)|\(String(clippedMsg.prefix(80)))"
            let now = Date().timeIntervalSince1970
            if let last = seen[signature], now - last < dedupWindow { return }
            let defaults = UserDefaults.standard
            let today = dayKey(Date())
            var count = defaults.string(forKey: keyDay) == today ? defaults.integer(forKey: keyDayCount) : 0
            if count >= dailyLimit { return }
            count += 1
            defaults.set(today, forKey: keyDay)
            defaults.set(count, forKey: keyDayCount)
            seen[signature] = now
            let logs = redact(LocalDiagnosticLog.recentLines(maxLines: maxLogLines, maxBytes: maxLogBytes))
            let event = buildEvent(
                errType: errType, msg: clippedMsg, profile: profile ?? lastProfile,
                stack: stack.map { prefixBytes($0, maxBytes: maxStackBytes) }, logs: logs
            )
            if let line = serialize(event) { appendLineSync(line) }
        }
    }

    /// 手动上报：不受开关、去重、每日限额限制，落盘后立即尝试上传。
    static func reportManual(_ text: String) {
        queue.async {
            let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
            let msg = String((trimmed.isEmpty ? "(用户未填写)" : trimmed).prefix(500))
            let logs = redact(LocalDiagnosticLog.recentLines(maxLines: maxLogLines, maxBytes: maxLogBytes))
            let event = buildEvent(errType: "manual", msg: msg, profile: lastProfile, stack: nil, logs: logs)
            // 手动事件插到队首，有积压时也保证这一条进入首批上传，尽快在 GitHub 可见。
            if let line = serialize(event) { appendLineSync(line, front: true) }
            let sent = uploadPendingSync()
            stateLock.lock(); pendingManualUpload = !sent; stateLock.unlock()
        }
    }

    static func flush() { flush(forcingManual: false) }

    private static func flush(forcingManual: Bool) {
        queue.async {
            processPendingCrashMarkersSync()
            guard isEnabled || forcingManual else { return }
            _ = uploadPendingSync()
        }
    }

    /// 网络恢复 / 回到前台 / 结束投屏时的自动补传；投屏流式进行中不发起网络请求。
    fileprivate static func autoFlush() {
        guard !isProjecting else { return }
        stateLock.lock()
        let manual = pendingManualUpload
        stateLock.unlock()
        guard isEnabled || manual else { return }
        flush(forcingManual: true)
    }

    // MARK: - Crash

    private static func installCrashHandlers() {
        if telemetryCrashMarkerPath == nil {
            telemetryCrashMarkerPath = strdup(crashMarkerURL.path)
        }
        NSSetUncaughtExceptionHandler(telemetryUncaughtExceptionHandler)
        for sig in [SIGABRT, SIGSEGV, SIGBUS, SIGILL, SIGFPE, SIGTRAP] {
            signal(sig, telemetryCrashSignalHandler)
        }
    }

    /// C 异常处理器入口；`NSSetUncaughtExceptionHandler` 需要无捕获的 C 函数指针，
    /// 因此由文件顶部全局函数转发到这里，不能直接在闭包里隐式捕获类型上下文。
    fileprivate static func recordUncaughtException(_ exception: NSException) {
        guard isEnabled else { return }
        let name = exception.name.rawValue
        let reason = exception.reason ?? ""
        let stack = Thread.callStackSymbols.joined(separator: "\n")
        let logs = redact(LocalDiagnosticLog.recentLines(maxLines: maxLogLines, maxBytes: maxLogBytes))
        let event = buildEvent(
            errType: "crash", msg: String("\(name): \(reason)".prefix(200)), profile: lastProfile,
            stack: prefixBytes(stack, maxBytes: maxStackBytes), logs: logs
        )
        if let line = serialize(event) { appendLineSync(line) }
    }

    private static func processPendingCrashMarkersSync() {
        guard let data = try? Data(contentsOf: crashMarkerURL), !data.isEmpty else { return }
        try? FileManager.default.removeItem(at: crashMarkerURL)
        guard isEnabled else { return }
        let codes = data.split(separator: 0x0A).compactMap { $0.first }
        let logs = redact(LocalDiagnosticLog.recentLines(maxLines: maxLogLines, maxBytes: maxLogBytes))
        for code in codes.prefix(10) {
            let name: String
            switch code {
            case 0x41: name = "SIGABRT"
            case 0x53: name = "SIGSEGV"
            case 0x42: name = "SIGBUS"
            case 0x49: name = "SIGILL"
            case 0x46: name = "SIGFPE"
            case 0x54: name = "SIGTRAP"
            default: name = "signal"
            }
            let event = buildEvent(errType: "crash", msg: "signal \(name)", profile: lastProfile, stack: nil, logs: logs)
            if let line = serialize(event) { appendLineSync(line) }
        }
    }

    // MARK: - Event / queue / upload

    private static func buildEvent(errType: String, msg: String, profile: String?, stack: String?, logs: String?) -> [String: Any] {
        let profileName: String
        if let profile, !profile.isEmpty { profileName = profile } else { profileName = "?" }
        var event: [String: Any] = [
            "v": 1,
            "platform": "ios",
            "appVersion": Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "?",
            "device": deviceModel(),
            "osVersion": "iOS \(UIDevice.current.systemVersion)",
            "profile": profileName,
            "errType": errType,
            "msg": msg,
            "net": networkState.current,
            "ts": Int(Date().timeIntervalSince1970 * 1000),
            "deviceId": deviceId(),
            "uptimeSec": Int(ProcessInfo.processInfo.systemUptime),
        ]
        if let stack, !stack.isEmpty { event["stack"] = prefixBytes(stack, maxBytes: maxStackBytes) }
        if let logs, !logs.isEmpty { event["logs"] = prefixBytes(logs, maxBytes: maxLogBytes) }
        return event
    }

    private static func serialize(_ event: [String: Any]) -> String? {
        var obj = event
        if let data = try? JSONSerialization.data(withJSONObject: obj, options: []), data.count <= maxEventBytes,
           let line = String(data: data, encoding: .utf8) {
            return line
        }
        if let logs = obj["logs"] as? String { obj["logs"] = prefixBytes(logs, maxBytes: maxLogBytes / 2) }
        if let stack = obj["stack"] as? String { obj["stack"] = prefixBytes(stack, maxBytes: maxStackBytes / 2) }
        if let data = try? JSONSerialization.data(withJSONObject: obj, options: []), data.count <= maxEventBytes,
           let line = String(data: data, encoding: .utf8) {
            return line
        }
        obj.removeValue(forKey: "logs")
        obj.removeValue(forKey: "stack")
        guard let data = try? JSONSerialization.data(withJSONObject: obj, options: []), data.count <= maxEventBytes else { return nil }
        return String(data: data, encoding: .utf8)
    }

    private static func appendLineSync(_ line: String, front: Bool = false) {
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        var lines: [String] = []
        if let text = try? String(contentsOf: queueURL, encoding: .utf8) {
            lines = text.split(separator: "\n", omittingEmptySubsequences: true).map(String.init)
        }
        if front { lines.insert(line, at: 0) } else { lines.append(line) }
        if lines.count > maxQueue { lines = Array(front ? lines.prefix(maxQueue) : lines.suffix(maxQueue)) }
        try? Data((lines.joined(separator: "\n") + "\n").utf8).write(to: queueURL, options: .atomic)
    }

    @discardableResult
    private static func uploadPendingSync() -> Bool {
        guard let text = try? String(contentsOf: queueURL, encoding: .utf8) else { return true }
        let all = text.split(separator: "\n", omittingEmptySubsequences: true).map(String.init)
        guard !all.isEmpty else { return true }
        let batch = Array(all.prefix(maxBatch))
        guard let body = ("[" + batch.joined(separator: ",") + "]").data(using: .utf8) else { return false }
        var request = URLRequest(url: endpoint)
        request.httpMethod = "POST"
        request.timeoutInterval = 20
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue(reportKey, forHTTPHeaderField: "X-Report-Key")
        request.httpBody = body
        let semaphore = DispatchSemaphore(value: 0)
        var status = 0
        let task = URLSession.shared.dataTask(with: request) { _, response, _ in
            if let http = response as? HTTPURLResponse { status = http.statusCode }
            semaphore.signal()
        }
        task.resume()
        if semaphore.wait(timeout: .now() + 25) == .timedOut {
            task.cancel()
            return false
        }
        guard (200...299).contains(status) || (400...499).contains(status) else { return false }
        let remaining = Array(all.dropFirst(batch.count))
        let data = remaining.isEmpty ? Data() : Data((remaining.joined(separator: "\n") + "\n").utf8)
        try? data.write(to: queueURL, options: .atomic)
        if remaining.isEmpty {
            stateLock.lock(); pendingManualUpload = false; stateLock.unlock()
        }
        return true
    }

    // MARK: - Helpers

    private static func redact(_ text: String) -> String {
        var result = text
        let full = NSRange(result.startIndex..., in: result)
        result = redactMAC.stringByReplacingMatches(in: result, range: full, withTemplate: "[MAC]")
        let next = NSRange(result.startIndex..., in: result)
        return redactSecret.stringByReplacingMatches(in: result, range: next, withTemplate: "[敏感内容已隐藏]")
    }

    private static func prefixBytes(_ text: String, maxBytes: Int) -> String {
        let data = Data(text.utf8)
        guard data.count > maxBytes, maxBytes > 0 else { return text }
        var end = data.index(data.startIndex, offsetBy: maxBytes)
        while end > data.startIndex {
            let last = data[data.index(before: end)]
            if last & 0xC0 == 0x80 { end = data.index(before: end); continue }
            if last & 0x80 != 0 {
                let start = data.index(before: end)
                let need = last >= 0xF0 ? 4 : (last >= 0xE0 ? 3 : 2)
                if data.distance(from: start, to: data.endIndex) < need { end = start }
            }
            break
        }
        return String(decoding: data[data.startIndex..<end], as: UTF8.self)
    }

    private static func suffixBytes(_ text: String, maxBytes: Int) -> String {
        let data = Data(text.utf8)
        guard data.count > maxBytes, maxBytes > 0 else { return text }
        var start = data.index(data.endIndex, offsetBy: -maxBytes)
        while start < data.endIndex, (data[start] & 0xC0) == 0x80 { start = data.index(after: start) }
        return String(decoding: data[start..<data.endIndex], as: UTF8.self)
    }

    private static func deviceModel() -> String {
        var system = utsname()
        uname(&system)
        return withUnsafeBytes(of: &system.machine) { String(decoding: $0.prefix { $0 != 0 }, as: UTF8.self) }
    }

    private static func deviceId() -> String {
        let seed = UIDevice.current.identifierForVendor?.uuidString ?? "unknown"
        return SHA256.hash(data: Data(seed.utf8)).prefix(8).map { String(format: "%02x", $0) }.joined()
    }

    private static func dayKey(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyyMMdd"
        return formatter.string(from: date)
    }
}
