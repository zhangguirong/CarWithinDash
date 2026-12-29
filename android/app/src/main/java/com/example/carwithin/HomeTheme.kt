package com.example.carwithin

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.PixelCopy
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Job
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.carwithin.ui.theme.isAppDarkTheme
import java.io.DataInputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

// MARK: - 主题模型与存储

enum class HomeTheme(val title: String) {
    CLASSIC("经典卡片"),
    POSTER("车辆海报"),
    DARK("暗黑风格"),
}

object HomeThemeStore {
    private const val PREFS = "home_theme_prefs"
    private const val KEY = "home_theme"

    fun current(context: Context): HomeTheme =
        runCatching { HomeTheme.valueOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: "") }
            .getOrDefault(HomeTheme.CLASSIC)

    fun save(context: Context, theme: HomeTheme) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, theme.name).apply()
    }
}

internal object PosterColors {
    val statusBar: Color @Composable get() = if (isAppDarkTheme()) Color(0xFF0E1320) else Color(0xFFEEF0F3)
    val topBar: Color @Composable get() = if (isAppDarkTheme()) Color(0xFF111725) else Color(0xFFF4F5F7)
    val heroTop: Color @Composable get() = if (isAppDarkTheme()) Color(0xFF161D2C) else Color(0xFFF5F6F8)
    val heroBottom: Color @Composable get() = if (isAppDarkTheme()) Color(0xFF0B101B) else Color(0xFFE4E7EC)
    val ink: Color @Composable get() = if (isAppDarkTheme()) Color(0xFFF2F5FA) else Color(0xFF1D1F22)
    val offDot = Color(0xFF9AA1AC)
    val onDot = Color(0xFF1AAD66)
    val captionBackground = Color(0xFF2B2C2F)
    val captionSecondary = Color(0xFFD2D3D6)
    val captionLink = Color(0xFFA8B9DC)
    val captionTag = Color(0xFF4B4D52)
    val actionBackground: Color @Composable get() = if (isAppDarkTheme()) Color(0xFF252D3E) else Color(0xFFE5E6E8)
    val actionIcon = Color(0xFF239B56)
    val railInk: Color @Composable get() = if (isAppDarkTheme()) Color(0xFFE6ECF8) else Color(0xFF3B3E45)
    val railCircle: Color @Composable get() = if (isAppDarkTheme()) Color(0x33FFFFFF) else Color(0xE6E8EC)
    val warnBorder = Color(0xFFE84848)
    val warnCircle = Color(0xFFF03E3E)
    val tabSpace = Color(0xFF1B1C1F)
    val linkBlue: Color @Composable get() = if (isAppDarkTheme()) Color(0xFF8AB2FF) else Color(0xFF2652E0)
    val pageTop: Color @Composable get() = if (isAppDarkTheme()) Color(0xFF121826) else Color(0xFFF5F6F8)
    val pageBottom: Color @Composable get() = if (isAppDarkTheme()) Color(0xFF080B13) else Color(0xFFE9ECF1)
}

// MARK: - 海报首页（待机 / 已投屏返回首页）

/**
 * 无方形水波纹的按压反馈：去除默认 ripple 底色，改为轻微缩放，避免按钮按下时出现方形灰底。
 */
@Composable
internal fun Modifier.posterPressable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = tween(110), label = "posterPress",
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

private fun formatPosterDuration(seconds: Long): String {
    val total = seconds.coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
}

/** 车型配色 → 标题副行小圆点颜色。 */
internal fun posterVehicleColorDot(color: String): Color = when {
    color.contains("紫") -> Color(0xFF6E5A9C)
    color.contains("蓝") -> Color(0xFF2F63E8)
    color.contains("红") -> Color(0xFFDE3E52)
    color.contains("绿") -> Color(0xFF1AAD66)
    color.contains("黑") -> Color(0xFF2F3138)
    color.contains("白") -> Color(0xFFCFD5DE)
    color.contains("灰") -> Color(0xFF8B93A2)
    color.contains("黄") || color.contains("金") -> Color(0xFFE5A024)
    else -> Color(0xFF6B768E)
}

/** 海报主题表面色：浅色玻璃（车辆海报）/ 暗黑（暗黑风格，参考经典首页的深色配色）。 */
internal class PosterSurface(val dark: Boolean) {
    val bgGradient: List<Color> = if (dark) {
        listOf(Color(0xFF0E1320), Color(0xFF0B0F1A), Color(0xFF080B13), Color(0xFF05060B))
    } else {
        listOf(Color(0xFFF7F9FC), Color(0xFFEEF2F7), Color(0xFFE3E9F1), Color(0xFFD8DEE8))
    }
    val glowRed: Color = if (dark) Color(0x52DE3E52) else Color(0x33DE3E52)
    val glowBlue: Color = if (dark) Color(0x522A74EC) else Color(0x332A74EC)
    val beamColors: List<Color> = if (dark) {
        listOf(Color.Transparent, Color(0x3DE84848), Color(0x1FFFFFFF), Color(0x3D2D7DEB), Color.Transparent)
    } else {
        listOf(Color.Transparent, Color(0x29E84848), Color(0xB8FFFFFF), Color(0x292D7DEB), Color.Transparent)
    }
    val ink: Color = if (dark) Color(0xFFF2F5FA) else Color(0xFF1D1F22)
    val subtitle: Color = if (dark) Color(0xFF9AA6BC) else Color(0xFF687181)
    val subtitleDotBorder: Color = if (dark) Color(0x33FFFFFF) else Color(0x24FFFFFF)
    val metricLabel: Color = if (dark) Color(0xFFA8B3C7) else Color(0xFF667080)
    val runningGreen: Color = if (dark) Color(0xFF4ADE80) else Color(0xFF15824E)
    val specPrimary: Color = if (dark) Color(0xFFC9D3E3) else Color(0xFF4E5666)
    val specRest: Color = if (dark) Color(0xFF8B97AD) else Color(0xFF7A8392)
    val hostName: Color = if (dark) Color(0xFF6EE3A6) else Color(0xFF1A7A4B)
    val hostWarn: Color = if (dark) Color(0xFFFF8A8A) else Color(0xFFC93B3B)
    val track: Color = if (dark) Color(0x29FFFFFF) else Color(0x1C283C64)
    val glassTop: Color = if (dark) Color(0xE61C2330) else Color(0xE6FFFFFF)
    val glassBottom: Color = if (dark) Color(0x99141825) else Color(0x99FFFFFF)
    val glassBorder: Color = if (dark) Color(0x24FFFFFF) else Color(0xF5FFFFFF)
    val glassShadow: Color = if (dark) Color(0x66000000) else Color(0x1F1E2C50)
    val chipShadow: Color = if (dark) Color(0x66000000) else Color(0x17203C64)
    val chipTop: Color = if (dark) Color(0xE61C2330) else Color(0xE0FFFFFF)
    val chipBottom: Color = if (dark) Color(0x99141825) else Color(0x99FFFFFF)
    val chipBorder: Color = if (dark) Color(0x24FFFFFF) else Color(0xF5FFFFFF)
    val pillOnText: Color = if (dark) Color(0xFF6EE3A6) else Color(0xFF15824E)
    val pillOffText: Color = if (dark) Color(0xFFA9B4C8) else Color(0xFF525B6B)
    val dotOn: Color = if (dark) Color(0xFF33D17A) else Color(0xFF1AAD66)
    val dotOff: Color = if (dark) Color(0xFF6F7B8F) else Color(0xFF9AA1AC)
    val dotConnecting: Color = Color(0xFFE5A024)
    val castIcon: Color = if (dark) Color(0xFFE6ECF8) else Color(0xFF1D1F22)
    val castOn: Color = if (dark) Color(0xFF4ADE80) else Color(0xFF15824E)
    val castDotRing: Color = if (dark) Color(0xFF182030) else Color.White
    val castDotBorder: Color = if (dark) Color(0x26FFFFFF) else Color(0xFFF4F6FA)
    val castOffDot: Color = if (dark) Color(0xFF6F7B8F) else Color(0xFFA2A9B4)
    val castShadowIdle: Color = if (dark) Color(0x59000000) else Color(0x1F1E2C50)
    val castShadowOn: Color = if (dark) Color(0x4D1AAD66) else Color(0x331AAD66)
    val railBgTop: Color = if (dark) Color(0xE61C2330) else Color(0xD6FFFFFF)
    val railBgBottom: Color = if (dark) Color(0x99111520) else Color(0x8CFFFFFF)
    val railBorder: Color = if (dark) Color(0x24FFFFFF) else Color(0xF5FFFFFF)
    val railShadow: Color = if (dark) Color(0x66000000) else Color(0x1A1E2C50)
    val railText: Color = if (dark) Color(0xFFC9D3E3) else Color(0xFF4E5666)
    val railChevron: Color = if (dark) Color(0xFF8C98AE) else Color(0xFF8B93A2)
    val railDot: Color = if (dark) Color(0xFF6C9BFF) else Color(0xFF4B7BF5)
    val shareIcon: Color = if (dark) Color(0xFFE2E9F6) else Color(0xFF252932)
    val shareLabel: Color = if (dark) Color(0xFFB3BED2) else Color(0xFF4A5262)
    val shareLabelBg: Color = if (dark) Color(0x990D121B) else Color(0x99FFFFFF)
    val actionBgTop: Color = if (dark) Color(0xE61C2330) else Color(0xEBFFFFFF)
    val actionBgBottom: Color = if (dark) Color(0x99141825) else Color(0xADFFFFFF)
    val actionBorder: Color = if (dark) Color(0x24FFFFFF) else Color(0xFAFFFFFF)
    val actionTitle: Color = if (dark) Color(0xFFEAF0FB) else Color(0xFF2B303A)
    val actionShadow: Color = if (dark) Color(0x66000000) else Color(0x17203C64)
    val statusCardTop: Color = if (dark) Color(0xF01C2330) else Color(0xFFFFFFFF)
    val statusCardBottom: Color = if (dark) Color(0xD9141825) else Color(0xFFEDF2F9)
    val statusCardBorder: Color = if (dark) Color(0x26FFFFFF) else Color.White
    val statusIconIdle: Color = if (dark) Color(0xFF7EA6FF) else Color(0xFF3C7AE8)
    val statusIconOn: Color = if (dark) Color(0xFF4ADE80) else Color(0xFF15824E)
}

