package com.example.carwithin

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.carwithin.ui.theme.isAppDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

// MARK: - 车况数据（本机手动记录，默认示例值，后续可接入真实协议数据）

internal data class CarStatusData(
    val fuelLiters: Float = 5.6f,
    val tankLiters: Float = 7.5f,
    val totalKm: Int = 12486,
    val avgConsumption: Float = 2.8f,
    val monthKm: Int = 186,
    val monthTrips: Int = 12,
    /** 近 7 天油耗，周一至周日 */
    val daily: List<Float> = listOf(2.9f, 2.7f, 2.6f, 3.0f, 2.8f, 2.5f, 2.6f),
    val lastRefuelDate: String = "12-20",
    val lastRefuelGrade: String = "92#",
    val lastRefuelLiters: Float = 4.4f,
    val maintenanceNextKm: Int = 13000,
    val updatedAt: Long = 0L,
) {
    val fuelPercent: Int
        get() = if (tankLiters > 0f) ((fuelLiters / tankLiters) * 100f).toInt().coerceIn(0, 100) else 0
    val estimatedRangeKm: Int
        get() = if (avgConsumption > 0f) ((fuelLiters / avgConsumption) * 100f).roundToInt().coerceAtLeast(0) else 0
    val maintenanceRemainKm: Int
        get() = (maintenanceNextKm - totalKm).coerceAtLeast(0)
}

internal object CarStatusStore {
    private const val PREFS = "car_status_prefs"
    private const val KEY = "record"

    fun load(context: Context): CarStatusData {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return CarStatusData()
        return runCatching {
            val o = JSONObject(raw)
            val days = o.optJSONArray("daily")
            val list = if (days != null) (0 until days.length()).map { days.optDouble(it, 2.8).toFloat() } else null
            CarStatusData(
                fuelLiters = o.optDouble("fuelLiters", 5.6).toFloat(),
                tankLiters = o.optDouble("tankLiters", 7.5).toFloat(),
                totalKm = o.optInt("totalKm", 12486),
                avgConsumption = o.optDouble("avgConsumption", 2.8).toFloat(),
                monthKm = o.optInt("monthKm", 186),
                monthTrips = o.optInt("monthTrips", 12),
                daily = list?.takeIf { it.size == 7 } ?: CarStatusData().daily,
                lastRefuelDate = o.optString("lastRefuelDate", "12-20"),
                lastRefuelGrade = o.optString("lastRefuelGrade", "92#"),
                lastRefuelLiters = o.optDouble("lastRefuelLiters", 4.4).toFloat(),
                maintenanceNextKm = o.optInt("maintenanceNextKm", 13000),
                updatedAt = o.optLong("updatedAt", 0L),
            )
        }.getOrDefault(CarStatusData())
    }

    fun save(context: Context, data: CarStatusData) {
        val o = JSONObject()
            .put("fuelLiters", data.fuelLiters.toDouble())
            .put("tankLiters", data.tankLiters.toDouble())
            .put("totalKm", data.totalKm)
            .put("avgConsumption", data.avgConsumption.toDouble())
            .put("monthKm", data.monthKm)
            .put("monthTrips", data.monthTrips)
            .put("daily", JSONArray(data.daily.map { it.toDouble() }))
            .put("lastRefuelDate", data.lastRefuelDate)
            .put("lastRefuelGrade", data.lastRefuelGrade)
            .put("lastRefuelLiters", data.lastRefuelLiters.toDouble())
            .put("maintenanceNextKm", data.maintenanceNextKm)
            .put("updatedAt", data.updatedAt)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).apply()
    }
}

// MARK: - 工具

private fun trimNumber(value: Float): String {
    val s = String.format(Locale.US, "%.2f", value)
    return s.trimEnd('0').trimEnd('.')
}

private fun formatKm(value: Int): String = String.format(Locale.US, "%,d", value)

private fun formatOneDecimal(value: Float): String = String.format(Locale.US, "%.1f", value)

private fun carStatusUpdatedLabel(updatedAt: Long): String {
    if (updatedAt <= 0L) return "示例数据"
    return "手动记录 · 更新于 " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(updatedAt))
}

private fun carStatusTime(updatedAt: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(updatedAt))

