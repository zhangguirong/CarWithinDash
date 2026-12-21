package com.example.carwithin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** 官方车型库（docs/catalog）数据模型，与 iOS 端 VehicleCatalogService 保持一致。 */
data class CatalogColor(
    val name: String,
    val image: String,
    val sourceImageUrl: String? = null,
)

data class CatalogModel(
    val id: String,
    val name: String,
    val code: String = "",
    val category: String = "",
    val group: String = "",
    val image: String,
    val pageUrl: String = "",
    val sourceImageUrl: String = "",
    val status: String = "",
    val color: String = "",
    val colors: List<CatalogColor> = emptyList(),
) {
    val catalogColors: List<CatalogColor>
        get() = if (colors.isNotEmpty()) colors
        else listOf(CatalogColor(color.ifBlank { "默认配色" }, image, sourceImageUrl.ifBlank { null }))

    val displayGroup: String
        get() {
            val value = group.trim()
            if (value.isNotEmpty()) return value
            val c = category.trim()
            return when {
                c.contains("踏板") -> "踏板"
                c.contains("跨骑") || c.contains("骑式") -> "跨骑"
                c.contains("弯梁") -> "弯梁"
                c.contains("电动") -> "电动"
                c.isEmpty() -> "其他"
                else -> c
            }
        }
}

data class CatalogBrand(
    val id: String,
    val name: String,
    val models: List<CatalogModel>,
)

data class CatalogSnapshot(
    val updatedAt: String,
    val brands: List<CatalogBrand>,
)

class CatalogException(message: String) : Exception(message)

/** 首页车辆卡片选中的官方车型（仅展示用，不影响投屏/连接配置）。 */
data class CatalogSelection(
    val brandId: String,
    val brandName: String,
    val modelId: String,
    val modelName: String,
    val colorName: String,
    val imagePath: String,
)

/**
 * 远程车型库：读取 CarWithinDash 仓库 `docs/catalog`，按
 * jsDelivr → raw.githubusercontent → gh-proxy 镜像 → GitHub Pages 顺序回退（合并上游时保留
 * fork 侧取值：国内 raw 直连经常超时，jsDelivr 最快放首位；Pages 作第四级兜底）。
 * 文本快照缓存 6 小时，图片按需下载并缓存到 cacheDir。
 */
object VehicleCatalogService {
    private const val CUSTOM_BASE_URL_KEY = "vehicleCatalogCustomBaseURL"
    private const val LAST_CHECK_KEY = "vehicleCatalogLastCheck"
    private const val CACHE_FOLDER = "VehicleCatalog"
    private const val IMAGE_CACHE_FOLDER = "VehicleCatalogImages"
    private const val MAX_JSON_BYTES = 8 * 1024 * 1024
    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    private const val CACHE_TTL_MS = 6 * 3600 * 1000L
    private val defaultBaseUrls = listOf(
        "https://cdn.jsdelivr.net/gh/zhangguirong/CarWithinDash@main/docs/catalog/",
        "https://raw.githubusercontent.com/zhangguirong/CarWithinDash/main/docs/catalog/",
        "https://gh-proxy.com/https://raw.githubusercontent.com/zhangguirong/CarWithinDash/main/docs/catalog/",
        "https://zhangguirong.github.io/CarWithinDash/catalog/",
    )

    private fun catalogPrefs(context: Context) = context.getSharedPreferences("dashboard_vehicle", Context.MODE_PRIVATE)

    fun baseUrls(context: Context): List<String> {
        val urls = mutableListOf<String>()
        val custom = catalogPrefs(context).getString(CUSTOM_BASE_URL_KEY, null)
        if (!custom.isNullOrBlank() && custom.startsWith("https://") && custom.endsWith("/")) urls += custom
        urls += defaultBaseUrls
        return urls
    }

