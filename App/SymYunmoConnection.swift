// SPDX-License-Identifier: AGPL-3.0-only
// 三阳 26 款 Yunmo 独立连接状态机（TCP 8200 + JPEG）。
// 与通用 YunmoConnection（凯越 625X / 摩托莫里尼 X-Cape 1200）完全分离；P0 行为与迁移前一致。
// Adapted from MOTO-HUB YunmoTransport.kt (16b14b8); Copyright (C) 2026 Vincenzo Buonomano and contributors.
import Darwin
import Foundation
#if SWIFT_PACKAGE
import TDSCarKitCore
#endif

final class SymYunmoConnection: @unchecked Sendable {
    private static let checkQueue = DispatchQueue(label: "CarWithin.SymYunmo.wifiCheck", qos: .utility)
    private let condition = NSCondition()
    private var socket: TailingSocket?
    private var wifiCheck: DispatchSourceTimer?
    private var closed = false
    private var error: Error?
    private var size: (Int, Int)?
    private var confirmed = false
    private var sent: Int64 = -1
    private var acked: Int64 = -1
    private var lastAck = ProcessInfo.processInfo.systemUptime
    private let log: (String) -> Void
    private let adaptive: SymYunmoAdaptiveLoad?

    init(log: @escaping (String) -> Void, adaptive: SymYunmoAdaptiveLoad? = nil) {
        self.log = log
        self.adaptive = adaptive
    }

    func start(local: String, target: String) throws -> (Int, Int) {
        let sock = try TailingSocket.create()
        let timer = DispatchSource.makeTimerSource(queue: Self.checkQueue)
        timer.schedule(deadline: .now() + SymYunmoPolicy.wifiCheckInterval,
                       repeating: SymYunmoPolicy.wifiCheckInterval, leeway: .milliseconds(200))
        timer.setEventHandler { [weak self] in self?.checkWiFi(local) }
        condition.lock()
        if closed { condition.unlock(); timer.resume(); timer.cancel(); sock.close(); throw TailingError.closed }
        socket = sock
        wifiCheck?.cancel()
        wifiCheck = timer
        timer.resume()
        condition.unlock()
        do {
            log("Yunmo TCP connect \(local) → \(target):\(SymYunmoPolicy.port)")
            try sock.connect(localIP: local, remoteIP: target, port: UInt16(SymYunmoPolicy.port))
            log("Yunmo TCP connected; requesting canvas B0 and display A0/06")
            log("Yunmo Wi-Fi 检查已启动（每 \(Int(SymYunmoPolicy.wifiCheckInterval))s）")
            DispatchQueue.global(qos: .userInitiated).async { [self] in receive(sock) }
            try sock.write(SymYunmoProtocol.simple(0xb0, Data([1, 0, 1])), timeout: SymYunmoPolicy.writeTimeout)
            // A1：官方只发一次 A0{6} 且不等 A0/06 回执（仪表从不回 06）。
            if SymYunmoPolicy.waitsForModeConfirm {
                // The dash may report dimensions only after the display mode has been requested.
                for _ in 0..<SymYunmoPolicy.handshakeAttempts {
                    try sock.write(SymYunmoProtocol.simple(0xa0, Data([6])), timeout: SymYunmoPolicy.writeTimeout)
                    condition.lock()
                    let deadline = Date().addingTimeInterval(SymYunmoPolicy.handshakeWait)
                    while !closed && error == nil && !confirmed { if !condition.wait(until: deadline) { break } }
                    let done = confirmed
                    condition.unlock()
                    if done { break }
                }
            } else {
                try sock.write(SymYunmoProtocol.simple(0xa0, Data([6])), timeout: SymYunmoPolicy.writeTimeout)
            }
            condition.lock(); defer { condition.unlock() }
            let deadline = Date().addingTimeInterval(SymYunmoPolicy.dimensionWait)
            while !closed && error == nil && size == nil { if !condition.wait(until: deadline) { break } }
            try checkLocked()
            log("Yunmo handshake state modeConfirmed=\(confirmed) dimensions=\(size.map { "\($0.0)×\($0.1)" } ?? "missing")")
            guard let size, confirmed || SymYunmoPolicy.allowsUnconfirmedMode else {
                throw TailingError.timeout("Yunmo 仪表未确认显示模式或尺寸，请确认仪表处于互联页面")
            }
            if !confirmed {
                log("Yunmo 未收到显示模式确认，按仪表报告的 \(size.0)×\(size.1) 尝试发送 JPEG")
            }
            log("Yunmo 协商 \(size.0)×\(size.1)，JPEG，发送窗口\(SymYunmoPolicy.window)")
            return size
        } catch { close(); throw error }
    }

    private func receive(_ sock: TailingSocket) {
        do {
            while true {
                let f = try SymYunmoProtocol.read(diagnostic: log) { try sock.readExactly($0, timeout: SymYunmoPolicy.socketReadTimeout) }
                if f.command != 0xa0 || f.payload.first != 0 {
                    log(String(format: "Yunmo RX cmd=%02x payloadBytes=%d opcode=%02x", f.command, f.payload.count, f.payload.first ?? 0))
                }
                condition.lock()
                switch f.command {
                case 0x32, 0x33:
                    if let next = SymYunmoProtocol.dimensions(f.payload) {
                        if let old = size, old != next { error = TailingError.protocolFailure("Yunmo 会话内尺寸改变，请重新启动") }
                        else { size = next }
                    }
                case 0xa0:
                    if f.payload.first == 6 { confirmed = true }
                    // C1：A0{5}=简单导航模式（可逆），只有 A0{2} 才视为退出。
                    else if f.payload.first == 2 || (f.payload.first == 5 && SymYunmoPolicy.a0Opcode5MeansExit) {
                        error = TailingError.protocolFailure("仪表已退出画面投屏")
                    }
                    else if let id = SymYunmoProtocol.ack(f.payload), Int64(id) <= sent, Int64(id) > acked {
                        acked = Int64(id); lastAck = ProcessInfo.processInfo.systemUptime
                        adaptive?.onAck(ackId: acked)
                    }
                case 0x34: error = TailingError.protocolFailure("Yunmo 仪表拒绝显示请求")
                default: break
                }
                condition.broadcast(); let failed = error != nil; condition.unlock()
                if failed { return }
            }
        } catch {
            condition.lock(); if !closed { self.error = error }; condition.broadcast(); condition.unlock()
        }
    }

