package com.example.carwithin.symyunmo

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build

/**
 * B1：三阳 Yunmo 会话保活（等价官方 NetworkOperator 的 WifiLock 行为）。
 * 前台服务由 ProjectionService.keepRunning() 维持；这里只负责会话期间持有 Wi-Fi 低延迟锁，
 * 避免锁屏后 Wi-Fi 进入省电休眠导致 TCP 8200 断链。不新增 WakeLock。
 */
internal object SymYunmoPower {
    @Suppress("DEPRECATION")
    inline fun <T> withSession(context: Context, block: () -> T): T {
        val wifi = runCatching {
            val manager = context.applicationContext.getSystemService(WifiManager::class.java)
                ?: return@runCatching null
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            manager.createWifiLock(mode, "CarWithin:SymYunmo").apply { acquire() }
        }.getOrNull()
        try {
            return block()
        } finally {
            runCatching { if (wifi?.isHeld == true) wifi.release() }
        }
    }
}