    private fun snapshotFile(context: Context): File {
        val dir = File(context.filesDir, CACHE_FOLDER)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "snapshot.json")
    }

    private fun imageDir(context: Context): File {
        val dir = File(context.cacheDir, IMAGE_CACHE_FOLDER)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun imageFile(context: Context, relativePath: String): File {
        val safe = relativePath.replace("/", "_").replace("..", "_")
        return File(imageDir(context), safe)
    }

    @Synchronized
    fun cachedSnapshot(context: Context): CatalogSnapshot? {
        val file = snapshotFile(context)
        if (!file.isFile) return null
        return try {
            parseSnapshot(JSONObject(file.readText(Charsets.UTF_8)))
        } catch (_: Exception) {
            null
        }
    }

    fun clearImageCache(context: Context) {
        val dir = File(context.cacheDir, IMAGE_CACHE_FOLDER)
        runCatching { dir.deleteRecursively() }
    }

    fun loadCatalog(context: Context, forceRefresh: Boolean = false): CatalogSnapshot {
        val cached = cachedSnapshot(context)
        val last = catalogPrefs(context).getLong(LAST_CHECK_KEY, 0L)
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && last > 0 && now >= last && now - last < CACHE_TTL_MS) {
            return cached
        }
        var lastError: Exception? = null
        for (base in baseUrls(context)) {
            try {
                val manifestJson = JSONObject(String(fetchBytes(context, base + "manifest.json", 8_000, MAX_JSON_BYTES), Charsets.UTF_8))
                val schemaVersion = manifestJson.optInt("schemaVersion", -1)
                if (schemaVersion != 1) throw CatalogException("车型库数据版本不兼容")
                val updatedAt = manifestJson.optString("updatedAt", "")
                val brands = mutableListOf<CatalogBrand>()
                val refs = manifestJson.optJSONArray("brands") ?: JSONArray()
                for (i in 0 until refs.length()) {
                    val ref = refs.optJSONObject(i) ?: continue
                    val id = ref.optString("id", "")
                    val name = ref.optString("name", "")
                    val path = ref.optString("models", "")
                    if (id.isBlank() || path.isBlank()) continue
                    val brandJson = JSONObject(String(fetchBytes(context, base + path, 8_000, MAX_JSON_BYTES), Charsets.UTF_8))
                    brands += CatalogBrand(id, name, parseModels(brandJson.optJSONArray("models")))
                }
                val snapshot = CatalogSnapshot(updatedAt, brands)
                if (cached != null && cached.updatedAt != snapshot.updatedAt) clearImageCache(context)
                writeSnapshot(context, snapshot)
                catalogPrefs(context).edit().putLong(LAST_CHECK_KEY, System.currentTimeMillis()).apply()
                return snapshot
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: CatalogException("车型库服务器返回异常")
    }

    fun cachedImage(context: Context, relativePath: String): Bitmap? {
        val file = imageFile(context, relativePath)
        if (!file.isFile) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun downloadImage(context: Context, relativePath: String): Bitmap? {
        cachedImage(context, relativePath)?.let { return it }
        for (base in baseUrls(context)) {
            try {
                val bytes = fetchBytes(context, base + relativePath, 12_000, MAX_IMAGE_BYTES)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
                val file = imageFile(context, relativePath)
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(file)) {
                    file.writeBytes(bytes)
                    tmp.delete()
                }
                return bitmap
            } catch (_: Exception) {
                continue
            }
        }
        return null
    }

    /** 首页车辆卡片用：优先读取缓存，必要时下载；裁掉透明留白后返回。 */
    fun heroBitmap(context: Context, relativePath: String): Bitmap? {
        val bitmap = downloadImage(context, relativePath) ?: return null
        return trimTransparentMargins(bitmap)
    }

    private fun trimTransparentMargins(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= 1 || height <= 1) return source
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val alpha = (pixels[row + x] ushr 24) and 0xFF
                if (alpha > 16) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return source
        if (minX == 0 && minY == 0 && maxX == width - 1 && maxY == height - 1) return source
        val padX = maxOf(3, (width * 0.015).toInt())
        val padY = maxOf(3, (height * 0.015).toInt())
        val left = maxOf(0, minX - padX)
        val top = maxOf(0, minY - padY)
        val right = minOf(width - 1, maxX + padX)
        val bottom = minOf(height - 1, maxY + padY)
        return runCatching {
            Bitmap.createBitmap(source, left, top, right - left + 1, bottom - top + 1)
        }.getOrDefault(source)
    }

    private fun writeSnapshot(context: Context, snapshot: CatalogSnapshot) {
        val root = JSONObject()
        root.put("updatedAt", snapshot.updatedAt)
        val brandsJson = JSONArray()
        snapshot.brands.forEach { brand ->
            val brandJson = JSONObject()
            brandJson.put("id", brand.id)
            brandJson.put("name", brand.name)
            val models = JSONArray()
            brand.models.forEach { models.put(modelToJson(it)) }
            brandJson.put("models", models)
            brandsJson.put(brandJson)
        }
        root.put("brands", brandsJson)
        val file = snapshotFile(context)
        val tmp = File(file.parentFile, "snapshot.json.tmp")
        tmp.writeText(root.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun modelToJson(model: CatalogModel): JSONObject {
        val json = JSONObject()
        json.put("id", model.id)
        json.put("name", model.name)
        if (model.code.isNotEmpty()) json.put("code", model.code)
        if (model.category.isNotEmpty()) json.put("category", model.category)
        if (model.group.isNotEmpty()) json.put("group", model.group)
        json.put("image", model.image)
        if (model.pageUrl.isNotEmpty()) json.put("pageUrl", model.pageUrl)
        if (model.sourceImageUrl.isNotEmpty()) json.put("sourceImageUrl", model.sourceImageUrl)
        if (model.status.isNotEmpty()) json.put("status", model.status)
        if (model.color.isNotEmpty()) json.put("color", model.color)
        if (model.colors.isNotEmpty()) {
            val colors = JSONArray()
            model.colors.forEach { color ->
                val c = JSONObject()
                c.put("name", color.name)
                c.put("image", color.image)
                if (!color.sourceImageUrl.isNullOrEmpty()) c.put("sourceImageUrl", color.sourceImageUrl)
                colors.put(c)
            }
            json.put("colors", colors)
        }
        return json
    }

    private fun parseSnapshot(json: JSONObject): CatalogSnapshot {
        val brands = mutableListOf<CatalogBrand>()
        val brandsJson = json.optJSONArray("brands") ?: JSONArray()
        for (i in 0 until brandsJson.length()) {
            val brandJson = brandsJson.optJSONObject(i) ?: continue
            brands += CatalogBrand(
                id = brandJson.optString("id", ""),
                name = brandJson.optString("name", ""),
                models = parseModels(brandJson.optJSONArray("models")),
            )
        }
        return CatalogSnapshot(json.optString("updatedAt", ""), brands)
    }

    private fun parseModels(array: JSONArray?): List<CatalogModel> {
        if (array == null) return emptyList()
        val models = mutableListOf<CatalogModel>()
        for (i in 0 until array.length()) {
            val json = array.optJSONObject(i) ?: continue
            val colors = mutableListOf<CatalogColor>()
            val colorsJson = json.optJSONArray("colors")
            if (colorsJson != null) {
                for (j in 0 until colorsJson.length()) {
                    val c = colorsJson.optJSONObject(j) ?: continue
                    val image = c.optString("image", "")
                    if (image.isBlank()) continue
                    colors += CatalogColor(
                        name = c.optString("name", ""),
                        image = image,
                        sourceImageUrl = c.optString("sourceImageUrl", "").ifBlank { null },
                    )
                }
            }
            val image = json.optString("image", "")
            val name = json.optString("name", "")
            if (name.isBlank() || image.isBlank()) continue
            models += CatalogModel(
                id = json.optString("id", ""),
                name = name,
                code = json.optString("code", ""),
                category = json.optString("category", ""),
                group = json.optString("group", ""),
                image = image,
                pageUrl = json.optString("pageUrl", ""),
                sourceImageUrl = json.optString("sourceImageUrl", ""),
                status = json.optString("status", ""),
                color = json.optString("color", ""),
                colors = colors,
            )
        }
        return models
    }

    private fun fetchBytes(context: Context, url: String, timeoutMs: Int, maxBytes: Int): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "CarWithin-Android")
            setRequestProperty("Accept", "*/*")
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code")
            val contentLength = connection.contentLengthLong
            if (contentLength > maxBytes) throw IOException("response too large")
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) throw IOException("response too large")
                    output.write(buffer, 0, read)
                }
            }
            val bytes = output.toByteArray()
            if (bytes.isEmpty()) throw IOException("empty response")
            return bytes
        } finally {
            connection.disconnect()
        }
    }
}

