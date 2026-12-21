package com.example.carwithin

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal object AndroidUpdates {
    // 本仓库发布通道（fork）：合并上游时保留 fork 侧取值，其余 URL 均由此派生。
    const val REPO = "https://github.com/zhangguirong/CarWithinDash"
    private const val API = "https://api.github.com/repos/zhangguirong/CarWithinDash/releases"
    private const val MANIFEST = "update.json"
    private const val DAY = 24 * 60 * 60 * 1000L
    private val safeTag = Regex("(?:android-)?v[0-9]+(?:\\.[0-9]+){1,2}")
    private val safeVersion = Regex("[0-9]+(?:\\.[0-9]+){1,2}")
    private val safeApk = Regex("[a-zA-Z0-9._-]+\\.apk")
    private val digest = Regex("[a-fA-F0-9]{64}")

    // 国内网络下 GitHub 直连不稳定：下载与清单读取失败时依次尝试镜像前缀（只换请求前缀，SHA-256 校验不变）。
    // API（api.github.com）不走镜像，发现失败时回退仓库 main 分支静态清单（见 inspect）。
    // fork 侧定制（SymDash）：默认源补 ghfast.top；记忆上次成功源排最前；诊断页可整体关闭加速（大文件下载生效）。
    internal val MIRROR_PREFIXES = listOf("https://ghfast.top/", "https://gh-proxy.com/", "https://gh-proxy.net/")
    internal const val MIRROR_ENABLED_KEY = "releaseDownloadMirrorEnabled"
    internal const val LAST_GOOD_MIRROR_KEY = "releaseLastGoodMirror"

    internal fun mirrorEnabled(prefs: android.content.SharedPreferences): Boolean =
        !prefs.contains(MIRROR_ENABLED_KEY) || prefs.getBoolean(MIRROR_ENABLED_KEY, true)

    internal fun downloadCandidates(address: String, prefs: android.content.SharedPreferences? = null): List<String> {
        if (prefs != null && !mirrorEnabled(prefs)) return listOf(address)
        val mirrors = MIRROR_PREFIXES.map { it + address }
        val preferred = prefs?.getString(LAST_GOOD_MIRROR_KEY, null)
            ?.takeIf { MIRROR_PREFIXES.contains(it) }
            ?.let { it + address }
        return if (preferred != null) listOf(preferred, address) + mirrors.filter { it != preferred }
        else listOf(address) + mirrors
    }

    /** 下载成功后记录实际使用的镜像前缀（直连成功则清除记忆），下次下载优先走它。 */
    internal fun noteMirrorSuccess(candidate: String, prefs: android.content.SharedPreferences) {
        prefs.edit().putString(LAST_GOOD_MIRROR_KEY, MIRROR_PREFIXES.firstOrNull { candidate.startsWith(it) }).apply()
    }

    data class Release(
        val tag: String, val name: String, val notes: String, val published: String,
        val apkSize: Long?, val hasManifest: Boolean,
    ) {
        val url get() = "$REPO/releases/tag/$tag"
    }

    data class Update(
        val release: Release,
        val version: String,
        val build: Int,
        val minSdk: Int,
        val notes: String,
        val download: String,
        val size: Long,
        val sha256: String,
    )

    private data class Candidate(val release: Release, val assets: JSONArray, val published: String)

    internal fun due(now: Long, previous: Long, failed: Boolean, snoozedUntil: Long): Boolean {
        val interval = if (failed) 15 * 60_000L else DAY
        return now >= snoozedUntil && (previous == 0L || now < previous || now - previous >= interval)
    }

    fun isDue(context: Context): Boolean {
        val prefs = context.getSharedPreferences("android_updates", Context.MODE_PRIVATE)
        val previous = prefs.getLong("last_check", 0)
        val now = System.currentTimeMillis()
        return due(now, previous, prefs.getBoolean("last_failed", false), prefs.getLong("snoozed_until", 0))
    }

    fun markChecked(context: Context, failed: Boolean = false) {
        context.getSharedPreferences("android_updates", Context.MODE_PRIVATE).edit()
            .putBoolean("last_failed", failed).putLong("last_check", System.currentTimeMillis())
            .apply()
    }

    fun isIgnored(context: Context, build: Int) =
        context.getSharedPreferences("android_updates", Context.MODE_PRIVATE).getInt("ignored_build", -1) == build

    fun ignore(context: Context, build: Int) =
        context.getSharedPreferences("android_updates", Context.MODE_PRIVATE).edit().putInt("ignored_build", build).apply()

    fun snooze(context: Context) =
        context.getSharedPreferences("android_updates", Context.MODE_PRIVATE).edit()
            .putLong("snoozed_until", System.currentTimeMillis() + DAY).apply()

    suspend fun history(): List<Release> = withContext(Dispatchers.IO) {
        val releases = candidates(includeLegacy = true).map { it.release }
        val tags = releases.map { it.tag }.toSet()
        releases.filter { it.tag.startsWith("android-") || "android-${it.tag}" !in tags }
    }

    suspend fun details(release: Release): Update = withContext(Dispatchers.IO) {
        val entry = JSONObject(read("$API/tags/${release.tag}", 1024 * 1024))
        val candidate = checkNotNull(candidate(entry)) { "此版本没有可校验的 Android 安装包" }
        check(candidate.release.tag == release.tag) { "发布标签不一致" }
        metadata(candidate)
    }

    suspend fun inspect(): Update? = withContext(Dispatchers.IO) {
        try {
            inspectWith(::read)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            staticUpdate() ?: throw failure
        }
    }

    // GitHub API 不可达时的发现回退：仓库 main 分支静态清单，与 Release 附件 update.json 同 schema。
    // 静态清单无法列出历史发布，只提供最新版本；APK 最终校验（SHA-256 / 包名 / 签名）不变。
    private fun staticUpdate(): Update? {
        val slug = REPO.removePrefix("https://github.com/")
        val bases = listOf(
            "https://cdn.jsdelivr.net/gh/$slug@main/updates/android-update.json",
            "https://raw.githubusercontent.com/$slug/main/updates/android-update.json",
        )
        for (base in bases) {
            try {
                val json = JSONObject(read(base, 131_072))
                val version = json.getString("versionName")
                val build = json.getInt("versionCode")
                val minSdk = json.optInt("minSdk", 26)
                val apk = json.getString("apkName")
                val sha256 = json.getString("sha256")
                val tag = json.getString("releaseTag")
                val notes = json.optString("notes")
                val size = json.optLong("size", 0L)
                check(safeTag.matches(tag) && safeVersion.matches(version) &&
                    tag == (if (tag.startsWith("android-")) "android-v$version" else "v$version") &&
                    build > 0 && minSdk >= 26 && safeApk.matches(apk) && digest.matches(sha256) && size > 0
                ) { "静态更新清单无效" }
                val release = Release(tag, tag, notes, "", size, true)
                return Update(release, version, build, minSdk, notes,
                    "$REPO/releases/download/$tag/$apk", size, sha256)
            } catch (failure: Exception) {
                // 换下一个镜像源
            }
        }
        return null
    }

    // Android releases use monotonically increasing version tags. Never hide a failed
    // latest manifest behind a successful check of an older release.
    internal fun inspectWith(fetch: (String, Int) -> String): Update? {
        val newest = candidates(fetch = fetch).maxWithOrNull(
            compareBy<Candidate> { part(it, 0) }.thenBy { part(it, 1) }.thenBy { part(it, 2) }
                .thenBy { it.release.tag.startsWith("android-") }
        ) ?: return null
        return metadata(newest, fetch)
    }

    private fun part(candidate: Candidate, index: Int) =
        candidate.release.tag.substringAfter('v').split('.').getOrNull(index)?.toInt() ?: 0

    private fun candidates(includeLegacy: Boolean = false, fetch: (String, Int) -> String = ::read): List<Candidate> {
        val result = mutableListOf<Candidate>()
        for (page in 1..5) {
            val values = JSONArray(fetch("$API?per_page=30&page=$page", 4 * 1024 * 1024))
            for (index in 0 until values.length()) {
                candidate(values.getJSONObject(index), includeLegacy)?.let(result::add)
            }
            if (values.length() < 30) break
        }
        return result.sortedByDescending { it.published }
    }

    private fun candidate(entry: JSONObject, includeLegacy: Boolean = false): Candidate? {
        val tag = entry.getString("tag_name")
        if (entry.optBoolean("draft") || entry.optBoolean("prerelease") || !safeTag.matches(tag)) return null
        val assets = entry.optJSONArray("assets") ?: return null
        val manifest = assets.asset(MANIFEST)
        val apk = assets.asset("CarWithin-Android-${tag.substringAfter('v')}.apk")
        if (manifest == null && !(includeLegacy && tag.startsWith("android-") && apk != null)) return null
        val published = entry.optString("published_at").takeUnless { it == "null" }.orEmpty()
        val title = entry.optString("name").takeUnless { it.isBlank() || it == "null" } ?: tag
        return Candidate(Release(tag, title, entry.optString("body").takeUnless { it == "null" }.orEmpty(),
            published, apk?.optLong("size")?.takeIf { it > 0 }, manifest != null),
            assets, maxOf(published, manifest?.optString("created_at").orEmpty()))
    }

    private fun metadata(candidate: Candidate, fetch: (String, Int) -> String = ::read): Update {
        val tag = candidate.release.tag
        val manifest = checkNotNull(candidate.assets.asset(MANIFEST))
        val manifestUrl = "$REPO/releases/download/$tag/$MANIFEST"
        check(manifest.getString("browser_download_url") == manifestUrl && manifest.getLong("size") in 1..131_072) {
            "Android 更新清单地址或大小无效"
        }
        val json = JSONObject(fetch(manifestUrl, 131_072))
        val version = json.getString("versionName")
        val build = json.getInt("versionCode")
        val minSdk = json.optInt("minSdk", 26)
        val apk = json.getString("apkName")
        val sha256 = json.getString("sha256")
        val declaredTag = json.optString("releaseTag")
        val matchesTag = if (tag.startsWith("android-")) tag == "android-v$version"
            else tag == "v$version" || declaredTag == tag
        check(safeVersion.matches(version) && matchesTag && (declaredTag.isEmpty() || declaredTag == tag) &&
            build > 0 && minSdk >= 26 && safeApk.matches(apk) && digest.matches(sha256)
        ) { "Android 更新清单内容无效" }
        val download = "$REPO/releases/download/$tag/$apk"
        val asset = checkNotNull(candidate.assets.asset(apk)) { "发布中缺少 APK 附件" }
        val assetDigest = asset.optString("digest")
        val size = asset.getLong("size")
        check(asset.getString("browser_download_url") == download && size > 0 && (!json.has("size") || json.getLong("size") == size) &&
            (assetDigest.isBlank() || assetDigest == "null" || assetDigest.equals("sha256:$sha256", true))
        ) { "APK 附件与更新清单不一致" }
        return Update(candidate.release, version, build, minSdk, json.optString("notes"), download, size, sha256)
    }

    private fun JSONArray.asset(name: String): JSONObject? =
        (0 until length()).map { getJSONObject(it) }.singleOrNull { it.optString("name") == name }

    private fun read(address: String, limit: Int): String {
        if (address.startsWith("https://api.github.com/")) return readOnce(address, limit)
        return try {
            readOnce(address, limit)
        } catch (failure: Exception) {
            var last: Exception = failure
            var recovered: String? = null
            for (prefix in MIRROR_PREFIXES) {
                try {
                    recovered = readOnce(prefix + address, limit)
                    break
                } catch (e: Exception) {
                    last = e
                }
            }
            recovered ?: throw last
        }
    }

    private fun readOnce(address: String, limit: Int): String {
        val connection = URL(address).openConnection() as HttpsURLConnection
        connection.connectTimeout = 7000
        connection.readTimeout = 7000
        connection.setRequestProperty("User-Agent", "CarWithin-Android/" + BuildConfig.VERSION_NAME)
        try {
            check(connection.responseCode == 200) { "GitHub 返回 HTTP " + connection.responseCode }
            val bytes = connection.inputStream.use { stream ->
                val result = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    check(result.size() + read <= limit) { "GitHub 响应超出大小限制" }
                    result.write(buffer, 0, read)
                }
                result.toByteArray()
            }
            return bytes.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }
}
