package com.example.carwithin.symyunmo

/**
 * 三阳 26 款 Yunmo 仪表（巡弋 250/400 · 飞度 5 · Husky ADV 300 26 款 · Husky 150 26 款）独立协议栈策略。
 *
 * P0 默认值逐项保持与迁移前共享 YunmoConnection 行为一致（等 A0/06 2s×3、同步窗口 2、q80、30fps 上限）；
 * 后续按官方包对齐的优化项（A1/A2/A3/B1/B2/C1）只改这里，不影响凯越 625X / 摩托莫里尼 X-Cape 1200 的通用 Yunmo 路径。
 */
object SymYunmoPolicy {
    /** 源画布（超采样后），仪表协商尺寸固定 800×352。 */
    const val CANVAS_WIDTH = 1600
    const val CANVAS_HEIGHT = 704
    const val SEND_WIDTH = 800
    const val SEND_HEIGHT = 352

    /** JPEG 编码质量与发送帧率上限（跟随设置的 20/30 后取 min）。 */
    const val JPEG_QUALITY = 80
    const val SEND_FPS_LIMIT = 30

    const val PORT = 8200
    const val CONNECT_TIMEOUT_MS = 4_000
    const val READ_TIMEOUT_MS = 15_000

    /** 握手：现状发 A0/06 后等 confirmed 2s×3（白等 6s），后续 A1 关闭。 */
    const val HANDSHAKE_ATTEMPTS = 3
    const val HANDSHAKE_WAIT_MS = 2_000L
    const val DIMENSION_WAIT_MS = 3_000L
    const val ALLOWS_UNCONFIRMED_MODE = true

    /** 发送窗口：现状同步窗口 2，每条阻塞等 ACK 6s，后续 A2 改异步窗口 3。 */
    const val WINDOW = 2
    const val ACK_WAIT_MS = 6_000L
}
