package com.example.carwithin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class CatalogPickerSection(
    val brand: CatalogBrand,
    val group: String,
    val models: List<CatalogModel>,
)

private val catalogGroupOrder = listOf("踏板", "跨骑", "弯梁", "电动", "公务", "联名/其他", "其他")

/**
 * 官方车型库选择页（Android 版，对应 iOS VehicleCatalogViewController）。
 * 数据从 GitHub 远程读取；点选多色车型会先弹颜色选择。
 */
@Composable
fun VehicleCatalogPickerDialog(
    selectedBrandId: String?,
    selectedModelId: String?,
    onDismiss: () -> Unit,
    onSelect: (CatalogBrand, CatalogModel, CatalogColor) -> Unit,
) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(VehicleCatalogService.cachedSnapshot(context)) }
    var status by remember {
        mutableStateOf(if (snapshot == null) "正在读取 GitHub 官方车型库…" else "正在更新车型库…")
    }
    var loading by remember { mutableStateOf(true) }
    var refreshToken by remember { mutableIntStateOf(0) }
    var searchText by remember { mutableStateOf("") }
    var brandFilterIndex by remember { mutableIntStateOf(0) }
    var colorChooser by remember { mutableStateOf<Pair<CatalogBrand, CatalogModel>?>(null) }

    LaunchedEffect(refreshToken) {
        loading = true
        status = if (snapshot == null) "正在读取 GitHub 官方车型库…" else "正在更新车型库…"
        val result = withContext(Dispatchers.IO) {
            runCatching { VehicleCatalogService.loadCatalog(context, forceRefresh = true) }
        }
        result.onSuccess { loaded ->
            snapshot = loaded
            brandFilterIndex = 0
            status = "更新于 ${loaded.updatedAt} · 数据来自 GitHub 官方车型库"
        }.onFailure { error ->
            status = if (snapshot == null) "车型库加载失败：${error.message ?: "未知错误"}"
            else "刷新失败，显示本地缓存"
        }
        loading = false
    }

    val brands = snapshot?.brands.orEmpty()
    val safeFilter = brandFilterIndex.coerceIn(0, brands.size)
    val query = searchText.trim().lowercase()
    val sections = remember(snapshot, query, safeFilter) {
        val result = mutableListOf<CatalogPickerSection>()
        val activeBrands = if (safeFilter == 0) brands else brands.getOrNull(safeFilter - 1)?.let { listOf(it) }.orEmpty()
        for (brand in activeBrands) {
            val filtered = brand.models.filter { model ->
                query.isEmpty() || model.name.lowercase().contains(query) ||
                    model.code.lowercase().contains(query) ||
                    model.displayGroup.lowercase().contains(query) ||
                    model.category.lowercase().contains(query)
            }
            val grouped = filtered.groupBy { it.displayGroup }
            val keys = grouped.keys.sortedWith(compareBy({ catalogGroupOrder.indexOf(it).let { i -> if (i < 0) catalogGroupOrder.size else i } }, { it }))
            for (key in keys) {
                result += CatalogPickerSection(brand, key, grouped[key].orEmpty())
            }
        }
        result
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        DashboardBackground(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回",
                            tint = DashboardPalette.primaryText)
                    }
                    Text(
                        "选择车型",
                        color = DashboardPalette.primaryText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(20.dp).padding(end = 4.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    IconButton(onClick = { refreshToken++ }, enabled = !loading) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新车型库",
                            tint = if (loading) DashboardPalette.tertiaryText else DashboardPalette.accent)
                    }
                }

                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    singleLine = true,
                    placeholder = { Text("搜索车型或型号") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val titles = listOf("全部") + brands.map { it.name }
                    titles.forEachIndexed { index, title ->
                        FilterChip(
                            selected = safeFilter == index,
                            onClick = { brandFilterIndex = index },
                            label = { Text(title, maxLines = 1) },
                        )
                    }
                }
                Text(
                    status,
                    color = DashboardPalette.secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                )

                if (sections.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        if (loading) {
                            CircularProgressIndicator()
                        } else {
                            Text(
                                if (snapshot == null) "暂时无法读取车型库，请检查网络后重试" else "没有匹配的车型",
                                color = DashboardPalette.secondaryText,
                                fontSize = 14.sp,
                            )
                        }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
                        sections.forEach { section ->
                            item(key = "header_${section.brand.id}_${section.group}") {
                                Text(
                                    "${section.brand.name} · ${section.group}（${section.models.size}）",
                                    color = DashboardPalette.secondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
                                )
                            }
                            section.models.forEach { model ->
                                item(key = "${section.brand.id}_${model.id}") {
                                    CatalogModelRow(
                                        brand = section.brand,
                                        model = model,
                                        selected = selectedBrandId == section.brand.id && selectedModelId == model.id,
                                        onClick = {
                                            val colors = model.catalogColors
                                            if (colors.size <= 1) {
                                                val color = colors.firstOrNull()
                                                    ?: CatalogColor(model.color.ifBlank { "默认配色" }, model.image)
                                                onSelect(section.brand, model, color)
                                            } else {
                                                colorChooser = section.brand to model
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    colorChooser?.let { (brand, model) ->
        AlertDialog(
            onDismissRequest = { colorChooser = null },
            title = { Text("选择颜色") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(model.name, color = DashboardPalette.secondaryText, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    model.catalogColors.forEach { color ->
                        TextButton(
                            onClick = {
                                colorChooser = null
                                onSelect(brand, model, color)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(color.name, modifier = Modifier.fillMaxWidth(), color = DashboardPalette.primaryText)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { colorChooser = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun CatalogModelRow(
    brand: CatalogBrand,
    model: CatalogModel,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) DashboardPalette.pillBackground else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CatalogThumb(
            path = model.image,
            modifier = Modifier.size(width = 84.dp, height = 64.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                model.name,
                color = DashboardPalette.primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val parts = buildList {
                if (model.code.isNotBlank() && model.code != model.name) add(model.code)
                if (model.displayGroup.isNotBlank()) add(model.displayGroup)
                if (model.catalogColors.size > 1) add("${model.catalogColors.size} 种颜色")
                if (model.status.isNotBlank()) add(model.status)
            }
            Text(
                parts.joinToString(" · "),
                color = DashboardPalette.secondaryText,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = "已选择",
                tint = DashboardPalette.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CatalogThumb(path: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) {
            VehicleCatalogService.downloadImage(context, path)?.asImageBitmap()
        }
    }
    Box(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(DashboardPalette.pillBackground),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image!!,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        }
    }
}
