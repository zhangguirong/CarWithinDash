package com.example.carwithin.symeasyconn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 三阳 EasyConn 解码输入自适应单测：温和档位、关键帧保护、快降慢升、重连继承与恢复上限。
 */
class SymEasyConnDecodeAdaptiveTest {

    private class Clock(var now: Long = 0L) : () -> Long {
        override fun invoke(): Long = now
    }

    private fun feedCount(adaptive: SymEasyConnDecodeAdaptive, frames: Int, sourceFps: Int = 60,
                          keyframeEvery: Int = 0, startNow: Long = 0L): Int {
        var kept = 0
        for (i in 0 until frames) {
            val key = keyframeEvery > 0 && i % keyframeEvery == 0
            if (adaptive.shouldFeed(key, sourceFps, startNow + i * 16L)) kept++
        }
        return kept
    }

    @Test
    fun `initial level keeps full 60fps and floor is 30fps`() {
        val adaptive = SymEasyConnDecodeAdaptive(Clock())
        assertEquals(0, adaptive.level())
        assertEquals(60, adaptive.targetFps())
        assertEquals(60, SymEasyConnDecodeAdaptive.targetFpsFor(0))
        assertEquals(45, SymEasyConnDecodeAdaptive.targetFpsFor(1))
        assertEquals(36, SymEasyConnDecodeAdaptive.targetFpsFor(2))
        assertEquals(30, SymEasyConnDecodeAdaptive.targetFpsFor(3))
        assertEquals(30, SymEasyConnDecodeAdaptive.targetFpsFor(99))
    }

    @Test
    fun `decimation matches target fps at 60fps input`() {
        val adaptive = SymEasyConnDecodeAdaptive(Clock())
        assertEquals(60, feedCount(adaptive, 60))
        adaptive.onDecodeFailure(0L) // L2 = 36fps
        assertEquals(36, feedCount(adaptive, 60))
        adaptive.onDecodeFailure(0L) // L3 = 30fps
        assertEquals(30, feedCount(adaptive, 60))
    }

    @Test
    fun `keyframes are always fed and reset decimation phase`() {
        val adaptive = SymEasyConnDecodeAdaptive(Clock())
        adaptive.onDecodeFailure(0L)
        adaptive.onDecodeFailure(0L) // L3 = 30fps
        var kept = 0
        for (i in 0 until 10) {
            if (adaptive.shouldFeed(keyframe = i % 3 == 0, sourceFps = 60, nowMs = i * 16L)) kept++
        }
        // 4 个关键帧（0/3/6/9）必然放行，其余 6 帧按 1/2 抽帧至少保留 3 帧
        assertTrue(kept >= 7)
        assertTrue(adaptive.shouldFeed(keyframe = true, sourceFps = 60, nowMs = 100L))
    }

    @Test
    fun `sustained high input wait downgrades one level after two seconds`() {
        val adaptive = SymEasyConnDecodeAdaptive(Clock())
        adaptive.onInputWait(SymEasyConnDecodeAdaptive.HIGH_WAIT_MS - 1, 0L)
        adaptive.onInputWait(SymEasyConnDecodeAdaptive.HIGH_WAIT_MS, 0L)
        adaptive.onInputWait(SymEasyConnDecodeAdaptive.HIGH_WAIT_MS, 1_999L)
        assertEquals(0, adaptive.level())
        assertEquals(1, adaptive.onInputWait(SymEasyConnDecodeAdaptive.HIGH_WAIT_MS, 2_000L))
        assertEquals(45, adaptive.targetFps())
    }

    @Test
    fun `decode failure drops at least two levels with bounded recovery attempts`() {
        val changes = mutableListOf<Pair<Int, Int>>()
        val adaptive = SymEasyConnDecodeAdaptive(Clock(), onLevelChange = { from, to -> changes.add(from to to) })
        assertEquals(2, adaptive.onDecodeFailure(0L))
        assertEquals(36, adaptive.targetFps())
        assertEquals(SymEasyConnDecodeAdaptive.STABLE_WINDOW_MS * 2, adaptive.stableWindowMs())
        assertEquals(1, adaptive.recoveryAttempts())
        assertFalse(adaptive.canRecover(499L))
        assertTrue(adaptive.canRecover(500L))
        assertEquals(3, adaptive.onDecodeFailure(1_000L))
        assertEquals(2, adaptive.recoveryAttempts())
        assertEquals(3, adaptive.onDecodeFailure(1_600L))
        assertEquals(3, adaptive.recoveryAttempts())
        // 第 4 次失败：调用方应先判断 canRecover() == false 再停输出
        assertEquals(3, adaptive.onDecodeFailure(2_200L))
        assertEquals(4, adaptive.recoveryAttempts())
        assertEquals(listOf(0 to 2, 2 to 3), changes)
    }

    @Test
    fun `upgrade requires cooldown plus doubled stable window`() {
        val adaptive = SymEasyConnDecodeAdaptive(Clock())
        assertEquals(2, adaptive.onDecodeFailure(0L)) // L2，冷却 30s，稳定窗口加倍到 120s
        adaptive.onInputWait(0L, 30_000L)
        adaptive.onInputWait(0L, 149_999L)
        assertEquals(2, adaptive.level())
        adaptive.onInputWait(0L, 150_000L)
        assertEquals(1, adaptive.level())
        assertEquals(45, adaptive.targetFps())
    }

    @Test
    fun `reconnect inherits level and resets recovery attempts`() {
        val adaptive = SymEasyConnDecodeAdaptive(Clock())
        adaptive.onDecodeFailure(0L) // L2, recoveryAttempts=1
        adaptive.startSession(10_000L)
        assertEquals(2, adaptive.level())
        assertEquals(36, adaptive.targetFps())
        assertEquals(0, adaptive.recoveryAttempts())
        adaptive.onInputWait(0L, 10_000L)
        adaptive.onInputWait(0L, 139_999L)
        assertEquals(2, adaptive.level())
        adaptive.onInputWait(0L, 140_000L)
        assertEquals(2, adaptive.level()) // 冷却结束，稳定窗口 120s 尚未满
        adaptive.onInputWait(0L, 140_000L + SymEasyConnDecodeAdaptive.STABLE_WINDOW_MS * 2)
        assertEquals(1, adaptive.level())
    }

    @Test
    fun `stable uptime resets recovery counter`() {
        val adaptive = SymEasyConnDecodeAdaptive(Clock())
        adaptive.onDecodeFailure(0L)
        assertEquals(1, adaptive.recoveryAttempts())
        adaptive.noteStable(0L)
        adaptive.noteStable(SymEasyConnDecodeAdaptive.STABLE_WINDOW_MS - 1)
        assertEquals(1, adaptive.recoveryAttempts())
        adaptive.noteStable(SymEasyConnDecodeAdaptive.STABLE_WINDOW_MS)
        assertEquals(0, adaptive.recoveryAttempts())
    }

    @Test
    fun `source below target fps passes all frames`() {
        val adaptive = SymEasyConnDecodeAdaptive(Clock())
        assertEquals(30, feedCount(adaptive, 30, sourceFps = 30))
        assertTrue(adaptive.shouldFeed(false, 30, 100L))
    }
}
