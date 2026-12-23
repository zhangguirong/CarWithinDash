// SPDX-License-Identifier: AGPL-3.0-only
// 三阳 26 款 Yunmo 仪表（巡弋 250/400 · 飞度 5 · Husky ADV 300/150 26 款）独立协议栈策略。
// P0 默认值逐项保持与迁移前共享 YunmoConnection 行为一致；后续官方对齐项只改这里。
import Foundation

enum SymYunmoPolicy {
    /// 源画布（超采样后），仪表协商尺寸固定 800×352。
    static let canvasWidth = 1600
    static let canvasHeight = 704
    static let sendWidth = 800
    static let sendHeight = 352
    static let defaultFPS = 30
    static let jpegQuality = 80
    static let port = 8200
    static let socketReadTimeout: TimeInterval = 15
    /// 握手：现状发 A0/06 后等 confirmed 2s×3（白等 6s），后续 A1 关闭。
    static let handshakeAttempts = 3
    static let handshakeWait: TimeInterval = 2
    static let dimensionWait: TimeInterval = 3
    static let allowsUnconfirmedMode = true
    /// 发送窗口：现状同步窗口 2，每条阻塞等 ACK 6s，后续 A2 改异步窗口 3。
    static let window: Int64 = 2
    static let ackWait: TimeInterval = 6
    /// 退出：iOS 现状 close 发送 A0{2}+A0{5}（B2 对齐项）。
    static let sendsExitOnClose = true
}
