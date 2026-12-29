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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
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

// MARK: - 车况数据（本机手动记录 + BLE 实时合并；无数据一律显示 --，不再有示例默认值）

/** 一次加油记录（满箱法平均油耗需要两次加油时的总里程）。 */
internal data class CarRefuelRecord(
    val date: String = "",
    val grade: String = "",
    val liters: Float = 0f,
    val odometerKm: Int = 0,
)

internal data class CarStatusData(
    /** 仅当车型无官方油箱容量（非三阳/未知车型）时的手动兜底；0 = 未设置 */
    val tankLiters: Float = 0f,
    /** 手动总里程；0 = 未填，拿不到实时总里程时点按填写 */
    val totalKm: Int = 0,
    /** 手动下次保养里程；0 = 未设置 */
    val maintenanceNextKm: Int = 0,
    /** 加油记录，最新在前，最多 10 条 */
    val refuels: List<CarRefuelRecord> = emptyList(),
    val updatedAt: Long = 0L,
) {
    val lastRefuel: CarRefuelRecord? get() = refuels.firstOrNull()

    /** 两次加满法：本次加油量 ÷ (本次总里程 − 上次总里程) × 100；不足两次或里程差 < 30 km 返回 null。 */
    val computedAvgConsumption: Float?
        get() {
            val latest = refuels.getOrNull(0) ?: return null
            val prev = refuels.getOrNull(1) ?: return null
            if (latest.liters <= 0f || latest.odometerKm <= 0 || prev.odometerKm <= 0) return null
            val delta = latest.odometerKm - prev.odometerKm
            if (delta < 30) return null
            return latest.liters / delta * 100f
        }
}

internal object CarStatusStore {
    private const val PREFS = "car_status_prefs"
    private const val KEY = "record_v2"

    fun load(context: Context): CarStatusData {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return CarStatusData()
        return runCatching {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("refuels")
            val refuels = if (arr != null) (0 until arr.length()).mapNotNull { i ->
                val r = arr.optJSONObject(i) ?: return@mapNotNull null
                CarRefuelRecord(
                    date = r.optString("date", ""),
                    grade = r.optString("grade", ""),
                    liters = r.optDouble("liters", 0.0).toFloat(),
                    odometerKm = r.optInt("odometerKm", 0),
                )
            } else emptyList()
            CarStatusData(
                tankLiters = o.optDouble("tankLiters", 0.0).toFloat(),
                totalKm = o.optInt("totalKm", 0),
                maintenanceNextKm = o.optInt("maintenanceNextKm", 0),
                refuels = refuels.take(10),
                updatedAt = o.optLong("updatedAt", 0L),
            )
        }.getOrDefault(CarStatusData())
    }

