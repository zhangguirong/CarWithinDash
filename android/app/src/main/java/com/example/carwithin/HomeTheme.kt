package com.example.carwithin

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.view.PixelCopy
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import java.io.DataInputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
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

private object PosterColors {
    val statusBar = Color(0xFFEEF0F3)
    val topBar = Color(0xFFF4F5F7)
    val heroTop = Color(0xFFF5F6F8)
    val heroBottom = Color(0xFFE4E7EC)
    val ink = Color(0xFF1D1F22)
    val offDot = Color(0xFF9AA1AC)
    val onDot = Color(0xFF1AAD66)
    val captionBackground = Color(0xFF2B2C2F)
    val captionSecondary = Color(0xFFD2D3D6)
    val captionLink = Color(0xFFA8B9DC)
    val captionTag = Color(0xFF4B4D52)
    val actionBackground = Color(0xFFE5E6E8)
    val actionIcon = Color(0xFF239B56)
    val railInk = Color(0xFF3B3E45)
    val railCircle = Color(0xE6E8EC)
    val warnBorder = Color(0xFFE84848)
    val warnCircle = Color(0xFFF03E3E)
    val tabSpace = Color(0xFF1B1C1F)
    val linkBlue = Color(0xFF2652E0)
    val pageTop = Color(0xFFF5F6F8)
    val pageBottom = Color(0xFFE9ECF1)
}

// MARK: - 海报首页（待机）

