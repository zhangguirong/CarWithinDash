package com.example.carwithin.symyunmo

/**
 * 三阳 Yunmo JPEG 载荷自适应（仅 SYM_YUNMO_TCP，其他车型不受影响）。
 *
 * 背景：官方 JPEG 模式为 q60 / ≈10fps，本档默认 q80 / 最高 30fps，载荷高出 3 倍以上，
 * 仪表 ACK 跟不上时会触发 `仪表未确认 JPEG`（窗口满等 ACK 6s 超时）并结束投屏会话。
 *
 * 依据仪表每帧回执 `A0{0, 帧号}` 统计 ACK 往返延迟（RTT）：
 * - 快降：ACK 超时 / 写超时直接降至少 2 档；高 RTT 持续 2s 或窗口满等待 ≥600ms 降 1 档；
 * - 慢升：低 RTT 连续稳定 60s（降级后稳定窗口逐次加倍，上限 240s）升 1 档，直到回到 L0；
 * - 重连继承当前档位（不清零、不回满档），仅清统计并进入 30s 观察冷却，避免重连即冲高再次超时。
 *
 * 时间统一为毫秒，时钟可注入以便确定性单测。
 */
class SymYunmoAdaptiveLoad(
    /** 用户设置的发送帧率上限（15/20/30/45/60），档位表按其缩放；默认 30 = 原有行为，零回归。 */
    initialFps: Int = 30,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val onLevelChange: (from: Int, to: Int) -> Unit = { _, _ -> },
) {
    companion object {
        const val MAX_LEVEL = 3

        /** ACK 平均 RTT 超过该值视为拥塞，持续 HIGH_RTT_HOLD_MS 后降档。 */
        const val HIGH_RTT_MS = 1_200L
        const val HIGH_RTT_HOLD_MS = 2_000L
        /** ACK 平均 RTT 低于该值且无超时才计入稳定窗口。 */
        const val LOW_RTT_MS = 500L
        const val STABLE_WINDOW_MS = 60_000L
        const val MAX_STABLE_WINDOW_MS = 240_000L
        const val DOWNGRADE_COOLDOWN_MS = 30_000L
        const val UPGRADE_COOLDOWN_MS = 10_000L
        /** 窗口满等待达到该时长视为轻度拥塞（30fps 基准；高帧率按 windowWaitMsFor 缩放）。 */
        const val WINDOW_WAIT_CONGESTION_MS = 600L

        /** 按用户帧率上限缩放档位表：L0=userFps，L1≈2/3、L2≈1/2（不低于基准档），L3 兜底 10。
         *  userFps=30 时与原表 [30,20,15,10] 完全一致；15 → [15,15,15,10]。 */
        fun fpsFor(level: Int, userFps: Int): Int {
            val fps = userFps.coerceIn(15, 60)
            val raw = when (level.coerceIn(0, MAX_LEVEL)) {
                0 -> fps
                1 -> maxOf(20, fps * 2 / 3)
                2 -> maxOf(15, fps / 2)
                else -> 10
            }
            return raw.coerceAtMost(fps)
        }

        /** 窗口满拥塞阈值按帧率缩放（高帧率下窗口积压更快，阈值同比例缩短，避免假拥塞抖动）。 */
        fun windowWaitMsFor(userFps: Int): Long =
            if (userFps <= 30) WINDOW_WAIT_CONGESTION_MS
            else (WINDOW_WAIT_CONGESTION_MS * 30L / userFps.coerceAtLeast(1)).coerceAtLeast(300L)

        private const val MAX_RTT_SAMPLES = 8
        private const val MAX_PENDING = 64
        /** 档位表：L0 保持原有 q80@30；L3 接近官方 JPEG 模式载荷量级。 */
        private val QUALITIES = intArrayOf(80, 70, 60, 55)
        private val FPS = intArrayOf(30, 20, 15, 10)

        fun qualityFor(level: Int): Int = QUALITIES[level.coerceIn(0, MAX_LEVEL)]
        fun fpsFor(level: Int): Int = FPS[level.coerceIn(0, MAX_LEVEL)]
    }

    private var level = 0
    private var currentFps = initialFps.coerceIn(15, 60)
    private var fpsTable = IntArray(MAX_LEVEL + 1) { fpsFor(it, currentFps) }
    private var windowWaitMs = windowWaitMsFor(currentFps)
    private var stableWindowMs = STABLE_WINDOW_MS
    private var cooldownUntil = 0L
    private var highRttSince = -1L
    private var stableSince = -1L
    private val rttSamples = ArrayDeque<Long>()
    private val pending = LinkedHashMap<Long, Long>()

    fun level(): Int = level
    fun quality(): Int = qualityFor(level)
    fun fps(): Int = fpsTable[level]
    /** 指定档位在当前用户上限下的帧率（供外部展示档位变化）。 */
    fun fpsAt(levelAt: Int): Int = fpsTable[levelAt.coerceIn(0, MAX_LEVEL)]
    /** 用户修改帧率档位后更新上限：档位 level 保持，仅重算表与拥塞阈值。 */
    @Synchronized
    fun updateUserFps(fps: Int) {
        val v = fps.coerceIn(15, 60)
        if (v == currentFps) return
        currentFps = v
        fpsTable = IntArray(MAX_LEVEL + 1) { fpsFor(it, v) }
        windowWaitMs = windowWaitMsFor(v)
    }
    fun stableWindowMs(): Long = stableWindowMs
    /** 无样本时返回 -1，不参与升降判定。 */
    fun averageRttMs(): Long = if (rttSamples.isEmpty()) -1L else rttSamples.sum() / rttSamples.size

    /** B1 重连：继承档位，清空统计并进入观察冷却，避免重连后立刻冲回高载荷。 */
    @Synchronized
    fun startSession(nowMs: Long = clockMs()) {
        rttSamples.clear()
        pending.clear()
        highRttSince = -1L
        stableSince = -1L
        cooldownUntil = nowMs + DOWNGRADE_COOLDOWN_MS
    }

    /** 每帧写出成功后登记发送时刻，供 ACK 到达时计算 RTT。 */
    @Synchronized
    fun onFrameSent(id: Long, nowMs: Long = clockMs()) {
        pending[id] = nowMs
        while (pending.size > MAX_PENDING) pending.remove(pending.keys.first())
    }

    /** 收到 ACK 时结算该帧及之前所有未确认帧的 RTT（仪表可能批量回执）。 */
    @Synchronized
    fun onAck(ackId: Long, nowMs: Long = clockMs()) {
        val iterator = pending.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key <= ackId) {
                val rtt = nowMs - entry.value
                if (rtt >= 0) {
                    rttSamples.addLast(rtt)
                    while (rttSamples.size > MAX_RTT_SAMPLES) rttSamples.removeFirst()
                }
                iterator.remove()
            }
        }
    }

    /** 拥塞信号：severe 为 ACK/写超时，直接降至少 L2；否则降 1 档。返回新档位。 */
    @Synchronized
    fun onCongestion(severe: Boolean, nowMs: Long = clockMs()): Int {
        val target = if (severe) maxOf(level + 2, 2).coerceAtMost(MAX_LEVEL)
                     else (level + 1).coerceAtMost(MAX_LEVEL)
        stableWindowMs = (stableWindowMs * 2).coerceAtMost(MAX_STABLE_WINDOW_MS)
        cooldownUntil = nowMs + DOWNGRADE_COOLDOWN_MS
        highRttSince = -1L
        stableSince = -1L
        rttSamples.clear()
        pending.clear()
        if (target != level) {
            val from = level
            level = target
            onLevelChange(from, target)
        }
        return level
    }

    /** 窗口满实际等待耗时超过阈值时视为轻度拥塞。 */
    @Synchronized
    fun onWindowWait(waitedMs: Long, nowMs: Long = clockMs()): Int =
        if (waitedMs >= windowWaitMs) onCongestion(false, nowMs) else level

    /** 每帧检查：高 RTT 持续触发降档；低 RTT 稳定满稳定窗口后升 1 档。 */
    @Synchronized
    fun tick(nowMs: Long = clockMs()): Int {
        val avg = averageRttMs()
        if (avg >= HIGH_RTT_MS) {
            if (highRttSince < 0L) highRttSince = nowMs
            stableSince = -1L
            if (nowMs - highRttSince >= HIGH_RTT_HOLD_MS) onCongestion(false, nowMs)
            return level
        }
        highRttSince = -1L
        if (avg in 0..LOW_RTT_MS && nowMs >= cooldownUntil) {
            if (stableSince < 0L) stableSince = nowMs
            if (level > 0 && nowMs - stableSince >= stableWindowMs) {
                val from = level
                level -= 1
                stableSince = -1L
                rttSamples.clear()
                cooldownUntil = nowMs + UPGRADE_COOLDOWN_MS
                onLevelChange(from, level)
            }
        } else {
            stableSince = -1L
        }
        return level
    }
}
