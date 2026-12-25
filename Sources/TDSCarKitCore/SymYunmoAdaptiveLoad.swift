// SPDX-License-Identifier: AGPL-3.0-only
// 三阳 Yunmo JPEG 载荷自适应（仅 SYM_YUNMO_TCP，其他车型不受影响）。
//
// 依据仪表每帧回执 A0{0, 帧号} 统计 ACK 往返延迟（RTT）：
// - 快降：ACK 超时 / 写超时直接降至少 2 档；高 RTT 持续 2s 或窗口满等待 ≥600ms 降 1 档；
// - 慢升：低 RTT 连续稳定 60s（降级后稳定窗口逐次加倍，上限 240s）升 1 档，直到回到 L0；
// - 重连继承当前档位（不清零、不回满档），仅清统计并进入 30s 观察冷却，避免重连即冲高再次超时。
//
// 与 Android SymYunmoAdaptiveLoad.kt 阈值和档位语义保持一致；时间统一为毫秒，时钟可注入以便确定性单测。
import Foundation

public final class SymYunmoAdaptiveLoad: @unchecked Sendable {
    public static let maxLevel = 3
    /// ACK 平均 RTT 超过该值视为拥塞，持续 highRttHoldMs 后降档。
    public static let highRttMs = 1_200.0
    public static let highRttHoldMs = 2_000.0
    /// ACK 平均 RTT 低于该值且无超时才计入稳定窗口。
    public static let lowRttMs = 500.0
    public static let stableWindowMs = 60_000.0
    public static let maxStableWindowMs = 240_000.0
    public static let downgradeCooldownMs = 30_000.0
    public static let upgradeCooldownMs = 10_000.0
    /// 窗口满等待达到该时长视为轻度拥塞（正常 30fps 等 1 帧约 33ms，不触发）。
    public static let windowWaitCongestionMs = 600.0

    private static let qualities = [0.6, 0.52, 0.44, 0.38]
    private static let frameRates = [30, 20, 15, 10]
    private static let maxRttSamples = 8
    private static let maxPending = 64

    public static func qualityFor(_ level: Int) -> Double { qualities[clamped(level)] }
    public static func fpsFor(_ level: Int) -> Int { frameRates[clamped(level)] }

    /// 按用户帧率上限缩放档位表：L0=userFps，L1≈2/3、L2≈1/2（不低于基准档），L3 兜底 10。
    /// userFps=30 时与原表 [30,20,15,10] 完全一致；15 → [15,15,15,10]。
    public static func fpsFor(_ level: Int, userFps: Int) -> Int {
        let fps = min(max(userFps, 15), 60)
        let raw: Int
        switch min(max(level, 0), maxLevel) {
        case 0: raw = fps
        case 1: raw = max(20, fps * 2 / 3)
        case 2: raw = max(15, fps / 2)
        default: raw = 10
        }
        return min(raw, fps)
    }

    /// 窗口满拥塞阈值按帧率缩放（30fps 基准 600ms），高帧率下窗口积压更快，避免假拥塞抖动。
    public static func windowWaitMsFor(_ userFps: Int) -> Double {
        if userFps <= 30 { return windowWaitCongestionMs }
        return max(300.0, windowWaitCongestionMs * 30.0 / Double(max(1, userFps)))
    }
    private static func clamped(_ level: Int) -> Int { min(max(level, 0), maxLevel) }

    private let lock = NSLock()
    private let clockMs: () -> Double
    private let onLevelChange: ((Int, Int) -> Void)?
    // Swift 不允许属性与方法同名（level()），内部状态命名为 currentLevel。
    private var currentLevel = 0
    private var currentFps = 30
    private var fpsTable: [Int] = [30, 20, 15, 10]
    private var windowWaitMs = SymYunmoAdaptiveLoad.windowWaitCongestionMs
    private var stableWindow = SymYunmoAdaptiveLoad.stableWindowMs
    private var cooldownUntil = 0.0
    private var highRttSince = -1.0
    private var stableSince = -1.0
    private var rttSamples: [Double] = []
    private var pending: [(id: Int64, sentAt: Double)] = []

    public init(userFps: Int = 30,
                clockMs: @escaping () -> Double = { ProcessInfo.processInfo.systemUptime * 1000 },
                onLevelChange: ((Int, Int) -> Void)? = nil) {
        self.clockMs = clockMs
        self.onLevelChange = onLevelChange
        let limit = min(max(userFps, 15), 60)
        self.currentFps = limit
        self.fpsTable = (0...Self.maxLevel).map { Self.fpsFor($0, userFps: limit) }
        self.windowWaitMs = Self.windowWaitMsFor(limit)
    }

