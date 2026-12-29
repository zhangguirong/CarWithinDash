package com.example.carwithin

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.util.Log
import android.util.Rational
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.ViewConfiguration
import kotlin.math.abs
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.os.Build
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import android.os.Bundle
import android.os.IBinder
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.remember
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import com.example.carwithin.ui.theme.CarWithinTheme
import com.example.carwithin.ui.theme.isAppDarkTheme
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.graphics.Color as UiColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Keep supported brands and their presets in the order used by the iOS output menu.
private val instrumentBrands = listOf(
    "三阳" to listOf(InstrumentModel.SYM_HUSKY_150, InstrumentModel.SYM_HUSKY_300, InstrumentModel.SYM_JIUMEI, InstrumentModel.SYM_HUSKY_300_26, InstrumentModel.SYM_HUSKY_150_26, InstrumentModel.SYM_CRUISYM_250, InstrumentModel.SYM_CRUISYM_400, InstrumentModel.SYM_FIDDLE_5, InstrumentModel.SYM_DRG_250_26),
    "九号" to listOf(InstrumentModel.NINEBOT_JPEG, InstrumentModel.NINEBOT_FIVE, InstrumentModel.NINEBOT_SEVEN),
    "台铃" to listOf(InstrumentModel.TAILING, InstrumentModel.TAILING_SEVEN),
    "极核" to listOf(InstrumentModel.ZEEHO, InstrumentModel.ZEEHO_AE5I, InstrumentModel.ZEEHO_SEPLUS, InstrumentModel.ZEEHO_AE2, InstrumentModel.ZEEHO_AE4I, InstrumentModel.ZEEHO_AE6, InstrumentModel.ZEEHO_AE3),
    "春风" to listOf(InstrumentModel.CFMOTO_5, InstrumentModel.CFMOTO_62, InstrumentModel.CFMOTO_700MT,
        InstrumentModel.CFMOTO_800MT, InstrumentModel.CFMOTO_800MTX, InstrumentModel.CFMOTO_675SRR, InstrumentModel.CFMOTO_500SR,
        InstrumentModel.CFMOTO_450MT, InstrumentModel.CFMOTO_450NK, InstrumentModel.CFMOTO_675NK, InstrumentModel.CFMOTO_800NK_ADVANCED),
    "本田" to listOf(InstrumentModel.HONDA_NS150LA, InstrumentModel.HONDA_NS125LA, InstrumentModel.HONDA_NS150GX, InstrumentModel.HONDA_NWG150, InstrumentModel.HONDA_NWZ150, InstrumentModel.HONDA_NWF150, InstrumentModel.WUYANG_NWT150_PRO_2025),
    "光阳" to listOf(InstrumentModel.KYMCO_H150),
    "小牛" to listOf(InstrumentModel.NIU_NX_PRO),
    "力刻" to listOf(InstrumentModel.LIKEMOTO),
    "赛科龙" to listOf(InstrumentModel.ZONGSHEN_RT150E, InstrumentModel.ZONGSHEN_RT250, InstrumentModel.ZONGSHEN_RC401),
    "贝纳利" to listOf(InstrumentModel.BENELLI_TRK, InstrumentModel.BENELLI_552X_2024,
        InstrumentModel.BENELLI_552X_2024_TEST2, InstrumentModel.BENELLI_552X_2025, InstrumentModel.BENELLI_552X_2026),
    "高金" to listOf(InstrumentModel.GAOKIN_STORR500),
    "无极" to listOf(InstrumentModel.VOGE_250RR, InstrumentModel.VOGE_DS625X_2026, InstrumentModel.VOGE_DS800X, InstrumentModel.VOGE_SR150C, InstrumentModel.VOGE_SR250GT),
    "升仕" to listOf(InstrumentModel.ZONTES_150D, InstrumentModel.ZONTES_368E, InstrumentModel.ZONTES_368G, InstrumentModel.ZONTES_703RR),
    "豪爵" to listOf(InstrumentModel.HAOJUE_UFR150_VVL),
    "钱江" to listOf(InstrumentModel.QJ_SRT550, InstrumentModel.QJ_SAISA_450, InstrumentModel.QJ_SAISA_550_ES, InstrumentModel.QJ_SAI_600_RS, InstrumentModel.QJ_XIAO_600_2024),
    "首驱" to listOf(InstrumentModel.SHOUQU_43, InstrumentModel.SHOUQU_FIVE, InstrumentModel.SHOUQU_FIVE_JPEG, InstrumentModel.SHOUQU_62),
    "张雪" to listOf(InstrumentModel.ZXMOTO_820R, InstrumentModel.ZXMOTO_500RR_2025, InstrumentModel.ZXMOTO_500RR_2026),
    "凯越" to listOf(InstrumentModel.KOVE_625X, InstrumentModel.KOVE_450RR_MAN_ISLAND_1, InstrumentModel.KOVE_450R_2024, InstrumentModel.KOVE_450RR_MAN_ISLAND_2, InstrumentModel.KOVE_450RR_HP, InstrumentModel.KOVE_450R, InstrumentModel.KOVE_450_RALLY, InstrumentModel.KOVE_800X, InstrumentModel.KOVE_800X_HARD, InstrumentModel.KOVE_800X_TRAVEL_2023),
    "摩托莫里尼" to listOf(InstrumentModel.MORINI_XCAPE_1200),
    "凯威" to listOf(InstrumentModel.KAIWEI_T502X),
)

private data class DashboardVehicle(
    val brand: String = "",
    val model: String = "",
    val color: String = "",
    val year: String = "",
)

