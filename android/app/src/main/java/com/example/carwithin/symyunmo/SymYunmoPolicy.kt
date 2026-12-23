package com.example.carwithin.symyunmo

/**
 * 三阳 26 款 Yunmo 仪表（巡弋 250/400 · 飞度 5 · Husky ADV 300 26 款 · Husky 150 26 款）独立协议栈策略。
 *
 * 按官方包 1.0.33 逆向对齐（P1/P2）：A1 不等 A0/06、A2 异步窗口 3、B2 close 发退出命令、
 * C1 A0{5}=SimpleNavi 不误判断开、B1 写超时 8s + 2s 检查重连最多 3 次。A3（q60@10fps）未采用，保持 q80@30。
 * 仅影响 SYM_YUNMO_TCP；凯越 625X / 摩托莫里尼 X-Cape 1200 的通用 Yunmo 路径不受影响。
 */
object SymYunmoPolicy {
    /** 源画布（超采样后），仪表协商尺寸固定 800×352。 */
    const val CANVAS_WIDTH = 1600
    const val CANVAS_HEIGHT = 704
    const val SEND_WIDTH = 800
    const val SEND_HEIGHT = 352

    /** A3 不修改：JPEG 质量 80、发送帧率上限 30（跟随设置 20/30 后取 min）。 */
    const val JPEG_QUALITY = 80
    const val SEND_FPS_LIMIT = 30

    const val PORT = 8200
    const val CONNECT_TIMEOUT_MS = 4_000
    const val READ_TIMEOUT_MS = 15_000

    /** A1：官方发一次 A0{6} 不等回执（仪表从不回 06）；保留开关以便回退。 */
    const val WAIT_FOR_MODE_CONFIRM = false
    const val HANDSHAKE_ATTEMPTS = 3
    const val HANDSHAKE_WAIT_MS = 2_000L
    /** B0 尺寸回包窗口：与官方 B0 2s×3 重试总窗口一致（6s），尺寸早到则立即继续。 */
    const val DIMENSION_WAIT_MS = 6_000L
    const val ALLOWS_UNCONFIRMED_MODE = true

    /** A2：异步滑动窗口 3，仅窗口满时等待 ACK，6s 无 ACK 判超时。 */
    const val WINDOW = 3
    const val ACK_WAIT_MS = 6_000L

    /** C1：A0{5}=简单导航模式（可逆），只有 A0{2} 才是退出。 */
    const val A0_05_MEANS_EXIT = false

    /** B1：写阻塞超过 8s 判定死链；断链后 2s 重连，最多 3 次，稳定出流 60s 重置计数。 */
    const val WRITE_TIMEOUT_MS = 8_000L
    const val RECONNECT_DELAY_MS = 2_000L
    const val RECONNECT_MAX_ATTEMPTS = 3
    const val RECONNECT_STABLE_MS = 60_000L
}
