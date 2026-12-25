import XCTest
@testable import TDSCarKitCore

/// 三阳 Yunmo 载荷自适应状态机单测：快降、慢升、迟滞冷却与重连继承（与 Android 用例一一对应）。
final class SymYunmoAdaptiveLoadTests: XCTestCase {
    private final class Clock {
        var now: Double
        init(_ now: Double = 0) { self.now = now }
        func ms() -> Double { now }
    }

    func testInitialLevelKeepsBaselineQualityAndFPS() {
        let adaptive = SymYunmoAdaptiveLoad(clockMs: Clock().ms)
        XCTAssertEqual(adaptive.level(), 0)
        XCTAssertEqual(adaptive.quality(), 0.6)
        XCTAssertEqual(adaptive.fps(), 30)
        XCTAssertEqual(adaptive.averageRttMs(), -1)
    }

    func testAckSettlesRttForAllEarlierPendingFrames() {
        let adaptive = SymYunmoAdaptiveLoad(clockMs: Clock().ms)
        adaptive.onFrameSent(id: 1, nowMs: 1_000)
        adaptive.onFrameSent(id: 2, nowMs: 1_100)
        adaptive.onFrameSent(id: 3, nowMs: 1_200)
        adaptive.onAck(ackId: 3, nowMs: 1_500)
        // 500 / 400 / 300 → 平均 400ms
        XCTAssertEqual(adaptive.averageRttMs(), 400)
    }

    func testSustainedHighRttDowngradesOneLevelAfterTwoSeconds() {
        let clock = Clock()
        let adaptive = SymYunmoAdaptiveLoad(clockMs: clock.ms)
        adaptive.onFrameSent(id: 1, nowMs: 0)
        adaptive.onAck(ackId: 1, nowMs: 1_500)
        XCTAssertEqual(adaptive.averageRttMs(), 1_500)

        _ = adaptive.tick(nowMs: 0)
        _ = adaptive.tick(nowMs: 1_999)
        XCTAssertEqual(adaptive.level(), 0)
        _ = adaptive.tick(nowMs: 2_000)
        XCTAssertEqual(adaptive.level(), 1)
        XCTAssertEqual(adaptive.quality(), 0.52)
        XCTAssertEqual(adaptive.fps(), 20)
    }

    func testSevereCongestionDropsAtLeastTwoLevelsAndDoublesStableWindow() {
        var changes: [(Int, Int)] = []
        let adaptive = SymYunmoAdaptiveLoad(clockMs: Clock().ms) { changes.append(($0, $1)) }
        _ = adaptive.onCongestion(severe: true, nowMs: 1_000)
        XCTAssertEqual(adaptive.level(), 2)
        XCTAssertEqual(adaptive.quality(), 0.44)
        XCTAssertEqual(adaptive.fps(), 15)
        XCTAssertEqual(adaptive.stableWindowMs(), SymYunmoAdaptiveLoad.stableWindowMs * 2)

        _ = adaptive.onCongestion(severe: true, nowMs: 2_000)
        XCTAssertEqual(adaptive.level(), 3)
        XCTAssertEqual(adaptive.quality(), 0.38)
        XCTAssertEqual(adaptive.fps(), 10)
        XCTAssertEqual(adaptive.stableWindowMs(), SymYunmoAdaptiveLoad.maxStableWindowMs)
        XCTAssertEqual(changes.count, 2)
        XCTAssertEqual(changes[0].0, 0)
        XCTAssertEqual(changes[0].1, 2)
        XCTAssertEqual(changes[1].0, 2)
        XCTAssertEqual(changes[1].1, 3)
    }

    func testWindowWaitOnlyDowngradesAtCongestionThreshold() {
        let adaptive = SymYunmoAdaptiveLoad(clockMs: Clock().ms)
        XCTAssertEqual(adaptive.onWindowWait(waitedMs: SymYunmoAdaptiveLoad.windowWaitCongestionMs - 1, nowMs: 0), 0)
        XCTAssertEqual(adaptive.onWindowWait(waitedMs: SymYunmoAdaptiveLoad.windowWaitCongestionMs, nowMs: 1_000), 1)
    }

    func testUpgradeRequiresCooldownPlusContinuousLowRttStableWindow() {
        let adaptive = SymYunmoAdaptiveLoad(clockMs: Clock().ms)
        _ = adaptive.onCongestion(severe: false, nowMs: 0) // L1，冷却 30s，稳定窗口加倍到 120s
        XCTAssertEqual(adaptive.level(), 1)

        func feedLowRtt(_ now: Double) {
            adaptive.onFrameSent(id: Int64(now / 100), nowMs: now)
            adaptive.onAck(ackId: Int64(now / 100), nowMs: now + 100)
            _ = adaptive.tick(nowMs: now)
        }

        feedLowRtt(30_000)
        feedLowRtt(149_999)
        XCTAssertEqual(adaptive.level(), 1)
        feedLowRtt(150_000) // 30s + 120s 稳定后才回升
        XCTAssertEqual(adaptive.level(), 0)
        XCTAssertEqual(adaptive.quality(), 0.6)
        XCTAssertEqual(adaptive.fps(), 30)
    }

    func testReconnectInheritsLevelAndEntersObservationCooldown() {
        let adaptive = SymYunmoAdaptiveLoad(clockMs: Clock().ms)
        _ = adaptive.onCongestion(severe: true, nowMs: 0) // L2
        adaptive.onFrameSent(id: 1, nowMs: 100)
        adaptive.onAck(ackId: 1, nowMs: 1_500)
        adaptive.startSession(nowMs: 10_000)
        XCTAssertEqual(adaptive.level(), 2)
        XCTAssertEqual(adaptive.averageRttMs(), -1)

        adaptive.onFrameSent(id: 2, nowMs: 10_000)
        adaptive.onAck(ackId: 2, nowMs: 10_100)
        _ = adaptive.tick(nowMs: 39_999)
        XCTAssertEqual(adaptive.level(), 2)
        _ = adaptive.tick(nowMs: 40_000)
        XCTAssertEqual(adaptive.level(), 2)
        _ = adaptive.tick(nowMs: 40_000 + SymYunmoAdaptiveLoad.stableWindowMs * 2)
        XCTAssertEqual(adaptive.level(), 1)
    }

    func testLevelMappingIsClamped() {
        XCTAssertEqual(SymYunmoAdaptiveLoad.qualityFor(-1), 0.6)
        XCTAssertEqual(SymYunmoAdaptiveLoad.fpsFor(99), 10)
        XCTAssertEqual(SymYunmoAdaptiveLoad.maxLevel, 3)
    }
}