@Composable
internal fun PosterHome(
    title: String,
    captionPrimary: String,
    captionSecondary: String,
    brandTag: String,
    wifiOn: Boolean,
    wifiConnecting: Boolean,
    instrumentOn: Boolean,
    instrumentConnecting: Boolean,
    displayed: Boolean,
    hero: ImageBitmap?,
    launchBusy: Boolean,
    launchTitle: String,
    progress: Float,
    onMenu: () -> Unit,
    onChangeVehicle: () -> Unit,
    onDiagnostics: () -> Unit,
    onShare: () -> Unit,
    onLaunch: () -> Unit,
    onDisplaySettings: () -> Unit,
) {
    val context = LocalContext.current
    val animator = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    val motion = hero != null && !displayed && animator > 0f
    val transition = rememberInfiniteTransition(label = "posterMotion")
    val sweep by transition.animateFloat(
        initialValue = -22f, targetValue = 22f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse), label = "sweep",
    )
    val flow by transition.animateFloat(
        initialValue = 0f, targetValue = 64f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "flow",
    )
    val floatY by transition.animateFloat(
        initialValue = 0f, targetValue = -3f,
        animationSpec = infiniteRepeatable(tween(1700, easing = LinearEasing), RepeatMode.Reverse), label = "float",
    )

    val appear = remember { Animatable(if (animator > 0f) 0.94f else 1f) }
    LaunchedEffect(Unit) {
        if (animator > 0f) appear.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    Column(
        Modifier.fillMaxSize().background(PosterColors.statusBar).statusBarsPadding()
            .graphicsLayer {
                scaleX = appear.value
                scaleY = appear.value
                alpha = ((appear.value - 0.94f) / 0.06f).coerceIn(0f, 1f)
            },
    ) {
        // 顶栏 52
        Column(Modifier.fillMaxWidth().height(52.dp).background(PosterColors.topBar)) {
            Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onMenu), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Menu, contentDescription = "打开设置", tint = PosterColors.ink, modifier = Modifier.size(22.dp))
                }
                Text(
                    title, color = PosterColors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = PosterColors.ink, modifier = Modifier.size(21.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color(0x14232A3A)))
        }

        // 海报区
        Box(
            Modifier.fillMaxWidth().weight(1f).drawBehind {
                drawRect(Brush.verticalGradient(listOf(PosterColors.heroTop, PosterColors.heroBottom)))
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x42DE3E52), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.80f), radius = size.width * 0.62f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x382A74EC), Color.Transparent),
                        center = Offset(size.width * 0.80f, size.height * 0.76f), radius = size.width * 0.52f,
                    )
                )
                // 地面速度线：仅真实车型图且有动效时流动
                val groundY = size.height * 0.671f
                val shift = if (motion) flow.dp.toPx() else 0f
                var x = -64.dp.toPx() + shift
                while (x < size.width + 64.dp.toPx()) {
                    drawLine(Color(0x262A3448), Offset(x, groundY), Offset(x, groundY + size.height * 0.06f), strokeWidth = 2.dp.toPx())
                    x += 64.dp.toPx()
                }
            },
        ) {
            // 左上角标：Wi-Fi / 仪表
            Column(Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PosterTile(kind = 0, on = wifiOn, connecting = wifiConnecting)
                PosterTile(kind = 1, on = instrumentOn, connecting = instrumentConnecting)
            }
            // 右上投屏状态块
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 14.dp)
                    .size(46.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = if (displayed) 0.68f else 0.30f))
                    .border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Share, contentDescription = if (displayed) "正在投屏" else "投屏未启动",
                    tint = if (displayed) PosterColors.onDot else PosterColors.offDot, modifier = Modifier.size(18.dp),
                )
                Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(8.dp).clip(CircleShape)
                        .background(if (displayed) PosterColors.onDot else PosterColors.offDot)
                        .border(1.5.dp, Color.White, CircleShape),
                )
            }

            // 光带
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 132.dp).fillMaxWidth().height(4.dp)
                    .graphicsLayer {
                        rotationZ = -2f
                        translationX = if (motion) sweep.dp.toPx() else 0f
                    }
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color(0xB3E63C50), Color(0xF2FFFFFF), Color(0xB32D7DEB), Color.Transparent)
                        )
                    ),
            )

            // 车图：真实车型图有浮动；默认 SYM logo 静态居中
            if (hero != null) {
                Image(
                    bitmap = hero, contentDescription = "当前车型",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp, start = 20.dp, end = 20.dp)
                        .fillMaxWidth().height(210.dp)
                        .graphicsLayer { translationY = if (motion) floatY.dp.toPx() else 0f },
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.brand_sym), contentDescription = "SYM",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.Center).width(138.dp).height(52.dp),
                )
            }

            // 右侧竖栏：换车型 / 诊断 / 分享
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PosterRailButton(label = "换车型", onClick = onChangeVehicle)
                PosterRailButton(label = "诊断", onClick = onDiagnostics)
                PosterRailButton(label = "分享", onClick = onShare)
            }

            // 启动 CarPlay / 停止 CarPlay
            Box(
                Modifier.align(Alignment.BottomCenter).padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
                    .fillMaxWidth().height(68.dp).clip(RoundedCornerShape(18.dp))
                    .background(PosterColors.actionBackground)
                    .clickable(enabled = !launchBusy, onClick = onLaunch),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (launchBusy) {
                        CircularProgressIndicator(color = PosterColors.actionIcon, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Text("正在校验…", color = PosterColors.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Outlined.Share, contentDescription = null, tint = PosterColors.actionIcon, modifier = Modifier.size(22.dp))
                        Text(launchTitle, color = PosterColors.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        // 深色信息条 109
        Column(Modifier.fillMaxWidth().height(109.dp).background(PosterColors.captionBackground).padding(start = 18.dp, end = 18.dp, top = 11.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("当前车辆", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (brandTag.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(PosterColors.captionTag).padding(horizontal = 6.dp, vertical = 1.dp)) {
                        Text(brandTag, color = Color(0xFFE6E6E6), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "显示与启动设置 ›", color = PosterColors.captionLink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onDisplaySettings),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "$captionPrimary\n$captionSecondary", color = PosterColors.captionSecondary, fontSize = 11.5.sp,
                lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(1.5.dp)).background(Color.White.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(Color(0xFFF2F2F2)))
            }
        }

        // 底部 3 Tab 悬浮区（深色预留）
        Box(Modifier.fillMaxWidth().background(PosterColors.tabSpace).navigationBarsPadding().height(86.dp))
    }
}

@Composable
private fun PosterTile(kind: Int, on: Boolean, connecting: Boolean) {
    val transition = rememberInfiniteTransition(label = "tilePulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f, targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "dotPulse",
    )
    val dotColor = if (on) PosterColors.onDot else PosterColors.offDot
    val label = if (kind == 0) "Wi-Fi" else "仪表"
    Box(
        Modifier.size(46.dp).shadow(4.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.68f)).border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(12.dp)),
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            if (kind == 0) {
                Icon(
                    painterResource(R.drawable.ic_dashboard_wifi), contentDescription = null,
                    tint = Color(0xFF23252A), modifier = Modifier.size(16.dp),
                )
                Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(3) { Box(Modifier.size(2.5.dp).clip(CircleShape).background(Color(0xFFA2A7B0))) }
                }
            } else {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = Color(0xFF23252A), modifier = Modifier.size(16.dp))
                Text("仪表", color = Color(0xFF23252A), fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(8.dp).clip(CircleShape).background(dotColor)
                .border(1.5.dp, Color.White, CircleShape)
                .graphicsLayer { alpha = if (on && connecting) dotAlpha else 1f },
        )
        Text("$label，${if (on) (if (connecting) "连接中" else "已连接") else "未连接"}", fontSize = 1.sp, color = Color.Transparent)
    }
}

