/*
 * CarWithinDash 关键报错自动上报（P0 · Android）。
 *
 * 设计见《CarWithinDash-日志上报功能设计.md》：
 * - 报错（crash / 仪表会话异常结束 / 手动）组装 JSON 追加到本地队列 filesDir/telemetry/queue.jsonl；
 * - 下次 App 冷启动且设备有网时批量 POST 到 Cloudflare Worker 网关，由网关写入 GitHub 私有仓 Issues；
 * - 节流：同一签名 10 分钟内只报 1 次（手动除外）；每天自动上报最多 10 条；队列最多 50 条 FIFO；
 * - 单条 64KB 上限，超限先砍日志片段；
 * - 脱敏复用 LogActions 的规则（MAC 地址 / 密码类行删除）；
 * - 投屏进行中绝不发起网络请求：上报只发生在冷启动 flush。
 */
package com.example.carwithin

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal object Telemetry {

    // ---- 网关地址与共享密钥（腾讯云函数 URL；改动需与网关环境变量一致） ----
    private const val ENDPOINT = "https://1256175089-323sojpkyl.ap-guangzhou.tencentscf.com"
    private const val REPORT_KEY = "17bc4e146d01e02330e15bd7aa638bb3"

    private const val PREFS = "telemetry"
    private const val KEY_ENABLED = "enabled"           // 默认开
    private const val KEY_DAY = "counter_day"
    private const val KEY_DAY_COUNT = "counter_count"
    private const val DAILY_LIMIT = 10
    private const val MAX_QUEUE = 50
    private const val MAX_EVENT_BYTES = 64 * 1024
    private const val MAX_LOG_LINES = 200
    private const val MAX_LOG_BYTES = 32 * 1024
    private const val MAX_STACK_BYTES = 8 * 1024
    private const val DEDUP_WINDOW_MS = 10 * 60 * 1000L

    /** 最近使用过的车型档位名（record() 里随手更新，crash 时兜底带上）。 */
    @Volatile internal var lastProfile: String? = null

    private val seen = ConcurrentHashMap<String, Long>()

    // ---- 脱敏（与 LogActions 同规则，单一来源迁到这里） ----
    private val hardwareAddress = Regex("""(?i)\b(?:[a-f0-9]{2}[:-]){5}[a-f0-9]{2}\b""")
    private val secretLine = Regex("""(?i)(?:password|passphrase|psk|token|密码|密钥|WIFI:S:|authorization)\s*[:=：]?.*""")
    internal fun redact(text: String): String =
        text.replace(hardwareAddress, "[MAC]").replace(secretLine, "[敏感内容已隐藏]")

    // ---- 开关 ----
    internal fun enabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    internal fun setEnabled(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    // ---- crash 捕获：App 冷启动时装一次 ----
    internal fun install(context: Context) {
        val prior = Thread.getDefaultUncaughtExceptionHandler()
        if (prior is CrashForwardingHandler) return
        Thread.setDefaultUncaughtExceptionHandler(CrashForwardingHandler(context.applicationContext, prior))
    }

    private class CrashForwardingHandler(
        private val appContext: Context,
        private val prior: Thread.UncaughtExceptionHandler?,
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            // 进程即将消亡：同步落盘，不碰网络。上传交给下次冷启动 flush。
            runCatching {
                if (enabled(appContext)) {
                    val json = buildJson(
                        appContext, errType = "crash",
                        msg = (throwable.message ?: throwable.javaClass.simpleName).take(200),
                        stack = throwable.stackTraceToString().takeBytes(MAX_STACK_BYTES),
                        profile = lastProfile,
                        logs = recentAppLogSync(),
                    )
                    appendQueueSync(appContext, json)
                }
            }
            prior?.uncaughtException(thread, throwable)
        }
    }

    // ---- 自动报错入口（异步；不阻塞调用线程） ----
    internal fun report(
        context: Context,
        errType: String,
        msg: String,
        profile: String? = null,
        stack: String? = null,
        logProvider: (() -> String?)? = null,
    ) {
        if (!enabled(context)) return
        val signature = errType + "|" + msg.take(80)
        val now = System.currentTimeMillis()
        val last = seen[signature]
        if (last != null && now - last < DEDUP_WINDOW_MS) return
        if (!bumpDailyCounter(context)) return
        seen[signature] = now
        Thread {
            runCatching {
                val json = buildJson(
                    context, errType, msg.take(200), stack, profile,
                    logs = logProvider?.let { provider -> redact(provider() ?: "").takeBytes(MAX_LOG_BYTES) },
                )
                appendQueueSync(context, json)
            }
        }.start()
    }

    // ---- 手动上报：不受开关和去重限制，仍受队列上限约束 ----
    internal fun reportManual(context: Context, userText: String, logProvider: (() -> String?)? = null) {
        Thread {
            runCatching {
                val json = buildJson(
                    context, errType = "manual", msg = userText.ifBlank { "(用户未填写)" }.take(500),
                    stack = null, profile = lastProfile,
                    logs = logProvider?.let { provider -> redact(provider() ?: "").takeBytes(MAX_LOG_BYTES) },
                )
                // 手动事件插到队首，有积压时也保证这一条进入首批上传，尽快在 GitHub 可见。
                appendQueueSync(context, json, front = true)
                uploadPending(context)
            }
        }.start()
    }

    // ---- 批量上传：只在有网时执行，2xx 后清队列（冷启动 / 网络恢复 / 回到前台 / 关闭投屏时触发） ----
    internal fun flushAsync(context: Context) {
        val app = context.applicationContext
        if (!hasNetwork(app)) return
        Thread { runCatching { uploadPending(app) } }.start()
    }

    internal fun hasNetwork(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private val uploadLock = Any()

    /** 返回 true 表示队列已被网关受理（或队列为空），false 表示离线/失败需稍后重试。 */
    private fun uploadPending(context: Context): Boolean {
        synchronized(uploadLock) {
            val file = queueFile(context)
            if (!file.exists() || !hasNetwork(context)) return false
            val lines = synchronizedQueue { file.readLines().filter { it.isNotBlank() } }
            if (lines.isEmpty()) return true
            val batch = lines.take(DAILY_LIMIT)
            val payload = "[" + batch.joinToString(",") + "]"
            val conn = URL(ENDPOINT).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("X-Report-Key", REPORT_KEY)
            try {
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                // 2xx：已受理，逐条删除；429/4xx：内容被拒，同样丢弃避免无限重试；5xx/网络错误：保留
                if (code in 200..299 || code in 400..499) {
                    val remaining = lines.drop(batch.size)
                    synchronizedQueue {
                        file.writeText(if (remaining.isEmpty()) "" else remaining.joinToString("\n") + "\n")
                    }
                    return true
                }
                return false
            } finally {
                conn.disconnect()
            }
        }
    }

    // ---- 队列（JSONL，逐行一条；上限 FIFO 淘汰） ----
    private val queueLock = Any()
    private inline fun <T> synchronizedQueue(block: () -> T): T = synchronized(queueLock) { block() }

    private fun queueFile(context: Context) =
        File(context.filesDir, "telemetry/queue.jsonl").apply { parentFile?.mkdirs() }

    private fun appendQueueSync(context: Context, json: String, front: Boolean = false) {
        synchronizedQueue {
            val file = queueFile(context)
            val existing = if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()
            val next = if (front) (listOf(json) + existing).take(MAX_QUEUE)
                       else (existing + json).takeLast(MAX_QUEUE)
            file.writeText(next.joinToString("\n") + "\n")
        }
    }

    // ---- 每日配额（仅自动上报；手动不受限） ----
    private fun bumpDailyCounter(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date())
        synchronized(queueLock) {
            val count = if (prefs.getString(KEY_DAY, "") == today) prefs.getInt(KEY_DAY_COUNT, 0) else 0
            if (count >= DAILY_LIMIT) return false
            prefs.edit().putString(KEY_DAY, today).putInt(KEY_DAY_COUNT, count + 1).apply()
            return true
        }
    }

    // ---- 事件组装 ----
    private fun buildJson(
        context: Context,
        errType: String,
        msg: String,
        stack: String?,
        profile: String?,
        logs: String?,
    ): String {
        val json = org.json.JSONObject()
        json.put("v", 1)
        json.put("platform", "android")
        json.put("appVersion", runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrDefault("?"))
        json.put("device", Build.MANUFACTURER.trim() + " " + Build.MODEL.trim())
        json.put("osVersion", "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
        json.put("profile", profile ?: "?")
        json.put("errType", errType)
        json.put("msg", msg)
        if (!stack.isNullOrBlank()) json.put("stack", stack)
        if (!logs.isNullOrBlank()) json.put("logs", logs)
        json.put("net", if (hasNetwork(context)) "yes" else "no")
        json.put("ts", System.currentTimeMillis())
        json.put("deviceId", deviceId(context))
        json.put("uptimeSec", (android.os.SystemClock.elapsedRealtime() / 1000).toInt())
        return capBytes(json.toString())
    }

    /** 超过单条上限时从日志里砍，绝不静默丢核心字段。 */
    private fun capBytes(json: String): String {
        if (json.toByteArray(Charsets.UTF_8).size <= MAX_EVENT_BYTES) return json
        return runCatching {
            val obj = org.json.JSONObject(json)
            if (obj.has("logs")) {
                obj.put("logs", obj.getString("logs").takeLast(MAX_LOG_BYTES / 2))
            }
            if (obj.has("stack") && obj.toString().toByteArray(Charsets.UTF_8).size > MAX_EVENT_BYTES) {
                obj.put("stack", obj.getString("stack").take(MAX_STACK_BYTES / 2))
            }
            obj.toString()
        }.getOrDefault(json.takeBytes(MAX_EVENT_BYTES))
    }

    private fun String.takeBytes(max: Int): String {
        val bytes = toByteArray(Charsets.UTF_8)
        if (bytes.size <= max) return this
        return String(bytes, 0, max, Charsets.UTF_8)
    }

    private fun deviceId(context: Context): String = runCatching {
        val seed = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
            .take(8).joinToString("") { "%02x".format(it) }
    }.getOrDefault("unknown")

    // ---- 日志片段：crash 时从 logcat 拉本应用 UID 的最近行 ----
    private fun recentAppLogSync(): String? = runCatching {
        val process = ProcessBuilder("logcat", "-d", "-t", "400", "-v", "time")
            .redirectErrorStream(true).start()
        val text = process.inputStream.bufferedReader().readText()
        process.destroy()
        val relevant = text.lineSequence()
            .filter { it.contains("CarWithin") || it.contains("FATAL") || it.contains("AndroidRuntime") }
            .toList()
            .takeLast(MAX_LOG_LINES)
            .joinToString("\n")
        redact(relevant).takeBytes(MAX_LOG_BYTES).ifBlank { null }
    }.getOrNull()

    /** 供 ProjectionService 的 logProvider 使用：留存日志尾巴（carwithin.log，已 512KB 滚动）。 */
    internal fun retainedLogTail(context: Context): String? = runCatching {
        val file = File(context.filesDir, "carwithin.log")
        if (!file.exists()) return@runCatching null
        file.readLines().takeLast(MAX_LOG_LINES).joinToString("\n").takeBytes(MAX_LOG_BYTES).ifBlank { null }
    }.getOrNull()
}
