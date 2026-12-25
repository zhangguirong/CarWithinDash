package com.example.carwithin.symeasyconn

/**
 * 三阳 EasyConn（Husky 150 / Husky ADV 300 23 款 / 九妹）仪表解码输入自适应。
 *
 * 与通用 EasyConn 车型隔离：仅当 `InstrumentModel.isSymEasyConn` 时启用，其他 EasyConn 档位
 * 保持原有全帧解码逻辑；与三阳 26 款 Yunmo（SYM_YUNMO_TCP / JPEG）也互不影响。
 *
 * 背景：宿主按 1920×848@60 推流，仪表实际只需 800×352；在 EMUI9 老麒麟上全量解码 + CPU
 * YUV→ARGB 缩放容易耗尽 MediaCodec 输入缓冲，旧逻辑等 48s 后直接停整条投屏。
 *
 * 策略（快降慢升，档位温和，最低不低于 30fps）：
 * - 在 `feedInstrument` 入口按目标帧率抽帧，关键帧（IDR）与 SPS/PPS 永远放行；
 * - 输入缓冲等待 ≥200ms 持续 2s 降 1 档；解码超时/异常直接降至少 L2 并触发解码器重建；
 * - 连续稳定 60s 升 1 档回到 L0（降级后稳定窗口逐次加倍，上限 240s）；
 * - 重连继承当前档位，仅清统计并进入 30s 观察冷却，避免每次重连从 60fps 冲高再崩。
 */
class SymEasyConnDecodeAdaptive(
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val onLevelChange: (from: Int, to: Int) -> Unit = { _, _ -> },
) {
    companion object {
        const val MAX_LEVEL = 3

        /** 宿主 60fps 输入下，送往仪表解码器的目标帧率；下限 30fps，不做激进降载。 */
        private val TARGET_FPS = intArrayOf(60, 45, 36, 30)

        const val HIGH_WAIT_MS = 200L
        const val HIGH_WAIT_HOLD_MS = 2_000L
        const val STABLE_WINDOW_MS = 60_000L
        const val MAX_STABLE_WINDOW_MS = 240_000L
        const val DOWNGRADE_COOLDOWN_MS = 30_000L
        const val UPGRADE_COOLDOWN_MS = 10_000L
        /** 单次投屏会话内解码器异常重建最多次数，超出才停输出。 */
        const val RECOVERY_MAX_ATTEMPTS = 3
        const val RECOVERY_COOLDOWN_MS = 500L

        fun targetFpsFor(level: Int): Int = TARGET_FPS[level.coerceIn(0, MAX_LEVEL)]
    }

    private var currentLevel = 0
    private var stableWindowMs = STABLE_WINDOW_MS
    private var cooldownUntil = 0L
    private var highWaitSince = -1L
    private var stableSince = -1L
    private var credit = 0
    private var recoveryAttempts = 0
    private var lastRecoveryAt = -1L
    private var lastStableAt = -1L

    fun level(): Int = currentLevel
    fun targetFps(): Int = targetFpsFor(currentLevel)
    fun stableWindowMs(): Long = stableWindowMs
    fun recoveryAttempts(): Int = recoveryAttempts

    /** 重连继承档位，清统计并进入观察冷却；重置单次会话的恢复计数。 */
    @Synchronized
    fun startSession(nowMs: Long = clockMs()) {
        credit = 0
        highWaitSince = -1L
        stableSince = -1L
        cooldownUntil = nowMs + DOWNGRADE_COOLDOWN_MS
        recoveryAttempts = 0
        lastRecoveryAt = -1L
        lastStableAt = -1L
    }

    /**
     * 按当前档位决定是否把这一帧送进仪表解码器。
     * 关键帧永远放行并重置抽帧相位，避免花屏或关键帧后连续丢帧。
     */
    @Synchronized
    fun shouldFeed(keyframe: Boolean, sourceFps: Int, nowMs: Long = clockMs()): Boolean {
        val source = sourceFps.coerceAtLeast(1)
        val target = targetFps()
        if (keyframe || target >= source) {
            credit = 0
            stableSince = if (stableSince < 0L) nowMs else stableSince
            return true
        }
        credit += target
        if (credit >= source) {
            credit -= source
            if (credit >= source) credit = source - 1
            return true
        }
        return false
    }

    /** 输入缓冲等待耗时：超过 HIGH_WAIT_MS 视为压力信号，持续 HIGH_WAIT_HOLD_MS 降档。 */
    @Synchronized
    fun onInputWait(waitedMs: Long, nowMs: Long = clockMs()): Int {
        if (waitedMs >= HIGH_WAIT_MS) {
            if (highWaitSince < 0L) highWaitSince = nowMs
            stableSince = -1L
            if (nowMs - highWaitSince >= HIGH_WAIT_HOLD_MS) return applyCongestion(severe = false, now = nowMs)
        } else {
            highWaitSince = -1L
            return tick(nowMs)
        }
        return currentLevel
    }

    /** 解码超时/异常：降至少 L2，计入本会话恢复次数，返回新档位。 */
    @Synchronized
    fun onDecodeFailure(nowMs: Long = clockMs()): Int {
        recoveryAttempts += 1
        lastRecoveryAt = nowMs
        return applyCongestion(severe = true, now = nowMs)
    }

    /** 是否允许再重建一次解码器（最多 RECOVERY_MAX_ATTEMPTS 次，且满足冷却）。 */
    @Synchronized
    fun canRecover(nowMs: Long = clockMs()): Boolean =
        recoveryAttempts < RECOVERY_MAX_ATTEMPTS && (lastRecoveryAt < 0L || nowMs - lastRecoveryAt >= RECOVERY_COOLDOWN_MS)

    /** 连续稳定出流后重置恢复计数，避免长会话中偶发抖动攒满上限。 */
    @Synchronized
    fun noteStable(nowMs: Long = clockMs()) {
        if (lastStableAt < 0L) lastStableAt = nowMs
        if (nowMs - lastStableAt >= STABLE_WINDOW_MS && recoveryAttempts > 0) recoveryAttempts = 0
    }

    /** 每帧检查：低压力稳定满稳定窗口后升 1 档，直到回到 L0。 */
    @Synchronized
    fun tick(nowMs: Long = clockMs()): Int {
        if (highWaitSince >= 0L || nowMs < cooldownUntil) return currentLevel
        if (stableSince < 0L) stableSince = nowMs
        if (currentLevel > 0 && nowMs - stableSince >= stableWindowMs) {
            val from = currentLevel
            currentLevel -= 1
            credit = 0
            stableSince = -1L
            cooldownUntil = nowMs + UPGRADE_COOLDOWN_MS
            noteStable(nowMs)
            onLevelChange(from, currentLevel)
        }
        return currentLevel
    }

    @Synchronized
    private fun applyCongestion(severe: Boolean, now: Long): Int {
        val target = if (severe) maxOf(currentLevel + 2, 2).coerceAtMost(MAX_LEVEL)
                     else (currentLevel + 1).coerceAtMost(MAX_LEVEL)
        stableWindowMs = (stableWindowMs * 2).coerceAtMost(MAX_STABLE_WINDOW_MS)
        cooldownUntil = now + DOWNGRADE_COOLDOWN_MS
        highWaitSince = -1L
        stableSince = -1L
        lastStableAt = -1L
        credit = 0
        if (target != currentLevel) {
            val from = currentLevel
            currentLevel = target
            onLevelChange(from, target)
        }
        return currentLevel
    }
}