@Composable
private fun PosterRailButton(label: String, onClick: () -> Unit) {
    Column(
        Modifier.width(56.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(Color(0x7030343C))
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when (label) {
                    "换车型" -> Icons.Outlined.Home
                    "诊断" -> Icons.Outlined.Refresh
                    else -> Icons.Outlined.Share
                },
                contentDescription = label, tint = Color.White, modifier = Modifier.size(17.dp),
            )
        }
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// MARK: - 已投屏页海报顶栏

@Composable
internal fun PosterLiveTopBar(title: String, onStop: () -> Unit, onSettings: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().height(52.dp).background(PosterColors.topBar)) {
        Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { menu = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Menu, contentDescription = "菜单", tint = PosterColors.ink, modifier = Modifier.size(22.dp))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("停止投屏") }, onClick = { menu = false; onStop() })
                    DropdownMenuItem(text = { Text("打开设置") }, onClick = { menu = false; onSettings() })
                }
            }
            Text(
                title, color = PosterColors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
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

@Composable
internal fun PosterToastHost(message: String, modifier: Modifier = Modifier) {
    LaunchedEffect(message) {
        delay(2600)
        // 宿主通过 key 替换消息；到期由宿主置空。
    }
    PosterToastCapsule(message, modifier)
}

// MARK: - 主题预览与切换确认

internal data class PosterPreviewData(
    val title: String,
    val greeting: String,
    val vehicleName: String,
    val wifiText: String,
    val playbackText: String,
    val hasImage: Boolean,
)

@Composable
private fun MiniThemePreview(theme: HomeTheme, data: PosterPreviewData) {
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.fillMaxWidth().height(210.dp).clip(shape).background(Color.White).border(1.dp, Color(0x1F2A3A66), shape)) {
        if (theme == HomeTheme.POSTER) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(16.dp).background(PosterColors.statusBar))
                Row(Modifier.fillMaxWidth().height(16.dp).background(PosterColors.topBar).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("≡", color = PosterColors.ink, fontSize = 8.sp)
                    Spacer(Modifier.weight(1f))
                    Text(data.title, color = PosterColors.ink, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.weight(1f))
                    Text("◔", color = PosterColors.ink, fontSize = 7.sp)
                }
                Box(
                    Modifier.fillMaxWidth().weight(1f)
                        .background(Brush.verticalGradient(listOf(PosterColors.heroTop, PosterColors.heroBottom))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (data.hasImage) "🏍" else "SYM", color = PosterColors.ink, fontSize = if (data.hasImage) 34.sp else 14.sp, fontWeight = FontWeight.Black)
                    Box(Modifier.align(Alignment.TopStart).padding(5.dp).size(11.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.7f)))
                    Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(11.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x99707478)))
                    Row(Modifier.align(Alignment.BottomCenter).padding(6.dp).fillMaxWidth().height(14.dp).clip(RoundedCornerShape(5.dp)).background(PosterColors.actionBackground), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Text("启动 CarPlay", color = PosterColors.ink, fontSize = 6.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(Modifier.fillMaxWidth().height(44.dp).background(PosterColors.captionBackground).padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("当前车辆", color = Color.White, fontSize = 6.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(4.dp))
                        Box(Modifier.clip(RoundedCornerShape(2.dp)).background(PosterColors.captionTag).padding(horizontal = 3.dp)) {
                            Text("EasyConn", color = Color.White, fontSize = 5.sp)
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text("${data.vehicleName} · ${data.wifiText}", color = PosterColors.captionSecondary, fontSize = 5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.fillMaxWidth().height(14.dp).background(PosterColors.tabSpace))
            }
        } else {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0E1320), Color(0xFF05060B))))) {
                Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("CarWithin.", color = Color(0xFFFAFAFA), fontSize = 9.sp, fontWeight = FontWeight.Black)
                    Text(data.greeting, color = Color(0xFFD4E3FF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xF2252A34)))
                    Box(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xF2252A34)))
                    Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xF2252A34)))
                }
            }
        }
    }
}