private enum class PosterPillToast { NONE, WIFI, BLUETOOTH, INSTRUMENT }

/** 读取系统当前已连接/已配对的蓝牙设备名（BLE 连接在系统层不总暴露，故合并配对列表作为兜底）。 */
internal fun posterConnectedBluetoothNames(context: Context): Set<String> {
    val manager = runCatching { context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager }.getOrNull()
        ?: return emptySet()
    val adapter: BluetoothAdapter = manager.adapter ?: return emptySet()
    if (!adapter.isEnabled) return emptySet()
    val canQuery = Build.VERSION.SDK_INT < 31 ||
        context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    if (!canQuery) return emptySet()
    val names = mutableSetOf<String>()
    runCatching {
        listOf(BluetoothProfile.GATT, BluetoothProfile.A2DP, BluetoothProfile.HEADSET, BluetoothProfile.HID_DEVICE)
            .flatMap { manager.getConnectedDevices(it) }
            .mapNotNull { runCatching { it.name }.getOrNull() }
            .forEach { names += it }
    }
    runCatching {
        adapter.bondedDevices.mapNotNull { runCatching { it.name }.getOrNull() }.forEach { names += it }
    }
    return names
}

/** 设置中选中的蓝牙名是否出现在当前已连接/配对蓝牙中（忽略大小写与包含关系）。 */
internal fun posterBluetoothConnected(selectedName: String?, connectedNames: Set<String>): Boolean {
    if (selectedName.isNullOrBlank()) return false
    val target = selectedName.trim()
    if (target.isEmpty()) return false
    return connectedNames.any { known ->
        val k = known.trim()
        k.equals(target, ignoreCase = true) ||
            k.contains(target, ignoreCase = true) ||
            (k.length >= 4 && target.contains(k, ignoreCase = true))
    }
}

/**
 * 全幅拉通海报首页（v16 + v17 B 版）：
 * 顶部左对齐车型名 + 紧跟其后的换车型双箭头按钮（严格上下居中）；
 * 左上读数区（待机「准备就绪」/ 投屏中「本次投屏时长」，点击可进入投屏页）+ 细进度条 + 车联组件副行；
 * 右上「多项状态」汇总胶囊，点击向下展开 Wi‑Fi / 蓝牙 / 仪表 / 投屏明细（投屏中投屏置首）；
 * 居中车图、右侧「车况」竖签 + 悬浮分享小圆按钮；
 * 底部深色胶囊底栏（首页 / WiFi 设置 ｜ 中央凸起启动键 ｜ 诊断 / 设置）。
 */
