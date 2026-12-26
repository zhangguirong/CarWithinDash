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

// MARK: - 海报首页（待机 / 已投屏返回首页）

/**
 * 无方形水波纹的按压反馈：去除默认 ripple 底色，改为轻微缩放，避免按钮按下时出现方形灰底。
 */
@Composable
private fun Modifier.posterPressable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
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

/**
 * 全幅拉通海报首页：灰阶渐变 + 红蓝光晕铺满整屏，顶部仅居中车型名，
 * 左上 Wi‑Fi / 仪表玻璃状态芯片，右上投屏状态块，右侧竖栏，底部居中玻璃启动按钮；3 Tab 由宿主悬浮覆盖。
 */
@Composable
internal fun PosterHome(
    title: String,
    wifiOn: Boolean,
    wifiConnecting: Boolean,
    instrumentOn: Boolean,
    instrumentConnecting: Boolean,
    displayed: Boolean,
    hero: ImageBitmap?,
    launchBusy: Boolean,
    launchTitle: String,
    onCastClick: () -> Unit,
    onChangeVehicle: () -> Unit,
    onDiagnostics: () -> Unit,
    onShare: () -> Unit,
    onLaunch: () -> Unit,
    onWifiClick: () -> Unit,
) {
    val context = LocalContext.current
    val animator = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    val reduceMotion = animator <= 0f
    val motion = hero != null && !displayed && !reduceMotion
    val transition = rememberInfiniteTransition(label = "posterMotion")
    val sweep by transition.animateFloat(
        initialValue = -26f, targetValue = 26f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Reverse), label = "sweep",
    )
    val flow by transition.animateFloat(
        initialValue = 0f, targetValue = 64f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "flow",
    )
    val floatY by transition.animateFloat(
        initialValue = 0f, targetValue = -5f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse), label = "float",
    )

    // 仪表状态小面板：出现在仪表芯片右侧（同 46dp 大小），2.4s 后自动收起
    var showInstrumentPanel by remember { mutableStateOf(false) }
    var panelTick by remember { mutableStateOf(0) }
    LaunchedEffect(panelTick) {
        if (showInstrumentPanel) {
            delay(2400)
            showInstrumentPanel = false
        }
    }
    val instrumentTone = when {
        instrumentOn -> Color(0xFF1AAD66)
        instrumentConnecting -> Color(0xFFE5A024)
        else -> Color(0xFF9AA1AC)
    }
    val instrumentLabel = when {
        instrumentOn -> "已连接"
        instrumentConnecting -> "连接中"
        else -> "未连接"
    }

    Box(
        Modifier.fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFF8F9FB), Color(0xFFEFF1F5), Color(0xFFE3E7EE), Color(0xFFD8DDE6))
                )
            )
            .drawBehind {
                // 红/蓝光晕
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x42DE3E52), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.80f), radius = size.width * 0.72f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x382A74EC), Color.Transparent),
                        center = Offset(size.width * 0.94f, size.height * 0.72f), radius = size.width * 0.62f,
                    )
                )
                // 斜向光带
                val beamCenterY = size.height * 0.44f
                rotate(-8f, pivot = Offset(size.width * 0.5f, beamCenterY)) {
                    val shift = if (motion) sweep.dp.toPx() else 0f
                    val bandWidth = size.width * 1.5f
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color(0x38E84848), Color(0xD9FFFFFF), Color(0x382D7DEB), Color.Transparent),
                            startX = -size.width * 0.25f + shift, endX = -size.width * 0.25f + shift + bandWidth,
                        ),
                        topLeft = Offset(-size.width * 0.25f + shift, beamCenterY - 40.dp.toPx()),
                        size = Size(bandWidth, 80.dp.toPx()),
                    )
                }
                // 地面速度线
                val groundY = size.height * 0.705f
                val lineShift = if (motion) flow.dp.toPx() else 0f
                var x = -64.dp.toPx() + lineShift
                while (x < size.width + 64.dp.toPx()) {
                    drawLine(Color(0x262A3448), Offset(x, groundY), Offset(x, groundY + size.height * 0.085f), strokeWidth = 2.dp.toPx())
                    x += 64.dp.toPx()
                }
            },
    ) {
        // 车辆图：保持原有显示尺寸（宽 屏宽-68dp、高 238dp）不变，改为左右对称留白实现严格居中；
        // 居中后与右侧竖栏仍留有间隙，不重叠
        if (hero != null) {
            Image(
                bitmap = hero, contentDescription = "当前车型", contentScale = ContentScale.Fit,
                modifier = Modifier.align(Alignment.Center)
                    .padding(start = 34.dp, end = 34.dp, top = 44.dp, bottom = 128.dp)
                    .fillMaxWidth().height(238.dp)
                    .graphicsLayer { translationY = if (motion) floatY.dp.toPx() else 0f },
            )
        } else {
            Image(
                painter = painterResource(R.drawable.brand_sym), contentDescription = "SYM",
                contentScale = ContentScale.Fit,
                modifier = Modifier.align(Alignment.Center).padding(bottom = 30.dp).width(132.dp).height(50.dp),
            )
        }

        // 顶部：仅居中车型名（去掉左上角操作按钮）
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title, color = PosterColors.ink, fontSize = 17.5.sp, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        // 右上投屏状态块（回到原位置：海报区右上角，带状态点；投屏中点击回到投屏页）
        Box(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 64.dp, end = 16.dp)
                .size(46.dp)
                .posterPressable(enabled = displayed, onClick = onCastClick)
                .shadow(
                    10.dp, RoundedCornerShape(16.dp),
                    ambientColor = if (displayed) Color(0x551AAD66) else Color(0x22203050),
                    spotColor = if (displayed) Color(0x551AAD66) else Color(0x22203050),
                )
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xE0FFFFFF), Color(0x94FFFFFF))))
                .border(1.dp, Color(0xF2FFFFFF), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_poster_cast),
                contentDescription = if (displayed) "正在投屏" else "投屏未启动",
                tint = if (displayed) Color(0xFF15824E) else PosterColors.ink, modifier = Modifier.size(23.dp),
            )
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(15.dp)
                    .clip(CircleShape).background(Color.White).border(1.dp, Color(0xFFF4F6FA), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(9.dp).clip(CircleShape)
                        .background(if (displayed) Color(0xFF1AAD66) else Color(0xFFA2A9B4)),
                )
            }
        }

        // 左上状态芯片：Wi‑Fi（点击跳 WiFi 设置）/ 仪表（点击在右侧展开同尺寸连接状态）
        Column(
            Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 64.dp, start = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PosterStatusChip(iconRes = R.drawable.ic_poster_wifi, label = "Wi-Fi", on = wifiOn, connecting = wifiConnecting, onClick = onWifiClick)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PosterStatusChip(
                    iconRes = R.drawable.ic_poster_gauge, label = "仪表", on = instrumentOn, connecting = instrumentConnecting,
                    onClick = {
                        showInstrumentPanel = true
                        panelTick++
                    },
                )
                AnimatedVisibility(
                    visible = showInstrumentPanel,
                    enter = slideInHorizontally(animationSpec = tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(160)),
                    exit = slideOutHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(140)),
                ) {
                    Column(
                        Modifier.size(46.dp)
                            .shadow(
                                10.dp, RoundedCornerShape(16.dp),
                                ambientColor = if (instrumentOn) Color(0x551AAD66) else Color(0x22203050),
                                spotColor = if (instrumentOn) Color(0x551AAD66) else Color(0x22203050),
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(Color(0xF2FFFFFF), Color(0xE6FFFFFF))))
                            .border(1.dp, Color(0xF2FFFFFF), RoundedCornerShape(16.dp)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(instrumentTone))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            instrumentLabel, color = instrumentTone, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                        )
                    }
                }
            }
        }

        // 右侧竖栏：换车型 / 诊断 / 分享（贴右 8dp，为居中车图让出更多间隙）
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 216.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PosterRailButton(label = "换车型", iconRes = R.drawable.ic_poster_swap, onClick = onChangeVehicle)
            PosterRailButton(label = "诊断", iconRes = R.drawable.ic_poster_pulse, onClick = onDiagnostics)
            PosterRailButton(label = "分享", iconRes = R.drawable.ic_poster_share, onClick = onShare)
        }

        // 启动 / 停止 CarLife：居中的轻量玻璃胶囊（自适应宽度 + 蓝色渐变图标 + 细渐变描边），融入浅色页面不突兀
        val stopping = launchTitle.startsWith("停止") || launchTitle.startsWith("取消")
        val accentStart = if (stopping) Color(0xFFF06A6A) else Color(0xFF4B7BF5)
        val accentEnd = if (stopping) Color(0xFFD53B3B) else Color(0xFF2652E0)
        val rimColors = if (stopping) listOf(Color(0xFFFFB0A0), Color(0xFFE84848), Color(0xFFFF8A7A))
            else listOf(Color(0xFF6EA8FF), Color(0xFF8A6BFF), Color(0xFF37D3FF))
        Box(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(bottom = 104.dp)
                .height(56.dp)
                .posterPressable(enabled = !launchBusy, onClick = onLaunch)
                .shadow(
                    14.dp, RoundedCornerShape(28.dp),
                    ambientColor = if (stopping) Color(0x33D53B3B) else Color(0x3D2652E0),
                    spotColor = if (stopping) Color(0x33D53B3B) else Color(0x3D2652E0),
                )
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFAFFFFFF), Color(0xEDF2F6FD))))
                .border(1.5.dp, Brush.linearGradient(rimColors), RoundedCornerShape(28.dp))
                .padding(start = 10.dp, end = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp)
                        .shadow(
                            6.dp, RoundedCornerShape(19.dp),
                            ambientColor = if (stopping) Color(0x55D53B3B) else Color(0x552652E0),
                            spotColor = if (stopping) Color(0x55D53B3B) else Color(0x552652E0),
                        )
                        .clip(RoundedCornerShape(19.dp))
                        .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                    contentAlignment = Alignment.Center,
                ) {
                    if (launchBusy) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(17.dp))
                    } else {
                        Icon(painter = painterResource(R.drawable.ic_poster_bolt), contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    if (launchBusy) "正在校验…" else launchTitle,
                    color = Color(0xFF1D1F22), fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp, maxLines = 1,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                    tint = Color(0xFF7A8496), modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PosterGlassCircle(onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.size(44.dp)
            .posterPressable(onClick = onClick)
            .shadow(6.dp, CircleShape, ambientColor = Color(0x2220304A), spotColor = Color(0x2220304A))
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xA6FFFFFF), Color(0x94FFFFFF))))
            .border(1.dp, Color(0xF2FFFFFF), CircleShape),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun PosterStatusChip(
    iconRes: Int, label: String, on: Boolean, connecting: Boolean, onClick: () -> Unit,
) {
    val pulse by rememberInfiniteTransition(label = "chipPulse").animateFloat(
        initialValue = 1f, targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dotPulse",
    )
    val dotColor = when {
        on -> PosterColors.onDot
        connecting -> Color(0xFFE5A024)
        else -> PosterColors.offDot
    }
    val iconTint = when {
        on -> Color(0xFF15824E)
        connecting -> Color(0xFFB7791F)
        else -> PosterColors.ink
    }
    val pulseGlow = if (on) 0x9933C47C else if (connecting) 0x88E5A024 else 0x00000000
    Box(modifier = Modifier.size(46.dp).posterPressable(onClick = onClick)) {
        Box(
            Modifier.fillMaxSize()
                .shadow(
                    10.dp, RoundedCornerShape(16.dp),
                    ambientColor = if (on) Color(pulseGlow) else Color(0x22203050),
                    spotColor = if (on) Color(pulseGlow) else Color(0x22203050),
                )
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xE0FFFFFF), Color(0x94FFFFFF))))
                .border(1.dp, Color(0xF2FFFFFF), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painter = painterResource(iconRes), contentDescription = label, tint = iconTint, modifier = Modifier.size(24.dp))
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 1.dp).size(15.dp)
                .clip(CircleShape).background(Color.White)
                .border(1.dp, Color(0xFFF4F6FA), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(9.dp).clip(CircleShape).background(dotColor)
                    .graphicsLayer { alpha = if (connecting && !on) pulse else 1f }
            )
        }
    }
}