@Composable
internal fun PosterThemePickerDialog(
    current: HomeTheme,
    data: PosterPreviewData,
    onDismiss: () -> Unit,
    onConfirm: (HomeTheme) -> Unit,
    onPreviewTheme: (HomeTheme) -> Unit,
) {
    var selected by remember { mutableStateOf(current) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFFF2F4F8))) {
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
                    "选择首页外观 · 预览效果 · 确认后立即切换", color = Color(0xFF667799), fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeTheme.entries.forEach { theme ->
                        val isSelected = selected == theme
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) Color(0xFFEAF0FF) else Color.White)
                                .border(if (isSelected) 2.dp else 1.dp, if (isSelected) PosterColors.linkBlue else Color(0x1A2F3E6E), RoundedCornerShape(16.dp))
                                .clickable {
                                    selected = theme
                                    onPreviewTheme(theme)
                                }
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            MiniThemePreview(theme, data)
                            Spacer(Modifier.height(8.dp))
                            Text(theme.title, color = PosterColors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (theme == HomeTheme.CLASSIC) "现有首页\n零改动" else "参考图新主题\n三态角标 + 动效",
                                color = Color(0xFF667799), fontSize = 10.sp, textAlign = TextAlign.Center, lineHeight = 14.sp,
                            )
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 12.dp).navigationBarsPadding()) {
                val unchanged = selected == current
                Text(
                    if (unchanged) "当前已使用「${current.title}」" else "已选择「${selected.title}」· 确认后返回首页加载",
                    color = Color(0xFF6B768E), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp))
                        .background(
                            if (unchanged) Brush.horizontalGradient(listOf(Color(0xFFD8DEE9), Color(0xFFD8DEE9)))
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
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
// level: 0 待检测, 1 检测中, 2 通过, 3 警告/跳过, 4 失败

internal data class PosterDiagReport(val ap: PosterDiagRow, val wifi: PosterDiagRow, val instrument: PosterDiagRow, val localIp: String?)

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
            // 滑动窗口重新同步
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
    input.read() // checksum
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
    } catch (e: Exception) {
        false to ((e.message ?: "连接失败") + "（$host:8200）")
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
    } catch (e: Exception) {
        false to ((e.message ?: "连接失败") + "（$host:$port）")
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

internal fun runPosterDiagnostics(context: Context, state: ProjectionState): PosterDiagReport {
    val local = posterLocalIPv4(context)
    val hotspot = state.hotspot
    val gateway = hotspot?.gateway
        ?: local?.split(".")?.take(3)?.joinToString(".")?.let { "$it.1" }
    val apRow: PosterDiagRow
    val wifiRow: PosterDiagRow
    if (local == null) {
        wifiRow = PosterDiagRow("本机 Wi-Fi", 4, "未连接 Wi-Fi", "请先在系统设置中加入车机热点；未连接 Wi-Fi 时无法启动投屏。")
        apRow = PosterDiagRow("车机 AP", 4, "未检测到车机 AP", "当前未连接 Wi-Fi，请加入车机热点。")
    } else {
        wifiRow = PosterDiagRow("本机 Wi-Fi", 2, "已连接 · $local", if (hotspot != null) "热点 ${hotspot.ssid ?: "名称不可见"}" else "未识别到车机热点")
        apRow = if (hotspot != null || state.connected) {
            PosterDiagRow("车机 AP", 2, "已匹配车机热点", "热点 ${hotspot?.ssid ?: "已连接"}" + (gateway?.let { " · 网关 $it" } ?: ""))
        } else {
            PosterDiagRow("车机 AP", 4, "当前 Wi-Fi 不是车机 AP", "未检测到车机热点（SSID/网关不匹配），请连接车机热点。")
        }
    }
    val instrumentRow = if (local == null || gateway == null) {
        PosterDiagRow("仪表握手", 4, "仪表未连接", "未连接车机热点，无法访问仪表。")
    } else {
        posterInstrumentProbe(state, gateway, 8000)
    }
    return PosterDiagReport(apRow, wifiRow, instrumentRow, local)
}

/** 启动前校验：① Wi-Fi 已连接 → ② 车机 AP → ③ 仪表真实握手；返回 nil 表示通过。 */
internal fun posterLaunchFailure(context: Context, state: ProjectionState): String? {
    val local = posterLocalIPv4(context)
    if (local == null) return "未连接 Wi-Fi · 请加入车机热点"
    val hotspot = state.hotspot
    if (hotspot == null && !state.connected) return "当前 Wi-Fi 不是车机 AP · 请连接热点"
    val gateway = hotspot?.gateway ?: local.split(".").take(3).joinToString(".") + ".1"
    val row = posterInstrumentProbe(state, gateway, 8000)
    if (row.level == 4) return "仪表未连接 · 请检查热点"
    return null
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
private fun PosterDiagRowView(row: PosterDiagRow) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color.White)
            .border(1.dp, Color(0xFFE2E6EE), RoundedCornerShape(15.dp)).padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(diagColor(row.level)))
            Text(row.title, color = PosterColors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(row.summary, color = diagTextColor(row.level), fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
        if (row.level == 1) {
            Spacer(Modifier.height(8.dp))
            CircularProgressIndicator(color = Color(0xFF3866F2), strokeWidth = 2.dp, modifier = Modifier.padding(start = 22.dp).size(16.dp))
        }
        if (row.detail.isNotBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(
                row.detail, fontSize = 11.sp, lineHeight = 16.sp,
                color = when (row.level) {
                    4 -> Color(0xFFB92B2B)
                    3 -> Color(0xFF9C6913)
                    else -> Color(0xFF6B7280)
                },
                modifier = Modifier.padding(start = 22.dp),
            )
        }
    }
}

