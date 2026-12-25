// SPDX-License-Identifier: AGPL-3.0-only
// 三阳 26 款 Yunmo 仪表（巡弋 250/400 · 飞度 5 · Husky ADV 300/150 26 款）独立协议栈策略。
// 按官方包 1.0.33 逆向对齐：A1 不等 A0/06、A2 异步窗口 3、B2 close 发送退出命令、C1 A0{5}=SimpleNavi；
// B1 Wi-Fi 定时检查 + 断链 2s 重连最多 3 次（对齐官方 iOS startWifiCheckIfNeed/checkWifiAction/tryReconnectSocket）；
// A3（q60@10fps）未采用，保持 q80@30。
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
    /// 每次 socket 写入的超时（B1 写超时约 8s）。
    static let writeTimeout: TimeInterval = 8
    /// B1：每 2s 检查本机仍持有连接时的 Wi-Fi 地址（仪表热点），掉线时立即触发断链而不是等读超时。
    static let wifiCheckInterval: TimeInterval = 2
    /// B1：断链后 2s 重连，最多 3 次；稳定出流 ≥60s 重置计数（与 Android SymYunmoPolicy 一致）。
    static let reconnectDelay: TimeInterval = 2
    static let reconnectMaxAttempts = 3
    static let reconnectStableWindow: TimeInterval = 60
    /// A1：官方发一次 A0{6} 不等回执（仪表从不回 06）；保留开关以便回退。
    static let waitsForModeConfirm = false
    static let handshakeAttempts = 3
    static let handshakeWait: TimeInterval = 2
    static let dimensionWait: TimeInterval = 6
    static let allowsUnconfirmedMode = true
    /// A2：异步滑动窗口 3，仅窗口满时等待 ACK，6s 无 ACK 判超时。
    static let window: Int64 = 3
    static let ackWait: TimeInterval = 6
    /// C1：A0{5}=简单导航模式（可逆），只有 A0{2} 才是退出。
    static let a0Opcode5MeansExit = false
    /// B2：iOS close 发送 A0{2}+A0{5}（与官方一致）。
    static let sendsExitOnClose = true
}