/** 车况展示层合并结果：BLE 实时值优先，缺失字段回退手动记录。 */
private data class CarStatusDisplay(
    val fuelLiters: Float,
    val fuelPercent: Int,
    val fuelLive: Boolean,
    val rangeText: String,
    val avgConsumption: Float,
    val avgLive: Boolean,
    val totalKm: Int,
    val totalLive: Boolean,
    val maintenanceRemainKm: Int,
    val maintenanceLive: Boolean,
    val sourceLabel: String,
    val live: SymVanBleProtocol.SymVanReading?,
)

private fun resolveCarStatus(data: CarStatusData, van: SymVanState): CarStatusDisplay {
    val live = van.reading?.takeIf { van.fresh && it.hasAny() }
    val oilPct = live?.oilPercent
    val percent = (oilPct ?: data.fuelPercent).coerceIn(0, 100)
    val fuelLiters = if (oilPct != null) data.tankLiters * percent / 100f else data.fuelLiters
    val avg = live?.avgFuelL100?.takeIf { it > 0f } ?: data.avgConsumption
    val total = live?.odometerKm?.takeIf { it > 0 } ?: data.totalKm
    val maint = live?.maintenanceRemainKm ?: data.maintenanceRemainKm
    val estimate = if (avg > 0f) ((fuelLiters / avg) * 100f).roundToInt().coerceAtLeast(0) else 0
    val rangeText = live?.rangeKm?.let { "实时续航 $it km" } ?: "预估续航 ≈ $estimate km"
    val sourceLabel = when {
        live != null && van.updatedAt > 0L -> "BLE 实时 · 更新于 ${carStatusTime(van.updatedAt)}"
        data.updatedAt > 0L -> carStatusUpdatedLabel(data.updatedAt)
        else -> "示例数据"
    }
    return CarStatusDisplay(
        fuelLiters = fuelLiters,
        fuelPercent = percent,
        fuelLive = oilPct != null,
        rangeText = rangeText,
        avgConsumption = avg,
        avgLive = live?.avgFuelL100 != null && live.avgFuelL100 > 0f,
        totalKm = total,
        totalLive = live?.odometerKm != null && live.odometerKm > 0,
        maintenanceRemainKm = maint,
        maintenanceLive = live?.maintenanceRemainKm != null,
        sourceLabel = sourceLabel,
        live = live,
    )
}

/** 车况页明暗配色：暗黑风格下整体深色玻璃 + 高亮文字。 */
private object CarStatusTone {
    val dark: Boolean @Composable get() = isAppDarkTheme()
    val cardTop: Color @Composable get() = if (dark) Color(0xEE1C2330) else Color(0xEBFFFFFF)
    val cardBottom: Color @Composable get() = if (dark) Color(0xCC111725) else Color(0xADFFFFFF)
    val cardBorder: Color @Composable get() = if (dark) Color(0x33FFFFFF) else Color(0xFAFFFFFF)
    val circleTop: Color @Composable get() = if (dark) Color(0xEE2B3446) else Color(0xE6FFFFFF)
    val circleBottom: Color @Composable get() = if (dark) Color(0xCC1C2330) else Color(0x99FFFFFF)
    val innerCircleTop: Color @Composable get() = if (dark) Color(0xFF2A3242) else Color(0xFFFFFFFF)
    val innerCircleBottom: Color @Composable get() = if (dark) Color(0xFF1C2330) else Color(0xFFF2F6FC)
    val pageTop: Color @Composable get() = if (dark) Color(0xFF121826) else Color(0xFFF7F9FC)
    val pageMid: Color @Composable get() = if (dark) Color(0xFF0B0F19) else Color(0xFFEEF2F7)
    val pageBottom: Color @Composable get() = if (dark) Color(0xFF05060B) else Color(0xFFE3E9F1)
    val dialogBg: Color @Composable get() = if (dark) Color(0xFF1C2330) else Color(0xFFF7F9FC)
    val ink: Color @Composable get() = if (dark) Color(0xFFF0F4FB) else Color(0xFF2B303A)
    val inkSecondary: Color @Composable get() = if (dark) Color(0xFFB2BDD2) else Color(0xFF7A8392)
    val inkMuted: Color @Composable get() = if (dark) Color(0xFF98A4BA) else Color(0xFF8B93A2)
    val accent: Color @Composable get() = if (dark) Color(0xFF8AB2FF) else Color(0xFF2652E0)
    val accentIcon: Color @Composable get() = if (dark) Color(0xFF7EA6FF) else Color(0xFF2F63E8)
    val green: Color @Composable get() = if (dark) Color(0xFF5BDD9A) else Color(0xFF138A52)
    val barIdleTop: Color @Composable get() = if (dark) Color(0xFF2C3548) else Color(0xFFB9CDFB)
    val barIdleBottom: Color @Composable get() = if (dark) Color(0xFF222A3A) else Color(0xFFDCE6FB)
    val divider: Color @Composable get() = if (dark) Color(0x26FFFFFF) else Color(0x14283C64)
    val track: Color @Composable get() = if (dark) Color(0x33FFFFFF) else Color(0x1A283C64)
    val iconBgBlue: Color @Composable get() = if (dark) Color(0x334B7BF5) else Color(0x1C4B7BF5)
    val iconBgGreen: Color @Composable get() = if (dark) Color(0x331AAD66) else Color(0x1C1AAD66)
    val fuelTagBg: Color @Composable get() = if (dark) Color(0x334B7BF5) else Color(0x1A4B7BF5)
}