@Composable
internal fun PosterDiagnosticsOverlay(state: ProjectionState, onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<PosterDiagReport?>(null) }
    var running by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("依次检测车机热点（AP）、本机 Wi-Fi 与仪表握手；投屏运行中跳过仪表握手。") }

    val start: () -> Unit = {
        if (!running) {
            running = true
            report = null
            hint = "正在检测…"
            scope.launch {
                val result = withContext(Dispatchers.IO) { runPosterDiagnostics(context, state) }
                report = result
                running = false
                val ok = result.ap.level == 2 && result.wifi.level == 2 && (result.instrument.level == 2 || result.instrument.level == 3)
                hint = if (ok) "检测完成：可以点击首页「启动投屏」。" else "检测完成：请按上方提示处理后再启动投屏。"
            }
        }
    }
    LaunchedEffect(Unit) { start() }
    val spin by rememberInfiniteTransition(label = "diagSpin").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "spin",
    )

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(PosterColors.pageTop, PosterColors.pageBottom)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.fillMaxWidth().background(PosterColors.topBar)) {
                Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                        Text("‹", color = PosterColors.ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("连接诊断", color = PosterColors.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    Text("重新检测", color = PosterColors.linkBlue, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 12.dp).clickable { start() })
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color(0x14232A3A)))
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(hint, color = Color(0xFF6B7280), fontSize = 11.5.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                Box(
                    Modifier.padding(top = 4.dp).size(168.dp).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color.White, Color(0xFFE3E7EE))))
                        .border(3.dp, if (running) Color(0xFF3866F2) else PosterColors.onDot, CircleShape)
                        .clickable { start() },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Outlined.Refresh, contentDescription = null,
                            tint = if (running) Color(0xFF3866F2) else PosterColors.onDot,
                            modifier = Modifier.size(44.dp).graphicsLayer { rotationZ = if (running) spin else 0f },
                        )
                        Text(if (running) "检测中…" else "重新检测", color = PosterColors.ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text(if (running) "正在进行真实握手" else "点击开始检测", color = Color(0xFF6B7280), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                val loadingRow = PosterDiagRow("…", 1, "检测中…")
                PosterDiagRowView(report?.ap ?: if (running) loadingRow.copy(title = "车机 AP") else PosterDiagRow("车机 AP", 0, "—"))
                PosterDiagRowView(report?.wifi ?: if (running) loadingRow.copy(title = "本机 Wi-Fi") else PosterDiagRow("本机 Wi-Fi", 0, "—"))
                PosterDiagRowView(report?.instrument ?: if (running) loadingRow.copy(title = "仪表握手") else PosterDiagRow("仪表握手", 0, "—"))
            }
            Row(
                Modifier.fillMaxWidth().background(PosterColors.topBar).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val copyText = {
                    val r = report
                    if (r == null) "连接诊断 · ${state.model.title}" else listOf(
                        "连接诊断 · ${state.model.title}",
                        "车机 AP：${r.ap.summary}",
                        "本机 Wi-Fi：${r.wifi.summary}",
                        "仪表握手：${r.instrument.summary}",
                        "本机地址：${r.localIp ?: "无"}",
                    ).joinToString("\n")
                }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFE3E7EE)).clickable {
                            clipboard.setText(AnnotatedString(copyText()))
                            hint = "诊断信息已复制到剪贴板"
                        },
                    contentAlignment = Alignment.Center,
                ) { Text("复制诊断信息", color = PosterColors.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp))
                        .background(PosterColors.linkBlue).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Text("返回首页", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