@Composable
private fun PosterRailButton(label: String, iconRes: Int, onClick: () -> Unit) {
    Column(
        Modifier.width(48.dp).posterPressable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.size(42.dp)
                .shadow(8.dp, CircleShape, ambientColor = Color(0x22203050), spotColor = Color(0x22203050))
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xDBFFFFFF), Color(0x8CFFFFFF))))
                .border(1.dp, Color(0xF2FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painter = painterResource(iconRes), contentDescription = label, tint = Color(0xFF252932), modifier = Modifier.size(20.dp))
        }
        Text(
            label, color = Color(0xFF3E4656), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xA6FFFFFF))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

// MARK: - 悬浮 3 Tab（poster 主题）

@Composable
internal fun PosterTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        Triple("显示设置", R.drawable.ic_poster_monitor, 0),
        Triple("WiFi 设置", R.drawable.ic_poster_wifi, 1),
        Triple("设置", R.drawable.ic_poster_gear, 2),
    )
    Row(
        modifier
            .fillMaxWidth().height(70.dp)
            .shadow(18.dp, RoundedCornerShape(35.dp), ambientColor = Color(0x3322345A), spotColor = Color(0x3322345A))
            .clip(RoundedCornerShape(35.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF1F4FA))))
            .border(1.dp, Color(0xFFFFFFFF), RoundedCornerShape(35.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, (label, iconRes, _) ->
            val selected = index == selectedIndex
            val pill = RoundedCornerShape(30.dp)
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .posterPressable { onSelect(index) }
                    .then(
                        if (selected) Modifier.shadow(8.dp, pill, ambientColor = Color(0x662652E0), spotColor = Color(0x662652E0))
                        else Modifier
                    )
                    .clip(pill)
                    .background(
                        if (selected) Brush.linearGradient(listOf(Color(0xFF4B7BF5), Color(0xFF2652E0)))
                        else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(
                        painter = painterResource(iconRes), contentDescription = label,
                        tint = if (selected) Color.White else Color(0xFF6C7484), modifier = Modifier.size(22.dp),
                    )
                    Text(
                        label, color = if (selected) Color.White else Color(0xFF6C7484), fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1,
                    )
                }
            }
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
                        Text("启动 CarLife", color = PosterColors.ink, fontSize = 6.sp, fontWeight = FontWeight.Bold)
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

/** 启动前校验：仅要求已连接 Wi‑Fi（连接车机热点）即可开始投屏；车机 AP 检测保留在诊断页。 */
internal fun posterLaunchFailure(context: Context): String? =
    if (posterLocalIPv4(context) == null) "未连接 Wi‑Fi · 请加入车机热点" else null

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
    val shape = RoundedCornerShape(18.dp)
    val borderColor = when {
        active -> Color(0x733866F2)
        level == 4 -> Color(0x66E84848)
        else -> Color(0xF2FFFFFF)
    }
    Column(
        Modifier.fillMaxWidth()
            .shadow(
                if (active) 12.dp else 6.dp, shape,
                ambientColor = if (active) Color(0x333866F2) else Color(0x14203050),
                spotColor = if (active) Color(0x2E3866F2) else Color(0x14203050),
            )
            .clip(shape)
            .background(if (active) Color(0xEBFFFFFF) else Color(0xD1FFFFFF))
            .border(if (active) 1.5.dp else 1.dp, borderColor, shape)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(26.dp).clip(CircleShape)
                    .background(
                        when {
                            active -> Brush.linearGradient(listOf(Color(0xFF4B7BF5), Color(0xFF2652E0)))
                            level == 2 -> Brush.linearGradient(listOf(Color(0xFF33C47C), Color(0xFF158A52)))
                            level == 4 -> Brush.linearGradient(listOf(Color(0xFFF06A6A), Color(0xFFD53B3B)))
                            else -> Brush.linearGradient(listOf(Color(0xFFEEF1F6), Color(0xFFEEF1F6)))
                        }
                    )
                    .then(if (level == 0) Modifier.border(1.dp, Color(0xFFE2E7F0), CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    level == 2 -> Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    level == 4 -> Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    else -> Text(
                        "$index", color = if (active) Color.White else Color(0xFF8B93A3),
                        fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Text(title, color = PosterColors.ink, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Text(
                row?.summary ?: "等待检测", color = if (active) Color(0xFF3866F2) else diagTextColor(level), fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
        }
        if (active) {
            Spacer(Modifier.height(9.dp))
            val bar by rememberInfiniteTransition(label = "stepBar").animateFloat(
                initialValue = 0.16f, targetValue = 0.92f,
                animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bar",
            )
            Box(
                Modifier.padding(start = 36.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFE9EDF5)),
            ) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(bar).clip(RoundedCornerShape(2.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF4B7BF5), Color(0xFF38D3FF)))),
                )
            }
        }
        if (!row?.detail.isNullOrBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(
                row.detail,
                color = when {
                    level == 4 -> Color(0xFFB92B2B)
                    active -> Color(0xFF4C6DD8)
                    else -> Color(0xFF6B7280)
                },
                fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(start = 36.dp),
            )
        }
    }
}