    func send(_ jpeg: Data) throws {
        let (socket, id) = try reserve()
        do {
            try socket.write(SymYunmoProtocol.jpeg(jpeg, id: id), timeout: SymYunmoPolicy.writeTimeout)
        } catch {
            adaptive?.onCongestion(severe: true)
            throw error
        }
        adaptive?.onFrameSent(id: Int64(id))
        adaptive?.tick()
    }

    func checkHealth() throws { condition.lock(); defer { condition.unlock() }; try checkLocked() }

    func waitWritable() throws {
        condition.lock(); defer { condition.unlock() }
        let started = ProcessInfo.processInfo.systemUptime
        let deadline = Date().addingTimeInterval(SymYunmoPolicy.ackWait)
        while !closed && error == nil && sent - acked >= SymYunmoPolicy.window {
            if !condition.wait(until: deadline) {
                adaptive?.onCongestion(severe: true)
                throw TailingError.timeout("Yunmo 等待图片确认")
            }
        }
        adaptive?.onWindowWait(waitedMs: (ProcessInfo.processInfo.systemUptime - started) * 1000)
        try checkLocked()
    }

    private func reserve() throws -> (TailingSocket, UInt32) {
        condition.lock(); defer { condition.unlock() }
        let started = ProcessInfo.processInfo.systemUptime
        let deadline = Date().addingTimeInterval(SymYunmoPolicy.ackWait)
        while !closed && error == nil && sent - acked >= SymYunmoPolicy.window {
            if !condition.wait(until: deadline) {
                adaptive?.onCongestion(severe: true)
                throw TailingError.timeout("Yunmo 等待图片确认")
            }
        }
        try checkLocked()
        adaptive?.onWindowWait(waitedMs: (ProcessInfo.processInfo.systemUptime - started) * 1000)
        if sent >= 0 && sent > acked && ProcessInfo.processInfo.systemUptime - lastAck > SymYunmoPolicy.ackWait {
            adaptive?.onCongestion(severe: true)
            throw TailingError.timeout("Yunmo 图片确认超时")
        }
        guard let socket, sent < Int64(UInt32.max) else { throw TailingError.closed }
        if sent < 0 { lastAck = ProcessInfo.processInfo.systemUptime }
        sent += 1
        return (socket, UInt32(sent))
    }

    private func checkLocked() throws { if closed { throw TailingError.closed }; if let error { throw error } }

    /// B1：定时确认本机仍持有连接时的 Wi-Fi 地址（仪表热点未掉线）；掉线立即置错，由上层触发 2s 重连。
    private func checkWiFi(_ local: String) {
        guard !SymYunmoLinkCheck.addressAvailable(local) else { return }
        condition.lock()
        if !closed && error == nil {
            log("Yunmo Wi-Fi 检查：本机地址 \(local) 已断开")
            error = TailingError.timeout("Yunmo Wi-Fi 已断开")
            condition.broadcast()
        }
        condition.unlock()
    }

    func close() {
        condition.lock()
        guard !closed else { condition.unlock(); return }
        closed = true; let sock = socket; socket = nil
        let timer = wifiCheck; wifiCheck = nil
        condition.broadcast(); condition.unlock()
        timer?.cancel()
        // Closing the socket promptly wakes pending I/O. Teardown is best effort and bounded.
        if let sock {
            if SymYunmoPolicy.sendsExitOnClose {
                try? sock.write(SymYunmoProtocol.simple(0xa0, Data([2])), timeout: 0.15)
                try? sock.write(SymYunmoProtocol.simple(0xa0, Data([5])), timeout: 0.15)
            }
            sock.close()
        }
    }
}

/// B1：本机 Wi-Fi 地址巡检（与官方 SDK `startWifiCheckIfNeed` / `checkWifiAction` 的定时检查语义对应）。
enum SymYunmoLinkCheck {
    /// 是否存在处于 UP 状态的非回环 IPv4 接口仍持有 `ip`；查询失败时返回 true，避免误判断线。
    static func addressAvailable(_ ip: String) -> Bool {
        var list: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&list) == 0 else { return true }
        defer { freeifaddrs(list) }
        var cursor = list
        while let entry = cursor {
            defer { cursor = entry.pointee.ifa_next }
            let flags = Int32(entry.pointee.ifa_flags)
            guard flags & IFF_UP != 0, flags & IFF_LOOPBACK == 0,
                  let address = entry.pointee.ifa_addr,
                  Int32(address.pointee.sa_family) == AF_INET else { continue }
            var host = [CChar](repeating: 0, count: Int(NI_MAXHOST))
            let length = socklen_t(address.pointee.sa_len)
            guard getnameinfo(address, length, &host, socklen_t(host.count), nil, 0, NI_NUMERICHOST) == 0,
                  String(cString: host) == ip else { continue }
            return true
        }
        return false
    }
}