@Composable
private fun Modifier.posterGlassCard(shape: Shape, elevation: Dp = 10.dp): Modifier =
    this.shadow(elevation, shape, ambientColor = Color(0x1A1E2C50), spotColor = Color(0x1A1E2C50))
        .clip(shape)
        .background(Brush.linearGradient(listOf(CarStatusTone.cardTop, CarStatusTone.cardBottom)))
        .border(1.dp, CarStatusTone.cardBorder, shape)

// MARK: - 车况页

/**
 * 车况页：油量主卡（剩余油量 / 环形进度 / 预估续航）、三格数据（总里程 / 平均油耗 / 本月里程）、
 * 近 7 天油耗柱状图、记录卡（上次加油 / 保养提醒）。数据来自本机手动记录，右上角可编辑更新。
 */
@Composable
internal fun PosterCarStatusPage(
    vehicleName: String,
    colorName: String,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var data by remember { mutableStateOf(CarStatusStore.load(context)) }
    var editing by remember { mutableStateOf(false) }
    var vanDialog by remember { mutableStateOf(false) }
    val labels = listOf("一", "二", "三", "四", "五", "六", "日")
    val vanLink = remember { SymVanBleLink(context) }
    val van by vanLink.state.collectAsState()
    DisposableEffect(Unit) {
        onDispose { vanLink.close() }
    }
    LaunchedEffect(Unit) { vanLink.startIfSaved() }
    val vanPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { vanLink.scan() }
    fun beginVanScan() {
        val missing = SymVanBleLink.permissions(true).filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) vanLink.scan() else vanPermissions.launch(missing.toTypedArray())
    }
    val view = resolveCarStatus(data, van)
    val bleConnected = van.phase == SymVanPhase.STREAMING && van.fresh

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(CarStatusTone.pageTop, CarStatusTone.pageMid, CarStatusTone.pageBottom)))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x292A74EC), Color.Transparent),
                        center = Offset(size.width * 0.22f, size.height * 0.16f), radius = size.width * 0.72f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x24DE3E52), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.70f), radius = size.width * 0.62f,
                    )
                )
            },
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(bottom = 52.dp),
        ) {
            // 顶栏：返回 / 标题 / 更新（编辑）
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp).height(42.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PosterRoundGlassButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回首页",
                        tint = PosterColors.ink, modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    "车况", color = PosterColors.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.2.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                PosterRoundGlassButton(
                    onClick = { vanDialog = true },
                    fillColors = if (bleConnected) listOf(Color(0xFF2FC085), Color(0xFF138A52)) else null,
                    borderColor = when {
                        bleConnected -> Color(0x66FFFFFF)
                        van.phase == SymVanPhase.FAILED -> Color(0x99E06A6A)
                        else -> Color(0x8A4B7BF5)
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_poster_bluetooth),
                        contentDescription = if (bleConnected) "车辆蓝牙已连接" else "车辆蓝牙未连接",
                        tint = if (bleConnected) Color.White else if (van.phase == SymVanPhase.FAILED) Color(0xFFE06A6A) else CarStatusTone.accentIcon,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(7.dp))
                PosterRoundGlassButton(onClick = { editing = true }) {
                    Icon(
                        Icons.Outlined.Refresh, contentDescription = "更新车况数据",
                        tint = PosterColors.ink, modifier = Modifier.size(19.dp),
                    )
                }
            }

            // 副行：车型 · 配色 + 更新时间
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp).height(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    listOf(vehicleName, colorName).filter { it.isNotBlank() }.joinToString(" · "),
                    color = CarStatusTone.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    view.sourceLabel, color = CarStatusTone.inkSecondary,
                    fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                )
            }

            Spacer(Modifier.height(10.dp))

            // 油量主卡
            Row(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(132.dp)
                    .posterGlassCard(RoundedCornerShape(24.dp), elevation = 12.dp)
                    .padding(start = 16.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("剩余油量", color = CarStatusTone.inkSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)
                    Row(Modifier.padding(top = 2.dp)) {
                        Text(
                            trimNumber(view.fuelLiters), color = PosterColors.ink, fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp, lineHeight = 36.sp,
                            maxLines = 1, modifier = Modifier.alignByBaseline(),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            "L", color = CarStatusTone.ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    Text(
                        "${view.fuelPercent}% · 油箱容量 ${trimNumber(data.tankLiters)} L" + if (view.fuelLive) " · 实时" else "",
                        color = CarStatusTone.inkSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.height(24.dp).clip(RoundedCornerShape(12.dp)).background(CarStatusTone.fuelTagBg).padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_poster_gauge), contentDescription = null,
                            tint = CarStatusTone.accent, modifier = Modifier.size(12.dp),
                        )
                        Text(
                            view.rangeText, color = CarStatusTone.accent,
                            fontSize = 9.8.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    val trackColor = CarStatusTone.track
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 9.dp.toPx()
                        val inset = stroke / 2f
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke),
                        )
                        val sweep = 360f * (view.fuelPercent / 100f).coerceIn(0f, 1f)
                        if (sweep > 0f) {
                            drawArc(
                                brush = Brush.sweepGradient(listOf(Color(0xFF4B7BF5), Color(0xFF37D3FF), Color(0xFF4B7BF5))),
                                startAngle = -90f, sweepAngle = sweep, useCenter = false,
                                topLeft = Offset(inset, inset), size = arcSize,
                                style = Stroke(stroke, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Box(
                        Modifier.size(78.dp).clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(CarStatusTone.innerCircleTop, CarStatusTone.innerCircleBottom))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${view.fuelPercent}%", color = PosterColors.ink, fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp, lineHeight = 21.sp,
                            )
                            Text("油量", color = CarStatusTone.inkSecondary, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 三格数据
            Row(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(74.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PosterCarStat(
                    "总里程", formatKm(view.totalKm), "km",
                    if (view.totalLive) "累计骑行 · 实时" else "累计骑行 · 手动", Modifier.weight(1f),
                )
                PosterCarStat(
                    "平均油耗", formatOneDecimal(view.avgConsumption), "L/100km",
                    if (view.avgLive) "近 500 km · 实时" else "近 500 km · 手动", Modifier.weight(1f),
                )
                PosterCarStat("本月里程", data.monthKm.toString(), "km", "共 ${data.monthTrips} 次骑行", Modifier.weight(1f))
            }

            // 实时车况小卡：仅 fresh 时显示（水温 / 电压 / 小计里程 / 故障 / 胎压）
            view.live?.let { live ->
                Spacer(Modifier.height(10.dp))
                PosterCarLiveCard(live)
            }

            Spacer(Modifier.height(10.dp))

            // 近 7 天油耗
            Column(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(132.dp)
                    .posterGlassCard(RoundedCornerShape(22.dp), elevation = 10.dp)
                    .padding(start = 16.dp, end = 16.dp, top = 13.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("近 7 天油耗", color = CarStatusTone.ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.1.sp)
                    Text("L/100km", color = CarStatusTone.inkSecondary, fontSize = 8.8.sp, fontWeight = FontWeight.Bold)
                }
                val days = if (data.daily.size == 7) data.daily else CarStatusData().daily
                val maxValue = (days.maxOrNull() ?: 1f).coerceAtLeast(0.1f)
                Row(
                    Modifier.fillMaxWidth().height(92.dp).padding(top = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    days.forEachIndexed { index, value ->
                        val today = index == 6
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                formatOneDecimal(value),
                                color = if (today) CarStatusTone.accent else CarStatusTone.inkMuted,
                                fontSize = 7.6.sp, fontWeight = FontWeight.Bold, lineHeight = 9.sp,
                            )
                            Spacer(Modifier.height(3.dp))
                            Box(Modifier.height(56.dp), contentAlignment = Alignment.BottomCenter) {
                                Box(
                                    Modifier.width(12.dp)
                                        .height((56f * (value / maxValue).coerceIn(0.2f, 1f)).dp)
                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                        .background(
                                            if (today) Brush.verticalGradient(listOf(Color(0xFF4B7BF5), CarStatusTone.accent))
                                            else Brush.verticalGradient(listOf(CarStatusTone.barIdleTop, CarStatusTone.barIdleBottom))
                                        ),
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                labels.getOrElse(index) { "" },
                                color = if (today) CarStatusTone.accent else CarStatusTone.inkMuted,
                                fontSize = 8.2.sp,
                                fontWeight = if (today) FontWeight.ExtraBold else FontWeight.SemiBold,
                                lineHeight = 9.sp,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 记录卡：上次加油 / 保养提醒
            Column(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(76.dp)
                    .posterGlassCard(RoundedCornerShape(22.dp), elevation = 10.dp)
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                PosterCarRecordRow(
                    iconRes = R.drawable.ic_poster_fuel, iconTint = CarStatusTone.accentIcon, iconBg = CarStatusTone.iconBgBlue,
                    title = "上次加油",
                    value = "${data.lastRefuelDate.ifBlank { "—" }} · ${data.lastRefuelGrade.ifBlank { "—" }} · ${trimNumber(data.lastRefuelLiters)} L",
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(CarStatusTone.divider))
                PosterCarRecordRow(
                    iconRes = R.drawable.ic_poster_shield, iconTint = CarStatusTone.green, iconBg = CarStatusTone.iconBgGreen,
                    title = "保养提醒",
                    value = if (view.maintenanceLive) "还剩 ${formatKm(view.maintenanceRemainKm)} km（实时）"
                            else "还差 ${formatKm(view.maintenanceRemainKm)} km（${formatKm(data.maintenanceNextKm)} km）",
                )
            }
        }

        Text(
            when {
                view.live != null -> "BLE 实时数据优先 · 未上报字段回退手动记录"
                van.saved != null -> "车况数据为本机记录 · 点击右上角蓝牙连接车机获取实时数据"
                else -> "车况数据为本机记录 · 点击右上角可更新"
            },
            color = CarStatusTone.inkMuted, fontSize = 8.8.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp),
        )
    }

    if (editing) {
        PosterCarStatusEditDialog(
            initial = data,
            live = view.live,
            onDismiss = { editing = false },
            onSave = { updated ->
                CarStatusStore.save(context, updated)
                data = updated
                editing = false
            },
        )
    }

    if (vanDialog) {
        SymVanScanDialog(
            van = van,
            onRefresh = { beginVanScan() },
            onConnect = { vanLink.connect(it) },
            onDisconnect = { vanLink.disconnect() },
            onRetry = { vanLink.retry() },
            onDismiss = { vanDialog = false },
        )
    }
}

@Composable
private fun PosterRoundGlassButton(
    onClick: () -> Unit,
    fillColors: List<Color>? = null,
    borderColor: Color? = null,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.size(40.dp)
            .posterPressable(onClick = onClick)
            .shadow(8.dp, CircleShape, ambientColor = Color(0x1F1E2C50), spotColor = Color(0x1F1E2C50))
            .clip(CircleShape)
            .background(
                if (fillColors != null) Brush.verticalGradient(fillColors)
                else Brush.linearGradient(listOf(CarStatusTone.circleTop, CarStatusTone.circleBottom))
            )
            .border(1.dp, borderColor ?: CarStatusTone.cardBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** 实时车况小卡：BLE 实时值生效时展示，0 值胎压显示「—」不显示 0 kPa。 */
@Composable
private fun PosterCarLiveCard(live: SymVanBleProtocol.SymVanReading) {
    val tires = live.tirePressureKpa?.takeIf { it.first != 0 || it.second != 0 }
    Column(
        Modifier.padding(horizontal = 18.dp).fillMaxWidth()
            .posterGlassCard(RoundedCornerShape(20.dp), elevation = 8.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "实时车况", color = CarStatusTone.ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.1.sp, modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.height(18.dp).clip(RoundedCornerShape(9.dp)).background(CarStatusTone.iconBgGreen)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("BLE 实时", color = CarStatusTone.green, fontSize = 7.8.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PosterCarLiveItem("水温", live.coolantC?.let { "$it℃" } ?: "—", Modifier.weight(1f))
            PosterCarLiveItem("电压", live.voltageV?.let { "${formatOneDecimal(it)} V" } ?: "—", Modifier.weight(1f))
            PosterCarLiveItem("小计里程", live.tripKm?.let { "${formatKm(it)} km" } ?: "—", Modifier.weight(1f))
            PosterCarLiveItem(
                "故障", live.fault?.let { if (it == 0) "正常" else "故障 $it" } ?: "—",
                Modifier.weight(0.85f), warn = (live.fault ?: 0) > 0,
            )
            PosterCarLiveItem(
                "胎压", tires?.let { "${it.first}/${it.second} kPa" } ?: "—", Modifier.weight(1.1f),
            )
        }
    }
}

@Composable
private fun PosterCarLiveItem(label: String, value: String, modifier: Modifier = Modifier, warn: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.Start) {
        Text(
            label, color = CarStatusTone.inkSecondary, fontSize = 8.2.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            value, color = if (warn) Color(0xFFE06A6A) else PosterColors.ink, fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

@Composable
private fun PosterCarStat(label: String, value: String, unit: String, sub: String, modifier: Modifier = Modifier) {
    Column(
        modifier.height(74.dp).posterGlassCard(RoundedCornerShape(20.dp), elevation = 8.dp)
            .padding(start = 11.dp, end = 10.dp, top = 11.dp),
    ) {
        Text(
            label, color = CarStatusTone.inkSecondary, fontSize = 8.8.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                value, color = PosterColors.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp, lineHeight = 22.sp, maxLines = 1,
            )
            Spacer(Modifier.width(2.dp))
            Text(
                unit, color = CarStatusTone.ink, fontSize = 8.5.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        Text(
            sub, color = CarStatusTone.inkMuted, fontSize = 8.2.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp),
        )
    }
}

@Composable
private fun PosterCarRecordRow(iconRes: Int, iconTint: Color, iconBg: Color, title: String, value: String) {
    Row(
        Modifier.fillMaxWidth().height(35.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(24.dp).clip(RoundedCornerShape(9.dp)).background(iconBg), contentAlignment = Alignment.Center) {
            Icon(painter = painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(13.dp))
        }
        Text(title, color = CarStatusTone.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
        Text(value, color = CarStatusTone.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

// MARK: - 车况编辑（本机手动记录）

@Composable
private fun PosterCarStatusEditDialog(
    initial: CarStatusData,
    live: SymVanBleProtocol.SymVanReading? = null,
    onDismiss: () -> Unit,
    onSave: (CarStatusData) -> Unit,
) {
    val fuelLive = live?.oilPercent != null
    val totalLive = live?.odometerKm != null && live.odometerKm > 0
    val avgLive = live?.avgFuelL100 != null && live.avgFuelL100 > 0f
    val maintenanceLive = live?.maintenanceRemainKm != null
    var fuel by remember { mutableStateOf(trimNumber(initial.fuelLiters)) }
    var tank by remember { mutableStateOf(trimNumber(initial.tankLiters)) }
    var total by remember { mutableStateOf(initial.totalKm.toString()) }
    var avg by remember { mutableStateOf(trimNumber(initial.avgConsumption)) }
    var month by remember { mutableStateOf(initial.monthKm.toString()) }
    var trips by remember { mutableStateOf(initial.monthTrips.toString()) }
    var refuelDate by remember { mutableStateOf(initial.lastRefuelDate) }
    var refuelGrade by remember { mutableStateOf(initial.lastRefuelGrade) }
    var refuelLiters by remember { mutableStateOf(trimNumber(initial.lastRefuelLiters)) }
    var maintenance by remember { mutableStateOf(initial.maintenanceNextKm.toString()) }
    var dailyText by remember { mutableStateOf(initial.daily.joinToString(", ") { trimNumber(it) }) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val fuelV = fuel.toFloatOrNull()
        val tankV = tank.toFloatOrNull()
        val totalV = total.toIntOrNull()
        val avgV = avg.toFloatOrNull()
        val monthV = month.toIntOrNull()
        val tripsV = trips.toIntOrNull()
        val refuelV = refuelLiters.toFloatOrNull()
        val maintenanceV = maintenance.toIntOrNull()
        if (fuelV == null || tankV == null || tankV <= 0f || totalV == null || avgV == null ||
            monthV == null || tripsV == null || refuelV == null || maintenanceV == null
        ) {
            error = "请检查数字格式：油量、里程、油耗、次数需为数字"
            return
        }
        val days = dailyText.split(",", "，", " ", "、")
            .mapNotNull { it.trim().toFloatOrNull() }
            .filter { it >= 0f }
        val daily = (days + List(7) { avgV }).take(7)
        error = null
        onSave(
            CarStatusData(
                fuelLiters = fuelV.coerceIn(0f, tankV),
                tankLiters = tankV,
                totalKm = totalV.coerceAtLeast(0),
                avgConsumption = avgV.coerceAtLeast(0f),
                monthKm = monthV.coerceAtLeast(0),
                monthTrips = tripsV.coerceAtLeast(0),
                daily = daily,
                lastRefuelDate = refuelDate.ifBlank { "—" },
                lastRefuelGrade = refuelGrade.ifBlank { "—" },
                lastRefuelLiters = refuelV.coerceAtLeast(0f),
                maintenanceNextKm = maintenanceV.coerceAtLeast(0),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(Color(0x990C1018)).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp).heightIn(max = 580.dp)
                    .shadow(26.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
                    .clip(RoundedCornerShape(26.dp))
                    .background(CarStatusTone.dialogBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "更新车况记录", color = PosterColors.ink, fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f),
                    )
                    Text(
                        "取消", color = CarStatusTone.inkSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Text(
                    if (live != null) "本机手动记录；置灰项来自车辆实时数据（BLE）"
                    else "本机手动记录，保存后「车况」页立即更新",
                    color = CarStatusTone.inkSecondary,
                    fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                        .padding(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarStatusField(
                            if (fuelLive) "剩余油量 (L) · 来自车辆" else "剩余油量 (L)",
                            fuel, Modifier.weight(1f), enabled = !fuelLive,
                        ) { fuel = sanitizeDecimal(it) }
                        CarStatusField("油箱容量 (L)", tank, Modifier.weight(1f)) { tank = sanitizeDecimal(it) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarStatusField(
                            if (totalLive) "总里程 (km) · 来自车辆" else "总里程 (km)",
                            total, Modifier.weight(1f), enabled = !totalLive,
                        ) { total = sanitizeInt(it) }
                        CarStatusField(
                            if (avgLive) "平均油耗 · 来自车辆" else "平均油耗 (L/100km)",
                            avg, Modifier.weight(1f), enabled = !avgLive,
                        ) { avg = sanitizeDecimal(it) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarStatusField("本月里程 (km)", month, Modifier.weight(1f)) { month = sanitizeInt(it) }
                        CarStatusField("本月骑行次数", trips, Modifier.weight(1f)) { trips = sanitizeInt(it) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarStatusField("上次加油日期", refuelDate, Modifier.weight(1f), numeric = false) { refuelDate = it.take(12) }
                        CarStatusField("油品", refuelGrade, Modifier.weight(1f), numeric = false) { refuelGrade = it.take(10) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarStatusField("上次加油量 (L)", refuelLiters, Modifier.weight(1f)) { refuelLiters = sanitizeDecimal(it) }
                        CarStatusField(
                            if (maintenanceLive) "下次保养 · 来自车辆" else "下次保养里程 (km)",
                            maintenance, Modifier.weight(1f), enabled = !maintenanceLive,
                        ) { maintenance = sanitizeInt(it) }
                    }
                    CarStatusField("近 7 天油耗（周一至周日，逗号分隔）", dailyText, Modifier.fillMaxWidth(), numeric = false, decimalMode = false) {
                        dailyText = it.take(72)
                    }
                }
                error?.let {
                    Text(
                        it, color = Color(0xFFD53B3B), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF4B7BF5), CarStatusTone.accent)))
                        .posterPressable { submit() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("保存车况记录", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

private fun sanitizeDecimal(text: String): String =
    text.filter { it.isDigit() || it == '.' }.let { raw ->
        val firstDot = raw.indexOf('.')
        if (firstDot < 0) raw else raw.substring(0, firstDot + 1) + raw.substring(firstDot + 1).filter { it != '.' }
    }.take(7)

private fun sanitizeInt(text: String): String = text.filter { it.isDigit() }.take(7)

@Composable
private fun CarStatusField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    numeric: Boolean = true,
    decimalMode: Boolean = true,
    enabled: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        label = { Text(label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                !numeric -> KeyboardType.Text
                decimalMode -> KeyboardType.Decimal
                else -> KeyboardType.Number
            }
        ),
        textStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    )
}