/** 官方车型库选中项持久化（与首页展示信息共用 dashboard_vehicle 偏好）。 */
object VehicleCatalogSelectionStore {
    private const val BRAND_ID_KEY = "catalogBrandId"
    private const val BRAND_NAME_KEY = "catalogBrandName"
    private const val MODEL_ID_KEY = "catalogModelId"
    private const val MODEL_NAME_KEY = "catalogModelName"
    private const val COLOR_NAME_KEY = "catalogColorName"
    private const val IMAGE_PATH_KEY = "catalogImagePath"
    private val keys = listOf(BRAND_ID_KEY, BRAND_NAME_KEY, MODEL_ID_KEY, MODEL_NAME_KEY, COLOR_NAME_KEY, IMAGE_PATH_KEY)

    private fun prefs(context: Context) = context.getSharedPreferences("dashboard_vehicle", Context.MODE_PRIVATE)

    fun selection(context: Context): CatalogSelection? {
        val store = prefs(context)
        val brandId = store.getString(BRAND_ID_KEY, null) ?: return null
        val modelId = store.getString(MODEL_ID_KEY, null) ?: return null
        val imagePath = store.getString(IMAGE_PATH_KEY, null) ?: return null
        return CatalogSelection(
            brandId = brandId,
            brandName = store.getString(BRAND_NAME_KEY, "").orEmpty(),
            modelId = modelId,
            modelName = store.getString(MODEL_NAME_KEY, "").orEmpty(),
            colorName = store.getString(COLOR_NAME_KEY, "").orEmpty(),
            imagePath = imagePath,
        )
    }

    fun save(context: Context, brand: CatalogBrand, model: CatalogModel, color: CatalogColor) {
        val editor = prefs(context).edit()
        keys.forEach { editor.remove(it) }
        editor.putString(BRAND_ID_KEY, brand.id)
            .putString(BRAND_NAME_KEY, brand.name)
            .putString(MODEL_ID_KEY, model.id)
            .putString(MODEL_NAME_KEY, model.name)
            .putString(COLOR_NAME_KEY, color.name)
            .putString(IMAGE_PATH_KEY, color.image)
        // 官方车型库图片替换之前的自选图片标记（Android 暂无相册选图，保持键位兼容）。
        editor.remove("customImage")
        editor.apply()
    }

    fun clear(context: Context) {
        val editor = prefs(context).edit()
        keys.forEach { editor.remove(it) }
        editor.apply()
    }

    fun imageSourceDescription(context: Context): String {
        val selection = selection(context) ?: return "未设置"
        val brand = if (selection.brandName.isBlank()) "" else selection.brandName + " "
        val color = if (selection.colorName.isBlank()) "" else " · " + selection.colorName
        return "官方车型库 · " + brand + selection.modelName + color
    }
}