@Composable
internal fun PosterDiagnosticsOverlay(state: ProjectionState, onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var job by remember { mutableStateOf<Job?>(null) }
    var apRow by remember { mutableStateOf<PosterDiagRow?>(null) }
    var wifiRow by remember { mutableStateOf<PosterDiagRow?>(null) }
    var instrumentRow by remember { mutableStateOf<PosterDiagRow?>(null) }
    var activeStep by remember { mutableStateOf(-1) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("依次检测车机 AP、本机 Wi‑Fi 与仪表握手，每完成一项立即显示结果。") }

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

            activeStep = -1
            running = false
            finished = true
            val rows = listOf(apRow, wifiRow, instrumentRow)
            val passed = rows.count { it != null && (it.level == 2 || it.level == 3) }
            hint = when {
                passed == 3 -> "检测完成：全部通过，点击首页「启动 CarLife」即可开始投屏。"
                passed == 0 -> "检测完成：全部未通过，请按上方提示处理后再启动投屏。"
                else -> "检测完成：$passed/3 项通过，请按上方提示处理后再启动投屏。"
            }
        }
    }

    LaunchedEffect(Unit) { start() }

    // 三项汇总：全部通过=绿，部分通过=黄，全部不通过=红
    val rows = listOf(apRow, wifiRow, instrumentRow)
    val passed = rows.count { it != null && (it.level == 2 || it.level == 3) }
    val complete = finished && rows.all { it != null }
    val overallColor = when {
        !complete -> Color(0xFF3866F2)
        passed == 3 -> Color(0xFF1AAD66)
        passed == 0 -> Color(0xFFE84848)
        else -> Color(0xFFE5A024)
    }
    val overallTitle = when {
        running -> "检测中…"
        complete && passed == 3 -> "全部通过"
        complete && passed == 0 -> "全部未通过"
        complete -> "部分通过"
        else -> "重新检测"
    }
    val overallSub = when {
        running -> "正在进行真实握手"
        complete -> "$passed/3 项通过 · 点击重新检测"
        else -> "点击开始检测"
    }
    val failedColor = overallColor
    val hintColor = if (complete) {
        when {
            passed == 3 -> Color(0xFF138A52)
            passed == 0 -> Color(0xFFD53B3B)
            else -> Color(0xFFB7791F)
        }
    } else Color(0xFF7A8291)

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF7F8FA), Color(0xFFEEF0F4), Color(0xFFE4E8EF))))) {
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
                    Modifier.size(44.dp).clip(CircleShape).background(Color(0xB3FFFFFF))
                        .border(1.dp, Color.White, CircleShape).clickable(onClick = onClose),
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
                    hint, color = hintColor, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, lineHeight = 16.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp),
                )
                // 扫描圆盘
                Box(Modifier.size(176.dp), contentAlignment = Alignment.Center) {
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
                        Modifier.size(154.dp)
                            .shadow(22.dp, CircleShape, ambientColor = overallColor.copy(alpha = 0.22f), spotColor = overallColor.copy(alpha = 0.16f))
                            .clip(CircleShape)
                            .background(
                                with(density) {
                                    Brush.radialGradient(
                                        listOf(Color.White, Color(0xFFF4F6FA), Color(0xFFE2E7F0)),
                                        center = Offset(154.dp.toPx() * 0.34f, 154.dp.toPx() * 0.28f), radius = 154.dp.toPx() * 0.92f,
                                    )
                                }
                            )
                            .border(2.dp, if (complete) overallColor.copy(alpha = 0.55f) else Color.White, CircleShape)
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
                                Modifier.size(44.dp)
                                    .shadow(8.dp, CircleShape, ambientColor = overallColor.copy(alpha = 0.35f), spotColor = overallColor.copy(alpha = 0.35f))
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            when {
                                                !complete -> listOf(Color(0xFF4B7BF5), Color(0xFF2652E0))
                                                passed == 3 -> listOf(Color(0xFF33C47C), Color(0xFF158A52))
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
                                        modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = spin },
                                    )
                                    !complete -> Icon(Icons.Outlined.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                    passed == 3 -> Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                    passed == 0 -> Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    else -> Text("!", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
                                }
                            }
                            Text(overallTitle, color = if (complete) failedColor else PosterColors.ink, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                            Text(overallSub, color = Color(0xFF7A8291), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                // 逐项结果：车机 AP → 本机 Wi‑Fi → 仪表握手
                PosterDiagStepCard(index = 1, title = "车机 AP", row = apRow, active = activeStep == 0)
                Spacer(Modifier.height(10.dp))
                PosterDiagStepCard(index = 2, title = "本机 Wi‑Fi", row = wifiRow, active = activeStep == 1)
                Spacer(Modifier.height(10.dp))
                PosterDiagStepCard(index = 3, title = "仪表握手", row = instrumentRow, active = activeStep == 2)
                Spacer(Modifier.height(14.dp))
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
                lines += "本机地址：${posterLocalIPv4(context) ?: "无"}"
                lines.joinToString("\n")
            }
            Row(
                Modifier.fillMaxWidth().background(Color(0xF2F6F7FA))
                    .navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE6FFFFFF)).border(1.dp, Color(0xFFE1E6EF), RoundedCornerShape(16.dp))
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