@Composable
internal fun PosterHome(
    title: String,
    subtitle: String,
    subtitleDot: Color,
    dark: Boolean,
    wifiOn: Boolean,
    wifiConnecting: Boolean,
    wifiSsid: String?,
    wifiIp: String?,
    bluetoothOn: Boolean,
    bluetoothName: String?,
    instrumentOn: Boolean,
    instrumentConnecting: Boolean,
    instrumentDetail: String,
    displayed: Boolean,
    castStartedAt: Long,
    specPrimary: String,
    specRest: String,
    hostLabel: String,
    hostAvailable: Boolean,
    hero: ImageBitmap?,
    launchBusy: Boolean,
    launchTitle: String,
    dockSelected: Int = 0,
    onCastClick: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenHome: () -> Unit,
    onOpenSettings: () -> Unit,
    onCarStatus: () -> Unit,
    onChangeVehicle: () -> Unit,
    onDiagnostics: () -> Unit,
    onShare: () -> Unit,
    onLaunch: () -> Unit,
) {
    val context = LocalContext.current
    val surface = remember(dark) { PosterSurface(dark) }
    val animator = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    val reduceMotion = animator <= 0f
    val motion = hero != null && !displayed && !reduceMotion
    val transition = rememberInfiniteTransition(label = "posterMotion")
    val sweep by transition.animateFloat(
        initialValue = -26f, targetValue = 26f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Reverse), label = "sweep",
    )
    val floatY by transition.animateFloat(
        initialValue = 0f, targetValue = -4f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Reverse), label = "float",
    )

    // 本次投屏时长（投屏中返回首页时计时）
    var elapsedSec by remember { mutableStateOf(0L) }
    LaunchedEffect(displayed, castStartedAt) {
        if (displayed && castStartedAt > 0L) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - castStartedAt) / 1000L).coerceAtLeast(0L)
                delay(1000)
            }
        } else {
            elapsedSec = 0L
        }
    }

    // 状态胶囊提示：Wi‑Fi / 仪表共用同一个深色提示位，2.8s 自动收起
    var pillToast by remember { mutableStateOf(PosterPillToast.NONE) }
    var toastTick by remember { mutableStateOf(0) }
    LaunchedEffect(toastTick) {
        if (pillToast != PosterPillToast.NONE) {
            delay(2800)
            pillToast = PosterPillToast.NONE
        }
    }

    val stopping = launchTitle.startsWith("停止")
    val canceling = launchTitle.startsWith("取消")

    Box(
        Modifier.fillMaxSize().clipToBounds()
            .background(Brush.verticalGradient(surface.bgGradient))
            .drawBehind {
                // 红/蓝光晕
                drawRect(
                    Brush.radialGradient(
                        listOf(surface.glowRed, Color.Transparent),
                        center = Offset(size.width * 0.25f, size.height * 0.52f), radius = size.width * 0.62f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(surface.glowBlue, Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.51f), radius = size.width * 0.58f,
                    )
                )
                // 斜向光带（与车图同步下移）
                val beamCenterY = size.height * 0.40f
                rotate(-8f, pivot = Offset(size.width * 0.5f, beamCenterY)) {
                    val shift = if (motion) sweep.dp.toPx() else 0f
                    val bandWidth = size.width * 1.6f
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = surface.beamColors,
                            startX = -size.width * 0.3f + shift, endX = -size.width * 0.3f + shift + bandWidth,
                        ),
                        topLeft = Offset(-size.width * 0.3f + shift, beamCenterY - 50.dp.toPx()),
                        size = Size(bandWidth, 100.dp.toPx()),
                    )
                }
            },
    ) {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            // 车辆图：放大到 328×266 显示区（宽 = 屏宽 - 32dp），水平居中；整体下移 24dp 与背景光带对齐
            if (hero != null) {
                Image(
                    bitmap = hero, contentDescription = "当前车型", contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.Center).offset(y = (-16).dp)
                        .fillMaxWidth().padding(horizontal = 16.dp).height(266.dp)
                        .graphicsLayer { translationY = if (motion) floatY.dp.toPx() else 0f },
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.brand_sym), contentDescription = "SYM",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.Center).offset(y = 0.dp).width(140.dp).height(54.dp),
                )
            }

            // 顶部：车型名 + 紧跟其后的换车型双箭头按钮（与名称严格上下居中），副行独立在下方
            Column(Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 4.dp, end = 18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        title, color = surface.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.3).sp, lineHeight = 28.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        Modifier.size(28.dp)
                            .posterPressable(onClick = onChangeVehicle)
                            .shadow(5.dp, RoundedCornerShape(9.dp), ambientColor = surface.chipShadow, spotColor = surface.chipShadow)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Brush.linearGradient(listOf(surface.statusCardTop, surface.statusCardBottom)))
                            .border(1.dp, surface.statusCardBorder, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_poster_swap), contentDescription = "换车型",
                            tint = surface.statusIconIdle, modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier.size(7.dp).clip(CircleShape).background(subtitleDot)
                            .border(1.dp, surface.subtitleDotBorder, CircleShape),
                    )
                    Text(
                        subtitle, color = surface.subtitle, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 左上读数区（点击投屏时长可进入投屏页）
            Column(Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 58.dp, end = 120.dp)) {
                if (displayed) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.posterPressable(onClick = onCastClick),
                    ) {
                        Text(
                            formatPosterDuration(elapsedSec), color = surface.ink, fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp, lineHeight = 30.sp, maxLines = 1,
                        )
                        Spacer(Modifier.width(5.dp))
                        Column {
                            Text("本次投屏", color = surface.metricLabel, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, lineHeight = 12.sp)
                            Text("运行中", color = surface.runningGreen, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 13.sp)
                        }
                    }
                } else {
                    Text(
                        "准备就绪", color = surface.ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.2.sp, lineHeight = 30.sp, maxLines = 1,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier.width(104.dp).height(3.5.dp).clip(RoundedCornerShape(2.dp)).background(surface.track),
                ) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(if (displayed) 0.64f else 0.72f)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.horizontalGradient(
                                    if (displayed) listOf(Color(0xFF1AAD66), Color(0xFF37D3FF))
                                    else listOf(Color(0xFF4B7BF5), Color(0xFF37D3FF))
                                )
                            ),
                    )
                }
                Spacer(Modifier.height(4.dp))
                when {
                    !hostAvailable -> Text(
                        "未检测到车联组件 · 请安装百度 CarLife+",
                        color = surface.hostWarn, fontSize = 9.2.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    )
                    !displayed -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("车联组件 · ", color = surface.specRest, fontSize = 9.2.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(hostLabel, color = surface.hostName, fontSize = 9.2.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(hostLabel, color = surface.hostName, fontSize = 9.2.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(" · $specPrimary", color = surface.specPrimary, fontSize = 9.2.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(" · $specRest", color = surface.specRest, fontSize = 9.2.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }

            // 右上：多项状态汇总胶囊，点击向下展开 4 条明细（投屏中投屏状态置首）
            var statusExpanded by remember { mutableStateOf(false) }
            val connectedCount = listOf(wifiOn, bluetoothOn, instrumentOn, displayed).count { it }
            val castItem = PosterStatusItem(
                label = if (displayed) "投屏运行中" else "投屏未启动",
                state = if (displayed) 2 else 0,
                onClick = if (displayed) onCastClick else null,
            )
            val wifiItem = PosterStatusItem(
                label = when {
                    wifiOn -> "Wi‑Fi 已连接"
                    wifiConnecting -> "Wi‑Fi 连接中"
                    else -> "Wi‑Fi 未连接"
                },
                state = when {
                    wifiOn -> 2
                    wifiConnecting -> 1
                    else -> 0
                },
                onClick = {
                    pillToast = PosterPillToast.WIFI
                    toastTick++
                },
            )
            val bluetoothItem = PosterStatusItem(
                label = if (bluetoothOn) "蓝牙已连接" else "蓝牙未连接",
                state = if (bluetoothOn) 2 else 0,
                onClick = {
                    pillToast = PosterPillToast.BLUETOOTH
                    toastTick++
                },
            )
            val instrumentItem = PosterStatusItem(
                label = when {
                    instrumentOn -> "仪表已连接"
                    instrumentConnecting -> "仪表连接中"
                    else -> "仪表未连接"
                },
                state = when {
                    instrumentOn -> 2
                    instrumentConnecting -> 1
                    else -> 0
                },
                onClick = {
                    pillToast = PosterPillToast.INSTRUMENT
                    toastTick++
                },
            )
            val detailItems = if (displayed) {
                listOf(castItem, wifiItem, bluetoothItem, instrumentItem)
            } else {
                listOf(wifiItem, bluetoothItem, instrumentItem, castItem)
            }
            Column(
                Modifier.align(Alignment.TopEnd).padding(end = 18.dp, top = 58.dp),
                horizontalAlignment = Alignment.End,
            ) {
                PosterStatusChip(
                    label = "多项状态",
                    count = "$connectedCount/4",
                    state = when {
                        connectedCount == 4 -> 2
                        connectedCount > 0 -> 1
                        else -> 0
                    },
                    surface = surface,
                    expanded = statusExpanded,
                    onClick = { statusExpanded = !statusExpanded },
                )
                if (statusExpanded) {
                    Spacer(Modifier.height(5.dp))
                    detailItems.forEach { item ->
                        PosterStatusChip(
                            label = item.label,
                            count = null,
                            state = item.state,
                            surface = surface,
                            modifier = Modifier.offset(x = (-8).dp),
                            onClick = item.onClick,
                        )
                        Spacer(Modifier.height(5.dp))
                    }
                }
            }

            // 右侧「车况」竖向签：贴右边缘 24×72dp，左圆角 12，玻璃底 + 蓝点 + 竖排文字 + ›
            Column(
                Modifier.align(Alignment.TopEnd).padding(top = 184.dp).width(24.dp).height(72.dp)
                    .posterPressable(onClick = onCarStatus)
                    .shadow(
                        8.dp, RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
                        ambientColor = surface.railShadow, spotColor = surface.railShadow,
                    )
                    .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                    .background(Brush.linearGradient(listOf(surface.railBgTop, surface.railBgBottom)))
                    .border(1.dp, surface.railBorder, RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(surface.railDot))
                Spacer(Modifier.height(4.dp))
                Text("车", color = surface.railText, fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
                Text("况", color = surface.railText, fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
                Spacer(Modifier.height(2.dp))
                Text("›", color = surface.railChevron, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
            }

            // 右侧悬浮分享小圆按钮（30dp，位于车况竖签下方，随车图下移至 y 348）
            Column(
                Modifier.align(Alignment.TopEnd).padding(top = 324.dp, end = 8.dp).posterPressable(onClick = onShare),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(30.dp)
                        .shadow(4.dp, CircleShape, ambientColor = surface.actionShadow, spotColor = surface.actionShadow)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(surface.glassTop, surface.glassBottom)))
                        .border(1.dp, surface.glassBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_poster_share), contentDescription = "分享",
                        tint = surface.shareIcon, modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "分享", color = surface.shareLabel, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(surface.shareLabelBg).padding(horizontal = 3.dp),
                )
            }

            // 状态胶囊点击提示 v2：车图下沿与底栏之间（y 428–474），不再覆盖车辆图
            Box(Modifier.align(Alignment.TopCenter).padding(top = 404.dp)) {
                AnimatedVisibility(visible = pillToast != PosterPillToast.NONE, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
                    val pillShape = RoundedCornerShape(23.dp)
                    val wifiTone = if (wifiOn) Color(0xFF33C47C) else Color(0xFF9AA1AC)
                    val wifiBorder = if (wifiOn) Color(0x8C33C47C) else Color(0x8C9AA1AC)
                    val instrumentToastTone = if (instrumentOn) Color(0xFF33C47C) else if (instrumentConnecting) Color(0xFFE5A024) else Color(0xFF9AA1AC)
                    val instrumentBorder = if (instrumentOn) Color(0x8C33C47C) else if (instrumentConnecting) Color(0x8CE5A024) else Color(0x8C9AA1AC)
                    val isWifi = pillToast == PosterPillToast.WIFI
                    val isBluetooth = pillToast == PosterPillToast.BLUETOOTH
                    val btTone = if (bluetoothOn) Color(0xFF33C47C) else Color(0xFF9AA1AC)
                    val btBorder = if (bluetoothOn) Color(0x8C33C47C) else Color(0x8C9AA1AC)
                    Row(
                        Modifier.height(46.dp).widthIn(max = 328.dp)
                            .posterPressable {
                                pillToast = PosterPillToast.NONE
                                if (isWifi) onOpenWifiSettings()
                            }
                            .shadow(12.dp, pillShape, ambientColor = Color(0x52101E30), spotColor = Color(0x52101E30))
                            .clip(pillShape)
                            .background(Color(0xF21E2024))
                            .border(
                                1.4.dp,
                                if (isWifi) wifiBorder else if (isBluetooth) btBorder else instrumentBorder,
                                pillShape,
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                when {
                                    isWifi -> R.drawable.ic_poster_wifi
                                    isBluetooth -> R.drawable.ic_poster_cast
                                    else -> R.drawable.ic_poster_gauge
                                }
                            ),
                            contentDescription = null,
                            tint = if (isWifi) wifiTone else if (isBluetooth) btTone else instrumentToastTone,
                            modifier = Modifier.size(18.dp),
                        )
                        when {
                            isWifi -> {
                                if (wifiOn) {
                                    Text(
                                        wifiSsid?.takeIf { it.isNotBlank() } ?: "已连接 Wi‑Fi",
                                        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp),
                                    )
                                    Box(Modifier.width(1.dp).height(14.dp).background(Color(0x38FFFFFF)))
                                    Text(
                                        wifiIp?.takeIf { it.isNotBlank() } ?: "—",
                                        color = Color(0xFFC6CDDB), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                    )
                                } else {
                                    Text(
                                        "未连接 Wi‑Fi · 点击去设置", color = Color(0xFFE7EAF0),
                                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                    )
                                }
                            }
                            isBluetooth -> {
                                Text(
                                    if (bluetoothOn) "蓝牙已连接" else "蓝牙未连接",
                                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                                )
                                Box(Modifier.width(1.dp).height(14.dp).background(Color(0x38FFFFFF)))
                                Text(
                                    when {
                                        bluetoothOn -> bluetoothName?.takeIf { it.isNotBlank() } ?: "已匹配仪表蓝牙"
                                        bluetoothName.isNullOrBlank() -> "请在输出设置中选择仪表蓝牙"
                                        else -> "当前未连接 $bluetoothName"
                                    },
                                    color = Color(0xFFC6CDDB), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            else -> {
                                Text(
                                    when {
                                        instrumentOn -> "仪表已连接"
                                        instrumentConnecting -> "仪表连接中"
                                        else -> "仪表未连接"
                                    },
                                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                                )
                                Box(Modifier.width(1.dp).height(14.dp).background(Color(0x38FFFFFF)))
                                Text(
                                    when {
                                        instrumentOn -> instrumentDetail.ifBlank { "仪表连接正常" }
                                        instrumentConnecting -> "正在建立仪表连接"
                                        else -> "请确认已加入仪表热点"
                                    },
                                    color = Color(0xFFC6CDDB), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // B 版深色胶囊底栏：首页 / WiFi 设置 ｜ 中央凸起启动键 ｜ 诊断 / 设置
            PosterDockBar(
                selected = dockSelected,
                stopping = stopping,
                launchBusy = launchBusy,
                launchTitle = launchTitle,
                dark = dark,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(horizontal = 18.dp).padding(bottom = 8.dp),
                onHome = onOpenHome,
                onWifi = onOpenWifiSettings,
                onDiagnostics = onDiagnostics,
                onSettings = onOpenSettings,
                onLaunch = onLaunch,
            )
        }
    }
}

/** 多项状态明细项：state 0 灰 / 1 琥珀（连接中）/ 2 绿。 */
private data class PosterStatusItem(
    val label: String,
    val state: Int,
    val onClick: (() -> Unit)? = null,
)

/** 参考图同款「圆点 + 短文案」状态胶囊，汇总条附加 x/4 与展开箭头。 */
@Composable
private fun PosterStatusChip(
    label: String,
    count: String?,
    state: Int,
    surface: PosterSurface,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val pulse by rememberInfiniteTransition(label = "statusChipPulse").animateFloat(
        initialValue = 1f, targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "statusChipDot",
    )
    val dotColor = when (state) {
        2 -> surface.dotOn
        1 -> surface.dotConnecting
        else -> surface.dotOff
    }
    val textColor = if (state == 2) surface.pillOnText else surface.pillOffText
    val chipBg = if (surface.dark) Color(0xFF1A2232) else Color(0xFFECF1F7)
    val chipBorder = if (surface.dark) Color(0x1AFFFFFF) else Color(0xE6FFFFFF)
    val chipShadow = if (surface.dark) Color(0x4D000000) else Color(0x12203C64)
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.height(30.dp)
            .then(if (onClick != null) Modifier.posterPressable(onClick = onClick) else Modifier)
            .shadow(4.dp, shape, ambientColor = chipShadow, spotColor = chipShadow)
            .clip(shape)
            .background(chipBg)
            .border(1.dp, chipBorder, shape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(7.dp).clip(CircleShape).background(dotColor)
                .graphicsLayer { alpha = if (state == 1) 0.55f + 0.45f * pulse else 1f },
        )
        Text(label, color = textColor, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (count != null) {
            Text(
                count, color = if (state == 2) surface.pillOnText else textColor,
                fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
            Icon(
                painter = painterResource(R.drawable.ic_poster_expand), contentDescription = null,
                tint = if (surface.dark) Color(0xFF8B97AD) else Color(0xFF7B8596),
                modifier = Modifier.size(10.dp).graphicsLayer { rotationZ = if (expanded) 180f else 0f },
            )
        }
    }
}

// MARK: - B 版深色胶囊底栏 + 中央凸起启动键（poster 主题）

/** selected: 0 首页 / 1 WiFi 设置 / 2 诊断 / 3 设置。 */
@Composable
internal fun PosterDockBar(
    selected: Int,
    stopping: Boolean,
    launchBusy: Boolean,
    launchTitle: String,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
    onHome: () -> Unit,
    onWifi: () -> Unit,
    onDiagnostics: () -> Unit,
    onSettings: () -> Unit,
    onLaunch: () -> Unit,
) {
    val canceling = launchTitle.startsWith("取消")
    val dockShape = RoundedCornerShape(32.dp)
    val slotShape = RoundedCornerShape(17.dp) // 内收圆角，选中底与 32dp 外胶囊留白更明显
    val barColors = if (dark) {
        listOf(Color(0xF6141B28), Color(0xF60A0E18))
    } else {
        listOf(Color(0xF11A2232), Color(0xF20D121E))
    }
    val barBorder = if (dark) Color(0x1FFFFFFF) else Color(0x24FFFFFF)
    // 经典主题选中效果：蓝紫胶囊底 + 浅蓝描边 + 强调蓝图标 + 白色主文案
    val selectedBg = Color(0xB8526BB8)
    val selectedBorder = Color(0x7394B3FF)
    val idleColor = Color(0xFF9EABC0)
    val activeIconColor = Color(0xFF9EBFFF)
    val activeTextColor = Color(0xFFFAFAFA)
    Box(modifier.fillMaxWidth().height(64.dp)) {
        Row(
            Modifier.fillMaxSize()
                .shadow(16.dp, dockShape, ambientColor = Color(0x66060E1E), spotColor = Color(0x66060E1E))
                .clip(dockShape)
                .background(Brush.verticalGradient(barColors))
                .border(1.dp, barBorder, dockShape)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            PosterDockSlot("首页", R.drawable.ic_poster_home, selected == 0, idleColor, activeIconColor, activeTextColor, selectedBg, selectedBorder, slotShape, onHome)
            PosterDockSlot("WiFi 设置", R.drawable.ic_poster_wifi, selected == 1, idleColor, activeIconColor, activeTextColor, selectedBg, selectedBorder, slotShape, onWifi)
            Spacer(Modifier.width(66.dp))
            PosterDockSlot("诊断", R.drawable.ic_poster_pulse, selected == 2, idleColor, activeIconColor, activeTextColor, selectedBg, selectedBorder, slotShape, onDiagnostics)
            PosterDockSlot("设置", R.drawable.ic_poster_gear, selected == 3, idleColor, activeIconColor, activeTextColor, selectedBg, selectedBorder, slotShape, onSettings)
        }
        val centerShadow = if (stopping) Color(0x80D63838) else Color(0x802652E0)
        Box(
            Modifier.align(Alignment.Center).offset(y = (-32).dp).size(66.dp)
                .posterPressable(enabled = !launchBusy, onClick = onLaunch)
                .shadow(12.dp, CircleShape, ambientColor = centerShadow, spotColor = centerShadow)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        if (stopping) listOf(Color(0xFFF26C6C), Color(0xFFD63838))
                        else listOf(Color(0xFF548CFF), Color(0xFF1E5BE8))
                    )
                )
                .border(3.dp, Color(0xFF0E1420), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            when {
                launchBusy || canceling -> CircularProgressIndicator(
                    color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp),
                )
                stopping -> Box(Modifier.size(21.dp).clip(RoundedCornerShape(5.dp)).background(Color.White))
                else -> Icon(
                    painter = painterResource(R.drawable.ic_poster_bolt), contentDescription = launchTitle,
                    tint = Color.White, modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun RowScope.PosterDockSlot(
    label: String,
    iconRes: Int,
    active: Boolean,
    idleColor: Color,
    activeIconColor: Color,
    activeTextColor: Color,
    selectedBg: Color,
    selectedBorder: Color,
    slotShape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    Box(
        Modifier.weight(1f).fillMaxHeight().posterPressable(onClick = onClick)
            .clip(slotShape)
            .background(if (active) selectedBg else Color.Transparent, slotShape)
            .then(if (active) Modifier.border(1.dp, selectedBorder, slotShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(iconRes), contentDescription = label,
                tint = if (active) activeIconColor else idleColor, modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                label, color = if (active) activeTextColor else idleColor,
                fontSize = 10.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

// MARK: - 已投屏页海报顶栏

@Composable
internal fun PosterLiveTopBar(title: String, onHome: () -> Unit) {
    Column(Modifier.fillMaxWidth().height(52.dp).background(PosterColors.topBar)) {
        Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onHome), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回首页", tint = PosterColors.ink, modifier = Modifier.size(20.dp))
            }
            Text(
                title, color = PosterColors.ink, fontSize = 17.5.sp, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(44.dp))
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color(0x14232A3A)))
    }
}

// MARK: - 提示胶囊（参考图同款红边深色胶囊）

@Composable
internal fun PosterToastCapsule(message: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .shadow(12.dp, RoundedCornerShape(27.dp))
            .clip(RoundedCornerShape(27.dp))
            .background(Color(0xF0202124))
            .border(2.dp, PosterColors.warnBorder, RoundedCornerShape(27.dp))
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(PosterColors.warnCircle), contentAlignment = Alignment.Center) {
            Text("!", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
        }
        Text(message, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

// MARK: - 主题预览与切换确认

/**
 * 首页主题选择：每张卡片由宿主传入的真实首页组件按 360×640 缩放渲染（含当前选中车辆），
 * 选中后点确认立即切换。
 */
@Composable
internal fun PosterThemePickerDialog(
    current: HomeTheme,
    onDismiss: () -> Unit,
    onConfirm: (HomeTheme) -> Unit,
    onPreviewTheme: (HomeTheme) -> Unit,
    preview: @Composable (HomeTheme, Modifier) -> Unit,
) {
    var selected by remember { mutableStateOf(current) }
    val dark = isAppDarkTheme()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(PosterColors.pageTop)) {
            Column(Modifier.fillMaxWidth().background(PosterColors.topBar).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                        Text("‹", color = PosterColors.ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("首页主题", color = PosterColors.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    Spacer(Modifier.size(44.dp))
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color(0x14232A3A)))
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    "选择一个首页外观 · 预览为真实页面渲染 · 确认后立即切换",
                    color = if (dark) Color(0xFFB2BDD2) else Color(0xFF667799), fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                HomeTheme.entries.forEach { theme ->
                    val isSelected = selected == theme
                    val isCurrent = current == theme
                    val cardShape = RoundedCornerShape(18.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 12.dp)
                            .clip(cardShape)
                            .background(if (dark) (if (isSelected) Color(0xFF1E2B45) else Color(0xFF1C2330)) else (if (isSelected) Color(0xFFEAF0FF) else Color.White))
                            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) PosterColors.linkBlue else (if (dark) Color(0x26FFFFFF) else Color(0x1A2F3E6E)), cardShape)
                            .clickable {
                                selected = theme
                                onPreviewTheme(theme)
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier.width(104.dp).aspectRatio(360f / 640f)
                                .clip(RoundedCornerShape(14.dp)).background(Color(0xFF10131A)),
                        ) {
                            preview(theme, Modifier.fillMaxSize())
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(theme.title, color = PosterColors.ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                if (isCurrent) {
                                    Text(
                                        "当前使用", color = PosterColors.linkBlue, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0x1F2652E0))
                                            .padding(horizontal = 5.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(themeDescription(theme), color = if (dark) Color(0xFFAAB6CB) else Color(0xFF667799), fontSize = 11.sp, lineHeight = 15.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (isSelected) "● 已选择" else "○ 点击预览",
                                color = if (isSelected) PosterColors.linkBlue else (if (dark) Color(0xFF8C98AE) else Color(0xFF98A3B8)),
                                fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(PosterColors.topBar).padding(horizontal = 18.dp, vertical = 12.dp).navigationBarsPadding()) {
                val unchanged = selected == current
                Text(
                    if (unchanged) "当前已使用「${current.title}」" else "已选择「${selected.title}」· 确认后返回首页加载",
                    color = if (dark) Color(0xFFAAB6CB) else Color(0xFF6B768E), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp))
                        .background(
                            if (unchanged) Brush.horizontalGradient(listOf(if (dark) Color(0xFF2C3445) else Color(0xFFD8DEE9), if (dark) Color(0xFF2C3445) else Color(0xFFD8DEE9)))
                            else Brush.horizontalGradient(listOf(Color(0xFF4B7BF5), Color(0xFF2652E0)))
                        )
                        .clickable(enabled = !unchanged) {
                            onConfirm(selected)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (unchanged) "确认使用当前主题" else "确认使用${selected.title}",
                        color = if (unchanged) Color(0xFF8C96A7) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

private fun themeDescription(theme: HomeTheme): String = when (theme) {
    HomeTheme.CLASSIC -> "经典卡片首页\n卡片式布局，随系统深色模式自动切换"
    HomeTheme.POSTER -> "全幅车辆海报\n浅色玻璃质感 + 车辆光效"
    HomeTheme.DARK -> "全幅车辆海报 · 暗黑版\n深色底 + 深色玻璃卡片"
}

// MARK: - 分享：当前窗口截图

internal suspend fun captureActivityBitmap(activity: Activity): Bitmap? = suspendCancellableCoroutine { cont ->
    val window = activity.window
    val view = window?.decorView
    if (window == null || view == null || view.width <= 0 || view.height <= 0) {
        cont.resume(null)
        return@suspendCancellableCoroutine
    }
    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    PixelCopy.request(window, bitmap, { result ->
        if (cont.isActive) cont.resume(if (result == PixelCopy.SUCCESS) bitmap else null)
    }, Handler(Looper.getMainLooper()))
}

// MARK: - 分享预览

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean {
    return try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "carwithin_home_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CarWithin")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: return false
        true
    } catch (_: Exception) {
        false
    }
}

@Composable
internal fun PosterShareDialog(bitmap: Bitmap, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("已生成当前首页截图，可保存到相册") }
    var saved by remember { mutableStateOf(false) }
    var messageColor by remember { mutableStateOf(Color(0xFFA9B4C7)) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF14171F))) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 34.dp, bottom = 16.dp)) {
                Box(
                    Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)).background(PosterColors.captionBackground)
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp)),
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(), contentDescription = "当前页面截图",
                        contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(Color(0xFF1E222B)).padding(horizontal = 22.dp, vertical = 18.dp),
                ) {
                    Text("分享当前页面", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(5.dp))
                    Text(message, color = messageColor, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp))
                            .background(if (saved) Color(0xFF1AAD66) else Color(0xFF1677FF))
                            .clickable(enabled = !saved) {
                                if (saveBitmapToGallery(context, bitmap)) {
                                    saved = true
                                    message = "已保存到相册"
                                    messageColor = Color(0xFF6EE7A8)
                                } else {
                                    message = "保存失败，请检查相册权限（Android 10 及以上可直接保存）"
                                    messageColor = Color(0xFFFF8A8A)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (saved) "已保存" else "保存到相册", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(21.dp))
                            .background(Color.White.copy(alpha = 0.08f)).clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("取消", color = Color(0xFFDBE3F2), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// MARK: - 连接诊断与启动前校验

internal data class PosterDiagRow(val title: String, val level: Int, val summary: String, val detail: String = "")
// level: 0 等待, 1 检测中, 2 通过, 3 跳过/警告, 4 失败

internal fun posterLocalIPv4(context: Context): String? {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        val network = cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(network) ?: return null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
        val lp = cm.getLinkProperties(network) ?: return null
        lp.linkAddresses.map { it.address }.filterIsInstance<Inet4Address>().firstOrNull()?.hostAddress
    } catch (_: Exception) {
        null
    }
}

private fun yunmoFrame(command: Int, payload: ByteArray): ByteArray {
    val out = ByteArray(9 + payload.size)
    out[0] = 0xFE.toByte(); out[1] = 0xFE.toByte(); out[2] = 0xFE.toByte(); out[3] = 0xFE.toByte()
    out[4] = command.toByte()
    out[5] = ((payload.size shr 8) and 0xFF).toByte()
    out[6] = (payload.size and 0xFF).toByte()
    out[7] = (out[5] + out[6]).toByte()
    System.arraycopy(payload, 0, out, 8, payload.size)
    var sum = 0
    for (i in 4 until 8 + payload.size) sum += out[i].toInt() and 0xFF
    out[8 + payload.size] = (sum and 0xFF).toByte()
    return out
}

private fun readYunmoFrame(input: InputStream, deadlineMs: Long): Pair<Int, ByteArray>? {
    val data = DataInputStream(input)
    val header = ByteArray(8)
    var filled = 0
    while (filled < 8) {
        if (System.currentTimeMillis() > deadlineMs) return null
        val b = input.read()
        if (b < 0) return null
        header[filled++] = b.toByte()
        if (filled >= 5 && !(header[0] == 0xFE.toByte() && header[1] == 0xFE.toByte() && header[2] == 0xFE.toByte() && header[3] == 0xFE.toByte())) {
            for (i in 0..3) header[i] = header[i + 1]
            header[4] = b.toByte()
            filled = 5
        }
    }
    val cmd = header[4].toInt() and 0xFF
    val len = ((header[5].toInt() and 0xFF) shl 8) or (header[6].toInt() and 0xFF)
    if (len > 10240) return null
    val body = ByteArray(len)
    data.readFully(body)
    input.read()
    return cmd to body
}

private fun probeYunmo(host: String, timeoutMs: Int): Pair<Boolean, String> {
    val socket = Socket()
    return try {
        socket.connect(InetSocketAddress(host, 8200), minOf(2000, timeoutMs))
        socket.soTimeout = 1000
        val out = socket.getOutputStream()
        out.write(yunmoFrame(0xB0, byteArrayOf(1, 0, 1)))
        out.write(yunmoFrame(0xA0, byteArrayOf(6)))
        out.flush()
        val deadline = System.currentTimeMillis() + timeoutMs
        var confirmed = false
        while (System.currentTimeMillis() < deadline) {
            val frame = readYunmoFrame(socket.getInputStream(), deadline) ?: break
            val cmd = frame.first
            if (cmd == 0xA0 && frame.second.isNotEmpty() && frame.second[0].toInt() == 6) confirmed = true
            if (cmd == 0x32 || cmd == 0x33) {
                return true to ("$host:8200 · JPEG" + if (confirmed) "" else " · 未收到显示模式确认")
            }
            if (cmd == 0x34) return false to "仪表拒绝显示请求"
        }
        false to "TCP $host:8200 已连接，但未收到仪表尺寸帧，请确认仪表处于互联页面。"
    } catch (_: Exception) {
        false to "TCP $host:8200 不可达，请确认已加入仪表热点"
    } finally {
        runCatching { socket.getOutputStream().write(yunmoFrame(0xA0, byteArrayOf(2))) }
        runCatching { socket.close() }
    }
}

private fun probeTcp(host: String, port: Int, timeoutMs: Int): Pair<Boolean, String> {
    val socket = Socket()
    return try {
        socket.connect(InetSocketAddress(host, port), timeoutMs)
        true to "TCP $host:$port 可达"
    } catch (_: Exception) {
        false to "TCP $host:$port 不可达（连接被拒绝或超时）"
    } finally {
        runCatching { socket.close() }
    }
}

private fun posterInstrumentProbe(state: ProjectionState, host: String, timeoutMs: Int): PosterDiagRow {
    if (state.carLifeRunning) {
        return PosterDiagRow("仪表握手", 3, "投屏运行中，已跳过", "投屏运行中不重复握手，避免打断当前连接。")
    }
    return if (state.model.isSymYunmo) {
        val (ok, detail) = probeYunmo(host, timeoutMs)
        PosterDiagRow("仪表握手", if (ok) 2 else 4, if (ok) "握手成功" else "仪表未连接", detail)
    } else {
        val (ok, detail) = probeTcp(host, 10930, minOf(2000, timeoutMs))
        PosterDiagRow("仪表握手", if (ok) 2 else 4, if (ok) "EasyConn 可达" else "仪表未连接", detail)
    }
}

/** 诊断页「车机 AP」检测：本机已连 Wi‑Fi 且已匹配车机热点（或已识别仪表连接）。 */
private fun posterApResult(local: String?, state: ProjectionState): PosterDiagRow {
    if (local == null) {
        return PosterDiagRow("车机 AP", 4, "未检测到车机 AP", "当前未连接 Wi-Fi，请加入车机热点。")
    }
    val hotspot = state.hotspot
    return if (hotspot != null || state.connected) {
        PosterDiagRow(
            "车机 AP", 2, "已匹配车机热点",
            "热点 ${hotspot?.ssid ?: "已连接"}" + (hotspot?.gateway?.let { " · 网关 $it" } ?: ""),
        )
    } else {
        PosterDiagRow("车机 AP", 4, "当前 Wi-Fi 不是车机 AP", "未检测到车机热点（SSID/网关不匹配），请连接车机热点。")
    }
}

private fun posterWifiResult(local: String?, state: ProjectionState): PosterDiagRow {
    if (local == null) {
        return PosterDiagRow("本机 Wi-Fi", 4, "未连接 Wi-Fi", "请先在系统设置中加入车机热点；未连接 Wi-Fi 时无法启动投屏。")
    }
    val hotspot = state.hotspot
    return PosterDiagRow(
        "本机 Wi-Fi", 2, "已连接 · $local",
        if (hotspot != null) "热点 ${hotspot.ssid ?: "名称不可见"} · 网关 ${hotspot.gateway ?: "—"}" else "Wi‑Fi 已连接",
    )
}

/** 启动前校验：需要已连接 Wi‑Fi（车机热点）且已安装本机车联组件；车机 AP 检测保留在诊断页。 */
internal fun posterLaunchFailure(context: Context, hasCarLifeHost: Boolean): String? = when {
    posterLocalIPv4(context) == null -> "未连接 Wi‑Fi · 请加入车机热点"
    !hasCarLifeHost -> "未检测到车联组件 · 请安装百度 CarLife+"
    else -> null
}

private fun diagColor(level: Int): Color = when (level) {
    2 -> PosterColors.onDot
    3 -> Color(0xFFE5A024)
    4 -> Color(0xFFE5484D)
    1 -> Color(0xFF3866F2)
    else -> Color(0xFFC5CBD6)
}

private fun diagTextColor(level: Int): Color = when (level) {
    2 -> Color(0xFF138A52)
    3 -> Color(0xFFB7791F)
    4 -> Color(0xFFD53B3B)
    1 -> Color(0xFF3866F2)
    else -> Color(0xFF9AA3B2)
}

@Composable
private fun PosterDiagStepCard(index: Int, title: String, row: PosterDiagRow?, active: Boolean) {
    val level = row?.level ?: 0
    val dark = isAppDarkTheme()
    val shape = RoundedCornerShape(14.dp)
    val borderColor = when {
        active -> Color(0x733866F2)
        level == 4 -> Color(0x66E84848)
        else -> if (dark) Color(0x26FFFFFF) else Color(0xF2FFFFFF)
    }
    Column(
        Modifier.fillMaxWidth()
            .shadow(
                if (active) 10.dp else 5.dp, shape,
                ambientColor = if (active) Color(0x333866F2) else Color(0x14203050),
                spotColor = if (active) Color(0x2E3866F2) else Color(0x14203050),
            )
            .clip(shape)
            .background(if (dark) (if (active) Color(0xFF1F2A40) else Color(0xEE1C2330)) else (if (active) Color(0xEBFFFFFF) else Color(0xD1FFFFFF)))
            .border(if (active) 1.5.dp else 1.dp, borderColor, shape)
            .padding(horizontal = 11.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(20.dp).clip(CircleShape)
                    .background(
                        when {
                            active -> Brush.linearGradient(listOf(Color(0xFF4B7BF5), Color(0xFF2652E0)))
                            level == 2 -> Brush.linearGradient(listOf(Color(0xFF33C47C), Color(0xFF158A52)))
                            level == 4 -> Brush.linearGradient(listOf(Color(0xFFF06A6A), Color(0xFFD53B3B)))
                            else -> Brush.linearGradient(listOf(if (dark) Color(0xFF2A3242) else Color(0xFFEEF1F6), if (dark) Color(0xFF2A3242) else Color(0xFFEEF1F6)))
                        }
                    )
                    .then(if (level == 0) Modifier.border(1.dp, if (dark) Color(0x33FFFFFF) else Color(0xFFE2E7F0), CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    level == 2 -> Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    level == 4 -> Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                    else -> Text(
                        "$index", color = if (active) Color.White else Color(0xFF8B93A3),
                        fontSize = 9.sp, fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Text(title, color = PosterColors.ink, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Text(
                row?.summary ?: "等待检测", color = if (active) Color(0xFF3866F2) else diagTextColor(level), fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
        }
        if (active) {
            Spacer(Modifier.height(5.dp))
            val bar by rememberInfiniteTransition(label = "stepBar").animateFloat(
                initialValue = 0.16f, targetValue = 0.92f,
                animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bar",
            )
            Box(
                Modifier.padding(start = 28.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (dark) Color(0xFF2C3445) else Color(0xFFE9EDF5)),
            ) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(bar).clip(RoundedCornerShape(2.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF4B7BF5), Color(0xFF38D3FF)))),
                )
            }
        }
        if (!row?.detail.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                row.detail,
                color = when {
                    level == 4 -> if (dark) Color(0xFFFF8A8A) else Color(0xFFB92B2B)
                    active -> if (dark) Color(0xFF9EBFFF) else Color(0xFF4C6DD8)
                    else -> if (dark) Color(0xFF9AA6BC) else Color(0xFF6B7280)
                },
                fontSize = 9.5.sp, lineHeight = 13.sp, modifier = Modifier.padding(start = 28.dp),
            )
        }
    }
}

@Composable
internal fun PosterDiagnosticsOverlay(
    state: ProjectionState,
    hosts: List<LocalCarLifeHost>,
    selectedHost: LocalCarLifeHost?,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var job by remember { mutableStateOf<Job?>(null) }
    var apRow by remember { mutableStateOf<PosterDiagRow?>(null) }
    var wifiRow by remember { mutableStateOf<PosterDiagRow?>(null) }
    var instrumentRow by remember { mutableStateOf<PosterDiagRow?>(null) }
    var hostRow by remember { mutableStateOf<PosterDiagRow?>(null) }
    var activeStep by remember { mutableStateOf(-1) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("依次检测车机 AP、本机 Wi‑Fi、仪表握手与车联组件，每完成一项立即显示结果。") }

    val spin by rememberInfiniteTransition(label = "diagSpin").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "spin",
    )
    val ripple by rememberInfiniteTransition(label = "diagRipple").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart), label = "ripple",
    )
    val sweep by rememberInfiniteTransition(label = "diagSweep").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "sweep",
    )

    fun start() {
        job?.cancel()
        job = scope.launch {
            running = true
            finished = false
            activeStep = 0
            apRow = PosterDiagRow("车机 AP", 1, "检测中…", "正在检测车机热点（AP）…")
            wifiRow = PosterDiagRow("本机 Wi-Fi", 0, "等待检测")
            instrumentRow = PosterDiagRow("仪表握手", 0, "等待检测")
            hostRow = PosterDiagRow("车联组件", 0, "等待检测")
            hint = "正在检测车机 AP…"

            // Step 1: 车机 AP
            val apStarted = SystemClock.elapsedRealtime()
            val local = withContext(Dispatchers.IO) { posterLocalIPv4(context) }
            val apWait = 650 - (SystemClock.elapsedRealtime() - apStarted)
            if (apWait > 0) delay(apWait)
            apRow = posterApResult(local, state)

            // Step 2: 本机 Wi‑Fi
            activeStep = 1
            delay(200)
            wifiRow = PosterDiagRow("本机 Wi-Fi", 1, "检测中…", "正在检查本机 Wi‑Fi 连接…")
            hint = "正在检测本机 Wi‑Fi…"
            delay(620)
            wifiRow = posterWifiResult(local, state)

            // Step 3: 仪表握手
            activeStep = 2
            delay(200)
            hint = "正在检测仪表握手…"
            val gateway = state.hotspot?.gateway
                ?: local?.split(".")?.take(3)?.joinToString(".")?.let { "$it.1" }
            val instrumentStarted = SystemClock.elapsedRealtime()
            val instrument = if (local == null || gateway == null) {
                PosterDiagRow("仪表握手", 4, "仪表未连接", "未连接 Wi‑Fi，无法访问仪表。")
            } else {
                instrumentRow = PosterDiagRow("仪表握手", 1, "检测中…", "正在与仪表真实握手，最长 8 秒…")
                hint = "正在与仪表握手（最长 8 秒）…"
                withContext(Dispatchers.IO) { posterInstrumentProbe(state, gateway, 8000) }
            }
            val instWait = 850 - (SystemClock.elapsedRealtime() - instrumentStarted)
            if (instWait > 0) delay(instWait)
            instrumentRow = instrument

            // Step 4: 车联组件
            activeStep = 3
            delay(200)
            hostRow = PosterDiagRow("车联组件", 1, "检测中…", "正在检测本机车联组件…")
            hint = "正在检测车联组件…"
            delay(350)
            hostRow = if (selectedHost == null) {
                PosterDiagRow(
                    "车联组件", 4, "未检测到车联组件",
                    "请安装百度 CarLife+ 或手机厂商车联组件（小米 CarWith / OPPO Car+ 等）。",
                )
            } else {
                PosterDiagRow(
                    "车联组件", 2, "已检测到 ${selectedHost.title}",
                    "本机可用：${hosts.joinToString("、") { it.title }}",
                )
            }

            activeStep = -1
            running = false
            finished = true
            val rows = listOf(apRow, wifiRow, instrumentRow, hostRow)
            val passed = rows.count { it != null && (it.level == 2 || it.level == 3) }
            hint = when {
                passed == rows.size -> "检测完成：全部通过，点击首页「启动投屏」即可开始投屏。"
                passed == 0 -> "检测完成：全部未通过，请按上方提示处理后再启动投屏。"
                else -> "检测完成：$passed/${rows.size} 项通过，请按上方提示处理后再启动投屏。"
            }
        }
    }

    LaunchedEffect(Unit) { start() }

    // 四项汇总：全部通过=绿，部分通过=黄，全部不通过=红
    val rows = listOf(apRow, wifiRow, instrumentRow, hostRow)
    val passed = rows.count { it != null && (it.level == 2 || it.level == 3) }
    val complete = finished && rows.all { it != null }
    val overallColor = when {
        !complete -> Color(0xFF3866F2)
        passed == rows.size -> Color(0xFF1AAD66)
        passed == 0 -> Color(0xFFE84848)
        else -> Color(0xFFE5A024)
    }
    val overallTitle = when {
        running -> "检测中…"
        complete && passed == rows.size -> "全部通过"
        complete && passed == 0 -> "全部未通过"
        complete -> "部分通过"
        else -> "重新检测"
    }
    val overallSub = when {
        running -> "正在进行真实握手"
        complete -> "$passed/${rows.size} 项通过 · 点击重测"
        else -> "点击开始检测"
    }
    val failedColor = overallColor
    val dark = isAppDarkTheme()
    val hintColor = if (complete) {
        when {
            passed == rows.size -> if (dark) Color(0xFF5BDD9A) else Color(0xFF138A52)
            passed == 0 -> if (dark) Color(0xFFFF7A7A) else Color(0xFFD53B3B)
            else -> if (dark) Color(0xFFE5A024) else Color(0xFFB7791F)
        }
    } else if (dark) Color(0xFF8C98AE) else Color(0xFF7A8291)

    Box(
        Modifier.fillMaxSize().background(
            if (dark) Brush.verticalGradient(listOf(Color(0xFF111725), Color(0xFF0B0F19), Color(0xFF05060B)))
            else Brush.verticalGradient(listOf(Color(0xFFF7F8FA), Color(0xFFEEF0F4), Color(0xFFE4E8EF)))
        )
    ) {
        // 顶部环境光
        Box(
            Modifier.fillMaxWidth().height(360.dp).drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x24304BF5), Color.Transparent),
                        center = Offset(size.width / 2f, 30.dp.toPx()), radius = size.width * 0.7f,
                    )
                )
            }
        )
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 自绘顶栏
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(if (dark) Color(0xCC1C2330) else Color(0xB3FFFFFF))
                        .border(1.dp, if (dark) Color(0x33FFFFFF) else Color.White, CircleShape).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = PosterColors.ink, modifier = Modifier.size(20.dp))
                }
                Text(
                    "连接诊断", color = PosterColors.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                Text(
                    "重新检测", color = PosterColors.linkBlue, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { start() }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    hint, color = hintColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, lineHeight = 15.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp),
                )
                // 扫描圆盘（放大主视觉，检查项紧凑排布，4 项一屏可见）
                Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val ringR = size.minDimension * 0.47f
                        if (running) {
                            val base = size.minDimension * 0.405f
                            // 呼吸波纹
                            val r1 = base * (0.86f + 0.42f * ripple)
                            drawCircle(Color(0x4D3866F2), radius = r1, center = center, style = Stroke(1.5.dp.toPx()))
                            val t2 = (ripple + 0.5f) % 1f
                            val r2 = base * (0.86f + 0.42f * t2)
                            drawCircle(Color(0x383866F2), radius = r2, center = center, style = Stroke(1.5.dp.toPx()))
                            // 旋转扫描弧
                            rotate(spin, pivot = center) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(Color.Transparent, Color(0x333866F2), Color(0xFF38D3FF), Color(0xFF3866F2), Color.Transparent),
                                        center = center,
                                    ),
                                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                                    topLeft = Offset(center.x - ringR, center.y - ringR),
                                    size = Size(ringR * 2, ringR * 2),
                                    style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                        } else if (complete) {
                            // 完成态外环按结果着色
                            drawCircle(overallColor.copy(alpha = 0.55f), radius = ringR, center = center, style = Stroke(4.dp.toPx()))
                        }
                    }
                    // 中心球体
                    Box(
                        Modifier.size(158.dp)
                            .shadow(22.dp, CircleShape, ambientColor = overallColor.copy(alpha = 0.22f), spotColor = overallColor.copy(alpha = 0.16f))
                            .clip(CircleShape)
                            .background(
                                with(density) {
                                    Brush.radialGradient(
                                        if (dark) listOf(Color(0xFF2B3446), Color(0xFF1C2330), Color(0xFF111725))
                                        else listOf(Color.White, Color(0xFFF4F6FA), Color(0xFFE2E7F0)),
                                        center = Offset(158.dp.toPx() * 0.34f, 158.dp.toPx() * 0.28f), radius = 158.dp.toPx() * 0.92f,
                                    )
                                }
                            )
                            .border(2.dp, if (complete) overallColor.copy(alpha = 0.55f) else (if (dark) Color(0x33FFFFFF) else Color.White), CircleShape)
                            .clickable(enabled = !running) { start() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (running) {
                            Canvas(Modifier.fillMaxSize()) {
                                val c = Offset(size.width / 2f, size.height / 2f)
                                rotate(sweep, pivot = c) {
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            listOf(Color.Transparent, Color(0x333866F2), Color(0x4D3866F2), Color.Transparent),
                                            center = c,
                                        ),
                                        startAngle = 0f, sweepAngle = 360f, useCenter = false,
                                        topLeft = Offset(c.x - size.minDimension * 0.47f, c.y - size.minDimension * 0.47f),
                                        size = Size(size.minDimension * 0.94f, size.minDimension * 0.94f),
                                        style = Stroke(22.dp.toPx()),
                                    )
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                Modifier.size(46.dp)
                                    .shadow(8.dp, CircleShape, ambientColor = overallColor.copy(alpha = 0.35f), spotColor = overallColor.copy(alpha = 0.35f))
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            when {
                                                !complete -> listOf(Color(0xFF4B7BF5), Color(0xFF2652E0))
                                                passed == rows.size -> listOf(Color(0xFF33C47C), Color(0xFF158A52))
                                                passed == 0 -> listOf(Color(0xFFF06A6A), Color(0xFFD53B3B))
                                                else -> listOf(Color(0xFFF5BC4A), Color(0xFFD98F14))
                                            }
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    running -> Icon(
                                        Icons.Outlined.Refresh, contentDescription = null, tint = Color.White,
                                        modifier = Modifier.size(25.dp).graphicsLayer { rotationZ = spin },
                                    )
                                    !complete -> Icon(Icons.Outlined.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                                    passed == rows.size -> Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                                    passed == 0 -> Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                    else -> Text("!", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                                }
                            }
                            Text(overallTitle, color = if (complete) failedColor else PosterColors.ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                            Text(overallSub, color = Color(0xFF7A8291), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                // 逐项结果：车机 AP → 本机 Wi‑Fi → 仪表握手 → 车联组件
                PosterDiagStepCard(index = 1, title = "车机 AP", row = apRow, active = activeStep == 0)
                Spacer(Modifier.height(5.dp))
                PosterDiagStepCard(index = 2, title = "本机 Wi‑Fi", row = wifiRow, active = activeStep == 1)
                Spacer(Modifier.height(5.dp))
                PosterDiagStepCard(index = 3, title = "仪表握手", row = instrumentRow, active = activeStep == 2)
                Spacer(Modifier.height(5.dp))
                PosterDiagStepCard(index = 4, title = "车联组件", row = hostRow, active = activeStep == 3)
                Spacer(Modifier.height(5.dp))
            }
            // 底部操作
            val copyText = {
                val lines = mutableListOf("连接诊断 · ${state.model.title}")
                apRow?.let { row ->
                    lines += "车机 AP：${row.summary}" + if (row.detail.isNotBlank()) " · ${row.detail}" else ""
                }
                wifiRow?.let { row ->
                    lines += "本机 Wi-Fi：${row.summary}" + if (row.detail.isNotBlank()) " · ${row.detail}" else ""
                }
                instrumentRow?.let { row ->
                    lines += "仪表握手：${row.summary}" + if (row.detail.isNotBlank()) " · ${row.detail}" else ""
                }
                hostRow?.let { row ->
                    lines += "车联组件：${row.summary}" + if (row.detail.isNotBlank()) " · ${row.detail}" else ""
                }
                lines += "本机地址：${posterLocalIPv4(context) ?: "无"}"
                lines.joinToString("\n")
            }
            Row(
                Modifier.fillMaxWidth().background(if (dark) Color(0xEE111725) else Color(0xF2F6F7FA))
                    .navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (dark) Color(0xFF252C3B) else Color(0xE6FFFFFF))
                        .border(1.dp, if (dark) Color(0x26FFFFFF) else Color(0xFFE1E6EF), RoundedCornerShape(16.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(copyText()))
                            hint = "诊断信息已复制到剪贴板"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(painter = painterResource(R.drawable.ic_poster_copy), contentDescription = null, tint = PosterColors.ink, modifier = Modifier.size(16.dp))
                        Text("复制诊断信息", color = PosterColors.ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF4B7BF5), Color(0xFF2652E0))))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("返回首页", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