class MainActivity : ComponentActivity() {
    private var projection by mutableStateOf<ProjectionService?>(null)
    private var wifiPermissionDenied by mutableStateOf(false)
    private var apRequest by mutableStateOf(0)
    private var bound = false
    private var resumed by mutableStateOf(false)
    private var floatingPreview by mutableStateOf(false)
    private var honorAdapterNeedsHost by mutableStateOf(false)
    private val navigationPreferences by lazy { getSharedPreferences("android_navigation", MODE_PRIVATE) }
    private var fullAmapEnabled by mutableStateOf(false)
    /** 本次会话按「纯地图模式」启动（首页快捷按钮，不改「高德完整地图」开关）；会话结束后清除。 */
    private var mapSessionFullAmap by mutableStateOf(false)
    private var amapFeedback by mutableStateOf<String?>(null)
    private var amapRequest = 0
    private var unrestricted by mutableStateOf(true)
    /** 全局首页主题；暗黑风格时整个 App（含系统状态栏/导航栏与原生弹窗）均为深色。 */
    private var homeTheme by mutableStateOf(HomeTheme.CLASSIC)
    /** onResume 递增，触发首页「后台保持」下宿主/自身省电策略状态重新查询。 */
    private var immersiveFullscreen by mutableStateOf(false)
    private var cutoutModeBeforeImmersive: Int? = null
    private var batteryRefresh by mutableStateOf(0)
    private var autoPipEnabled = true
    /** 启动车联宿主会立刻把本页切到后台：仅抑制那次离开触发的自动画中画（用时间戳，不能依赖会被 onPause 清掉的 Handler 回调）。 */
    private var suppressAutoPiPUntil = 0L
    /** onUserLeaveHint 与 onPause 兜底同一次离开只请求一次，避免重复进入 PiP。 */
    private var lastAutoPiPRequestAt = 0L
    /** 启动车联宿主后，等首帧就绪自动把 CarWithin 切回前台（不需要用户手动从宿主返回）。 */
    private var returnToCarWithinOnPicture = false
    /** 上一次通过 armEnterPipFlag 给系统置位的时间（3s 内不重复）。 */
    private var lastPipArmAt = 0L
    /** API 31+：已通过 setPictureInPictureParams(autoEnterEnabled=true) 交给系统自动进入画中画。 */
    private var autoEnterPipArmed = false
    /** 仅用于模拟器（无可用 CarLife 画面源）验证 API 31+ auto-enter 的调试开关；正常构建必须为 false。 */
    private val pipDebugForce = false
    /** 网络恢复/切网时若 App 在前台且未投屏，立即补传日志队列，不必等下次冷启动。 */
    private val telemetryNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { requestTelemetryFlushIfIdle() }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) requestTelemetryFlushIfIdle()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Log.i("CarWithinPip", "onNewIntent (reused instance, launchMode=singleTask)")
    }

    /** 启动宿主后首帧已就绪：把本任务带回到前台（宿主继续留在后台推流）。 */
    private fun bringSelfToFront() {
        val moved = runCatching {
            getSystemService(ActivityManager::class.java)?.moveTaskToFront(taskId, 0)
        }.isSuccess
        Log.i("CarWithinPip", "bringSelfToFront moveTaskToFront=$moved")
        if (moved) return
        runCatching {
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }.onFailure { Log.w("CarWithinPip", "bringSelfToFront fallback failed", it) }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        floatingPreview = isInPictureInPictureMode
        Log.i("CarWithinPip", "onPictureInPictureModeChanged inPip=$isInPictureInPictureMode")
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        requestAutoPiP("onUserLeaveHint")
    }

    /**
     * 离开本页时自动进入画中画。
     * 部分 ROM（如 EMUI 9）在切到桌面/手势返回时不会调用 onUserLeaveHint，因此 onPause 也做兜底；
     * 两者共用同一套判断，并用时间戳保证同一次离开只请求一次。
     */
    private fun requestAutoPiP(source: String) {
        val now = android.os.SystemClock.elapsedRealtime()
        val live = projection?.state?.value
        Log.i("CarWithinPip", "$source auto=$autoPipEnabled suppress=${suppressAutoPiPUntil - now} projection=${projection != null} carLife=${live?.carLifeRunning} pictureReady=${live?.pictureReady} pipFeature=${packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)} inPip=$isInPictureInPictureMode")
        if (!autoPipEnabled) return
        if (now < suppressAutoPiPUntil) {
            Log.i("CarWithinPip", "skip: suppressed ${suppressAutoPiPUntil - now}ms")
            return
        }
        if (now - lastAutoPiPRequestAt in 0 until 1500) {
            Log.i("CarWithinPip", "skip: already requested ${now - lastAutoPiPRequestAt}ms ago")
            return
        }
        if (Build.VERSION.SDK_INT >= 31 && autoEnterPipArmed) {
            // Android 12+：系统按 autoEnterEnabled 自动平滑进入画中画，不再主动调用。
            Log.i("CarWithinPip", "skip: API31+ auto-enter armed, system handles PiP")
            return
        }
        val current = live ?: run {
            Log.i("CarWithinPip", "skip: no projection state")
            return
        }
        if (!current.carLifeRunning || !current.pictureReady) {
            Log.i("CarWithinPip", "skip: carLife=${current.carLifeRunning} pictureReady=${current.pictureReady}")
            return
        }
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) || isInPictureInPictureMode) return
        lastAutoPiPRequestAt = now
        runCatching { openFloatingWindow(current) }
            .onFailure {
                Log.w("CarWithinPip", "auto PiP failed", it)
                projection?.record("自动画中画失败：${it.message ?: it}")
            }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Re-hide bars after a dialog, notification shade, or PiP return gives the window focus back.
        if (hasFocus && immersiveFullscreen) applyImmersiveWindow(true)
        if (hasFocus) applySystemBarsAppearance(effectiveAppDark(homeTheme, systemDarkMode()))
    }

    private fun updateImmersiveFullscreen(enabled: Boolean) {
        if (immersiveFullscreen == enabled) return
        immersiveFullscreen = enabled
        applyImmersiveWindow(enabled)
    }

    private fun applyImmersiveWindow(enabled: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (cutoutModeBeforeImmersive == null) cutoutModeBeforeImmersive = window.attributes.layoutInDisplayCutoutMode
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                if (window.attributes.layoutInDisplayCutoutMode != mode) {
                    window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = mode }
                }
            }
            // Sticky immersive: edge swipe transiently reveals bars, then they auto-hide.
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller.show(WindowInsetsCompat.Type.systemBars())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                cutoutModeBeforeImmersive?.let { mode ->
                    window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = mode }
                }
            }
            cutoutModeBeforeImmersive = null
        }
    }
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            projection = (binder as ProjectionService.LocalBinder).service
            if (resumed) projection?.resumeAntBattery()
            requestTelemetryFlushIfIdle()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            projection = null
        }
    }
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasWifiPermission()) {
            wifiPermissionDenied = false
            projection?.scan()
        } else {
            projection?.record("请授予附近 Wi-Fi 设备或精确位置权限，然后重新扫描")
            wifiPermissionDenied = true
        }
    }
    private val instrumentHotspotPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        apRequest++
    }
    private val thinkerRidePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (ThinkerRideBle.hasPermissions(this, scan = true)) projection?.scanThinkerRide()
        else android.widget.Toast.makeText(this, "请允许仪表蓝牙扫描权限", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun scanThinkerRide() {
        val missing = ThinkerRideBle.permissions(scan = true).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) projection?.scanThinkerRide() else thinkerRidePermissions.launch(missing.toTypedArray())
    }
    private var pendingEasyConnBleConnect: EasyConnBleLink.Device? = null
    private var pendingEasyConnBleShowAll = false
    private val easyConnBlePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val connectTarget = pendingEasyConnBleConnect
        val showAll = pendingEasyConnBleShowAll
        pendingEasyConnBleConnect = null
        pendingEasyConnBleShowAll = false
        if (connectTarget != null) {
            if (EasyConnBleLink.hasPermissions(this, scan = false)) projection?.connectEasyConnBle(connectTarget)
            else android.widget.Toast.makeText(this, "请允许蓝牙与附近 Wi-Fi 设备权限", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            if (EasyConnBleLink.hasPermissions(this, scan = true)) projection?.scanEasyConnBle(showAll)
            else android.widget.Toast.makeText(this, "请允许蓝牙与附近 Wi-Fi 设备权限", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun scanEasyConnBle(showAll: Boolean = false) {
        val missing = EasyConnBleLink.permissions(scan = true).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) projection?.scanEasyConnBle(showAll) else {
            pendingEasyConnBleConnect = null
            pendingEasyConnBleShowAll = showAll
            easyConnBlePermissions.launch(missing.toTypedArray())
        }
    }

    private fun connectEasyConnBle(device: EasyConnBleLink.Device) {
        val missing = EasyConnBleLink.permissions(scan = false).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) projection?.connectEasyConnBle(device) else {
            pendingEasyConnBleConnect = device
            pendingEasyConnBleShowAll = false
            easyConnBlePermissions.launch(missing.toTypedArray())
        }
    }
    private var pendingVehicleScan = false
    private var restoreBatteryAfterPermission = false
    private fun performBatteryScan() {
        val service = projection ?: return
        if (!restoreBatteryAfterPermission || !service.resumeRememberedBattery()) service.findBatteryDevices()
    }
    private val batteryPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (NinebotVehicleBle.permissions(true).all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED })
            performBatteryScan()
    }

    private fun requestBatteryScan(restore: Boolean = false) {
        restoreBatteryAfterPermission = restore
        val missing = NinebotVehicleBle.permissions(true).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) performBatteryScan() else batteryPermissions.launch(missing.toTypedArray())
    }
    private var pendingVehiclePair: NinebotVehicle? = null
    private val vehiclePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val scan = pendingVehicleScan
        val pair = pendingVehiclePair
        pendingVehicleScan = false
        pendingVehiclePair = null
        if (NinebotVehicleBle.permissions(scan).all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            if (scan) projection?.vehicleBle?.scan()
            else if (pair != null) projection?.vehicleBle?.pair(pair)
        } else {
            projection?.record("请在应用权限中允许九号车辆蓝牙访问")
            android.widget.Toast.makeText(this, "请允许九号车辆蓝牙权限", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestVehicleAccess(vehicle: NinebotVehicle? = null) {
        val scan = vehicle == null
        val missing = NinebotVehicleBle.permissions(scan).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) {
            if (vehicle == null) projection?.vehicleBle?.scan() else projection?.vehicleBle?.pair(vehicle)
        } else {
            pendingVehicleScan = scan
            pendingVehiclePair = vehicle
            vehiclePermissions.launch(missing.toTypedArray())
        }
    }

    private val hostPreferences by lazy { getPreferences(MODE_PRIVATE) }
    private var preferredHost by mutableStateOf<LocalCarLifeHost?>(null)
    private var installedHosts by mutableStateOf(emptyList<LocalCarLifeHost>())
    private val selectedHost: LocalCarLifeHost?
        get() = LocalCarLifeHost.resolve(preferredHost, installedHosts)

    /** 经典卡片随系统深浅切换；暗黑风格强制全 App 深色；车辆海报保持浅色。 */
    private fun systemDarkMode(): Boolean =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    private fun effectiveAppDark(theme: HomeTheme, systemDark: Boolean): Boolean =
        theme == HomeTheme.DARK || (theme == HomeTheme.CLASSIC && systemDark)

    override fun onCreate(savedInstanceState: Bundle?) {
        homeTheme = HomeThemeStore.current(this)
        setTheme(if (effectiveAppDark(homeTheme, systemDarkMode())) R.style.Theme_CarWithin_Dark else R.style.Theme_CarWithin)
        super.onCreate(savedInstanceState)
        Telemetry.install(this)
        Telemetry.flushAsync(this)
        runCatching {
            getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(telemetryNetworkCallback)
        }
        fullAmapEnabled = Build.VERSION.SDK_INT >= 29 && navigationPreferences.getBoolean("full_amap", false)
        autoPipEnabled = dashboardPrefs().getBoolean("auto_pip", true)
        // 手动边到边：避免 enableEdgeToEdge() 在运行时按浅色主题属性重置系统栏图标明暗（Android 9 真机复现黑图标）
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applySystemBarsAppearance(effectiveAppDark(homeTheme, systemDarkMode()))
        val savedHost = hostPreferences.getString("carlife_host", null)
        preferredHost = LocalCarLifeHost.entries.firstOrNull { it.name == savedHost }
        bound = bindService(Intent(this, ProjectionService::class.java), connection, Context.BIND_AUTO_CREATE)
        setContent {
            val dark = effectiveAppDark(homeTheme, isSystemInDarkTheme())
            DisposableEffect(dark) {
                applySystemBarsAppearance(dark)
                onDispose { }
            }
            CarWithinTheme(darkTheme = dark) { Interface() }
        }
    }

    /** 暗黑风格下把系统状态栏/导航栏图标改为浅色，避免在深色背景上看不清。 */
    private fun applySystemBarsAppearance(dark: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        // Android 9/10 等旧版本上显式同步 decorView 标志，避免系统栏图标仍为黑色
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val decor = window.decorView
            val lightFlag = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
            var flags = decor.systemUiVisibility
            flags = if (dark) flags and lightFlag.inv() else flags or lightFlag
            decor.systemUiVisibility = flags
        }
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }

    override fun onResume() {
        super.onResume()
        applySystemBarsAppearance(effectiveAppDark(homeTheme, systemDarkMode()))
        resumed = true
        // 已回到本页说明「启动车联宿主导致的离开」结束，之后切后台恢复正常自动画中画。
        suppressAutoPiPUntil = 0L
        lastAutoPiPRequestAt = 0L
        returnToCarWithinOnPicture = false
        Log.i("CarWithinPip", "onResume")
        projection?.resumeAntBattery()
        requestTelemetryFlushIfIdle()
        unrestricted = isUnrestricted()
        batteryRefresh++
        installedHosts = LocalCarLifeHost.installed(this)
        honorAdapterNeedsHost = LocalCarLifeHost.honorAdapterNeedsSeparateHost { name ->
            runCatching { packageManager.getPackageInfo(name, 0) }.isSuccess
        }
        scheduleArmEnterPipFlag()
    }

    /** 延迟置位：刚退出画中画/恢复前台时窗口尚未稳定，立即启动空壳可能不会触发系统置位。 */
    private fun scheduleArmEnterPipFlag(delayMs: Long = 400) {
        runCatching { window?.decorView?.postDelayed({ if (resumed) armEnterPipFlag() }, delayMs) }
    }

    private fun startLocalCarLife(service: ProjectionService, mapMode: Boolean = false) {
        val live = service.state.value
        if (live.model == InstrumentModel.LIKEMOTO && !live.connected && !live.connecting && hasWifiPermission() &&
            service.connectRememberedPeer(launchWhenReady = true)) {
            if (mapMode) mapSessionFullAmap = true
            return
        }
        launchLocalCarLife(service, mapMode)
    }

    private fun launchLocalCarLife(service: ProjectionService, mapMode: Boolean = false) {
        mapSessionFullAmap = mapMode
        val host = selectedHost
        amapRequest++
        amapFeedback = null
        if (!service.startCarLife(withInstrument = true, canReconnect = hasWifiPermission(), host = host, sessionFullMap = mapMode)) {
            mapSessionFullAmap = false
            return
        }
        val wantFullMap = fullAmapEnabled || mapMode
        service.setFullAmapPending(wantFullMap)
        if (wantFullMap && !unrestricted) service.record("省电策略未设为无限制，锁屏后 CarLife 会断流")
        if (host == LocalCarLifeHost.XIAOMI && wantFullMap) warmUpAmapForXiaomi()
        if (host == null) service.record("请手动打开系统车联组件或独立百度 CarLife+")
        else {
            // 启动车联组件会把本 App 切到后台，这次离开不应自动进入画中画悬浮窗。
            // 用截止时间而不是 postDelayed：宿主启动后本页 onPause 会清空 barHandler 的回调，
            // 旧实现的 suppress 标志因此永远为 true，之后手动切后台再也无法自动进入画中画。
            suppressAutoPiPUntil = android.os.SystemClock.elapsedRealtime() + 4000
            // 宿主启动后等 CarLife 首帧就绪，自动把 CarWithin 切回前台。
            returnToCarWithinOnPicture = true
            host.launch(this, service::record)
        }
    }

    private val barHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendingBar: Runnable? = null
    private var pendingCode = 0

    private val heldBarKeys = mutableSetOf<Int>()

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean =
        heldBarKeys.remove(keyCode) || super.onKeyUp(keyCode,event)

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        val service = projection
        val live = service?.state?.value
        val plus = event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP
        val volume = plus || event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN
        if (!volume || !resumed || service == null || live == null || !live.pictureReady ||
            !live.outputRunning || live.testPattern || !service.inputEnabled("volume_keys"))
            return super.onKeyDown(keyCode,event)
        val single = service.mapped(if (plus) BarGesture.PLUS else BarGesture.MINUS)
        val double = service.mapped(if (plus) BarGesture.DOUBLE_PLUS else BarGesture.DOUBLE_MINUS)
        if (single == HandlebarAction.NONE && double == HandlebarAction.NONE) return super.onKeyDown(keyCode,event)
        heldBarKeys.add(keyCode)
        if (event.repeatCount > 0) return true
        pendingBar?.let { last ->
            barHandler.removeCallbacks(last)
            pendingBar = null
            if (pendingCode == event.keyCode) {
                service.sendKey(double)
                return true
            }
            last.run()
        }
        if (double == HandlebarAction.NONE) service.sendKey(single)
        else {
            pendingCode = event.keyCode
            pendingBar = Runnable {
                pendingBar = null
                val now = service.state.value
                if (resumed && now.outputRunning && now.outputStartedMs == live.outputStartedMs &&
                    service.inputEnabled("volume_keys")) service.sendKey(single)
            }.also { barHandler.postDelayed(it, 300) }
        }
        return true
    }

    /** 投屏进行中不发网络请求（沿用日志上报设计约束）；否则立即补传离线积压队列。 */
    private fun flushTelemetryIfIdle() {
        val current = projection?.state?.value ?: return
        if (current.carLifeRunning || current.outputRunning) return
        Telemetry.flushAsync(this)
    }

    private fun requestTelemetryFlushIfIdle() {
        runOnUiThread { if (resumed) flushTelemetryIfIdle() }
    }

    /**
     * 让系统把本 Activity 标记为 supportsEnterPipOnTaskSwitch（Android 9 允许在 onPause 进入画中画的前提）。
     * 把本任务再 bringToFront 一次：任务已在前台，界面不变，但系统走 moveTaskToFrontLocked 时会把当前
     * 顶层 Activity（就是本页）标记为该标志。EMUI 9 手势回桌面不回调 onUserLeaveHint、也不置这个标志，
     * 不提前置位时 onPause 里 enterPictureInPictureMode 会被系统拒绝（返回 false）。
     * 仅在投屏已出画面时执行，3 秒内最多一次。
     */
    private fun armEnterPipFlag() {
        if (!autoPipEnabled) return
        val live = projection?.state?.value ?: return
        if (!pipDebugForce && (!live.carLifeRunning || !live.pictureReady)) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        if (isInPictureInPictureMode) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastPipArmAt < 3000) return
        lastPipArmAt = now
        if (Build.VERSION.SDK_INT >= 31) {
            // Android 12+：注册 setAutoEnterEnabled(true)，由系统负责离开时的平滑画中画过渡。
            applyAutoEnterPipParams()
            return
        }
        val moved = runCatching {
            getSystemService(ActivityManager::class.java)?.moveTaskToFront(taskId, ActivityManager.MOVE_TASK_NO_USER_ACTION)
        }.isSuccess
        Log.i("CarWithinPip", "armEnterPipFlag via moveTaskToFront moved=$moved")
    }

    /** Android 12+（API 31）：设置 autoEnterEnabled，离开 App 时由系统自动进入画中画（手势过渡更平滑）。 */
    @android.annotation.TargetApi(31)
    private fun applyAutoEnterPipParams() {
        if (Build.VERSION.SDK_INT < 31) return
        val live = projection?.state?.value
        val ready = live != null && live.carLifeRunning && live.pictureReady
        val enabled = autoPipEnabled && (pipDebugForce || ready) &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) && !isInPictureInPictureMode
        val builder = PictureInPictureParams.Builder()
        if (live != null && live.width > 0 && live.height > 0) {
            val ratio = (live.width.toFloat() / live.height.coerceAtLeast(1)).coerceIn(0.5f, 2.3f)
            builder.setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
        }
        builder.setAutoEnterEnabled(enabled)
        builder.setSeamlessResizeEnabled(enabled)
        runCatching { setPictureInPictureParams(builder.build()) }
            .onSuccess {
                autoEnterPipArmed = enabled
                Log.i("CarWithinPip", "applyAutoEnterPipParams enabled=$enabled")
            }
            .onFailure { Log.w("CarWithinPip", "applyAutoEnterPipParams failed", it) }
    }

    override fun onPause() {
        // 在 super.onPause() 前兜底：EMUI 9 等 ROM 切桌面时不一定回调 onUserLeaveHint。
        requestAutoPiP("onPause")
        heldBarKeys.clear()
        barHandler.removeCallbacksAndMessages(null)
        pendingBar = null
        resumed = false
        super.onPause()
    }

    private enum class Page { HOME, SETTINGS, OUTPUT, VEHICLES, VEHICLE_NAME, BATTERY, BATTERY_DEVICE, BATTERY_SUPPORT, BATTERY_CARD, BATTERY_FIELDS, BATTERY_RECORDS, BATTERY_DETAILS, SOUND, ABOUT, HISTORY, DIAGNOSTICS, COFFEE, THANKS, SUPPORT_INFO, FULLSCREEN }
    private enum class Tab { HOME, WIFI, SETTINGS }

    @Composable
    private fun Interface() {
        var page by rememberSaveable { mutableStateOf(Page.HOME) }
        var pairingParent by rememberSaveable { mutableStateOf(Page.SETTINGS) }
        fun showPairing() {
            pairingParent = page
            page = Page.VEHICLES
        }
        var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
        var outputParent by rememberSaveable { mutableStateOf(Page.HOME) }
        var vehicleProfile by remember { mutableStateOf(loadDashboardVehicle()) }
        var editingDashboardVehicle by remember { mutableStateOf(false) }
        var catalogSelection by remember { mutableStateOf(VehicleCatalogSelectionStore.selection(this@MainActivity)) }
        var showCatalogPicker by remember { mutableStateOf(false) }
        var showThemePicker by remember { mutableStateOf(false) }
        var posterDiagVisible by remember { mutableStateOf(false) }
        var posterBusy by remember { mutableStateOf(false) }
        var posterMapBusy by remember { mutableStateOf(false) }
        var posterToast by remember { mutableStateOf<String?>(null) }
        var posterShareBitmap by remember { mutableStateOf<Bitmap?>(null) }
        var posterLiveHidden by remember { mutableStateOf(false) }
        var posterCarStatusVisible by remember { mutableStateOf(false) }
        var vanSettingsOpen by remember { mutableStateOf(false) }
        var castStartedAt by remember { mutableStateOf(0L) }
        val uiScope = rememberCoroutineScope()
        val heroBitmap by produceState<ImageBitmap?>(initialValue = null, catalogSelection?.imagePath) {
            val selection = catalogSelection
            value = withContext(Dispatchers.IO) {
                selection?.let {
                    VehicleCatalogService.heroBitmap(this@MainActivity.applicationContext, it.imagePath)
                }?.asImageBitmap()
            }
        }
        var autoPip by remember { mutableStateOf(autoPipEnabled) }
        var coffeeFromSettings by rememberSaveable { mutableStateOf(false) }
        var supportRoot by rememberSaveable { mutableStateOf(Page.COFFEE) }
        fun showOutput(parent: Page) {
            outputParent = parent
            page = Page.OUTPUT
            tab = Tab.SETTINGS
        }
        fun depth(destination: Page) = when (destination) {
            Page.HOME -> 0
            Page.OUTPUT -> if (outputParent == Page.SETTINGS) 2 else 1
            Page.SETTINGS, Page.FULLSCREEN -> 1
            Page.ABOUT, Page.DIAGNOSTICS, Page.VEHICLES, Page.VEHICLE_NAME, Page.BATTERY, Page.SOUND -> 2
            Page.COFFEE, Page.THANKS -> (if (supportRoot == Page.THANKS) 3 else 2) + if (destination == supportRoot) 0 else 1
            Page.BATTERY_DEVICE, Page.BATTERY_SUPPORT, Page.BATTERY_CARD, Page.BATTERY_RECORDS, Page.BATTERY_DETAILS, Page.HISTORY -> 3
            Page.BATTERY_FIELDS -> 4
            Page.SUPPORT_INFO -> if (supportRoot == Page.COFFEE) 3 else 5
        }
        var checking by remember { mutableStateOf(false) }
        var tryingMirror by remember { mutableStateOf(false) }
        var fullscreenMenuOpen by remember { mutableStateOf(false) }
        // 0 = drawer fully hidden, 1 = fully open. Dragging snaps this value so the drawer follows the finger;
        // releasing animates it to the nearest settled state.
        val fullscreenDrawerProgress = remember { Animatable(0f) }
        val fullscreenDrawerScope = rememberCoroutineScope()
        fun setFullscreenMenuOpen(open: Boolean, animate: Boolean = true) {
            fullscreenMenuOpen = open
            fullscreenDrawerScope.launch {
                if (animate) {
                    fullscreenDrawerProgress.animateTo(
                        if (open) 1f else 0f,
                        tween(if (open) 220 else 180, easing = FastOutSlowInEasing),
                    )
                } else {
                    fullscreenDrawerProgress.snapTo(if (open) 1f else 0f)
                }
            }
        }
        var fullscreenMenuHint by remember { mutableStateOf(false) }
        var result by remember { mutableStateOf<UpdateResult?>(null) }
        var releaseDetails by remember { mutableStateOf<AndroidReleaseDetails?>(null) }
        var downloadingUpdate by remember { mutableStateOf<Pair<AndroidUpdates.Update, Boolean>?>(null) }
        var loadingRelease by remember { mutableStateOf<AndroidUpdates.Release?>(null) }
        var releaseError by remember { mutableStateOf<String?>(null) }
        val service = projection
        val state = service?.state?.collectAsState()?.value ?: ProjectionState()
        val posterIp by produceState<String?>(initialValue = null, state.connected, state.hotspot, resumed, homeTheme) {
            value = withContext(Dispatchers.IO) { posterLocalIPv4(this@MainActivity) }
        }
        val posterSsid by produceState<String?>(initialValue = null, state.hotspot?.ssid, state.connected, posterIp, resumed, homeTheme) {
            value = withContext(Dispatchers.IO) {
                state.hotspot?.ssid ?: this@MainActivity.wifiSnapshot(service).first
            }
        }
        var posterBtNames by remember { mutableStateOf(emptySet<String>()) }
        LaunchedEffect(resumed, homeTheme) {
            while (true) {
                posterBtNames = withContext(Dispatchers.IO) { posterConnectedBluetoothNames(this@MainActivity) }
                delay(3000)
            }
        }
        val posterBtName = state.thinkerRideDevice?.name ?: state.easyConnBleDevice?.name
        val posterBtOn = posterBluetoothConnected(posterBtName, posterBtNames)
        LaunchedEffect(state.carLifeRunning) {
            if (!state.carLifeRunning) {
                posterLiveHidden = false
                mapSessionFullAmap = false
            }
            if (state.carLifeRunning) {
                if (castStartedAt == 0L) castStartedAt = System.currentTimeMillis()
            } else {
                castStartedAt = 0L
            }
        }
        LaunchedEffect(posterToast) {
            val message = posterToast ?: return@LaunchedEffect
            delay(2600)
            if (posterToast == message) posterToast = null
        }
        fun posterTryLaunch(target: ProjectionService?, mapMode: Boolean) {
            if (posterBusy || posterMapBusy) return
            if (mapMode) posterMapBusy = true else posterBusy = true
            uiScope.launch {
                val failure = withContext(Dispatchers.IO) { posterLaunchFailure(this@MainActivity, selectedHost != null) }
                if (mapMode) posterMapBusy = false else posterBusy = false
                val live = target?.state?.value
                if (failure != null) posterToast = failure
                else if (target != null && live != null && !live.carLifeRunning && !live.connecting && !live.pendingCarLifeStart) {
                    startLocalCarLife(target, mapMode)
                }
            }
        }
        fun posterLaunchClick() {
            val live = service?.state?.value ?: state
            if (live.connecting || live.pendingCarLifeStart || live.carLifeRunning) service?.stopCarLife()
            else posterTryLaunch(service, mapMode = false)
        }
        // 观测宿主在后台时链路状态（切回 CarWithin 后宿主进入后台，看 carLifeRunning/pictureReady 是否保持）。
        LaunchedEffect(state.carLifeRunning, state.pictureReady) {
            Log.i("CarWithinHost", "state carLife=${state.carLifeRunning} pictureReady=${state.pictureReady} resumed=$resumed")
        }
        LaunchedEffect(state.carLifeRunning, state.pictureReady, resumed) {
            if (resumed && state.carLifeRunning && state.pictureReady) scheduleArmEnterPipFlag()
            if (!resumed && returnToCarWithinOnPicture && state.carLifeRunning && state.pictureReady) {
                returnToCarWithinOnPicture = false
                Log.i("CarWithinHost", "CarLife 首帧就绪，自动切回 CarWithin")
                service?.record("CarLife 画面已出，自动切回 CarWithin（宿主保留在后台）")
                bringSelfToFront()
            }
            if (!state.carLifeRunning) returnToCarWithinOnPicture = false
        }
        val pageState = rememberSaveableStateHolder()
        LaunchedEffect(resumed, state.pictureReady, state.fullAmapPending) {
            if (resumed && state.pictureReady && state.fullAmapPending && service != null) {
                // The car host can still bring its default navigation to the front after the first video frame.
                delay(2_500)
                // Clearing the effect key before the display retries finish cancels this coroutine.
                openFullAmap(service, state.width, state.height)
                service.setFullAmapPending(false)
            }
        }
        LaunchedEffect(service, resumed, state.pendingCarLifeStart, state.connected) {
            if (service != null && resumed && state.pendingCarLifeStart && state.connected && !state.carLifeRunning) {
                launchLocalCarLife(service)
            }
        }
        val idle = service != null && !state.carLifeRunning && !state.outputRunning && !state.connecting
        fun check(manual: Boolean) {
            if (checking || downloadingUpdate != null || loadingRelease != null) return
            val currentSession = projection?.state?.value
            if (currentSession?.let { it.carLifeRunning || it.outputRunning || it.connecting } == true) {
                if (manual) result = UpdateResult("请先停止投屏", "结束连接或投屏后再检查更新。")
                return
            }
            checking = true
            lifecycleScope.launch {
                var notice: AndroidReleaseDetails? = null
                var listing: SharedApk? = null
                fun canShow(): Boolean {
                    val live = projection?.state?.value ?: return false
                    return resumed && !live.carLifeRunning && !live.outputRunning && !live.connecting &&
                        result == null && releaseDetails === notice && page == (if (manual) Page.ABOUT else Page.HOME)
                }
                fun showMirror(apk: SharedApk) {
                    if (!canShow() || (!manual && !apk.shouldNotify(BuildConfig.VERSION_CODE,
                            AndroidUpdates.isIgnored(this@MainActivity, apk.build)))) return
                    releaseError = null
                    notice = AndroidReleaseDetails(null, automatic = !manual, listing = apk)
                    releaseDetails = notice
                }
                try {
                    val update = checkWithMirror(onFallback = { tryingMirror = true }) { apk ->
                        listing = apk
                        if (manual) showMirror(apk)
                    }
                    AndroidUpdates.markChecked(this@MainActivity)
                    val current = projection?.state?.value
                    val stillIdle = current != null && !current.carLifeRunning && !current.outputRunning && !current.connecting
                    if (manual || (resumed && stillIdle && tab == Tab.HOME &&
                            releaseDetails == null && result == null && update != null &&
                            update.build > BuildConfig.VERSION_CODE && update.minSdk <= Build.VERSION.SDK_INT &&
                            !AndroidUpdates.isIgnored(this@MainActivity, update.build))) {
                        if (update == null) {
                            releaseDetails = null
                            result = UpdateResult("尚无 Android 发布", "公开发布后，可在这里查看版本与下载入口。")
                        } else {
                            releaseError = null
                            releaseDetails = AndroidReleaseDetails(update.release, update, automatic = !manual,
                                listing = listing?.takeIf { manual && it.matches(update) })
                        }
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    AndroidUpdates.markChecked(this@MainActivity, failed = true)
                    if (failure is java.io.IOException && listing != null) {
                        if (notice == null) listing?.let(::showMirror)
                    } else if (manual && canShow()) {
                        releaseDetails = null
                        val network = failure is java.io.IOException
                        result = UpdateResult("检查更新失败",
                            if (network) "暂时无法读取版本信息，请检查网络后重试，或前往夸克手动查看安卓安装包。"
                            else "无法验证发布信息，请稍后重试。",
                            quark = network, retry = true)
                    }
                } finally {
                    tryingMirror = false
                    checking = false
                }
            }
        }
        val canAutoCheck = resumed && idle && !checking && downloadingUpdate == null &&
            releaseDetails == null && result == null && tab == Tab.HOME
        LaunchedEffect(canAutoCheck, service, state.model, selectedHost, state.autoStartOnOpen) {
            if (canAutoCheck && service != null && state.model.canProbe &&
                (service.automatic(state.model) || state.autoStartOnOpen) && selectedHost != null) {
                while (true) {
                    delay(2500)
                    if (service.instrumentReady(hasWifiPermission()) && resumed && tab == Tab.HOME) {
                        startLocalCarLife(service)
                        break
                    }

                }
            }
        }
        LaunchedEffect(canAutoCheck) {
            if (!canAutoCheck) return@LaunchedEffect
            delay(2_000)
            while (true) {
                if (AndroidUpdates.isDue(this@MainActivity)) check(false)
                delay(60_000)
            }
        }
        LaunchedEffect(Unit) {
            if (BuildConfig.DEBUG && intent.getBooleanExtra("show_update_preview", false)) {
                intent.removeExtra("show_update_preview")
                val release = AndroidUpdates.Release("android-v1.0.8", "CarWithin Android 1.0.8",
                    "此弹窗用于预览自动更新界面。", "", 14_000_000L, true)
                val update = AndroidUpdates.Update(release, "1.0.8", BuildConfig.VERSION_CODE + 1,
                    26, release.notes, "", 14_000_000L, "")
                releaseDetails = AndroidReleaseDetails(release, update, automatic = true, preview = true)
            }
        }
        fun back() {
            val next = when (page) {
                Page.VEHICLES -> pairingParent
                Page.ABOUT, Page.DIAGNOSTICS, Page.VEHICLE_NAME, Page.BATTERY, Page.SOUND -> Page.SETTINGS
                Page.BATTERY_FIELDS -> Page.BATTERY_CARD
                Page.BATTERY_DEVICE, Page.BATTERY_SUPPORT, Page.BATTERY_CARD, Page.BATTERY_RECORDS, Page.BATTERY_DETAILS -> Page.BATTERY
                Page.HISTORY -> Page.ABOUT
                Page.SUPPORT_INFO -> supportRoot
                Page.COFFEE, Page.THANKS -> if (page != supportRoot) supportRoot
                    else if (supportRoot == Page.THANKS) Page.ABOUT else Page.SETTINGS
                Page.OUTPUT -> outputParent
                else -> Page.HOME
            }
            page = next
            tab = if (next == Page.HOME) Tab.HOME else Tab.SETTINGS
        }
        BackHandler(tab != Tab.HOME || page != Page.HOME) {
            if (tab == Tab.SETTINGS && page != Page.SETTINGS) back()
            else {
                tab = Tab.HOME
                page = Page.HOME
            }
        }
        val inFullscreen = (page == Page.FULLSCREEN || floatingPreview) && service != null
        val previewVisible = inFullscreen ||
            (tab == Tab.HOME && service != null && state.carLifeRunning && state.pictureReady)
        val hasModal = result != null || releaseDetails != null || downloadingUpdate != null
        val preserveVirtualIme = previewVisible && fullAmapEnabled && !hasModal
        // Keep Back/gesture input deliverable while the preview's input method belongs to the virtual display.
        val previewFocusFlag = WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        DisposableEffect(preserveVirtualIme, previewFocusFlag) {
            if (preserveVirtualIme) window.addFlags(previewFocusFlag)
            onDispose {
                if (preserveVirtualIme) window.clearFlags(previewFocusFlag)
            }
        }
        val immersiveFullscreen = page == Page.FULLSCREEN && service != null && !floatingPreview
        DisposableEffect(immersiveFullscreen) {
            updateImmersiveFullscreen(immersiveFullscreen)
            onDispose { if (immersiveFullscreen) updateImmersiveFullscreen(false) }
        }
        LaunchedEffect(immersiveFullscreen) {
            if (!immersiveFullscreen) {
                setFullscreenMenuOpen(false, animate = false)
                fullscreenMenuHint = false
                return@LaunchedEffect
            }
            if (!navigationPreferences.getBoolean("fullscreen_drawer_hint_seen_v2", false)) {
                navigationPreferences.edit().putBoolean("fullscreen_drawer_hint_seen_v2", true).apply()
                fullscreenMenuHint = true
                delay(3_200)
                fullscreenMenuHint = false
            }
        }
        val fullscreenLandscape = page == Page.FULLSCREEN && !floatingPreview && service != null && state.width >= state.height
        DisposableEffect(fullscreenLandscape) {
            requestedOrientation = if (fullscreenLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            onDispose {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        if (inFullscreen) {
            BoxWithConstraints(Modifier.fillMaxSize().background(UiColor(0xFF030819))) {
                val videoRatio = state.width.toFloat() / state.height.coerceAtLeast(1)
                val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else videoRatio
                val fit = if (containerRatio > videoRatio) {
                    Modifier.fillMaxHeight().aspectRatio(videoRatio, matchHeightConstraintsFirst = true)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(videoRatio)
                }
                Box(fit.align(Alignment.Center)) {
                    AndroidView(modifier = Modifier.fillMaxSize(), factory = { previewView(it, service) })
                    val card by service.batteryCard.frame.collectAsState()
                    BatteryOverlay(card, Modifier.fillMaxSize())
                }
                if (!floatingPreview) {
                    val drawerWidth = (maxWidth * 0.38f).coerceAtMost(360.dp)
                        .coerceAtLeast(minOf(280.dp, maxWidth * 0.86f))
                    val density = LocalDensity.current
                    val drawerWidthPx = with(density) { drawerWidth.toPx() }
                    val openThreshold = with(density) { 24.dp.toPx() }
                    val closeThreshold = with(density) { 48.dp.toPx() }
                    // Keep the activation strip narrow so the map remains touchable:
                    // swipe left to open the drawer, including gestures that start right at the bezel.
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(0.65f)
                            .width(24.dp)
                            .systemGestureExclusion()
                            .pointerInput(drawerWidthPx) {
                                var drag = 0f
                                var startProgress = 0f
                                var snapJob: Job? = null
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        drag = 0f
                                        startProgress = fullscreenDrawerProgress.value
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        drag += dragAmount
                                        change.consume()
                                        snapJob?.cancel()
                                        snapJob = fullscreenDrawerScope.launch {
                                            fullscreenDrawerProgress.snapTo(
                                                (startProgress - drag / drawerWidthPx).coerceIn(0f, 1f),
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        snapJob?.cancel()
                                        if (drag <= -openThreshold) {
                                            fullscreenMenuHint = false
                                            setFullscreenMenuOpen(true)
                                        } else {
                                            setFullscreenMenuOpen(false)
                                        }
                                    },
                                    onDragCancel = {
                                        snapJob?.cancel()
                                        setFullscreenMenuOpen(false)
                                    },
                                )
                            },
                    )
                    BackHandler(enabled = fullscreenMenuOpen) { setFullscreenMenuOpen(false) }
                    if (fullscreenDrawerProgress.value > 0f || fullscreenMenuOpen) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = fullscreenDrawerProgress.value * 0.45f }
                                .background(UiColor.Black)
                                .pointerInput(Unit) { detectTapGestures { setFullscreenMenuOpen(false) } },
                        )
                    }
                    // Offset (not graphicsLayer translation) keeps hit testing aligned with the visible drawer.
                    Surface(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(drawerWidth)
                            .offset {
                                IntOffset(
                                    (drawerWidthPx * (1f - fullscreenDrawerProgress.value)).roundToInt(),
                                    0,
                                )
                            }
                            .systemGestureExclusion()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .pointerInput(drawerWidthPx) {
                                var drag = 0f
                                var startProgress = 1f
                                var snapJob: Job? = null
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        drag = 0f
                                        startProgress = fullscreenDrawerProgress.value
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        drag += dragAmount
                                        if (drag > 0f) change.consume()
                                        snapJob?.cancel()
                                        snapJob = fullscreenDrawerScope.launch {
                                            fullscreenDrawerProgress.snapTo(
                                                (startProgress - drag / drawerWidthPx).coerceIn(0f, 1f),
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        snapJob?.cancel()
                                        setFullscreenMenuOpen(drag < closeThreshold)
                                    },
                                    onDragCancel = {
                                        snapJob?.cancel()
                                        setFullscreenMenuOpen(true)
                                    },
                                )
                            },
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                        tonalElevation = 3.dp,
                        shadowElevation = 12.dp,
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                        ) {
                            FullscreenDrawerAction("退出全屏") {
                                setFullscreenMenuOpen(false)
                                back()
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                modifier = Modifier.padding(horizontal = 16.dp))
                            if (state.carLifeRunning && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
                                FullscreenDrawerAction("悬浮窗") {
                                    setFullscreenMenuOpen(false)
                                    openFloatingWindow(state)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            FullscreenDrawerAction("停止 CarLife", danger = true) {
                                setFullscreenMenuOpen(false)
                                service.stopCarLife()
                                back()
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = fullscreenMenuHint,
                        modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 28.dp),
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(300)),
                        label = "CarLife fullscreen hint",
                    ) {
                        Text("从屏幕右侧边缘向左滑，打开全屏菜单",
                            modifier = Modifier
                                .background(UiColor.Black.copy(alpha = 0.74f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            color = UiColor.White,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            DashboardBackground {
              Box(Modifier.fillMaxSize()) {
                if (tab == Tab.SETTINGS) {
            Scaffold(
                containerColor = UiColor.Transparent,
                topBar = {
                    Box(Modifier.fillMaxWidth().background(UiColor.Transparent)
                        .statusBarsPadding().heightIn(min = 58.dp).padding(horizontal = 16.dp)) {
                        val title = when (page) {
                            Page.HOME -> "CarWithin"
                            Page.SETTINGS -> "设置"
                            Page.OUTPUT -> "输出设置"
                            Page.VEHICLES -> "车辆配对"
                            Page.VEHICLE_NAME -> "车辆名称与按钮"
                            Page.BATTERY -> "电池与 BMS"
                            Page.BATTERY_DEVICE -> "BMS 连接设备"
                            Page.BATTERY_SUPPORT -> "板型与支持范围"
                            Page.BATTERY_CARD -> "BMS 卡片显示"
                            Page.BATTERY_FIELDS -> "字段顺序"
                            Page.BATTERY_RECORDS -> "本次统计与记录"
                            Page.BATTERY_DETAILS -> "电池详情"
                            Page.SOUND -> "声音"
                            Page.ABOUT -> "关于"
                            Page.HISTORY -> "版本记录"
                            Page.DIAGNOSTICS -> "诊断与实验"
                            Page.COFFEE -> "请我喝杯咖啡"
                            Page.THANKS -> "赞赏与支持"
                            Page.SUPPORT_INFO -> "名单说明"
                            Page.FULLSCREEN -> "CarLife"
                        }
                        Text(title, modifier = Modifier.align(Alignment.Center).padding(horizontal = 56.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (page != Page.HOME && page != Page.SETTINGS) {
                            NavigationButton(Icons.AutoMirrored.Outlined.ArrowBack, "返回",
                                Modifier.align(Alignment.CenterStart), onClick = ::back)
                        }
                        when (page) {
                            Page.HOME -> Unit
                            Page.SETTINGS -> NavigationButton(Icons.Outlined.Check, "完成",
                                Modifier.align(Alignment.CenterEnd), primary = true, onClick = ::back)
                            // fork 侧定制：咖啡页名单已隐藏，「名单说明」仅在原赞赏页出现。
                            Page.THANKS -> NavigationButton(Icons.Outlined.Info, "名单说明",
                                Modifier.align(Alignment.CenterEnd)) { page = Page.SUPPORT_INFO }
                            else -> Unit
                        }
                    }
                },
            ) { padding ->
                AnimatedContent(
                    targetState = page,
                    modifier = Modifier.fillMaxSize().padding(padding).clipToBounds(),
                    transitionSpec = {
                        val direction = if (depth(targetState) >= depth(initialState)) 1 else -1
                        (slideInHorizontally(tween(250, easing = FastOutSlowInEasing)) { direction * it / 5 } +
                            fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -direction * it / 7 } +
                                fadeOut(tween(140)))
                    },
                    label = "CarWithin page transition",
                ) { visiblePage ->
                    pageState.SaveableStateProvider(visiblePage.name) {
                        if (visiblePage == Page.COFFEE || visiblePage == Page.THANKS) {
                            Box(Modifier.fillMaxSize().padding(bottom = 96.dp)) {
                                SupportContent(
                                    coffee = visiblePage == Page.COFFEE,
                                    autoOpenAlipay = page == Page.COFFEE && visiblePage == page && coffeeFromSettings,
                                )
                            }
                            return@SaveableStateProvider
                        }
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 108.dp),
                            verticalArrangement = Arrangement.spacedBy(22.dp),
                        ) {
                            when (visiblePage) {
                                Page.HOME -> Unit
                                Page.OUTPUT -> if (service != null) Output(service, state, ::showPairing)
                                Page.VEHICLES -> if (service != null) VehiclePairing(service, state)
                                Page.VEHICLE_NAME -> if (service != null) VehicleName(service, state)
                                Page.BATTERY -> if (service != null) BatteryOverview(service,
                                    toggle = { enabled ->
                                        service.setBatteryReading(enabled)
                                        if (enabled && service.rememberedBattery.value != null) requestBatteryScan(restore = true)
                                    }, device = { page = Page.BATTERY_DEVICE }, support = { page = Page.BATTERY_SUPPORT },
                                    card = { page = Page.BATTERY_CARD }, records = { page = Page.BATTERY_RECORDS },
                                    details = { page = Page.BATTERY_DETAILS })
                                Page.BATTERY_DEVICE -> if (service != null) BatteryConnectionSettings(service) {
                                    if (service.bms.state.value.scanning) service.stopBatteryDiscovery()
                                    else {
                                        service.setBatteryReading(true)
                                        requestBatteryScan()
                                    }
                                }
                                Page.BATTERY_SUPPORT -> if (service != null) BatterySupportSettings(service)
                                Page.BATTERY_CARD -> if (service != null) {
                                    val frame by service.batteryCard.frame.collectAsState()
                                    BatteryCardSettings(frame.config, frame.reading, state.imported?.profile ?: state.model.profile,
                                        onFields = { page = Page.BATTERY_FIELDS }, update = service.batteryCard::update)
                                }
                                Page.BATTERY_FIELDS -> if (service != null) {
                                    val config by service.batteryCard.config.collectAsState()
                                    BatteryFieldSettings(config, service.batteryCard::update)
                                }
                                Page.BATTERY_RECORDS -> if (service != null) {
                                    val remembered by service.rememberedBattery.collectAsState()
                                    Group("骑行记录") {
                                        BatteryRideSettings(service.batteryHistory,
                                            remembered?.id, remembered?.name, state.vehicleLabel)
                                    }
                                }
                                Page.BATTERY_DETAILS -> if (service != null) BatteryDetailSettings(service)
                                Page.SOUND -> if (service != null) SoundSettings(service, state)
                                Page.SETTINGS -> {
                                    Group("首页外观") {
                                        Setting(Icons.Outlined.Home, Indigo, "首页主题", homeTheme.title) {
                                            showThemePicker = true
                                        }
                                    }
                                    Group("连接与输出") {
                                        if (service != null) ModelSelector(service, state)
                                        else Setting(Icons.Outlined.Share, Indigo, "当前输出", (state.imported?.name ?: state.model.title), enabled = false)
                                        if (service != null && state.model.supportsVehicleBle) {
                                            val ble by service.vehicleBle.state.collectAsState()
                                            Rule()
                                            Setting(Icons.Outlined.Share, Blue, "车辆配对", ble.saved?.name ?: "未选车辆") {
                                                showPairing()
                                            }
                                        }
                                        Rule()
                                        Setting(Icons.Outlined.Build, Gray, "输出设置") { showOutput(Page.SETTINGS) }
                                        Rule()
                                        val vanSavedName = remember(vanSettingsOpen) {
                                            SymVanStore(this@MainActivity).device()?.name
                                        }
                                        Setting(Icons.Outlined.Share, Blue, "车辆蓝牙 · 车况", vanSavedName ?: "未连接") {
                                            vanSettingsOpen = true
                                        }
                                        if (vanSettingsOpen) {
                                            SymVanSettingsDialog { vanSettingsOpen = false }
                                        }
                                        if (service != null) {
                                            var presets by remember { mutableStateOf(false) }
                                            Rule()
                                            Setting(Icons.Outlined.Share, Blue, "车型预设", enabled = state.canChangeModel,
                                                subtitle = if (state.canChangeModel) null else "停播后可导入与管理") { presets = true }
                                            if (presets) VehicleProfileDialog(service) { presets = false }
                                        }
                                    }
                                    Group("CarLife") {
                                        Box {
                                            var hostsExpanded by remember { mutableStateOf(false) }
                                            val hostLabel = if (preferredHost in installedHosts) selectedHost?.title
                                                else selectedHost?.let { "自动 · ${it.title}" } ?: "自动"
                                            Setting(Icons.Outlined.Build, Blue, "本机车联组件", hostLabel,
                                                enabled = !state.carLifeRunning, selector = true) { hostsExpanded = true }
                                            DropdownMenu(hostsExpanded, { hostsExpanded = false }) {
                                                (listOf(null) + installedHosts).forEach { host ->
                                                    DropdownMenuItem(text = { Text(host?.title ?: "自动") }, onClick = {
                                                        preferredHost = host
                                                        hostPreferences.edit().putString("carlife_host", host?.name).apply()
                                                        hostsExpanded = false
                                                    })
                                                }
                                            }
                                        }
                                    }
                                    Group("启动与后台") {
                                        Setting(Icons.Outlined.PlayArrow, Blue, "打开 App 自动启动",
                                            subtitle = "前台检测到车机后自动启动 CarLife",
                                            trailing = {
                                                Switch(state.autoStartOnOpen, onCheckedChange = { enabled ->
                                                    if (service != null) service.setAutoStartOnOpen(enabled)
                                                })
                                            })
                                        Rule()
                                        Setting(Icons.Outlined.Share, Blue, "离开 App 自动画中画",
                                            subtitle = "投屏时切到后台自动进入悬浮窗",
                                            trailing = {
                                                Switch(autoPip, onCheckedChange = { enabled ->
                                                    autoPip = enabled
                                                    autoPipEnabled = enabled
                                                    dashboardPrefs().edit().putBoolean("auto_pip", enabled).apply()
                                                    applyAutoEnterPipParams()
                                                })
                                            })
                                    }
                                    Group("画面与声音") {
                                        if (service != null && state.model.isInstrument) {
                                            var editingArea by remember(state.model) { mutableStateOf(false) }
                                            Setting(Icons.Outlined.Build, Gray, "显示区域",
                                                subtitle = if (state.model == InstrumentModel.VOGE_SR250GT) "可避让原车指示灯" else null,
                                                enabled = !state.outputRunning) { editingArea = true }
                                            if (editingArea) OutputDisplayAreaDialog(state.model, service.displayArea(state.model), imported = state.imported,
                                                dismiss = { editingArea = false }) {
                                                service.saveDisplayArea(state.model, it)
                                                editingArea = false
                                            }
                                            Rule()
                                        }
                                        var expanded by remember { mutableStateOf(false) }
                                        Box {
                                            Setting(ImageVector.vectorResource(R.drawable.ic_frame_speed), Green, "请求帧率",
                                                "${state.displayFps} FPS",
                                                enabled = idle, selector = true) { expanded = true }
                                            DropdownMenu(expanded, { expanded = false }) {
                                                carLifeFrameRates.forEach { fps ->
                                                    DropdownMenuItem(text = { Text("$fps FPS") }, onClick = {
                                                        service?.selectFps(fps)
                                                        expanded = false
                                                    })
                                                }
                                            }
                                        }
                                        Rule()
                                        Setting(Icons.Outlined.PlayArrow, Orange, "声音",
                                            if (state.model == InstrumentModel.BROWSER && state.browserSound) "Wi-Fi 伴音" else "手机输出") { page = Page.SOUND }
                                        Rule()
                                        Setting(Icons.Outlined.Build, Blue, "车辆名称与按钮") { page = Page.VEHICLE_NAME }
                                    }
                                    if (Build.VERSION.SDK_INT >= 29) {
                                        Group("导航") {
                                            Setting(Icons.AutoMirrored.Outlined.ArrowForward, Blue, "高德完整地图", trailing = {
                                                Switch(fullAmapEnabled, onCheckedChange = { enabled ->
                                                    amapRequest++
                                                    amapFeedback = null
                                                    fullAmapEnabled = enabled
                                                    if (!enabled) projection?.setFullAmapPending(false)
                                                    navigationPreferences.edit().putBoolean("full_amap", enabled).apply()
                                                })
                                            })
                                            if ((fullAmapEnabled || state.model == InstrumentModel.CFMOTO_800MTX || state.model == InstrumentModel.KAIWEI_T502X || state.model.isSymHusky) &&
                                                state.model != InstrumentModel.BROWSER) {
                                                Rule()
                                                var resolutionExpanded by remember { mutableStateOf(false) }
                                                Box {
                                                    val currentCanvas = service?.resolvedCanvasFor(state.resolutionMode, state.model)
                                                        ?: (state.resolvedCanvasWidth to state.resolvedCanvasHeight)
                                                    val resValue = when (state.resolutionMode) {
                                                        CarLifeResolutionMode.PHONE_PROPORTIONAL,
                                                        CarLifeResolutionMode.INSTRUMENT_SMOOTH,
                                                        CarLifeResolutionMode.INSTRUMENT_PROPORTIONAL ->
                                                            "${state.resolutionMode.title}（${currentCanvas.first}×${currentCanvas.second}）"
                                                        else -> state.resolutionMode.title
                                                    }
                                                    Setting(Icons.Outlined.Build, Blue, "画布分辨率", resValue,
                                                        enabled = idle, selector = true) { resolutionExpanded = true }
                                                    DropdownMenu(resolutionExpanded, { resolutionExpanded = false }) {
                                                        CarLifeResolutionMode.entries.filter { it.availableFor(state.model) }.forEach { mode ->
                                                            val size = service?.resolvedCanvasFor(mode, state.model)
                                                            val label = when (mode) {
                                                                CarLifeResolutionMode.PHONE_PROPORTIONAL,
                                                                CarLifeResolutionMode.INSTRUMENT_SMOOTH,
                                                                CarLifeResolutionMode.INSTRUMENT_PROPORTIONAL ->
                                                                    if (size != null) "${mode.title} · ${size.first}×${size.second}（${mode.note}）"
                                                                    else "${mode.title}（${mode.note}）"
                                                                else -> "${mode.title}（${mode.note}）"
                                                            }
                                                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                                                service?.selectResolutionMode(mode)
                                                                resolutionExpanded = false
                                                            })
                                                        }
                                                    }
                                                }
                                            }
                                            Rule()
                                            Setting(Icons.Outlined.CheckCircle, if (unrestricted) Green else Orange, "锁屏继续投屏",
                                                if (unrestricted) "已允许" else "去设置", external = !unrestricted) { openAppDetails() }
                                        }
                                    }
                                    if (service != null && state.model.isInstrument) {
                                        HandlebarOptions(service, state)
                                    }
                                    Group("电池") {
                                        Setting(Icons.Outlined.CheckCircle, Green, "电池与 BMS") { page = Page.BATTERY }
                                    }
                                    Group("帮助") {
                                        Setting(Icons.AutoMirrored.Outlined.List, Orange, "使用说明") {
                                            result = UpdateResult("使用说明", state.model.usage)
                                        }
                                        Rule()
                                        Setting(Icons.Outlined.Settings, Blue, "Wi-Fi 与网络") {
                                            open("", android.provider.Settings.ACTION_WIFI_SETTINGS)
                                        }
                                    }
                                    Group("支持") {
                                        // fork 侧定制：作者本人的抖音主页（由短链 v.douyin.com/Xqq0I6fh0fY 解析出 sec_uid，永久有效）。合并上游时保留 fork 侧取值。
                                        Setting(Icons.Outlined.FavoriteBorder, Red, "关注作者", "抖音", external = true) { open("https://www.douyin.com/user/MS4wLjABAAAAIXBWNmEamA6K3v_eVAd4YpEQLUzwePTK2xFnhGfSc14") }
                                        Rule()
                                        Setting(ImageVector.vectorResource(R.drawable.ic_support_coffee), Orange, "请我喝杯咖啡", "支付宝") {
                                            supportRoot = Page.COFFEE
                                            coffeeFromSettings = true
                                            page = Page.COFFEE
                                        }
                                        Rule()
                                        Setting(Icons.Outlined.Build, Indigo, "诊断与实验") { page = Page.DIAGNOSTICS }
                                        Rule()
                                        // fork 侧定制：屏蔽「反馈与建议」（上游问卷）。合并上游时保留 fork 侧取值。
                                        Setting(Icons.Outlined.Info, Blue, "关于", BuildConfig.VERSION_NAME) { page = Page.ABOUT }
                                    }
                                }
                                Page.ABOUT -> {
                                    Group {
                                        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Image(painterResource(R.drawable.carwithin_ios_icon), null,
                                                Modifier.size(76.dp).clip(RoundedCornerShape(16.dp)))
                                            Text("CarWithin", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                                            Text("版本 ${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("在 Android 手机上运行本机 CarLife，并把画面投送到兼容仪表。",
                                                modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Center,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Group {
                                            Setting(Icons.Outlined.Share, Indigo, "GitHub 项目", external = true) { open(AndroidUpdates.REPO) }
                                            Rule()
                                            val checkStatus = when {
                                                tryingMirror -> "正在尝试备用渠道"
                                                checking -> "正在检查"
                                                else -> null
                                            }
                                            Setting(Icons.Outlined.Refresh, Blue, "检查更新", checkStatus,
                                                enabled = !checking, chevron = false) { check(true) }
                                            Rule()
                                            Setting(Icons.Outlined.DateRange, Purple, "版本记录", chevron = false) { page = Page.HISTORY }
                                        // fork 侧定制：屏蔽「赞赏与支持」（上游赞赏页对本仓库用户无意义）。合并上游时保留 fork 侧取值。
                                    }
                                        Text("Copyright © 2026 xmz28", Modifier.padding(horizontal = 18.dp),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        TextButton(onClick = {
                                            val text = listOf("CarNine-NOTICE.txt", "KCP-LICENSE.txt").joinToString("\n\n") { file ->
                                                assets.open("licenses/$file").bufferedReader().use { it.readText() }
                                            }
                                            result = UpdateResult("第三方许可", text)
                                        }) { Text("第三方许可") }
                                    }
                                }
                                Page.HISTORY -> History { release ->
                                    releaseError = null
                                    releaseDetails = AndroidReleaseDetails(release)
                                }
                                Page.DIAGNOSTICS -> {
                                    Group("CarLife") {
                                        Setting(Icons.AutoMirrored.Outlined.ArrowForward, Blue, "仅连接 CarLife", enabled = !state.carLifeRunning && service != null) {
                                            service?.startCarLife()
                                        }
                                    }
                                    // 问题上报（P0）：自动上报默认开、可在下方开关关闭；手动上报不受开关限制。
                                    Group("问题上报") {
                                        var telemetryEnabled by remember { mutableStateOf(Telemetry.enabled(this@MainActivity)) }
                                        Setting(Icons.AutoMirrored.Outlined.Send, Green, "自动上报错误日志", chevron = false,
                                            onClick = {
                                                val on = !telemetryEnabled
                                                telemetryEnabled = on
                                                Telemetry.setEnabled(this@MainActivity, on)
                                                if (on) Telemetry.flushAsync(this@MainActivity)
                                            },
                                            trailing = {
                                                Switch(telemetryEnabled, onCheckedChange = { on ->
                                                    telemetryEnabled = on
                                                    Telemetry.setEnabled(this@MainActivity, on)
                                                    if (on) Telemetry.flushAsync(this@MainActivity)
                                                })
                                            })
                                        Rule()
                                        var manualReport by remember { mutableStateOf(false) }
                                        Setting(Icons.Outlined.Email, Indigo, "上报问题", chevron = false) {
                                            manualReport = true
                                        }
                                        if (manualReport) {
                                            var reportText by remember { mutableStateOf("") }
                                            AlertDialog(
                                                onDismissRequest = { manualReport = false },
                                                title = { Text("上报问题") },
                                                text = {
                                                    OutlinedTextField(value = reportText, onValueChange = { reportText = it },
                                                        placeholder = { Text("描述问题，可留空（会附带留存日志）") }, minLines = 2)
                                                },
                                                confirmButton = {
                                                    TextButton(onClick = {
                                                        manualReport = false
                                                        Telemetry.reportManual(this@MainActivity, reportText) {
                                                            Telemetry.retainedLogTail(service ?: this@MainActivity)
                                                        }
                                                        android.widget.Toast.makeText(this@MainActivity,
                                                            "已提交，有网络时自动发送", android.widget.Toast.LENGTH_SHORT).show()
                                                    }) { Text("发送") }
                                                },
                                                dismissButton = { TextButton(onClick = { manualReport = false }) { Text("取消") } },
                                            )
                                        }
                                    }
                                    Group("连接日志") {
                                        LogActions(service, state)
                                        if (state.logs.isEmpty()) Text("暂无日志", Modifier.padding(16.dp))
                                        else state.logs.forEach { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                                            style = MaterialTheme.typography.bodySmall) }
                                    }
                                }
                                Page.COFFEE, Page.THANKS -> Unit
                                Page.SUPPORT_INFO -> SupportInfo()
                                Page.FULLSCREEN -> Unit
                            }
                        }
                    }
                }
            }
                } else {
                    if (tab == Tab.HOME) {
                        val posterIdle = homeTheme != HomeTheme.CLASSIC && (!state.carLifeRunning || posterLiveHidden)
                        val posterLive = homeTheme != HomeTheme.CLASSIC && state.carLifeRunning && service != null && !posterLiveHidden
                        if (posterIdle) {
                            val vehicle = resolveDashboardVehicle(vehicleProfile, state)
                            val yearLabel = vehicle.year.takeIf { it.isNotBlank() }?.let {
                                if (it.endsWith("款")) it else "${it}款"
                            }
                            val posterSubtitle = listOf(vehicle.color, yearLabel)
                                .filterNotNull().filter { it.isNotBlank() }
                                .joinToString(" · ").ifBlank { "车型配置" }
                            PosterHome(
                                title = vehicle.model.ifBlank { "车型" },
                                subtitle = posterSubtitle,
                                subtitleDot = posterVehicleColorDot(vehicle.color),
                                dark = homeTheme == HomeTheme.DARK,
                                wifiOn = posterIp != null,
                                wifiConnecting = state.connecting,
                                wifiSsid = state.hotspot?.ssid ?: posterSsid,
                                wifiIp = posterIp,
                                bluetoothOn = posterBtOn,
                                bluetoothName = posterBtName,
                                instrumentOn = state.carLifeRunning && state.connected && state.pictureReady,
                                instrumentConnecting = state.connecting || (state.carLifeRunning && !state.pictureReady),
                                instrumentDetail = if (state.model.isSymYunmo) "三阳 Yunmo · 8200" else "EasyConn · 10930",
                                displayed = state.carLifeRunning,
                                castStartedAt = castStartedAt,
                                specPrimary = "${state.width}×${state.height}",
                                specRest = posterSpecText(state),
                                hostLabel = selectedHost?.title.orEmpty(),
                                hostAvailable = selectedHost != null,
                                hero = heroBitmap,
                                launchBusy = posterBusy,
                                launchTitle = when {
                                    state.connecting || state.pendingCarLifeStart -> "取消连接"
                                    state.carLifeRunning -> "停止投屏"
                                    else -> "启动投屏"
                                },
                                dockSelected = 0,
                                onCastClick = {
                                    if (state.carLifeRunning) {
                                        tab = Tab.HOME
                                        page = Page.HOME
                                        posterLiveHidden = false
                                    }
                                },
                                onOpenWifiSettings = {
                                    tab = Tab.WIFI
                                    page = Page.HOME
                                },
                                onOpenHome = {
                                    tab = Tab.HOME
                                    page = Page.HOME
                                    posterLiveHidden = false
                                },
                                onOpenSettings = {
                                    tab = Tab.SETTINGS
                                    page = Page.SETTINGS
                                },
                                onCarStatus = { posterCarStatusVisible = true },
                                onChangeVehicle = { showCatalogPicker = true },
                                onDiagnostics = { posterDiagVisible = true },
                                onShare = {
                                    uiScope.launch {
                                        val shot = captureActivityBitmap(this@MainActivity)
                                        if (shot != null) posterShareBitmap = shot
                                        else posterToast = "截图失败，请稍后重试"
                                    }
                                },
                                onLaunch = { posterLaunchClick() },
                            )
                        } else if (posterLive) {
                            PosterLiveHome(
                                service = service!!,
                                state = state,
                                fullScreen = { page = Page.FULLSCREEN },
                                vehicleProfile = vehicleProfile,
                                autoPip = autoPip,
                                onToggleAutoPip = { enabled ->
                                    autoPip = enabled
                                    autoPipEnabled = enabled
                                    dashboardPrefs().edit().putBoolean("auto_pip", enabled).apply()
                                    applyAutoEnterPipParams()
                                },
                                onOpenPiP = { openFloatingWindow(state) },
                                onOpenBatterySettings = ::openAppDetails,
                                onShowOutput = { showOutput(Page.HOME) },
                                onBackHome = {
                                    tab = Tab.HOME
                                    page = Page.HOME
                                    posterLiveHidden = true
                                },
                                onStop = { service.stopCarLife() },
                            )
                        } else {
                        DashboardHome(
                            service = service, state = state,
                            showOutput = { showOutput(Page.HOME) },
                            fullScreen = { page = Page.FULLSCREEN },
                            showLiveSurface = true,
                            vehicleProfile = vehicleProfile,
                            vehicleHero = heroBitmap,
                            editVehicle = { editingDashboardVehicle = true },
                            autoPip = autoPip,
                            onToggleAutoPip = { enabled ->
                                autoPip = enabled
                                autoPipEnabled = enabled
                                dashboardPrefs().edit().putBoolean("auto_pip", enabled).apply()
                                applyAutoEnterPipParams()
                            },
                            onOpenPiP = { openFloatingWindow(state) },
                            onOpenBatterySettings = ::openAppDetails,
                        )
                        }
                    } else {
                        DashboardWifi(service, state)
                    }
                }
                val hidePosterTabBar = homeTheme != HomeTheme.CLASSIC && tab == Tab.HOME && state.carLifeRunning && !posterLiveHidden
                if (!hidePosterTabBar) {
                    val selectTabIndex: (Int) -> Unit = { index ->
                        val target = Tab.entries[index]
                        if (target != tab) {
                            tab = target
                            page = if (target == Tab.SETTINGS) Page.SETTINGS else Page.HOME
                        }
                    }
                    if (homeTheme != HomeTheme.CLASSIC) {
                        // PosterHome 内部已渲染 B 版胶囊底栏；其余页（WiFi / 设置）由宿主补绘同一底栏
                        val posterHomeHasDock = tab == Tab.HOME && (!state.carLifeRunning || posterLiveHidden)
                        if (!posterHomeHasDock) {
                            PosterDockBar(
                                selected = when (tab) {
                                    Tab.HOME -> 0
                                    Tab.WIFI -> 1
                                    else -> 3
                                },
                                stopping = state.carLifeRunning,
                                launchBusy = posterBusy,
                                launchTitle = when {
                                    state.connecting || state.pendingCarLifeStart -> "取消连接"
                                    state.carLifeRunning -> "停止投屏"
                                    else -> "启动投屏"
                                },
                                dark = homeTheme == HomeTheme.DARK,
                                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                                    .padding(horizontal = 18.dp).padding(bottom = 8.dp),
                                onHome = {
                                    tab = Tab.HOME
                                    page = Page.HOME
                                    posterLiveHidden = false
                                },
                                onWifi = {
                                    tab = Tab.WIFI
                                    page = Page.HOME
                                },
                                onDiagnostics = { posterDiagVisible = true },
                                onSettings = {
                                    tab = Tab.SETTINGS
                                    page = Page.SETTINGS
                                },
                                onLaunch = { posterLaunchClick() },
                            )
                        }
                    } else {
                        DashboardTabBar(
                            selectedIndex = tab.ordinal,
                            items = listOf(
                                DashboardTab("显示设置", Icons.Outlined.Home),
                                DashboardTab("WiFi 设置", ImageVector.vectorResource(R.drawable.ic_dashboard_wifi)),
                                DashboardTab("设置", Icons.Outlined.Settings),
                            ),
                            onSelect = selectTabIndex,
                            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                                .padding(horizontal = 18.dp).padding(bottom = 8.dp),
                        )
                    }
                }
              }
            }
        }
        editingDashboardVehicle.let { editing ->
            if (editing) {
                DashboardVehicleDialog(
                    profile = vehicleProfile,
                    defaults = defaultDashboardVehicle(state),
                    imageSource = VehicleCatalogSelectionStore.imageSourceDescription(this@MainActivity),
                    hasCatalogImage = catalogSelection != null,
                    dismiss = { editingDashboardVehicle = false },
                    pickCatalog = {
                        editingDashboardVehicle = false
                        showCatalogPicker = true
                    },
                    clearImage = {
                        VehicleCatalogSelectionStore.clear(this@MainActivity)
                        catalogSelection = null
                    },
                ) { updated ->
                    vehicleProfile = updated
                    saveDashboardVehicle(updated)
                    if (updated.brand.isBlank() && updated.model.isBlank() &&
                        updated.color.isBlank() && updated.year.isBlank()) {
                        VehicleCatalogSelectionStore.clear(this@MainActivity)
                        catalogSelection = null
                    }
                    editingDashboardVehicle = false
                }
            }
        }
        if (showCatalogPicker) {
            VehicleCatalogPickerDialog(
                selectedBrandId = catalogSelection?.brandId,
                selectedModelId = catalogSelection?.modelId,
                onDismiss = { showCatalogPicker = false },
            ) { brand, model, color ->
                VehicleCatalogSelectionStore.save(this@MainActivity, brand, model, color)
                catalogSelection = VehicleCatalogSelectionStore.selection(this@MainActivity)
                val current = vehicleProfile
                val year = Regex("20\\d{2}").find(model.name)?.value
                    ?: Regex("（(\\d{2})款").find(model.name)?.groupValues?.getOrNull(1)?.let { "20$it" }
                    ?: current.year
                val updated = DashboardVehicle(
                    brand = brand.name,
                    model = model.name,
                    color = color.name.ifBlank { current.color },
                    year = year,
                )
                vehicleProfile = updated
                saveDashboardVehicle(updated)
                showCatalogPicker = false
            }
        }
        if (showThemePicker) {
            val themeVehicle = resolveDashboardVehicle(vehicleProfile, state)
            val themeYear = themeVehicle.year.takeIf { it.isNotBlank() }?.let {
                if (it.endsWith("款")) it else "${it}款"
            }
            val themeSubtitle = listOf(themeVehicle.color, themeYear)
                .filterNotNull().filter { it.isNotBlank() }
                .joinToString(" · ").ifBlank { "车型配置" }
            PosterThemePickerDialog(
                current = homeTheme,
                onDismiss = { showThemePicker = false },
                onConfirm = { theme ->
                    HomeThemeStore.save(this@MainActivity, theme)
                    homeTheme = theme
                    applySystemBarsAppearance(effectiveAppDark(theme, systemDarkMode()))
                    showThemePicker = false
                    tab = Tab.HOME
                    page = Page.HOME
                },
                onPreviewTheme = { },
            ) { theme, modifier ->
                // 真实首页按 360×640 等比缩小渲染（降低密度），含当前选中的车辆图片与实时状态
                val previewBg = when (theme) {
                    HomeTheme.DARK -> 0xFF05060B
                    HomeTheme.CLASSIC -> if (isAppDarkTheme()) 0xFF0E1320 else 0xFFEEF2F7
                    HomeTheme.POSTER -> 0xFFEEF2F7
                }
                BoxWithConstraints(modifier.background(UiColor(previewBg))) {
                    val baseDensity = LocalDensity.current
                    val previewScale = maxWidth / 360.dp
                    val previewDensity = Density(density = baseDensity.density * previewScale, fontScale = 1f)
                    CompositionLocalProvider(LocalDensity provides previewDensity) {
                        Box(Modifier.fillMaxSize()) {
                            when (theme) {
                                HomeTheme.CLASSIC -> DashboardHome(
                                    service = service, state = state,
                                    showOutput = {}, fullScreen = {}, showLiveSurface = false,
                                    vehicleProfile = vehicleProfile, vehicleHero = heroBitmap,
                                    editVehicle = {}, autoPip = autoPip,
                                    onToggleAutoPip = {}, onOpenPiP = {}, onOpenBatterySettings = {},
                                )
                                else -> PosterHome(
                                    title = themeVehicle.model.ifBlank { "车型" },
                                    subtitle = themeSubtitle,
                                    subtitleDot = posterVehicleColorDot(themeVehicle.color),
                                    dark = theme == HomeTheme.DARK,
                                    wifiOn = posterIp != null,
                                    wifiConnecting = false,
                                    wifiSsid = state.hotspot?.ssid ?: posterSsid,
                                    wifiIp = posterIp,
                                    bluetoothOn = posterBtOn,
                                    bluetoothName = posterBtName,
                                    instrumentOn = state.carLifeRunning && state.connected && state.pictureReady,
                                    instrumentConnecting = state.carLifeRunning && !state.pictureReady,
                                    instrumentDetail = if (state.model.isSymYunmo) "三阳 Yunmo · 8200" else "EasyConn · 10930",
                                    displayed = state.carLifeRunning && !posterLiveHidden,
                                    castStartedAt = castStartedAt,
                                    specPrimary = "${state.width}×${state.height}",
                                    specRest = posterSpecText(state),
                                    hostLabel = selectedHost?.title.orEmpty(),
                                    hostAvailable = selectedHost != null,
                                    hero = heroBitmap,
                                    launchBusy = false,
                                    launchTitle = if (state.carLifeRunning) "停止投屏" else "启动投屏",
                                    dockSelected = 0,
                                    onCastClick = {}, onOpenWifiSettings = {}, onOpenHome = {}, onOpenSettings = {},
                                    onCarStatus = {}, onChangeVehicle = {}, onDiagnostics = {}, onShare = {},
                                    onLaunch = {},
                                )
                            }
                        }
                    }
                }
            }
        }
        if (posterDiagVisible) {
            Dialog(
                onDismissRequest = { posterDiagVisible = false },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
            ) {
                PosterDiagnosticsOverlay(
                    state = state,
                    hosts = installedHosts,
                    selectedHost = selectedHost,
                ) { posterDiagVisible = false }
            }
        }
        if (posterCarStatusVisible) {
            Dialog(
                onDismissRequest = { posterCarStatusVisible = false },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
            ) {
                PosterCarStatusPage(
                    officialTankLiters = if (catalogSelection != null) {
                        fuelTankForCatalog(catalogSelection?.modelId, catalogSelection?.modelName)
                    } else if (state.imported == null) state.model.fuelTankLiters else null,
                    onBack = { posterCarStatusVisible = false },
                    onOpenVehicleBluetooth = {
                        posterCarStatusVisible = false
                        tab = Tab.SETTINGS
                        page = Page.SETTINGS
                        vanSettingsOpen = true
                    },
                )
            }
        }
        posterShareBitmap?.let { shot ->
            PosterShareDialog(shot) { posterShareBitmap = null }
        }
        posterToast?.let { message ->
            Box(
                Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 96.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                PosterToastCapsule(message)
            }
        }
        result?.let { detail ->
            AlertDialog(
                onDismissRequest = { result = null },
                title = { Text(detail.title) },
                text = {
                    Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(detail.message)
                    }
                },
                confirmButton = {
                    if (detail.retry) {
                        Column(Modifier.fillMaxWidth()) {
                            Button(onClick = { result = null; check(true) }, modifier = Modifier.fillMaxWidth()) { Text("重试") }
                            if (detail.quark) TextButton(onClick = { result = null; open(QuarkListing.LINK) },
                                modifier = Modifier.fillMaxWidth()) { Text("打开夸克网盘") }
                            TextButton(onClick = { result = null }, modifier = Modifier.fillMaxWidth()) { Text("关闭") }
                        }
                    } else TextButton(onClick = { result = null }) { Text("完成") }
                },
            )
        }
        releaseDetails?.takeIf { downloadingUpdate == null }?.let { detail ->
            AndroidReleaseDetailsScreen(
                detail = detail,
                busy = loadingRelease != null && loadingRelease == detail.release,
                checking = checking,
                error = releaseError,
                close = { releaseDetails = null },
                open = { url ->
                    if (!detail.preview) {
                        if (url == QuarkListing.LINK) releaseDetails = null
                        open(url)
                    }
                },
                download = {
                    fun begin(update: AndroidUpdates.Update) {
                        val install = detail.update != null && update.build > BuildConfig.VERSION_CODE &&
                            update.minSdk <= Build.VERSION.SDK_INT
                        downloadingUpdate = update to install
                    }
                    val known = detail.update
                    if (known != null && !detail.preview) begin(known)
                    else if (!detail.preview && detail.release != null && loadingRelease == null) {
                        loadingRelease = detail.release
                        releaseError = null
                        lifecycleScope.launch {
                            try {
                                val update = AndroidUpdates.details(detail.release)
                                if (releaseDetails === detail) begin(update)
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                if (releaseDetails === detail) releaseError = failure.message ?: "无法验证发布信息"
                            } finally {
                                loadingRelease = null
                            }
                        }
                    }
                },
                snooze = {
                    if (!detail.preview) AndroidUpdates.snooze(this@MainActivity)
                    releaseDetails = null
                },
                ignore = {
                    if (!detail.preview) (detail.update?.build ?: detail.listing?.build)?.let { AndroidUpdates.ignore(this@MainActivity, it) }
                    releaseDetails = null
                },
            )
        }
        downloadingUpdate?.let { (update, install) ->
            UpdateInstallDialog(update, install, resumed) {
                downloadingUpdate = null
            }
        }
    }

    private data class UpdateResult(
        val title: String,
        val message: String,
        val quark: Boolean = false,
        val retry: Boolean = false,
    )

    @Composable
    private fun History(show: (AndroidUpdates.Release) -> Unit) {
        var items by remember { mutableStateOf<List<AndroidUpdates.Release>?>(null) }
        var failed by remember { mutableStateOf(false) }
        var attempt by remember { mutableStateOf(0) }
        LaunchedEffect(attempt) {
            failed = false
            try {
                items = AndroidUpdates.history()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            }
        }
        Group {
            when {
                failed -> Setting(Icons.Outlined.Refresh, Blue, "加载失败 · 重试") { attempt++ }
                items == null -> Text("正在读取 Android 发布…", Modifier.padding(16.dp))
                items.orEmpty().isEmpty() -> Text("暂无 Android 发布记录", Modifier.padding(16.dp))
                else -> items.orEmpty().forEachIndexed { index, release ->
                    if (index > 0) Rule()
                    Setting(Icons.Outlined.DateRange, Blue, release.name,
                        androidReleaseDate(release.published).takeIf(String::isNotBlank)) { show(release) }
                }
            }
            Rule()
            Setting(Icons.Outlined.Share, Indigo, "在 GitHub 查看", external = true) { open(AndroidUpdates.REPO + "/releases") }
        }
    }

    @Composable
    private fun SoundSettings(service: ProjectionService, state: ProjectionState) {
        val browserOutput = state.model == InstrumentModel.BROWSER
        val wifi = browserOutput && state.browserSound
        Group {
            Setting(Icons.Outlined.PlayArrow, Orange, "由手机输出",
                subtitle = "使用系统当前的声音设备，可通过车机蓝牙播放。",
                enabled = !state.carLifeRunning, chevron = false,
                trailing = { OutputSelectionMark(!wifi) }) { service.selectSound(false) }
            if (browserOutput) {
                Rule()
                Setting(Icons.Outlined.Share, Orange, "随画面传输（Wi-Fi）",
                    subtitle = "媒体声音由浏览器播放，请在接收页点「开启声音」。",
                    enabled = !state.carLifeRunning, chevron = false,
                    trailing = { OutputSelectionMark(wifi) }) { service.selectSound(true) }
            }
        }
        if (browserOutput) Text(
            if (state.carLifeRunning) "停止 CarLife 后可切换声音输出。"
            else "更改在下次启动 CarLife 时生效。导航提示继续由手机输出。",
            modifier = Modifier.padding(horizontal = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }

    private fun openFloatingWindow(state: ProjectionState) {
        val ratio = (state.width.toFloat() / state.height.coerceAtLeast(1)).coerceIn(0.5f, 2.3f)
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational((ratio * 1000).toInt(), 1000)).build()
        val result = runCatching { enterPictureInPictureMode(params) }
        Log.i("CarWithinPip", "enterPictureInPictureMode result=$result")
    }

    @Composable
    private fun DashboardHeader() {
        val today = remember {
            java.text.SimpleDateFormat("M月d日 · EEE", java.util.Locale.CHINA).format(java.util.Date())
        }
        val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
        val greeting = when (hour) {
            in 5..10 -> "早上好，骑士。"
            in 11..12 -> "中午好，骑士。"
            in 13..17 -> "下午好，骑士。"
            else -> "晚上好，骑士。"
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildAnnotatedString {
                        append("CarWithin")
                        withStyle(SpanStyle(color = DashboardPalette.accent)) { append(".") }
                    },
                    color = DashboardPalette.primaryText,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.clip(RoundedCornerShape(15.dp)).background(DashboardPalette.pillBackground)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(today, color = DashboardPalette.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            Text(
                greeting,
                color = DashboardPalette.greeting,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    @Composable
    private fun DashboardLivePreview(
        service: ProjectionService,
        state: ProjectionState,
        fullScreen: () -> Unit,
        showFpsTag: Boolean = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(state.width.toFloat() / state.height.coerceAtLeast(1))
                    .clip(RoundedCornerShape(28.dp)).background(UiColor(0xFF080F24))
            ) {
                AndroidView(modifier = Modifier.fillMaxSize(), factory = { previewView(it, service) })
                val card by service.batteryCard.frame.collectAsState()
                BatteryOverlay(card, Modifier.fillMaxSize())
                if (showFpsTag) {
                    Text(
                        posterSpecText(state),
                        color = UiColor(0xFF9FB0D0), fontSize = 8.5.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 12.dp)
                            .clip(RoundedCornerShape(12.dp)).background(UiColor(0xB80A1020))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryPillButton("全屏显示", modifier = Modifier.weight(1f), icon = Icons.Outlined.PlayArrow, onClick = fullScreen)
                if (packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
                    SecondaryPillButton("悬浮窗", modifier = Modifier.weight(1f).height(60.dp)) {
                        openFloatingWindow(state)
                    }
                }
            }
        }
    }

    @Composable
    private fun DashboardVehicleCard(profile: DashboardVehicle, state: ProjectionState, hero: ImageBitmap?, onEdit: () -> Unit) {
        val statusColor = dashboardStatusColor(state)
        GlassCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit), cornerRadius = 28.dp) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (profile.color.isBlank()) "当前车型" else "当前车型 · ${profile.color}",
                        color = DashboardPalette.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier.clip(RoundedCornerShape(15.dp)).background(DashboardPalette.pillBackground)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "${state.displayFps} FPS",
                            color = DashboardPalette.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(profile.brand, color = DashboardPalette.secondaryText, fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Spacer(Modifier.width(6.dp))
                    // 车型自动缩字（对齐 iOS 32pt·0.45：28sp 向下缩到 13sp），长车型名不再被截断成「HUSKY AD...」。
                    // 注意：LocalTextStyle.current 的读取要放在 BasicText 调用之外（该重载非 @Composable 上下文）。
                    val modelStyle = LocalTextStyle.current.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = DashboardPalette.primaryText,
                    )
                    BasicText(
                        text = profile.model,
                        modifier = Modifier.weight(1f, fill = false),
                        style = modelStyle,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 28.sp, stepSize = 1.sp),
                    )
                    if (profile.year.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text("| ${profile.year}", color = DashboardPalette.tertiaryText, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DashboardStatusDot(statusColor)
                            Text(dashboardStatusText(state), color = DashboardPalette.primaryText, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            DashboardStatusRow("Wi-Fi", dashboardWifiValue(state))
                            DashboardStatusRow("仪表", dashboardInstrumentValue(state))
                            DashboardStatusRow("投屏", dashboardPlaybackValue(state))
                        }
                    }
                    if (hero != null) {
                        Image(
                            bitmap = hero,
                            contentDescription = "首页车辆图片",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(width = 146.dp, height = 108.dp),
                        )
                    } else {
                        // fork 侧定制：车辆图未加载时按品牌显示官方 logo 占位，占位尺寸与车辆图一致避免布局跳动。
                        dashboardBrandLogoRes(profile)?.let { logo ->
                            Image(
                                painter = painterResource(logo),
                                contentDescription = "品牌标志",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 146.dp, height = 108.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // fork 侧定制：按品牌文本模糊匹配官方 logo（SYM / Benelli），其他品牌不占位。
    private fun dashboardBrandLogoRes(vehicle: DashboardVehicle): Int? {
        val text = "${vehicle.brand} ${vehicle.model}"
        return when {
            text.contains("SYM", ignoreCase = true) || "三阳" in text || "夏杏" in text -> R.drawable.brand_sym
            text.contains("Benelli", ignoreCase = true) || "贝纳利" in text -> R.drawable.brand_benelli
            else -> null
        }
    }

    @Composable
    private fun DashboardConnectCard(service: ProjectionService?, state: ProjectionState, showOutput: () -> Unit) {
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("本机 CarLife", color = DashboardPalette.primaryText, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    if (state.carLifeRunning) "在车机画面查看，或点击下方按钮停止" else "使用兼容的车联组件运行 CarLife",
                    color = DashboardPalette.secondaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(DashboardPalette.pillBackground).padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    DashboardStatusDot(dashboardStatusColor(state))
                    Text(
                        when {
                            state.carLifeRunning -> state.source
                            selectedHost != null -> selectedHost?.title.orEmpty()
                            LocalCarLifeHost.HONOR in installedHosts -> "请在设置中选择荣耀车联（实验）"
                            honorAdapterNeedsHost -> "荣耀内置转换盒不支持同机连接"
                            else -> "需要兼容车联组件"
                        },
                        color = DashboardPalette.primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (!state.carLifeRunning && selectedHost == null && honorAdapterNeedsHost) {
                    Text(
                        if (LocalCarLifeHost.HONOR in installedHosts) "可手动选择荣耀车联，也可安装独立百度 CarLife+。"
                        else "请在荣耀应用市场安装独立百度 CarLife+（包名 com.baidu.carlife），再返回重试。",
                        color = DashboardPalette.secondaryText,
                        fontSize = 12.sp,
                    )
                }
                PrimaryPillButton(
                    text = if (state.carLifeRunning) "停止 CarLife" else "启动本机 CarLife",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = service != null,
                    icon = if (state.carLifeRunning) Icons.Outlined.Close else Icons.Outlined.PlayArrow,
                ) {
                    if (service != null) {
                        if (state.carLifeRunning) service.stopCarLife() else startLocalCarLife(service)
                    }
                }
                if (fullAmapEnabled && state.carLifeRunning && service != null) {
                    // The car host may bring its own desktop back; this returns to the phone map without ending guidance.
                    FilledTonalButton(
                        onClick = {
                            service.setFullAmapPending(false)
                            lifecycleScope.launch { openFullAmap(service, state.width, state.height, resumeExisting = true) }
                        },
                        enabled = state.pictureReady,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(15.dp),
                    ) { Text("在车机画面打开高德完整地图") }
                    amapFeedback?.let { message ->
                        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selectedHost == LocalCarLifeHost.XIAOMI) {
                        Text(
                            "若导航无语音或没有退出键，请在 CarWith 中将其他地图排在高德前面。无法打开时，先在手机上启动一次高德再试。",
                            color = DashboardPalette.secondaryText,
                            fontSize = 12.sp,
                        )
                    }
                    if (!unrestricted) {
                        TextButton(onClick = ::openAppDetails, modifier = Modifier.fillMaxWidth()) {
                            Text("锁屏会断流 · 把省电策略设为「无限制」", color = DashboardPalette.statusOrange)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun DashboardBrowserCard(service: ProjectionService?, state: ProjectionState) {
        if (state.model != InstrumentModel.BROWSER) return
        val address = state.browserUrl ?: remember(state.browserUrl, state.carLifeRunning, resumed) {
            service?.browserAddress()?.let { "http://${it.hostAddress}:9888/" }
        }
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CardEyebrow("局域网浏览器访问")
                Text("兼容模式（HTTP）", color = DashboardPalette.secondaryText, fontSize = 12.sp)
                if (address != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(
                                    address.removeSuffix("/"),
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    color = DashboardPalette.primaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        SecondaryPillButton("复制") {
                            getSystemService(android.content.ClipboardManager::class.java)
                                .setPrimaryClip(android.content.ClipData.newPlainText("局域网浏览器地址", address))
                        }
                    }
                }
                Text(
                    if (address == null) "请先连接 Wi-Fi" else if (state.browserUrl == null) "启动 CarLife 后可访问" else "接收设备需与手机连接同一 Wi-Fi",
                    color = DashboardPalette.secondaryText,
                    fontSize = 12.sp,
                )
                if (state.carLifeRunning && state.browserUrl == null) {
                    Text(state.output, color = DashboardPalette.secondaryText, fontSize = 12.sp)
                    TextButton(onClick = { service?.startBrowser() }) { Text("重试") }
                }
            }
        }
    }

    @Composable
    private fun DashboardInstrumentCard(state: ProjectionState, showOutput: () -> Unit) {
        if (!state.model.isInstrument) return
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CardEyebrow(state.vehicleLabel.ifBlank { "摩托车仪表连接" })
                Text(
                    when {
                        state.connecting -> "连接期间请保持仪表在投屏页面。"
                        state.connected -> state.output
                        state.model.is500rr -> "退出原厂投屏，手机加入仪表 Wi-Fi，再到连接设置核对网关。"
                        state.model == InstrumentModel.ZONGSHEN_RC401 -> "让仪表加入手机热点，再到连接设置填写仪表 IP。"
                        else -> "让仪表进入投屏模式，再到连接设置扫描并选择仪表。"
                    },
                    color = DashboardPalette.primaryText,
                    fontSize = 14.sp,
                )
                Text(state.connection, color = DashboardPalette.secondaryText, fontSize = 12.sp)
                SecondaryPillButton("连接设置", modifier = Modifier.fillMaxWidth(), onClick = showOutput)
            }
        }
    }

    @Composable
    private fun DashboardDisplaySettingsCard(
        state: ProjectionState,
        profile: DashboardVehicle,
        showOutput: () -> Unit,
        editVehicle: () -> Unit,
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CardEyebrow("显示设置")
                Spacer(Modifier.height(6.dp))
                DashboardInfoRow("车机画面", "${state.width}×${state.height} · ${state.displayFps} FPS",
                    Icons.Outlined.Build, onClick = showOutput)
                DashboardInfoRow("当前输出", state.model.title, Icons.Outlined.Share, onClick = showOutput)
                DashboardInfoRow("首页车辆", "${profile.brand} ${profile.model}".trim(),
                    Icons.Outlined.Home, onClick = editVehicle)
            }
        }
    }

    /** 首页规格副行与投屏页仪表连接模块共用的实时帧率文案（待机 / 未出画显示占位符）。 */
    private fun posterSpecText(state: ProjectionState): String {
        val active = state.carLifeRunning && state.pictureReady &&
            (state.liveReceiveFps > 0f || state.livePreviewFps > 0f)
        return if (active) {
            String.format(
                java.util.Locale.ROOT, "接收 %.1f / 预览 %.1f FPS",
                state.liveReceiveFps, state.livePreviewFps,
            )
        } else "接收 — / 预览 — FPS"
    }

    private fun posterInstrumentChannel(state: ProjectionState): String = when {
        state.imported != null -> "车型库"
        state.model.isSymYunmo -> "三阳 Yunmo · 8200"
        else -> "EasyConn · 10930"
    }

    /** 投屏页「摩托车仪表连接」模块：沿用经典首页 DashboardInstrumentCard 的内容并补齐实时输出信息。 */
    @Composable
    private fun PosterLiveInstrumentCard(state: ProjectionState, onShowOutput: () -> Unit) {
        if (!state.model.isInstrument) return
        val connected = state.connected && state.pictureReady
        val connecting = state.connecting || state.carLifeRunning
        val statusColor = when {
            connected -> UiColor(0xFF1AAD66)
            connecting -> UiColor(0xFFE5A024)
            else -> UiColor(0xFF9AA1AC)
        }
        val statusText = when {
            connected -> "已连接"
            connecting -> "连接中"
            else -> "未连接"
        }
        val statusBg = when {
            connected -> UiColor(0x1F1AAD66)
            connecting -> UiColor(0x1FE5A024)
            else -> UiColor(0x1F9AA1AC)
        }
        val statusTextColor = when {
            connected -> UiColor(0xFF15824E)
            connecting -> UiColor(0xFFB8750B)
            else -> UiColor(0xFF7A8392)
        }
        val cardShape = RoundedCornerShape(24.dp)
        val rowShape = RoundedCornerShape(14.dp)
        Column(
            Modifier.fillMaxWidth()
                .clip(cardShape)
                .background(Brush.verticalGradient(listOf(UiColor(0xF2FFFFFF), UiColor(0xD1FFFFFF))), cardShape)
                .border(1.dp, UiColor(0xF5FFFFFF), cardShape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.vehicleLabel.ifBlank { "摩托车仪表连接" },
                    color = UiColor(0xFF667799), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Row(
                    Modifier.clip(RoundedCornerShape(11.dp))
                        .background(statusBg)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(statusColor))
                    Text(statusText, color = statusTextColor, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Text(
                when {
                    state.connecting -> "连接期间请保持仪表在投屏页面。"
                    state.connected -> state.output
                    state.model.is500rr -> "退出原厂投屏，手机加入仪表 Wi-Fi，再到连接设置核对网关。"
                    state.model == InstrumentModel.ZONGSHEN_RC401 -> "让仪表加入手机热点，再到连接设置填写仪表 IP。"
                    else -> "让仪表进入投屏模式，再到连接设置扫描并选择仪表。"
                },
                color = UiColor(0xFF1D1F22), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Column(
                Modifier.fillMaxWidth().clip(rowShape)
                    .background(UiColor(0xC7ECF0F7), rowShape)
                    .border(1.dp, UiColor(0x0F2F3E6E), rowShape)
                    .padding(horizontal = 12.dp, vertical = 2.dp),
            ) {
                val rows = listOf(
                    "连接通道" to posterInstrumentChannel(state),
                    "实时输出" to "${state.width}×${state.height} · ${posterSpecText(state)}",
                    "连接状态" to if (connected) "已连接 · 投屏中" else dashboardInstrumentValue(state),
                )
                rows.forEachIndexed { index, (key, value) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 27.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            key, color = UiColor(0xFF7A8392), fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f),
                        )
                        Text(
                            value,
                            color = if (index == 2 && connected) UiColor(0xFF15824E) else UiColor(0xFF1D1F22),
                            fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (index < rows.lastIndex) {
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(UiColor(0x0F2F3E6E)))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(20.dp))
                    .background(UiColor(0x1A4B7BF5))
                    .border(1.dp, UiColor(0x384B7BF5), RoundedCornerShape(20.dp))
                    .clickable(onClick = onShowOutput),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("连接设置  ›", color = UiColor(0xFF2652E0), fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }

    @Composable
    private fun PosterLiveHome(
        service: ProjectionService,
        state: ProjectionState,
        fullScreen: () -> Unit,
        vehicleProfile: DashboardVehicle,
        autoPip: Boolean,
        onToggleAutoPip: (Boolean) -> Unit,
        onOpenPiP: () -> Unit,
        onOpenBatterySettings: () -> Unit,
        onShowOutput: () -> Unit,
        onBackHome: () -> Unit,
        onStop: () -> Unit,
    ) {
        val profile = resolveDashboardVehicle(vehicleProfile, state)
        val title = profile.model.ifBlank { state.model.title }
        val dark = isAppDarkTheme()
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().background(PosterColors.topBar).statusBarsPadding()) {
                PosterLiveTopBar(title = title, onHome = onBackHome)
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.carLifeRunning && state.pictureReady) {
                    DashboardLivePreview(service, state, fullScreen, showFpsTag = true)
                }
                PosterLiveInstrumentCard(state, onShowOutput)
                DashboardDisplaySettingsCard(state, profile, onShowOutput) { }
                DashboardAutomationCard(state, service, autoPip, onToggleAutoPip, onOpenPiP, onOpenBatterySettings)
            }
            Row(
                Modifier.fillMaxWidth().background(PosterColors.topBar).navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (dark) UiColor(0xFF252C3B) else UiColor.White)
                        .border(1.dp, if (dark) UiColor(0x26FFFFFF) else UiColor(0xFFE1E6EF), RoundedCornerShape(16.dp))
                        .clickable(onClick = onBackHome),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Home, contentDescription = null, tint = PosterColors.ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("返回首页", color = PosterColors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(UiColor(0xFFF06A6A), UiColor(0xFFD53B3B))))
                        .clickable(onClick = onStop),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = UiColor.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("结束投屏", color = UiColor.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }

    @Composable
    private fun DashboardHome(
        service: ProjectionService?,
        state: ProjectionState,
        showOutput: () -> Unit,
        fullScreen: () -> Unit,
        showLiveSurface: Boolean,
        vehicleProfile: DashboardVehicle,
        vehicleHero: ImageBitmap?,
        editVehicle: () -> Unit,
        autoPip: Boolean,
        onToggleAutoPip: (Boolean) -> Unit,
        onOpenPiP: () -> Unit,
        onOpenBatterySettings: () -> Unit,
    ) {
        val profile = resolveDashboardVehicle(vehicleProfile, state)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DashboardHeader()
            if (service != null && state.carLifeRunning && showLiveSurface) {
                DashboardLivePreview(service, state, fullScreen)
            }
            DashboardVehicleCard(profile, state, vehicleHero) { editVehicle() }
            DashboardConnectCard(service, state, showOutput)
            DashboardBrowserCard(service, state)
            DashboardInstrumentCard(state, showOutput)
            DashboardDisplaySettingsCard(state, profile, showOutput) { editVehicle() }
            DashboardAutomationCard(state, service, autoPip, onToggleAutoPip, onOpenPiP, onOpenBatterySettings)
        }
    }

    @Composable
    private fun DashboardAutomationCard(
        state: ProjectionState,
        service: ProjectionService?,
        autoPip: Boolean,
        onToggleAutoPip: (Boolean) -> Unit,
        onOpenPiP: () -> Unit,
        onOpenBatterySettings: () -> Unit,
    ) {
        val host = selectedHost
        val hostUnrestricted = remember(host, batteryRefresh) {
            host?.let { isUnrestricted(it.packageName) } ?: true
        }
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CardEyebrow("启动与后台")
                Spacer(Modifier.height(6.dp))
                DashboardSwitchRow(
                    title = "打开 App 自动启动",
                    subtitle = "前台检测到车机后自动启动 CarLife，可随时关闭",
                    checked = state.autoStartOnOpen,
                    onCheckedChange = { service?.setAutoStartOnOpen(it) },
                    icon = Icons.Outlined.PlayArrow,
                    enabled = service != null,
                )
                DashboardSwitchRow(
                    title = "离开 App 自动画中画",
                    subtitle = "投屏时切到后台自动进入悬浮窗",
                    checked = autoPip,
                    onCheckedChange = onToggleAutoPip,
                    icon = Icons.Outlined.Share,
                )
                DashboardInfoRow(
                    title = "立即开启画中画",
                    value = if (state.carLifeRunning && state.pictureReady) "悬浮窗" else "投屏后可用",
                    icon = Icons.Outlined.Home,
                    enabled = state.carLifeRunning && state.pictureReady,
                    onClick = onOpenPiP,
                )
                DashboardInfoRow(
                    title = "后台保持（省电策略）",
                    value = if (unrestricted) "已允许" else "去设置",
                    icon = Icons.Outlined.CheckCircle,
                    onClick = onOpenBatterySettings,
                )
                if (host != null) {
                    // 当前宿主省电策略：与「后台保持（省电策略）」同款行样式，显示宿主名称。
                    DashboardInfoRow(
                        title = "${host.title} 省电策略",
                        value = if (hostUnrestricted) "已允许" else "去设置",
                        icon = Icons.Outlined.CheckCircle,
                        onClick = { openHostBatterySettings(host) },
                    )
                    // Android 无统一 API 查询宿主「自启动 / 后台活动」，固定常驻提醒（不可点击）。
                    Text(
                        "请在宿主应用信息中允许「自启动/后台活动」，投屏时不要划掉${host.title}。",
                        color = DashboardPalette.secondaryText,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(start = 29.dp, end = 2.dp, top = 2.dp, bottom = 4.dp),
                    )
                }
            }
        }
    }

    @Composable
    private fun DashboardWifi(service: ProjectionService?, state: ProjectionState) {
        var refreshKey by remember { mutableStateOf(0) }
        val snapshot = remember(refreshKey, state.browserUrl, state.carLifeRunning, resumed) {
            wifiSnapshot(service)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("WiFi 设置", color = DashboardPalette.primaryText, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text("加入仪表热点，保持连接稳定", color = DashboardPalette.secondaryText, fontSize = 14.sp,
                    fontWeight = FontWeight.Medium)
            }
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CardEyebrow("当前网络")
                    Text(
                        snapshot.first,
                        color = DashboardPalette.primaryText,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("本机 ${snapshot.second}", color = DashboardPalette.secondaryText, fontSize = 13.sp,
                        fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryPillButton("打开 Wi-Fi 设置", modifier = Modifier.weight(1f),
                            icon = Icons.Outlined.Settings) {
                            open("", android.provider.Settings.ACTION_WIFI_SETTINGS)
                        }
                        SecondaryPillButton("刷新", modifier = Modifier.weight(1f), icon = Icons.Outlined.Refresh) {
                            refreshKey++
                        }
                    }
                }
            }
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardEyebrow("连接步骤")
                    Text(
                        "1. 在系统 Wi-Fi 中加入仪表热点或与车机相同的 Wi-Fi\n" +
                            "2. 回到「显示设置」选择当前输出并启动本机 CarLife\n" +
                            "3. 仪表模式下在「设置 → 输出设置」扫描并连接仪表",
                        color = DashboardPalette.secondaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }

    @Composable
    private fun InstrumentStatus(
        service: ProjectionService, state: ProjectionState, showPairing: () -> Unit, onHome: Boolean = false,
    ) {
        val model = state.model
        var now by remember(state.outputStartedMs, state.lastReplyMs) {
            androidx.compose.runtime.mutableLongStateOf(android.os.SystemClock.elapsedRealtime())
        }
        LaunchedEffect(state.outputStartedMs, state.lastReplyMs) {
            if (model.supportsVehicleBle && state.outputRunning) {
                val deadline = maxOf(state.outputStartedMs, state.lastReplyMs) + REPLY_WINDOW_MS
                kotlinx.coroutines.delay((deadline - now).coerceAtLeast(0))
                now = android.os.SystemClock.elapsedRealtime()
            }
        }
        val reply = state.dashboardReply(now)
        val prompt = when {
            state.connecting -> state.connection
            !state.connected && state.existingPeer != null -> "发现已有 P2P 连接，请在连接设置中选择仪表"
            !state.connected && state.hotspot != null -> "检测到 Wi-Fi，请在连接设置中确认仪表热点"
            !state.connected && state.pictureReady -> "手机已有画面，仪表尚未连接 · " + model.connectionMethod
            !state.connected -> "仪表尚未连接 · " + model.connectionMethod
            !state.outputRunning -> state.connection
            reply != null -> reply
            else -> state.output
        }
        if (onHome || reply != null) {
            Text(prompt, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        }
        if (onHome && state.model == InstrumentModel.LIKEMOTO && state.carLifeRunning &&
            !state.connected && !state.connecting && !state.outputRunning) {
            val peer = service.rememberedPeer(state.model)
            if (peer != null) {
                FilledTonalButton(onClick = {
                    if (!service.connectRememberedPeer()) service.inspectConnections()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("自动连接仪表 ${peer.name()}")
                }
            }
        }
        if (onHome && !state.connected && !state.connecting && !state.carLifeRunning) {
            Text(model.setup, style = MaterialTheme.typography.bodySmall)
        } else if (!state.outputRunning && state.carLifeRunning && !state.connecting) {
            val detail = if (!state.connected && state.connection != "仪表未连接") state.connection else state.output
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        if (model.supportsVehicleBle) {
            val ble by service.vehicleBle.state.collectAsState()
            val needsHelp = reply == NO_REPLY || state.carLifeRunning && !state.outputRunning && ble.saved != null && !ble.busy
            var expanded by remember(model) { mutableStateOf(false) }
            if (needsHelp || expanded) {
                Text(when {
                    ble.saved != null -> "检查已选车辆与当前仪表的关联。若九号出行更新了密钥，请重新配对。"
                    !state.carLifeRunning -> "先启动本机 CarLife，再到九号出行开启投屏导航。也可以在这里配对车辆，启动时自动唤醒仪表。"
                    else -> model.pairingTip
                },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilledTonalButton(onClick = {
                    if (state.testPattern) service.stopTest()
                    if (state.carLifeRunning) service.stopCarLife()
                    showPairing()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.canChangeModel) "前往车辆配对" else "停止投屏并前往车辆配对")
                }
            } else {
                TextButton(onClick = { expanded = true }) { Text("没有画面？查看九号车辆配对方法") }
            }
        }
    }

    @Composable
    private fun DashboardVehicleDialog(
        profile: DashboardVehicle,
        defaults: DashboardVehicle,
        imageSource: String,
        hasCatalogImage: Boolean,
        dismiss: () -> Unit,
        pickCatalog: () -> Unit,
        clearImage: () -> Unit,
        save: (DashboardVehicle) -> Unit,
    ) {
        var brand by remember { mutableStateOf(profile.brand) }
        var model by remember { mutableStateOf(profile.model) }
        var color by remember { mutableStateOf(profile.color) }
        var year by remember { mutableStateOf(profile.year) }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("首页车辆") },
            text = {
                Column(
                    Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("车辆图片",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(imageSource,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = pickCatalog) { Text("从官方车型库选择") }
                        if (hasCatalogImage) {
                            TextButton(onClick = clearImage) { Text("使用默认外观") }
                        }
                    }
                    HorizontalDivider()
                    androidx.compose.material3.OutlinedTextField(brand, { brand = it.take(24) },
                        singleLine = true, label = { Text("品牌 / 车系（默认 ${defaults.brand}）") })
                    androidx.compose.material3.OutlinedTextField(model, { model = it.take(24) },
                        singleLine = true, label = { Text("车型（默认 ${defaults.model}）") })
                    androidx.compose.material3.OutlinedTextField(color, { color = it.take(16) },
                        singleLine = true, label = { Text("颜色（默认 ${defaults.color}）") })
                    androidx.compose.material3.OutlinedTextField(year, { year = it.take(6) },
                        singleLine = true, label = { Text("年份（默认 ${defaults.year}）") })
                    Text("仅用于首页车辆卡片展示，不影响实际投屏和仪表连接。官方车型库从 GitHub 远程读取，按需下载并缓存图片。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    save(DashboardVehicle(brand.trim(), model.trim(), color.trim(), year.trim()))
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { save(DashboardVehicle()) }) { Text("恢复默认") }
            },
        )
    }

    private fun dashboardPrefs() = getSharedPreferences("dashboard_vehicle", MODE_PRIVATE)

    private fun loadDashboardVehicle(): DashboardVehicle {
        val prefs = dashboardPrefs()
        return DashboardVehicle(
            prefs.getString("brand", "").orEmpty(),
            prefs.getString("model", "").orEmpty(),
            prefs.getString("color", "").orEmpty(),
            prefs.getString("year", "").orEmpty(),
        )
    }

    private fun saveDashboardVehicle(vehicle: DashboardVehicle) {
        dashboardPrefs().edit()
            .putString("brand", vehicle.brand)
            .putString("model", vehicle.model)
            .putString("color", vehicle.color)
            .putString("year", vehicle.year)
            .apply()
    }

    private fun defaultDashboardVehicle(state: ProjectionState): DashboardVehicle =
        if (state.model == InstrumentModel.BROWSER) DashboardVehicle("CarPlay", "浏览器", "局域网", "2026")
        else DashboardVehicle("仪表", state.model.title, "深海蓝", "2026")

    private fun resolveDashboardVehicle(profile: DashboardVehicle, state: ProjectionState): DashboardVehicle {
        val fallback = defaultDashboardVehicle(state)
        return DashboardVehicle(
            profile.brand.ifBlank { fallback.brand },
            profile.model.ifBlank { fallback.model },
            profile.color.ifBlank { fallback.color },
            profile.year.ifBlank { fallback.year },
        )
    }

    private fun dashboardStatusText(state: ProjectionState): String = when {
        state.carLifeRunning -> if (state.pictureReady) "运行中" else "连接中"
        state.outputRunning -> "运行中"
        state.connecting -> "连接中"
        else -> "准备就绪"
    }

    @Composable
    private fun dashboardStatusColor(state: ProjectionState): UiColor = when {
        state.carLifeRunning || state.outputRunning || state.connecting -> DashboardPalette.accentStrong
        else -> DashboardPalette.statusGreen
    }

    private fun dashboardLocalAddress(state: ProjectionState): String? {
        val fromBrowser = state.browserUrl?.let { runCatching { android.net.Uri.parse(it).host }.getOrNull() }
        if (!fromBrowser.isNullOrBlank()) return fromBrowser
        return runCatching {
            val cm = getSystemService(android.net.ConnectivityManager::class.java)
            val lp = cm?.getLinkProperties(cm.activeNetwork)
            lp?.linkAddresses?.firstOrNull { it.address is java.net.Inet4Address && !it.address.isLoopbackAddress }
                ?.address?.hostAddress
        }.getOrNull()
    }

    private fun dashboardWifiValue(state: ProjectionState): String {
        val host = dashboardLocalAddress(state)
        return host ?: if (state.connected) "已连接" else "未连接"
    }

    private fun dashboardInstrumentValue(state: ProjectionState): String = when {
        !state.model.isInstrument -> "不适用"
        state.connected -> "已连接"
        state.connecting -> "连接中…"
        else -> "未连接"
    }

    private fun dashboardPlaybackValue(state: ProjectionState): String = when {
        state.outputRunning -> if (state.pictureReady) "正在投屏" else "等待画面"
        state.carLifeRunning -> if (state.pictureReady) "正在投屏" else "等待画面"
        state.connecting -> "连接中…"
        else -> "未启动"
    }

    /** 读取当前 Wi-Fi 名称与本机 IPv4；无权限时退回系统地址。 */
    private fun wifiSnapshot(service: ProjectionService?): Pair<String, String> {
        val rawSsid = runCatching {
            @Suppress("DEPRECATION")
            getSystemService(android.net.wifi.WifiManager::class.java)?.connectionInfo?.ssid
        }.getOrNull()?.removeSurrounding("\"")
        val ssid = rawSsid?.takeIf { it.isNotBlank() && !it.contains("<unknown") && it != "0x" }
        val ip = runCatching {
            val cm = getSystemService(android.net.ConnectivityManager::class.java)
            val lp = cm?.getLinkProperties(cm.activeNetwork)
            lp?.linkAddresses?.firstOrNull { it.address is java.net.Inet4Address && !it.address.isLoopbackAddress }
                ?.address?.hostAddress
        }.getOrNull() ?: runCatching { service?.browserAddress()?.hostAddress }.getOrNull()
        val name = ssid ?: if (ip != null) "已连接 Wi-Fi" else "未连接 Wi-Fi"
        return name to (ip ?: "未获取到地址")
    }

    @Composable
    private fun ModelSelector(service: ProjectionService, state: ProjectionState) {
        var expanded by remember { mutableStateOf(false) }
        var brand by remember { mutableStateOf<String?>(null) }
        var managing by remember { mutableStateOf(false) }
        if (managing) VehicleProfileDialog(service) { managing = false }
        val enabled = state.canChangeModel
        fun dismiss() {
            expanded = false
            brand = null
        }
        Box {
            Setting(Icons.Outlined.Share, Indigo, "当前输出", (state.imported?.name ?: state.model.title), enabled = enabled, selector = true,
                subtitle = when {
                    state.testPattern -> "停止动态测试图后可切换"
                    !enabled -> "停止 CarLife 后可切换"
                    state.connected || state.connecting -> "换档会结束当前仪表连接"
                    else -> null
                }) {
                expanded = true
            }
            DropdownMenu(expanded && enabled, ::dismiss, modifier = Modifier.widthIn(min = 216.dp)) {
                val choose: (InstrumentModel) -> Unit = { model ->
                    service.selectModel(model)
                    dismiss()
                }
                OutputPresetItem(InstrumentModel.BROWSER, state.model, choose)
                HorizontalDivider()
                DropdownMenuItem(text = { Text("导入与管理车型预设") }, onClick = {
                    dismiss()
                    managing = true
                })
                if (expanded) remember(expanded, state.imported) { service.profiles() }.forEach { item ->
                    DropdownMenuItem(text = { Text(item.name) },
                        leadingIcon = { OutputSelectionMark(state.imported?.id == item.id) },
                        onClick = { service.selectModel(InstrumentModel.IMPORTED,item); dismiss() })
                }
                HorizontalDivider()
                instrumentBrands.forEach { (name, models) ->
                    val showModels = brand == name
                    DropdownMenuItem(
                        text = { Text(name, fontWeight = if (showModels) FontWeight.SemiBold else FontWeight.Normal) },
                        onClick = { brand = if (showModels) null else name },
                        leadingIcon = { OutputSelectionMark(state.model in models) },
                        trailingIcon = {
                            Icon(
                                if (showModels) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                if (showModels) "收起" else "展开",
                            )
                        },
                    )
                    if (showModels) {
                        models.forEach { model ->
                            OutputPresetItem(model, state.model, choose, Modifier.padding(start = 18.dp))
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun OutputPresetItem(
        model: InstrumentModel,
        selected: InstrumentModel,
        choose: (InstrumentModel) -> Unit,
        modifier: Modifier = Modifier,
    ) {
        DropdownMenuItem(
            text = { Text(model.title) },
            onClick = { choose(model) },
            modifier = modifier,
            leadingIcon = { OutputSelectionMark(model == selected) },
        )
    }

    @Composable
    private fun OutputSelectionMark(selected: Boolean) {
        if (selected) Icon(Icons.Outlined.Check, "当前选中")
        else Spacer(Modifier.size(24.dp))
    }

    @Composable
    private fun HotspotChoice(service: ProjectionService, state: ProjectionState) {
        val model = state.model
        val ap = state.hotspot
        var gateway by remember(model, ap?.gateway) {
            mutableStateOf(service.instrumentGateway().ifBlank { ap?.gateway.orEmpty() })
        }
        // fork 侧修复：Wi-Fi 重扫每次生成新 Hotspot（ssid/bssid/gateway 可见性变化都会改变相等性），
        // confirming 不能以 ap 为 key，否则确认弹窗出现后随下次重扫立即消失。
        // confirming 只随车型重置；保留最近一次非空热点供弹窗展示，确认连接时以当前值为准（连接服务会再次校验）。
        var confirming by remember(model) { mutableStateOf(false) }
        var lastAp by remember { mutableStateOf<Hotspot?>(null) }
        SideEffect { if (ap != null) lastAp = ap }
        val dialogAp = ap ?: lastAp
        if (model.usesManualGateway) {
            androidx.compose.material3.OutlinedTextField(
                value = gateway, singleLine = true,
                onValueChange = { gateway = it.trim().take(15) },
                label = { Text("仪表热点网关 IPv4") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }
        if (ap != null) {
            if (model.usesNamedAp && ap.ssid == null &&
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                Setting(Icons.Outlined.Settings, Blue, "允许读取热点名称", subtitle = "需要精确位置权限和系统定位开关") {
                    instrumentHotspotPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                }
            } else {
                Setting(Icons.Outlined.Share, Indigo, "使用当前热点", subtitle = ap.label, enabled = !model.usesManualGateway || gateway.isNotBlank()) {
                    confirming = true
                }
            }
            if (dialogAp != null && confirming) AlertDialog(
                onDismissRequest = { confirming = false },
                title = { Text("确认这是仪表热点？") },
                text = { Text(dialogAp.label + "\n请确认手机已连接自己的仪表热点。连接后可能立即投屏，切勿选择家庭或办公网络。") },
                confirmButton = { TextButton(onClick = {
                    confirming = false
                    val target = ap ?: dialogAp
                    if (target != null) service.connectInstrumentAp(target, gateway)
                }) { Text("确认连接") } },
                dismissButton = { TextButton(onClick = { confirming = false }) { Text("取消") } })
        }
    }

    @Composable
    private fun Output(service: ProjectionService, state: ProjectionState, showPairing: () -> Unit) {
        Group { ModelSelector(service, state) }
        if (!state.model.isInstrument) {
            if (state.model == InstrumentModel.BROWSER) {
                Group("浏览器访问") {
                    Text("让接收设备连接本机热点，或让两台设备加入同一 Wi-Fi。启动 CarLife 后，用接收设备的浏览器打开首页显示的地址。", Modifier.padding(16.dp))
                    state.browserScreens.forEach { size ->
                        Rule()
                        Setting(Icons.Outlined.CheckCircle, Blue, "接收页尺寸", size)
                    }
                }
            }
            return
        }
        var readingInstrumentQr by remember(state.model) { mutableStateOf(false) }
        LaunchedEffect(state.model, state.imported, resumed, state.connected, state.connecting) {
            if (resumed && !state.connected && !state.connecting) service.inspectConnections()
        }
        if (readingInstrumentQr && (state.model.hasInstrumentQr || state.imported?.wifi?.qr == true)) InstrumentQrDialog { readingInstrumentQr = false }
        if (state.model.usesThinkerRide) ThinkerRideDashboard(service, state)
        if (!state.model.usesEasyConnBle || state.connected || state.connecting) Group("仪表连接") {
            if (state.connected || state.connecting) {
                Setting(Icons.Outlined.CheckCircle, if (state.connected) Green else Orange, state.connection)
            }
            if (!state.connected && (state.model.hasInstrumentQr || state.imported?.wifi?.qr == true)) {
                Setting(Icons.Outlined.Share, Indigo, "仪表二维码", subtitle = "扫码、从图片或文本读取配网信息") { readingInstrumentQr = true }
            }
            if (!state.connected && state.model == InstrumentModel.ZONGSHEN_RC401) {
                var address by remember { mutableStateOf("") }
                androidx.compose.material3.OutlinedTextField(
                    value = address, singleLine = true,
                    onValueChange = { address = it.trim().take(15) },
                    label = { Text("热点设备列表中的仪表 IPv4 地址") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                Setting(Icons.Outlined.Share, Indigo, "使用本机热点连接仪表", enabled = address.isNotBlank()) {
                    service.connectRc401(address)
                }
            } else if (!state.connected && !state.connecting && (state.model.supportsPeer || state.model.supportsAp)) {
                if (state.model == InstrumentModel.LIKEMOTO) {
                    val rememberedPeer = service.rememberedPeer(state.model)
                    if (rememberedPeer != null && state.model.matches(rememberedPeer.name())) {
                        Setting(Icons.Outlined.Refresh, Blue, "重连 ${rememberedPeer.name()}",
                            subtitle = "已记住的 P2P 仪表") {
                            service.connectRememberedPeer()
                        }
                        Rule()
                    }
                }
                if (state.model.supportsPeer) {
                    Setting(Icons.Outlined.Search, Blue, "扫描 P2P 仪表", onClick = ::scan)
                    val current = state.existingPeer
                    if (current != null) {
                        Rule()
                        Setting(Icons.Outlined.CheckCircle, Green, current.name(), "已连接",
                            subtitle = if (!state.model.matchesP2p(current.name(), state.showAllP2pDevices)) "与当前车型不匹配" else null,
                            enabled = state.model.matchesP2p(current.name(), state.showAllP2pDevices)) {
                            service.reusePeer(current)
                        }
                    }
                    val available = state.peers.filter {
                        !it.deviceAddress.equals(current?.mac(), true) &&
                            state.model.matchesP2p(it.deviceName, state.showAllP2pDevices)
                    }.distinctBy { it.deviceAddress }.sortedBy { it.deviceName.orEmpty() }
                    available.forEach { device ->
                        Rule()
                        Setting(ImageVector.vectorResource(R.drawable.ic_output_screen), Indigo,
                            device.deviceName.orEmpty().ifBlank { "未命名设备" }, subtitle = device.deviceAddress) {
                            service.connect(device)
                        }
                    }
                    if (current == null && available.isEmpty() && state.connection !in listOf("", "仪表未连接")) {
                        Hint(if (state.connection == "已完成搜索") "未找到匹配的仪表，可开启下方开关查看其他设备。" else state.connection)
                    }
                    Rule()
                    Setting(Icons.Outlined.Settings, Gray, "显示全部 P2P 设备", trailing = {
                        Switch(state.showAllP2pDevices, onCheckedChange = service::setShowAllP2pDevices)
                    })
                    if (wifiPermissionDenied) {
                        Text("请在应用权限中允许附近 Wi-Fi 设备或精确位置，然后重新扫描。",
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = {
                            open("package:$packageName", android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("打开应用权限设置") }
                    }
                }
                if (state.model.supportsAp && (state.imported == null || state.imported.rules != null)) {
                    Rule()
                    ApScan(service, state)
                }
            }
            if (state.connected || state.connecting) {
                Rule()
                Setting(Icons.Outlined.Close, Red, "断开仪表", onClick = service::disconnect)
            }
        }
        if (state.model.usesEasyConnBle) EasyConnBleDashboard(service, state)
        if (state.connected || state.testPattern || state.outputRunning) Group("投屏与测试") {
            state.outputFailure?.let { Hint(it) }
            if (state.model.supportsVehicleBle && state.outputRunning) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    InstrumentStatus(service, state, showPairing)
                }
            }
            if (state.testPattern) {
                Setting(ImageVector.vectorResource(R.drawable.ic_stop_screen), Red, "停止测试") { service.stopTest() }
            } else if (state.outputRunning) {
                Setting(ImageVector.vectorResource(R.drawable.ic_stop_screen), Red, "停止仪表投屏") { service.pauseOutput() }
            } else if (state.carLifeRunning) {
                Setting(Icons.Outlined.PlayArrow, Blue, "投送 CarLife", enabled = state.connected) {
                    service.resumeOutput(hasWifiPermission())
                }
            } else {
                Setting(ImageVector.vectorResource(R.drawable.ic_test_grid), Orange, "动态测试图", subtitle = "无需启动 CarLife，检查仪表能否出画", enabled = state.connected) { service.startOutput(true) }
            }
        }
        if (state.model == InstrumentModel.HONDA_NS125LA && state.outputRunning) Group {
            Setting(Icons.Outlined.Refresh, Blue, "恢复仪表投屏页", onClick = service::restoreDashboard)
        }
        val profile = state.model.profile
        if (state.model.canProbe || profile?.easyConn() == true) Group("自动化与控制") {
            if (state.model.canProbe) {
                var automatic by remember(state.model) { mutableStateOf(service.automatic(state.model)) }
                Setting(Icons.Outlined.PlayArrow, Blue, "仪表应答后启动 CarLife",
                    subtitle = if (state.model == InstrumentModel.LIKEMOTO)
                        "仅在首页前台生效：自动连接已记住的仪表，应答后启动 CarLife。手动停止后，可重新打开此开关。"
                    else "仅在首页前台生效。手动停止后，可重新打开此开关。", trailing = {
                        Switch(automatic, { automatic = it; service.setAutomatic(it) })
                    })
            }
            if (profile?.isZeeho() == true) {
                Rule()
                InputOption(service, state.model, "instrument_buttons", "车把方向与媒体键")
            }
            if (profile?.isZeeho() == true || profile?.easyConn() == true || state.model == InstrumentModel.TAILING) {
                Rule()
                InputOption(service, state.model, "instrument_touch", "仪表触控回传")
            }
        }
        Group("帮助") {
            var expanded by remember(state.model) { mutableStateOf(false) }
            val method = if (state.imported != null && state.imported.rules == null) "P2P 直连" else state.model.connectionMethod
            Setting(Icons.AutoMirrored.Outlined.List, Blue, "连接说明", method,
                selector = true) { expanded = !expanded }
            if (expanded) Hint(when {
                state.imported == null -> state.model.setup
                state.imported.rules == null -> "连接九号 P2P 仪表，组主地址需为 " + state.imported.address
                else -> state.model.setup + " 目标地址为 " + state.imported.address
            })
            if (state.model.supportsVehicleBle && !state.outputRunning) {
                Rule()
                Setting(Icons.Outlined.Share, Blue, "九号车辆配对", subtitle = "连接后没有画面时使用", onClick = showPairing)
            }
        }
    }

    @Composable
    private fun HandlebarOptions(service: ProjectionService, state: ProjectionState) {
        var enabled by remember(state.model,state.imported) { mutableStateOf(service.inputEnabled("volume_keys")) }
        Group("车把按键（实验）") {
            Setting(Icons.Outlined.Settings, Blue, "映射音量键", subtitle = if (enabled)
                "仅在本应用前台投屏时接管音量键。部分车联组件不响应硬键。" else "适用于发送音量键的蓝牙车把", trailing = {
                Switch(enabled, { enabled = it; service.setInputEnabled("volume_keys",it) })
            })
            if (enabled) BarGesture.entries.forEach { gesture ->
                Rule()
                var action by remember(gesture,state.model,state.imported) { mutableStateOf(service.mapped(gesture)) }
                var open by remember { mutableStateOf(false) }
                Box {
                    Setting(Icons.Outlined.Build, Gray, gesture.title, action.title, selector = true) { open = true }
                    DropdownMenu(open, { open = false }) {
                        HandlebarAction.entries.forEach { choice ->
                            DropdownMenuItem(text = { Text(choice.title) }, onClick = {
                                action = choice
                                service.mapKey(gesture,choice)
                                open = false
                            })
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun InputOption(service: ProjectionService, model: InstrumentModel, key: String, label: String) {
        var enabled by remember(key,model) { mutableStateOf(service.inputEnabled(key)) }
        Setting(Icons.Outlined.Settings, Indigo, label, trailing = {
            Switch(enabled, { enabled = it; service.setInputEnabled(key,it) })
        })
    }

    @Composable
    private fun Hint(content: String) {
        Text(content, Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Suppress("DEPRECATION")
    @Composable
    private fun ApScan(service: ProjectionService, state: ProjectionState) {
        var request by remember(state.model) { mutableStateOf(apRequest) }
        val wifiProfile = state.imported?.wifi
        val presetId = state.imported?.id
        var names by remember(state.model, wifiProfile) { mutableStateOf(emptyList<PanelAp>()) }
        var choice by remember(state.model, wifiProfile) { mutableStateOf<PanelAp?>(null) }
        var copyTarget by remember(state.model, wifiProfile) { mutableStateOf<PanelAp?>(null) }
        var note by remember(state.model) { mutableStateOf("") }
        var rememberedVersion by remember(presetId) { mutableStateOf(0) }
        val remembered = remember(presetId, state.connected, rememberedVersion) {
            presetId?.let(service::rememberedProfileAp)
        }
        fun locationAllowed() = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        LaunchedEffect(apRequest) {
            if (request == apRequest) return@LaunchedEffect
            request = apRequest
            names = emptyList()
            service.inspectConnections()
            if (!locationAllowed()) {
                note = "扫描热点需要精确位置权限。也可以直接打开系统 Wi-Fi。"
                return@LaunchedEffect
            }
            val wifi = applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)
            note = "正在扫描附近热点…"
            val fresh = runCatching { wifi.startScan() }.getOrDefault(false)
            if (fresh) delay(3500)
            val scans = runCatching { wifi.scanResults }.getOrDefault(emptyList())
            names = scans.sortedByDescending { it.level }.mapNotNull {
                val name = it.SSID?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                PanelAp(name, it.BSSID.orEmpty())
            }.distinct()
            note = if (names.isEmpty()) "未发现热点，请检查系统定位和 Wi-Fi。"
                else "请选择自己的仪表热点，长按可复制名称或 MAC 地址。"
        }
        if (remembered != null && state.model == InstrumentModel.IMPORTED && state.imported?.rules != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !state.connected && !state.connecting) {
            Setting(
                icon = Icons.Outlined.CheckCircle,
                accent = Green,
                label = "重连 ${remembered.first.ssid}",
                detail = "已记住密码",
                subtitle = remembered.first.bssid.uppercase(java.util.Locale.US),
            ) {
                service.connectProfileAp(remembered.first, remembered.second, remember = true)
            }
            TextButton(
                onClick = {
                    presetId?.let(service::forgetProfileAp)
                    rememberedVersion++
                },
                modifier = Modifier.padding(horizontal = 10.dp),
            ) { Text("清除已记住的密码", color = MaterialTheme.colorScheme.error) }
            Rule()
        }
        Setting(Icons.Outlined.Search, Blue, "扫描 AP 仪表") {
            if (locationAllowed()) apRequest++
            else instrumentHotspotPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
        }
        if (state.hotspot != null) HotspotChoice(service, state)
        if (note.isNotEmpty()) {
            Hint(note)
            val nearby = names.filterNot { it.ssid == state.hotspot?.ssid && it.bssid.equals(state.hotspot?.bssid,true) }
                .sortedByDescending { ap -> wifiProfile?.let { ap.ssid.startsWith(it.prefix) } ?: state.model.matches(ap.ssid) }
            var expanded by remember(request) { mutableStateOf(false) }
            val visibleNames = if (expanded) nearby else nearby.take(4)
            visibleNames.forEach { ap ->
                Rule()
                val canConfigureInApp = state.model == InstrumentModel.IMPORTED && state.imported?.rules != null &&
                    runCatching { Target(ap.ssid, ap.bssid) }.isSuccess &&
                    (wifiProfile == null || wifiProfile.matchesHotspot(ap.ssid, ap.bssid))
                Setting(
                    icon = Icons.Outlined.Share,
                    accent = Indigo,
                    label = ap.ssid,
                    subtitle = ap.bssid.uppercase(java.util.Locale.US),
                    external = !canConfigureInApp,
                    onLongClick = { copyTarget = ap },
                ) {
                    if (canConfigureInApp) choice = ap
                    else open("", android.provider.Settings.ACTION_WIFI_SETTINGS)
                }
            }
            TextButton({ open("", android.provider.Settings.ACTION_WIFI_SETTINGS) }) { Text("打开系统 Wi-Fi") }
            copyTarget?.let { ap ->
                val mac = ap.bssid.trim().uppercase(java.util.Locale.US)
                fun copyText(label: String, text: String) {
                    getSystemService(android.content.ClipboardManager::class.java)
                        .setPrimaryClip(android.content.ClipData.newPlainText(label, text))
                    android.widget.Toast.makeText(this@MainActivity, "已复制$label：$text", android.widget.Toast.LENGTH_SHORT).show()
                    copyTarget = null
                }
                AlertDialog(
                    onDismissRequest = { copyTarget = null },
                    title = { Text("复制热点信息") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("名称：${ap.ssid}", style = MaterialTheme.typography.bodyMedium)
                            if (mac.isNotEmpty()) {
                                Text("MAC：$mac", style = MaterialTheme.typography.bodyMedium)
                            }
                            FilledTonalButton(
                                onClick = { copyText("名称", ap.ssid) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("复制名称") }
                            if (mac.isNotEmpty()) {
                                FilledTonalButton(
                                    onClick = { copyText("MAC 地址", mac) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("复制 MAC 地址") }
                            }
                        }
                    },
                    confirmButton = { TextButton({ copyTarget = null }) { Text("取消") } },
                )
            }
            choice?.let { ap ->
                val hint = wifiProfile?.passwordHint
                val presetPasswords = wifiProfile?.presetPasswords.orEmpty()
                val configs = wifiProfile?.choices(ap).orEmpty()
                val savedPass = remembered?.takeIf {
                    it.first.ssid == ap.ssid && it.first.bssid.equals(ap.bssid, true)
                }?.second
                var password by remember(ap, wifiProfile, savedPass) {
                    mutableStateOf(
                        savedPass ?: if (wifiProfile?.autoFillPassword == true) presetPasswords.firstOrNull().orEmpty() else ""
                    )
                }
                var rememberPassword by remember(ap, wifiProfile, savedPass) { mutableStateOf(savedPass != null) }
                AlertDialog(
                    onDismissRequest = { choice = null },
                    shape = RoundedCornerShape(24.dp),
                    title = { Text("连接仪表热点", fontWeight = FontWeight.SemiBold) },
                    text = {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            ap.ssid,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (savedPass != null) {
                                            Text(
                                                "已记住密码",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Green,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                    Text(
                                        ap.bssid.uppercase(java.util.Locale.US),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (hint != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        "密码提示：$hint",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            androidx.compose.material3.OutlinedTextField(
                                value = password,
                                onValueChange = { password = it.take(63) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                label = { Text("Wi-Fi 密码") },
                                placeholder = { Text(hint ?: "请输入 8–63 位 WPA2 密码") },
                                supportingText = if (password.isNotEmpty() && !validWpa2(password)) {
                                    { Text("WPA2 密码需为 8–63 位可见字符（当前 ${password.length} 位）") }
                                } else null,
                                trailingIcon = if (password.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { password = "" }) {
                                            Icon(Icons.Outlined.Close, "清空密码", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                } else null,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (presetPasswords.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "快捷填入",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        presetPasswords.forEach { candidate ->
                                            FilterChip(
                                                selected = password == candidate,
                                                onClick = { password = candidate },
                                                label = { Text(candidate, style = MaterialTheme.typography.bodySmall) },
                                            )
                                        }
                                    }
                                }
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("记住密码，下次启动 CarLife 时连接", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = rememberPassword, onCheckedChange = { rememberPassword = it })
                                }
                                Button(
                                    onClick = {
                                        choice = null
                                        service.connectProfileAp(ap, password, remember = rememberPassword)
                                    },
                                    enabled = validWpa2(password),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) { Text("连接此热点") }
                                Text(
                                    "通过系统弹窗申请仪表本地网络。部分手机会切换 Wi-Fi，停止投屏时将释放此连接。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (configs.isNotEmpty()) {
                                HorizontalDivider()
                                Text("预设已知配置", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                configs.forEach { config ->
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        FilledTonalButton(
                                            onClick = {
                                                choice = null
                                                service.connectProfileAp(ap, config.password, remember = rememberPassword)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("直连 · " + config.label) }
                                    }
                                }
                            }
                        }
                    },
                    dismissButton = {
                        TextButton({ open("", android.provider.Settings.ACTION_WIFI_SETTINGS) }) { Text("系统 Wi-Fi") }
                    },
                    confirmButton = {
                        TextButton({ choice = null }) { Text("取消") }
                    },
                )
            }
            if (nearby.size > 4) TextButton({ expanded = !expanded }, Modifier.padding(horizontal = 10.dp)) {
                Text(if (expanded) "收起" else "显示全部热点（" + nearby.size + "）")
            }
        }
    }

    @Composable
    private fun ThinkerRideDashboard(service: ProjectionService, state: ProjectionState) {
        val scan by service.thinkerRideScanner.state.collectAsState()
        val selected = state.thinkerRideDevice
        Group("仪表蓝牙") {
            Text("先扫描并选择自己的仪表蓝牙。开始投屏后，请按仪表提示确认配对，并在连接过程中长按仪表向上键（UP）开启投屏。",
                Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            Rule()
            Setting(Icons.Outlined.CheckCircle, Blue, selected?.name ?: "未选择仪表蓝牙", selected?.address, chevron = false)
            Rule()
            Setting(Icons.Outlined.Search, Blue, "扫描仪表蓝牙", enabled = !state.outputRunning && !scan.scanning,
                onClick = ::scanThinkerRide)
            if (scan.scanning) {
                Rule()
                Setting(Icons.Outlined.Close, Red, "停止蓝牙扫描") { service.thinkerRideScanner.stop() }
            }
            if (scan.status.isNotEmpty() && (scan.scanning || scan.devices.isEmpty() || selected == null)) {
                Text(scan.status, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            scan.devices.filter { it.address != selected?.address }.forEach { device ->
                Rule()
                Setting(Icons.Outlined.Share, Indigo, device.name, device.address, enabled = !state.outputRunning) {
                    service.selectThinkerRideDevice(device)
                }
            }
        }
    }

    @Composable
    private fun EasyConnBleDashboard(service: ProjectionService, state: ProjectionState) {
        val scan by service.easyConnBleScanner.state.collectAsState()
        val remembered = state.easyConnBleDevice
        Group("亿连蓝牙配网") {
            Text("请关闭手机个人热点、保持 Wi-Fi 与蓝牙开启，并在仪表进入「连接设置 → WIFI连接」二维码页面。点击仪表蓝牙（如 KY055D46）后会自动完成配网并建网。",
                Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            if (remembered != null) {
                Rule()
                Setting(Icons.Outlined.CheckCircle, Blue,
                    if (state.connected) "已连接 ${remembered.name}" else "重连 ${remembered.name}",
                    remembered.address,
                    enabled = !state.connected && !state.connecting,
                    chevron = !state.connected && !state.connecting) {
                    connectEasyConnBle(remembered)
                }
            }
            if (!state.connected && !state.connecting) {
                Rule()
                Setting(Icons.Outlined.Search, Blue, "扫描亿连仪表蓝牙", enabled = !scan.scanning) {
                    scanEasyConnBle(state.showAllP2pDevices)
                }
                Rule()
                Setting(Icons.Outlined.Settings, Gray, "显示全部附近蓝牙设备", trailing = {
                    Switch(state.showAllP2pDevices, onCheckedChange = service::setShowAllP2pDevices)
                })
                if (scan.scanning) {
                    Rule()
                    Setting(Icons.Outlined.Close, Red, "停止蓝牙扫描") { service.easyConnBleScanner.stop() }
                }
                if (scan.status.isNotEmpty()) {
                    Text(scan.status, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                scan.devices.forEach { device ->
                    Rule()
                    Setting(Icons.Outlined.Share, Indigo, device.name, device.address) {
                        connectEasyConnBle(device)
                    }
                }
            }
        }
    }

    @Composable
    private fun VehicleName(service: ProjectionService, state: ProjectionState) {
        var editingVehicle by remember { mutableStateOf(false) }
        var vehicleName by remember { mutableStateOf("") }
        Group("车辆名称") {
            Setting(Icons.Outlined.Build, Blue, "编辑显示名称", state.vehicleLabel.ifBlank { "使用默认名称" }) {
                vehicleName = state.vehicleLabel
                editingVehicle = true
            }
        }
        if (editingVehicle) {
            AlertDialog(onDismissRequest = { editingVehicle = false }, title = { Text("车辆名称") },
                text = {
                    androidx.compose.material3.OutlinedTextField(vehicleName, { vehicleName = it.take(40) },
                        singleLine = true, label = { Text("CarWithin 内的显示名称") })
                },
                confirmButton = {
                    TextButton(onClick = { service.setVehicleLabel(vehicleName); editingVehicle = false }) { Text("保存") }
                },
                dismissButton = { TextButton(onClick = { editingVehicle = false }) { Text("取消") } })
        }
    }

    @Composable
    private fun VehiclePairing(service: ProjectionService, state: ProjectionState) {
        val ble by service.vehicleBle.state.collectAsState()
        val available = !state.carLifeRunning && !state.outputRunning
        Group("九号车辆配对") {
            Text(PAIRING_STEPS, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            if (!available) {
                Setting(Icons.Outlined.Close, Red, "停止投屏以配对") {
                    service.stopTest()
                    service.stopCarLife()
                }
            }
            Rule()
            Text(ble.status, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium,
                color = if (ble.pressButton) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (ble.pressButton) FontWeight.Bold else FontWeight.Normal)
            Rule()
            Setting(Icons.Outlined.Search, Blue, "扫描九号车辆", enabled = available && !ble.busy) {
                requestVehicleAccess()
            }
            if (available && ble.busy) {
                Rule()
                Setting(Icons.Outlined.Close, Red, "取消扫描或配对") { service.vehicleBle.cancelPairing() }
            }
            ble.devices.filter { device -> ble.vehicles.none { it.address == device.address } }.forEach { vehicle ->
                Rule()
                Setting(Icons.Outlined.CheckCircle, Indigo, "配对 ${vehicle.name}", vehicle.address,
                    enabled = available && (!ble.busy || ble.scanning)) { requestVehicleAccess(vehicle) }
            }
            ble.vehicles.forEach { vehicle ->
                val selected = vehicle.address == ble.saved?.address
                Rule()
                Setting(Icons.Outlined.CheckCircle, Indigo, vehicle.name,
                    if (selected) "自动连接 · ${vehicle.address}" else vehicle.address,
                    enabled = available && !ble.busy) { service.vehicleBle.select(if (selected) null else vehicle) }
                if (selected && state.connected) {
                    Rule()
                    Setting(Icons.Outlined.Share, Indigo, "将已连接仪表关联到此车辆",
                        enabled = available && !ble.busy) { service.bindConnectedVehicleTarget() }
                }
                Rule()
                Setting(Icons.Outlined.Build, Blue, "重新配对（按 P 键）", enabled = available && !ble.busy) {
                    requestVehicleAccess(vehicle)
                }
                Rule()
                Setting(Icons.Outlined.Close, Red, "删除本机配对", enabled = available && !ble.busy) {
                    service.vehicleBle.forget(vehicle)
                }
            }
        }
    }

    private fun open(url: String, action: String = Intent.ACTION_VIEW) {
        runCatching { startActivity(Intent(action).apply { if (url.isNotEmpty()) data = android.net.Uri.parse(url) }) }
            .onFailure { android.widget.Toast.makeText(this, "找不到可打开此链接的应用", android.widget.Toast.LENGTH_SHORT).show() }
    }


    private fun hasWifiPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES
        else Manifest.permission.ACCESS_FINE_LOCATION
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun scan() {
        if (hasWifiPermission()) {
            wifiPermissionDenied = false
            projection?.scan()
        } else permissions.launch(
            if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
            else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
        )
    }

    private fun previewView(context: Context, service: ProjectionService) = PreviewView(context, service, { fullAmapEnabled || mapSessionFullAmap }) {
        if (!service.state.value.fullAmapPending) {
            val state = service.state.value
            lifecycleScope.launch { openFullAmap(service, state.width, state.height, resumeExisting = true) }
        }
    }

    // HyperOS may block a cold launch onto the CarWith display. Keep the current
    // navigation task intact and return to the existing CarWithin activity.
    private fun warmUpAmapForXiaomi() {
        val amap = packageManager.getLaunchIntentForPackage("com.autonavi.minimap")
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            ?: return
        val self = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        runCatching { startActivities(arrayOf(amap, self)) }
    }

    private suspend fun openFullAmap(service: ProjectionService, width: Int, height: Int, resumeExisting: Boolean = false) {
        if (Build.VERSION.SDK_INT < 29 || !(fullAmapEnabled || mapSessionFullAmap)) return
        val request = ++amapRequest
        fun feedback(message: String) {
            if (request != amapRequest) return
            amapFeedback = message
            service.record(message)
        }
        amapFeedback = "正在查找车机显示屏…"
        val amap = if (resumeExisting || selectedHost == LocalCarLifeHost.XIAOMI) {
            // The regular launcher brings the map task forward without ending current guidance.
            packageManager.getLaunchIntentForPackage("com.autonavi.minimap")
                ?.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse("androidamap://rootmap?sourceApplication=CarWithin"))
                .setPackage("com.autonavi.minimap").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (amap == null || amap.resolveActivity(packageManager) == null) {
            feedback("未找到可启动的高德地图，请先在手机上安装并打开一次。")
            return
        }
        val displays = getSystemService(DisplayManager::class.java)
        val tasks = getSystemService(ActivityManager::class.java)
        var reason = ""
        repeat(8) {
            if (request != amapRequest || !(fullAmapEnabled || mapSessionFullAmap)) return
            if (!service.state.value.pictureReady) {
                amapFeedback = null
                return
            }
            val screens = displays.displays.mapNotNull { display ->
                runCatching {
                    val mode = display.mode
                    CarDisplay(display.displayId, display.name, mode.physicalWidth, mode.physicalHeight)
                }.getOrNull()
            }
            val match = matchCarDisplay(screens, width, height, selectedHost == LocalCarLifeHost.BAIDU_CARLIFE)
            reason = match.reason
            val id = match.id
            if (id != null) {
                if (!runCatching { tasks.isActivityStartAllowedOnDisplay(this, id, amap) }.getOrDefault(false)) {
                    feedback("已识别车机显示屏，但系统不允许在此屏幕启动高德。可继续使用 CarLife 自带导航。")
                    return
                }
                val opened = runCatching {
                    startActivity(amap, ActivityOptions.makeBasic().setLaunchDisplayId(id).toBundle())
                }.isSuccess
                feedback(when {
                    !opened -> "已识别车机显示屏，但高德启动失败"
                    resumeExisting -> "已向车机显示屏发送高德启动请求"
                    else -> "已请求打开高德手机版 · 搜索目的地后选骑行 → 电动车，或摩托车"
                })
                return
            }
            delay(250)
        }
        feedback("无法在车机画面打开高德 · $reason。可继续使用 CarLife 自带导航。")
    }

    /** HyperOS freezes apps a few seconds after screen off unless their battery policy is unrestricted. */
    private fun isUnrestricted() = isUnrestricted(packageName)

    /** 查询不到状态（异常 / 返回 null）时按「去设置」处理。 */
    private fun isUnrestricted(pkg: String): Boolean =
        runCatching {
            getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(pkg)
        }.getOrNull() ?: false

    private fun openAppDetails() {
        // B1：电池优化白名单引导优先拉起系统「忽略电池优化」请求弹窗，失败再回退应用详情。
        if (!isUnrestricted()) {
            val request = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName"))
            if (runCatching { startActivity(request) }.isSuccess) return
        }
        openPackageDetails(packageName)
    }

    /** 宿主（CarWith / CarLife+ 等）省电策略：优先系统忽略电池优化弹窗，再回退宿主应用信息页。 */
    private fun openHostBatterySettings(host: LocalCarLifeHost) {
        if (!isUnrestricted(host.packageName)) {
            val request = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${host.packageName}"))
            if (runCatching { startActivity(request) }.isSuccess) return
        }
        openPackageDetails(host.packageName)
    }

    private fun openPackageDetails(pkg: String) {
        runCatching {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", pkg, null)))
        }
    }

    override fun onDestroy() {
        runCatching {
            getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(telemetryNetworkCallback)
        }
        if (bound) unbindService(connection)
        super.onDestroy()
    }


}


private val Blue = UiColor(0xFF317BE6)
private val Indigo = UiColor(0xFF584CE2)
private val Orange = UiColor(0xFFB9500D)
private val Red = UiColor(0xFFBA3650)
private val Purple = UiColor(0xFF9E33B7)
private val Green = UiColor(0xFF357E46)
private val Gray = UiColor(0xFF686870)

@Composable
private fun FullscreenDrawerAction(label: String, danger: Boolean = false, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        shape = RoundedCornerShape(0.dp),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun NavigationButton(
    icon: ImageVector, label: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick, modifier.size(48.dp), colors = IconButtonDefaults.iconButtonColors(
        containerColor = if (primary) colors.primary else colors.surface,
        contentColor = if (primary) colors.onPrimary else colors.onSurface,
    )) { Icon(icon, label) }
}

@Composable
internal fun Group(
    title: String? = null,
    titleStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleSmall,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        if (title != null) Text(title, Modifier.padding(horizontal = 18.dp),
            style = titleStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(shape = RoundedCornerShape(25.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
internal fun Rule() = HorizontalDivider(Modifier.padding(start = 65.dp, end = 18.dp),
    color = MaterialTheme.colorScheme.outlineVariant)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Setting(
    icon: ImageVector, accent: UiColor, label: String, detail: String? = null,
    enabled: Boolean = true, external: Boolean = false, trailing: (@Composable () -> Unit)? = null,
    selector: Boolean = false, chevron: Boolean = true, subtitle: String? = null,
    onLongClick: (() -> Unit)? = null, onClick: (() -> Unit)? = null,
) {
    val action = when {
        onClick == null && onLongClick == null -> Modifier
        onLongClick != null -> Modifier.combinedClickable(enabled = enabled, onClick = { onClick?.invoke() }, onLongClick = onLongClick)
        else -> Modifier.clickable(enabled = enabled, onClick = requireNotNull(onClick))
    }
    val colors = MaterialTheme.colorScheme
    val detailBelow = LocalDensity.current.fontScale >= 1.3f
    BoxWithConstraints(Modifier.fillMaxWidth().then(action).heightIn(min = 56.dp)
        .padding(horizontal = 18.dp, vertical = 10.dp)) {
        val inlineDetail = !detailBelow && maxWidth >= 255.dp
        val detailWidth = if (label.length <= 4) maxWidth * 0.54f else maxWidth * 0.42f
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(29.dp).background(if (enabled) accent else colors.surfaceVariant, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = if (enabled) UiColor.White else colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) colors.onSurface else colors.onSurfaceVariant)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                if (detail != null && !inlineDetail) Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant)
            }
            if (detail != null && inlineDetail) Text(detail, Modifier.widthIn(max = detailWidth),
                textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            if (trailing != null) trailing()
            else if (onClick != null && enabled && chevron) Icon(
                when {
                    external -> ImageVector.vectorResource(R.drawable.ic_external_link)
                    selector -> Icons.Outlined.KeyboardArrowDown
                    else -> Icons.AutoMirrored.Outlined.KeyboardArrowRight
                },
                contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(17.dp),
            )
        }
    }
}

private class PreviewView(
    context: Context,
    private val service: ProjectionService,
    private val fullAmapEnabled: () -> Boolean,
    private val openAmap: () -> Unit,
) :
    SurfaceView(context), SurfaceHolder.Callback {
    private var surface: android.view.Surface? = null
    private var dragging = false
    private var lastX = 0f
    private var lastY = 0f
    private var dockDown: Pair<Float, Float>? = null
    private var gesture = 0
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val ui = Handler(Looper.getMainLooper())

    init {
        holder.addCallback(this)
        contentDescription = "CarLife 画面与触控区域"
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surface = holder.surface
        service.attachPreview(holder.surface)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        gesture++
        cancelTouch()
        surface?.let(service::detachPreview)
        surface = null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gesture++
                if (fullAmapEnabled() && width > 0 && height > 0 && service.state.value.pictureReady &&
                    AmapDock.isInSlot(event.x / width, event.y / height)) {
                    dockDown = event.x to event.y
                    parent.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                dragging = send(event, MotionEvent.ACTION_DOWN)
                if (dragging) parent.requestDisallowInterceptTouchEvent(true)
                return dragging
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_DOWN -> {
                val down = dockDown
                if (down != null) {
                    if (event.actionMasked == MotionEvent.ACTION_MOVE &&
                        abs(event.x - down.first) <= touchSlop && abs(event.y - down.second) <= touchSlop) return true
                    dockDown = null
                    dragging = service.touch(MotionEvent.ACTION_DOWN, down.first / width, down.second / height)
                }
                if (dragging && event.actionMasked == MotionEvent.ACTION_MOVE) send(event, MotionEvent.ACTION_MOVE)
            }
            MotionEvent.ACTION_UP -> {
                val down = dockDown
                if (down != null) {
                    dockDown = null
                    parent.requestDisallowInterceptTouchEvent(false)
                    handleDockTap(down, event.x, event.y)
                    performClick()
                    return true
                }
                if (!dragging) return false
                send(event, MotionEvent.ACTION_UP)
                dragging = false
                parent.requestDisallowInterceptTouchEvent(false)
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelTouch()
                return true
            }
        }
        return dragging
    }

    override fun performClick(): Boolean = super.performClick()

    private fun handleDockTap(down: Pair<Float, Float>, x: Float, y: Float) {
        val startX = down.first / width
        val startY = down.second / height
        val endX = x / width
        val endY = y / height
        fun forward() {
            service.touch(MotionEvent.ACTION_DOWN, startX, startY)
            service.touch(MotionEvent.ACTION_UP, endX, endY)
        }
        if (!AmapDock.isInSlot(endX, endY) || abs(x - down.first) > touchSlop || abs(y - down.second) > touchSlop) {
            forward()
            return
        }

        val serial = gesture
        // Scale the whole video frame first. The decoder buffer size can differ from the view size.
        val pixels = Bitmap.createBitmap(320, 150, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(this, pixels, { result ->
                val isAmap = result == PixelCopy.SUCCESS && AmapDock.matches(
                    pixels.getPixel(7, 40), pixels.getPixel(10, 44), pixels.getPixel(12, 46))
                pixels.recycle()
                if (gesture == serial && isAttachedToWindow && service.state.value.pictureReady) {
                    if (isAmap && fullAmapEnabled()) openAmap() else forward()
                }
            }, ui)
        } catch (_: IllegalArgumentException) {
            pixels.recycle()
            forward()
        }
    }

    private fun send(event: MotionEvent, action: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        lastX = (event.x / width).coerceIn(0f, 1f)
        lastY = (event.y / height).coerceIn(0f, 1f)
        return service.touch(action, lastX, lastY)
    }

    private fun cancelTouch() {
        if (dockDown != null) {
            dockDown = null
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        if (dragging) {
            service.touch(MotionEvent.ACTION_UP, lastX, lastY)
            parent?.requestDisallowInterceptTouchEvent(false)
            dragging = false
        }
    }
}