    public func level() -> Int { lock.withLock { currentLevel } }
    public func quality() -> Double { lock.withLock { Self.qualityFor(currentLevel) } }
    public func fps() -> Int { lock.withLock { fpsTable[currentLevel] } }
    /// 指定档位在当前用户上限下的帧率（供外部展示档位变化）。
    public func fpsAt(_ levelAt: Int) -> Int { lock.withLock { fpsTable[min(max(levelAt, 0), Self.maxLevel)] } }
    /// 用户修改帧率档位后更新上限：档位 level 保持，仅重算表与拥塞阈值。
    @discardableResult
    public func updateUserFps(_ newFps: Int) -> Int {
        lock.withLock {
            let v = min(max(newFps, 15), 60)
            guard v != currentFps else { return currentFps }
            currentFps = v
            fpsTable = (0...Self.maxLevel).map { Self.fpsFor($0, userFps: v) }
            windowWaitMs = Self.windowWaitMsFor(v)
            return currentFps
        }
    }
    public func stableWindowMs() -> Double { lock.withLock { stableWindow } }
    /// 无样本时返回 -1，不参与升降判定。
    public func averageRttMs() -> Double {
        lock.withLock { rttSamples.isEmpty ? -1 : rttSamples.reduce(0, +) / Double(rttSamples.count) }
    }

    /// B1 重连：继承档位，清空统计并进入观察冷却，避免重连后立刻冲回高载荷。
    public func startSession(nowMs: Double? = nil) {
        let now = nowMs ?? clockMs()
        lock.withLock {
            rttSamples.removeAll(keepingCapacity: true)
            pending.removeAll(keepingCapacity: true)
            highRttSince = -1
            stableSince = -1
            cooldownUntil = now + Self.downgradeCooldownMs
        }
    }

    /// 每帧写出成功后登记发送时刻，供 ACK 到达时计算 RTT。
    public func onFrameSent(id: Int64, nowMs: Double? = nil) {
        let now = nowMs ?? clockMs()
        lock.withLock {
            pending.append((id, now))
            while pending.count > Self.maxPending { pending.removeFirst() }
        }
    }

    /// 收到 ACK 时结算该帧及之前所有未确认帧的 RTT（仪表可能批量回执）。
    public func onAck(ackId: Int64, nowMs: Double? = nil) {
        let now = nowMs ?? clockMs()
        lock.withLock {
            var remaining: [(id: Int64, sentAt: Double)] = []
            var settled: [Double] = []
            for item in pending {
                if item.id <= ackId {
                    let rtt = now - item.sentAt
                    if rtt >= 0 { settled.append(rtt) }
                } else {
                    remaining.append(item)
                }
            }
            pending = remaining
            for rtt in settled {
                rttSamples.append(rtt)
                if rttSamples.count > Self.maxRttSamples { rttSamples.removeFirst() }
            }
        }
    }

    /// 拥塞信号：severe 为 ACK/写超时，直接降至少 L2；否则降 1 档。返回新档位。
    @discardableResult
    public func onCongestion(severe: Bool, nowMs: Double? = nil) -> Int {
        let now = nowMs ?? clockMs()
        return lock.withLock { applyCongestion(severe: severe, now: now) }
    }

    /// 窗口满实际等待耗时超过阈值时视为轻度拥塞。
    @discardableResult
    public func onWindowWait(waitedMs: Double, nowMs: Double? = nil) -> Int {
        let now = nowMs ?? clockMs()
        return waitedMs >= windowWaitMs ? onCongestion(severe: false, nowMs: now) : level()
    }

    /// 每帧检查：高 RTT 持续触发降档；低 RTT 稳定满稳定窗口后升 1 档。
    @discardableResult
    public func tick(nowMs: Double? = nil) -> Int {
        let now = nowMs ?? clockMs()
        return lock.withLock {
            let avg = rttSamples.isEmpty ? -1 : rttSamples.reduce(0, +) / Double(rttSamples.count)
            if avg >= Self.highRttMs {
                if highRttSince < 0 { highRttSince = now }
                stableSince = -1
                if now - highRttSince >= Self.highRttHoldMs {
                    return applyCongestion(severe: false, now: now)
                }
                return currentLevel
            }
            highRttSince = -1
            if avg >= 0 && avg <= Self.lowRttMs && now >= cooldownUntil {
                if stableSince < 0 { stableSince = now }
                if currentLevel > 0 && now - stableSince >= stableWindow {
                    let from = currentLevel
                    currentLevel -= 1
                    stableSince = -1
                    rttSamples.removeAll(keepingCapacity: true)
                    cooldownUntil = now + Self.upgradeCooldownMs
                    onLevelChange?(from, currentLevel)
                }
            } else {
                stableSince = -1
            }
            return currentLevel
        }
    }

    /// 调用方已持有 lock；与 onCongestion 共享降级逻辑，避免重复加锁。
    private func applyCongestion(severe: Bool, now: Double) -> Int {
        let target = severe ? min(max(currentLevel + 2, 2), Self.maxLevel) : min(currentLevel + 1, Self.maxLevel)
        stableWindow = min(stableWindow * 2, Self.maxStableWindowMs)
        cooldownUntil = now + Self.downgradeCooldownMs
        highRttSince = -1
        stableSince = -1
        rttSamples.removeAll(keepingCapacity: true)
        pending.removeAll(keepingCapacity: true)
        if target != currentLevel {
            let from = currentLevel
            currentLevel = target
            onLevelChange?(from, target)
        }
        return currentLevel
    }
}