    fun save(context: Context, data: CarStatusData) {
        val arr = JSONArray()
        data.refuels.forEach { r ->
            arr.put(
                JSONObject()
                    .put("date", r.date)
                    .put("grade", r.grade)
                    .put("liters", r.liters.toDouble())
                    .put("odometerKm", r.odometerKm)
            )
        }
        val o = JSONObject()
            .put("tankLiters", data.tankLiters.toDouble())
            .put("totalKm", data.totalKm)
            .put("maintenanceNextKm", data.maintenanceNextKm)
            .put("refuels", arr)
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

private fun tankText(tank: Float): String = if (tank > 0f) trimNumber(tank) else "--"

/** 按三阳官网参数映射首页目录所选车型的油箱容量（L）；未命中/非三阳返回 null。 */
internal fun fuelTankForCatalog(modelId: String?, modelName: String?): Float? {
    val key = ((modelId ?: "") + " " + (modelName ?: "")).uppercase(Locale.US)
    if (key.isBlank()) return null
    return when {
        key.contains("HUSKY") && key.contains("150") -> if (key.contains("26")) 15.2f else 15f
        key.contains("HUSKY") && key.contains("300") -> 16f
        key.contains("JOYMAX") || key.contains("九妹") -> 12f
        (key.contains("CRUISYM") || key.contains("巡弋")) && key.contains("250") -> 12f
        (key.contains("CRUISYM") || key.contains("巡弋")) && key.contains("400") -> 14.5f
        key.contains("FIDDLE") || key.contains("飞度") -> 7f
        key.contains("DRG") -> 7.3f
        else -> null
    }
}

private fun carStatusFooter(updatedAt: Long): String =
    if (updatedAt <= 0L) "更新于 --"
    else "更新于 " + SimpleDateFormat("yyyy年M月d日", Locale.getDefault()).format(Date(updatedAt))

/** 车况展示层合并结果：BLE 实时值优先；无实时且无手动值一律 null（UI 显示 --）。 */
private data class CarStatusDisplay(
    val tankLiters: Float,
    val fuelLiters: Float?,
    val fuelPercent: Int?,
    val fuelLive: Boolean,
    val fuelSub: String,
    val rangeText: String,
    val avgConsumption: Float?,
    val avgLive: Boolean,
    val avgComputed: Boolean,
    val totalKm: Int?,
    val totalLive: Boolean,
    val maintenanceRemainKm: Int?,
    val maintenanceNextKm: Int?,
    val maintenanceLive: Boolean,
    val live: SymVanBleProtocol.SymVanReading?,
    val updatedAt: Long,
)

private fun resolveCarStatus(
    data: CarStatusData,
    van: SymVanState,
    officialTankLiters: Float?,
): CarStatusDisplay {
    val live = van.reading?.takeIf { van.fresh && it.hasAny() }
    val tank = officialTankLiters ?: data.tankLiters.takeIf { it > 0f } ?: 0f
    val oilPct = live?.oilPercent?.coerceIn(0, 100)
    val fuelLiters = if (oilPct != null && tank > 0f) tank * oilPct / 100f else null

    val liveAvg = live?.avgFuelL100?.takeIf { it > 0f }
    val computedAvg = data.computedAvgConsumption
    val avg = liveAvg ?: computedAvg

    val liveTotal = live?.odometerKm?.takeIf { it > 0 }
    val manualTotal = data.totalKm.takeIf { it > 0 }
    val total = liveTotal ?: manualTotal

    val liveMaint = live?.maintenanceRemainKm
    val manualNext = data.maintenanceNextKm.takeIf { it > 0 }
    val manualRemain = if (liveMaint == null && manualNext != null && total != null) manualNext - total else null

    val rangeText = when {
        live?.rangeKm != null -> "实时续航 ${live.rangeKm} km"
        fuelLiters != null && avg != null && avg > 0f ->
            "预估续航 ≈ ${((fuelLiters / avg) * 100f).roundToInt().coerceAtLeast(0)} km"
        else -> "续航 --"
    }
    val fuelSub = when {
        oilPct != null -> "${oilPct}% · 油箱容量 ${tankText(tank)} L · 实时"
        live != null -> "车机未上报油量 · 油箱容量 ${tankText(tank)} L"
        else -> "尚未连接车辆 · 油箱容量 ${tankText(tank)} L"
    }
    val updatedAt = listOf(van.updatedAt, data.updatedAt).filter { it > 0L }.maxOrNull() ?: 0L
    return CarStatusDisplay(
        tankLiters = tank,
        fuelLiters = fuelLiters,
        fuelPercent = oilPct,
        fuelLive = oilPct != null,
        fuelSub = fuelSub,
        rangeText = rangeText,
        avgConsumption = avg,
        avgLive = liveAvg != null,
        avgComputed = liveAvg == null && computedAvg != null,
        totalKm = total,
        totalLive = liveTotal != null,
        maintenanceRemainKm = liveMaint ?: manualRemain,
        maintenanceNextKm = manualNext,
        maintenanceLive = liveMaint != null,
        live = live,
        updatedAt = updatedAt,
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
    val editableBorder: Color @Composable get() = if (dark) Color(0x7A8AB2FF) else Color(0x802652E0)
    val green: Color @Composable get() = if (dark) Color(0xFF5BDD9A) else Color(0xFF138A52)
    val divider: Color @Composable get() = if (dark) Color(0x26FFFFFF) else Color(0x14283C64)
    val track: Color @Composable get() = if (dark) Color(0x33FFFFFF) else Color(0x1A283C64)
    val iconBgBlue: Color @Composable get() = if (dark) Color(0x334B7BF5) else Color(0x1C4B7BF5)
    val iconBgGreen: Color @Composable get() = if (dark) Color(0x331AAD66) else Color(0x1C1AAD66)
    val fuelTagBg: Color @Composable get() = if (dark) Color(0x334B7BF5) else Color(0x1A4B7BF5)
    val warnBg: Color @Composable get() = if (dark) Color(0x14FFCF7A) else Color(0x22F2B33D)
    val warnBorder: Color @Composable get() = if (dark) Color(0x3DFFCF7A) else Color(0x66E0A030)
    val warnText: Color @Composable get() = if (dark) Color(0xFFF0D6A4) else Color(0xFF7A5200)
    val warnDot: Color @Composable get() = if (dark) Color(0xFFFFCF7A) else Color(0xFFD08A00)
    val danger: Color @Composable get() = if (dark) Color(0xFFE06A6A) else Color(0xFFC93B3B)
}

@Composable
private fun Modifier.posterGlassCard(shape: Shape, elevation: Dp = 10.dp): Modifier =
    this.shadow(elevation, shape, ambientColor = Color(0x1A1E2C50), spotColor = Color(0x1A1E2C50))
        .clip(shape)
        .background(Brush.linearGradient(listOf(CarStatusTone.cardTop, CarStatusTone.cardBottom)))
        .border(1.dp, CarStatusTone.cardBorder, shape)

// MARK: - 车况页

/**
 * 车况页：油量主卡（剩余油量 / 环形进度 / 续航）、三格数据（总里程 / 平均油耗 / 本月里程）、
 * 实时车况小卡、近 7 天油耗空态、记录卡（上次加油 / 保养提醒）。
 * 进入页面自动识别/连接车机蓝牙（GATT b360 校验），未连接时页内提示条给出重试/去设置。
 */
@Composable
internal fun PosterCarStatusPage(
    officialTankLiters: Float?,
    onBack: () -> Unit,
    onOpenVehicleBluetooth: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var data by remember { mutableStateOf(CarStatusStore.load(context)) }
    var editTotal by remember { mutableStateOf(false) }
    var editMaintenance by remember { mutableStateOf(false) }
    var editRefuel by remember { mutableStateOf(false) }
    var editTank by remember { mutableStateOf(false) }
    val vanLink = remember { SymVanBleLink(context) }
    val van by vanLink.state.collectAsState()
    DisposableEffect(Unit) {
        onDispose { vanLink.close() }
    }
    LaunchedEffect(Unit) { vanLink.autoStart() }
    val vanPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { vanLink.autoStart() }
    fun requestPermissionThenAuto() {
        val missing = SymVanBleLink.permissions(true).filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) vanLink.autoStart() else vanPermissions.launch(missing.toTypedArray())
    }
    fun saveData(updated: CarStatusData) {
        CarStatusStore.save(context, updated)
        data = updated
    }

    val view = resolveCarStatus(data, van, officialTankLiters)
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
                .padding(bottom = 48.dp),
        ) {
            // 顶栏：返回 / 标题（蓝牙按钮已移除，进入页面自动识别车机）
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
                Spacer(Modifier.size(40.dp))
            }

            // 页内状态条：仅未连接 / 识别中 / 权限 / 多台时出现；连上并收到 fresh 数据即隐藏
            when {
                bleConnected -> Unit
                van.permissionNeeded -> {
                    Spacer(Modifier.height(2.dp))
                    PosterVanBanner(
                        text = "车机蓝牙未连接 · 需要蓝牙权限",
                        actions = listOf("去授权" to { requestPermissionThenAuto() }),
                    )
                }
                van.multipleFound -> {
                    Spacer(Modifier.height(2.dp))
                    PosterVanBanner(
                        text = "发现多台车机蓝牙，请去设置选择",
                        actions = listOf("去设置" to onOpenVehicleBluetooth),
                    )
                }
                van.phase == SymVanPhase.SCAN || van.phase == SymVanPhase.CONNECT ||
                    van.phase == SymVanPhase.DISCOVER || van.phase == SymVanPhase.RECONNECT -> {
                    Spacer(Modifier.height(2.dp))
                    PosterVanBanner(text = "正在识别车机蓝牙…", actions = emptyList())
                }
                else -> {
                    Spacer(Modifier.height(2.dp))
                    PosterVanBanner(
                        text = "车机蓝牙未连接",
                        actions = listOf(
                            "重试" to { if (van.permissionNeeded) requestPermissionThenAuto() else vanLink.retry() },
                            "去设置" to onOpenVehicleBluetooth,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // 油量主卡
            Row(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(132.dp)
                    .then(
                        if (officialTankLiters == null) {
                            Modifier.clickable { editTank = true }
                        } else Modifier
                    )
                    .posterGlassCard(RoundedCornerShape(24.dp), elevation = 12.dp)
                    .padding(start = 16.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("剩余油量", color = CarStatusTone.inkSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)
                    Row(Modifier.padding(top = 2.dp)) {
                        Text(
                            view.fuelLiters?.let { trimNumber(it) } ?: "--",
                            color = PosterColors.ink, fontSize = 34.sp,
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
                        view.fuelSub,
                        color = CarStatusTone.inkSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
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
                    val percent = view.fuelPercent
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 9.dp.toPx()
                        val inset = stroke / 2f
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke),
                        )
                        val sweep = 360f * ((percent ?: 0) / 100f).coerceIn(0f, 1f)
                        if (percent != null && sweep > 0f) {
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
                                percent?.let { "$it%" } ?: "--%", color = PosterColors.ink, fontSize = 19.sp,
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
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(82.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val totalSub = when {
                    view.totalLive -> "实时 · 车辆上报"
                    view.totalKm != null -> "手动 · 点击修改"
                    else -> "点击填写"
                }
                PosterCarStat(
                    label = "总里程",
                    value = view.totalKm?.let { formatKm(it) } ?: "--",
                    unit = "km",
                    sub = totalSub,
                    modifier = Modifier.weight(1f),
                    editable = !view.totalLive,
                    showEditIcon = view.totalKm == null && !view.totalLive,
                    onClick = if (view.totalLive) null else ({ editTotal = true }),
                )
                val avgSub = when {
                    view.avgLive -> "实时 · 车辆上报"
                    view.avgComputed -> "按加油记录计算"
                    else -> "需 2 次加油记录"
                }
                PosterCarStat(
                    label = "平均油耗",
                    value = view.avgConsumption?.let { formatOneDecimal(it) } ?: "--",
                    unit = "L/100km",
                    sub = avgSub,
                    modifier = Modifier.weight(1f),
                )
                PosterCarStat(
                    label = "本月里程",
                    value = "--",
                    unit = "km",
                    sub = "车机未上报",
                    modifier = Modifier.weight(1f),
                )
            }

            // 实时车况小卡：仅 fresh 时显示（水温 / 电压 / 小计里程 / 故障 / 胎压）
            view.live?.let { live ->
                Spacer(Modifier.height(10.dp))
                PosterCarLiveCard(live)
            }

            Spacer(Modifier.height(10.dp))

            // 近 7 天油耗：车机不上报每日油耗，仅空态
            Column(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(104.dp)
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
                Column(
                    Modifier.fillMaxWidth().height(62.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("暂无数据", color = CarStatusTone.inkSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text("车机不上报每日油耗", color = CarStatusTone.inkMuted, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold)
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
                val last = data.lastRefuel
                PosterCarRecordRow(
                    iconRes = R.drawable.ic_poster_fuel, iconTint = CarStatusTone.accentIcon, iconBg = CarStatusTone.iconBgBlue,
                    title = "上次加油",
                    value = last?.let { "${it.date.ifBlank { "--" }} · ${it.grade.ifBlank { "--" }} · ${trimNumber(it.liters)} L" } ?: "--",
                    valueMuted = last == null,
                    pill = if (last == null) "记录" else "修改",
                    onClick = { editRefuel = true },
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(CarStatusTone.divider))
                val maintValue = when {
                    view.maintenanceLive -> "还剩 ${formatKm(view.maintenanceRemainKm?.coerceAtLeast(0) ?: 0)} km（实时）"
                    view.maintenanceRemainKm != null -> {
                        val remain = view.maintenanceRemainKm
                        if (remain >= 0) "还剩 ${formatKm(remain)} km（下次 ${formatKm(view.maintenanceNextKm ?: 0)} km）"
                        else "已超 ${formatKm(-remain)} km"
                    }
                    else -> "--"
                }
                PosterCarRecordRow(
                    iconRes = R.drawable.ic_poster_shield, iconTint = CarStatusTone.green, iconBg = CarStatusTone.iconBgGreen,
                    title = "保养提醒",
                    value = maintValue,
                    valueMuted = view.maintenanceRemainKm == null && !view.maintenanceLive,
                    pill = if (view.maintenanceLive) null else "设置",
                    onClick = if (view.maintenanceLive) null else ({ editMaintenance = true }),
                )
            }
        }

        Text(
            carStatusFooter(view.updatedAt),
            color = CarStatusTone.inkMuted, fontSize = 8.8.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp),
        )
    }

    if (editTotal) {
        PosterCarNumberDialog(
            title = "设置总里程",
            label = "总里程 (km)",
            initial = data.totalKm.takeIf { it > 0 }?.toString() ?: "",
            onDismiss = { editTotal = false },
            onSave = { text ->
                text.toIntOrNull()?.let { value ->
                    saveData(data.copy(totalKm = value, updatedAt = System.currentTimeMillis()))
                    editTotal = false
                }
            },
        )
    }

    if (editMaintenance) {
        PosterCarNumberDialog(
            title = "设置下次保养里程",
            label = "下次保养里程 (km)",
            initial = data.maintenanceNextKm.takeIf { it > 0 }?.toString() ?: "",
            onDismiss = { editMaintenance = false },
            onSave = { text ->
                text.toIntOrNull()?.let { value ->
                    saveData(data.copy(maintenanceNextKm = value, updatedAt = System.currentTimeMillis()))
                    editMaintenance = false
                }
            },
        )
    }

    if (editTank) {
        PosterCarNumberDialog(
            title = "设置油箱容量",
            label = "油箱容量 (L)",
            initial = data.tankLiters.takeIf { it > 0f }?.let { trimNumber(it) } ?: "",
            decimal = true,
            onDismiss = { editTank = false },
            onSave = { text ->
                text.toFloatOrNull()?.let { value ->
                    saveData(data.copy(tankLiters = value, updatedAt = System.currentTimeMillis()))
                    editTank = false
                }
            },
        )
    }

    if (editRefuel) {
        val latest = data.lastRefuel
        PosterCarRefuelDialog(
            latest = latest,
            defaultOdometer = view.totalKm ?: 0,
            onDismiss = { editRefuel = false },
            onDeleteLatest = if (latest != null) ({
                saveData(data.copy(refuels = data.refuels.drop(1), updatedAt = System.currentTimeMillis()))
                editRefuel = false
            }) else null,
            onSave = { record ->
                val now = System.currentTimeMillis()
                val updated = if (latest != null && latest.copy(
                        date = record.date, grade = record.grade,
                        liters = record.liters, odometerKm = record.odometerKm,
                    ) == latest
                ) data.copy(updatedAt = now)
                else data.copy(refuels = (listOf(record) + data.refuels).take(10), updatedAt = now)
                saveData(updated)
                editRefuel = false
            },
        )
    }
}

/** 页内连接状态条：圆点 + 短文案 + 右侧文字操作（重试 / 去授权 / 去设置）。 */
@Composable
private fun PosterVanBanner(text: String, actions: List<Pair<String, () -> Unit>>) {
    Row(
        Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(34.dp).clip(RoundedCornerShape(17.dp))
            .background(CarStatusTone.warnBg).border(1.dp, CarStatusTone.warnBorder, RoundedCornerShape(17.dp))
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(CarStatusTone.warnDot))
        Text(
            text, color = CarStatusTone.warnText, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        actions.forEach { (label, onClick) ->
            Text(
                label, color = CarStatusTone.accent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = onClick)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun PosterRoundGlassButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(40.dp)
            .posterPressable(onClick = onClick)
            .shadow(8.dp, CircleShape, ambientColor = Color(0x1F1E2C50), spotColor = Color(0x1F1E2C50))
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(CarStatusTone.circleTop, CarStatusTone.circleBottom)))
            .border(1.dp, CarStatusTone.cardBorder, CircleShape),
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
            value, color = if (warn) CarStatusTone.danger else PosterColors.ink, fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

@Composable
private fun PosterCarStat(
    label: String,
    value: String,
    unit: String,
    sub: String,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    showEditIcon: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.height(82.dp)
            .then(if (onClick != null) Modifier.posterPressable(onClick = onClick) else Modifier)
            .shadow(
                8.dp, shape,
                ambientColor = if (editable) Color(0x332A74EC) else Color(0x1A1E2C50),
                spotColor = if (editable) Color(0x332A74EC) else Color(0x1A1E2C50),
            )
            .clip(shape)
            .background(Brush.linearGradient(listOf(CarStatusTone.cardTop, CarStatusTone.cardBottom)))
            .border(1.dp, if (editable) CarStatusTone.editableBorder else CarStatusTone.cardBorder, shape)
            .padding(start = 11.dp, end = 10.dp, top = 8.dp),
    ) {
        Text(
            label, color = CarStatusTone.inkSecondary, fontSize = 8.8.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.padding(top = 1.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                value, color = PosterColors.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp, lineHeight = 20.sp, maxLines = 1,
            )
            Spacer(Modifier.width(2.dp))
            Text(
                unit, color = CarStatusTone.ink, fontSize = 8.5.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                sub, color = if (editable) CarStatusTone.accent else CarStatusTone.inkMuted,
                fontSize = 8.2.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            if (showEditIcon) {
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.Outlined.Edit, contentDescription = null,
                    tint = CarStatusTone.accent, modifier = Modifier.size(9.dp),
                )
            }
        }
    }
}

@Composable
private fun PosterCarRecordRow(
    iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    title: String,
    value: String,
    valueMuted: Boolean = false,
    pill: String? = null,
    pillTint: Color = CarStatusTone.accent,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().height(37.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(24.dp).clip(RoundedCornerShape(9.dp)).background(iconBg), contentAlignment = Alignment.Center) {
            Icon(painter = painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(13.dp))
        }
        Text(title, color = CarStatusTone.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
        Text(
            value, color = if (valueMuted) CarStatusTone.inkSecondary else PosterColors.ink,
            fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.6f, fill = false),
        )
        if (pill != null) {
            Text(
                pill, color = pillTint, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                modifier = Modifier.border(1.dp, pillTint.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

// MARK: - 小弹窗（总里程 / 保养里程 / 油箱容量 / 加油记录）

@Composable
private fun PosterCarDialogScaffold(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0x990C1018)).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp)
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
                        title, color = PosterColors.ink, fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f),
                    )
                    Text(
                        "取消", color = CarStatusTone.inkSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                content()
            }
        }
    }
}

@Composable
private fun PosterCarPrimaryButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.padding(top = 12.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF4B7BF5), CarStatusTone.accent)))
            .posterPressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun PosterCarNumberDialog(
    title: String,
    label: String,
    initial: String,
    onDismiss: () -> Unit,
    decimal: Boolean = false,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    PosterCarDialogScaffold(title = title, onDismiss = onDismiss) {
        Text(
            "仅保存在本机，用于车况展示",
            color = CarStatusTone.inkSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
        if (decimal) {
            CarStatusField(label, text, Modifier.fillMaxWidth()) { text = sanitizeDecimal(it) }
        } else {
            CarStatusField(label, text, Modifier.fillMaxWidth()) { text = sanitizeInt(it) }
        }
        error?.let {
            Text(it, color = Color(0xFFD53B3B), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        }
        PosterCarPrimaryButton("保存") {
            val ok = if (decimal) {
                val v = text.toFloatOrNull()
                if (v == null || v <= 0f) { error = "请输入大于 0 的数字"; false } else true
            } else {
                val v = text.toIntOrNull()
                if (v == null || v < 0) { error = "请输入有效数字"; false } else true
            }
            if (ok) onSave(text.trim())
        }
    }
}

@Composable
private fun PosterCarRefuelDialog(
    latest: CarRefuelRecord?,
    defaultOdometer: Int,
    onDismiss: () -> Unit,
    onDeleteLatest: (() -> Unit)?,
    onSave: (CarRefuelRecord) -> Unit,
) {
    val today = remember { SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date()) }
    var date by remember { mutableStateOf(latest?.date?.takeIf { it.isNotBlank() } ?: today) }
    var grade by remember { mutableStateOf(latest?.grade?.takeIf { it.isNotBlank() } ?: "92#") }
    var liters by remember { mutableStateOf(latest?.liters?.takeIf { it > 0f }?.let { trimNumber(it) } ?: "") }
    var odometer by remember {
        mutableStateOf(
            when {
                latest != null && latest.odometerKm > 0 -> latest.odometerKm.toString()
                defaultOdometer > 0 -> defaultOdometer.toString()
                else -> ""
            }
        )
    }
    var error by remember { mutableStateOf<String?>(null) }
    PosterCarDialogScaffold(title = "记录加油", onDismiss = onDismiss) {
        Text(
            "保存后记为最新一次加油（保留最近 10 条）；填了两次总里程即可计算平均油耗",
            color = CarStatusTone.inkSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, lineHeight = 14.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarStatusField("加油日期 (MM-dd)", date, Modifier.weight(1f), numeric = false, decimalMode = false) {
                    date = it.take(5)
                }
                CarStatusField("油品", grade, Modifier.weight(1f), numeric = false, decimalMode = false) {
                    grade = it.take(6)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarStatusField("加油量 (L)", liters, Modifier.weight(1f)) { liters = sanitizeDecimal(it) }
                CarStatusField("加油时总里程 (km)", odometer, Modifier.weight(1f)) { odometer = sanitizeInt(it) }
            }
        }
        error?.let {
            Text(it, color = Color(0xFFD53B3B), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        }
        if (onDeleteLatest != null) {
            Text(
                "删除上次加油记录", color = CarStatusTone.danger, fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDeleteLatest).padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        PosterCarPrimaryButton("保存") {
            val litersV = liters.toFloatOrNull()
            if (date.isBlank()) {
                error = "请填写加油日期"
                return@PosterCarPrimaryButton
            }
            if (litersV == null || litersV <= 0f) {
                error = "请填写加油量（L）"
                return@PosterCarPrimaryButton
            }
            val odoV = if (odometer.isBlank()) 0 else odometer.toIntOrNull()
            if (odoV == null || odoV < 0) {
                error = "总里程需为数字"
                return@PosterCarPrimaryButton
            }
            onSave(CarRefuelRecord(date.trim(), grade.trim().ifBlank { "—" }, litersV, odoV))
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
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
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
