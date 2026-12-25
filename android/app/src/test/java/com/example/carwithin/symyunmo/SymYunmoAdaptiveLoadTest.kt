package com.example.carwithin.symyunmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 三阳 Yunmo 载荷自适应状态机单测：快降、慢升、迟滞冷却与重连继承。
 */
class SymYunmoAdaptiveLoadTest {

    private class Clock(var now: Long = 0L) : () -> Long {
        override fun invoke(): Long = now
    }

    @Test
    fun `initial level keeps q80 at 30fps`() {
        val adaptive = SymYunmoAdaptiveLoad(clockMs = Clock())
        assertEquals(0, adaptive.level())
        assertEquals(80, adaptive.quality())
        assertEquals(30, adaptive.fps())
        assertEquals(-1L, adaptive.averageRttMs())
    }

    @Test
    fun `ack settles rtt for all earlier pending frames`() {
        val adaptive = SymYunmoAdaptiveLoad(clockMs = Clock())
        adaptive.onFrameSent(1, 1_000L)
        adaptive.onFrameSent(2, 1_100L)
        adaptive.onFrameSent(3, 1_200L)
        adaptive.onAck(3, 1_500L)
        // 500 / 400 / 300 → 平均 400ms
        assertEquals(400L, adaptive.averageRttMs())
    }

    @Test
    fun `sustained high rtt downgrades one level after two seconds`() {
        val clock = Clock(0L)
        val adaptive = SymYunmoAdaptiveLoad(clockMs = clock)
        adaptive.onFrameSent(1, 0L)
        adaptive.onAck(1, 1_500L)
        assertEquals(1_500L, adaptive.averageRttMs())

        adaptive.tick(0L)
        adaptive.tick(1_999L)
        assertEquals(0, adaptive.level())
        adaptive.tick(2_000L)
        assertEquals(1, adaptive.level())
        assertEquals(70, adaptive.quality())
        assertEquals(20, adaptive.fps())
    }

    @Test
    fun `severe congestion drops at least two levels and doubles stable window`() {
        val changes = mutableListOf<Pair<Int, Int>>()
        val adaptive = SymYunmoAdaptiveLoad(clockMs = Clock(), onLevelChange = { from, to -> changes.add(from to to) })
        adaptive.onCongestion(true, 1_000L)
        assertEquals(2, adaptive.level())
        assertEquals(60, adaptive.quality())
        assertEquals(15, adaptive.fps())
        assertEquals(SymYunmoAdaptiveLoad.STABLE_WINDOW_MS * 2, adaptive.stableWindowMs())

        adaptive.onCongestion(true, 2_000L)
        assertEquals(3, adaptive.level())
        assertEquals(55, adaptive.quality())
        assertEquals(10, adaptive.fps())
        assertEquals(SymYunmoAdaptiveLoad.MAX_STABLE_WINDOW_MS, adaptive.stableWindowMs())
        assertEquals(listOf(0 to 2, 2 to 3), changes)
    }

    @Test
    fun `window wait only downgrades at congestion threshold`() {
        val adaptive = SymYunmoAdaptiveLoad(clockMs = Clock())
        assertEquals(0, adaptive.onWindowWait(SymYunmoAdaptiveLoad.WINDOW_WAIT_CONGESTION_MS - 1, 0L))
        assertEquals(1, adaptive.onWindowWait(SymYunmoAdaptiveLoad.WINDOW_WAIT_CONGESTION_MS, 1_000L))
    }

    @Test
    fun `upgrade requires cooldown plus continuous low rtt stable window`() {
        val clock = Clock(0L)
        val adaptive = SymYunmoAdaptiveLoad(clockMs = clock)
        adaptive.onCongestion(false, 0L) // L1，冷却 30s，稳定窗口加倍到 120s
        assertEquals(1, adaptive.level())

        fun feedLowRtt(now: Long) {
            adaptive.onFrameSent(now / 100, now)
            adaptive.onAck(now / 100, now + 100L)
            adaptive.tick(now)
        }

        feedLowRtt(30_000L)
        feedLowRtt(149_999L)
        assertEquals(1, adaptive.level())
        feedLowRtt(150_000L) // 30s + 120s 稳定后才回升
        assertEquals(0, adaptive.level())
        assertEquals(80, adaptive.quality())
        assertEquals(30, adaptive.fps())
    }

    @Test
    fun `reconnect inherits level and enters observation cooldown`() {
        val clock = Clock(0L)
        val adaptive = SymYunmoAdaptiveLoad(clockMs = clock)
        adaptive.onCongestion(true, 0L) // L2
        adaptive.onFrameSent(1, 100L)
        adaptive.onAck(1, 1_500L)
        adaptive.startSession(10_000L)
        assertEquals(2, adaptive.level())
        assertEquals(-1L, adaptive.averageRttMs())

        adaptive.onFrameSent(2, 10_000L)
        adaptive.onAck(2, 10_100L)
        adaptive.tick(39_999L)
        assertEquals(2, adaptive.level())
        adaptive.tick(40_000L)
        assertEquals(2, adaptive.level()) // 冷却结束但稳定窗口未满（已加倍到 120s）
        adaptive.tick(40_000L + SymYunmoAdaptiveLoad.STABLE_WINDOW_MS * 2)
        assertEquals(1, adaptive.level())
    }

    @Test
    fun `level mapping is clamped`() {
        assertEquals(80, SymYunmoAdaptiveLoad.qualityFor(-1))
        assertEquals(10, SymYunmoAdaptiveLoad.fpsFor(99))
        assertTrue(SymYunmoAdaptiveLoad.MAX_LEVEL == 3)
    }
}
