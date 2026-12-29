package com.example.carwithin

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.carwithin.ui.theme.isAppDarkTheme

/**
 * 设置 → 连接与输出 → 车辆蓝牙 · 车况：
 * 首次权限授权、设备列表、保存设备、断开与重新扫描都在这里完成；
 * 车况页只负责按保存设备自动连接 / 自动识别。
 */
@Composable
internal fun SymVanSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val link = remember { SymVanBleLink(context) }
    val van by link.state.collectAsState()
    DisposableEffect(Unit) {
        onDispose { link.close() }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // 未授权时 scan() 会停在「需要蓝牙权限」状态并把 permissionNeeded 置位
        link.scan()
    }
    fun rescan() {
        val missing = SymVanBleLink.permissions(true).filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) link.scan() else permissionLauncher.launch(missing.toTypedArray())
    }
    LaunchedEffect(Unit) {
        val saved = van.saved
        val connectPermsGranted = SymVanBleLink.permissions(false).all {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
        when {
            saved != null && van.enabled && connectPermsGranted -> link.startIfSaved()
            saved != null && van.enabled -> rescan()
            else -> rescan()
        }
    }
    SymVanScanDialog(
        van = van,
        onRefresh = { rescan() },
        onConnect = { link.connect(it) },
        onDisconnect = { link.disconnect() },
        onRetry = { rescan() },
        onDismiss = onDismiss,
    )
}

/** 车辆蓝牙（VAN 车况）设备选择弹窗：列表、刷新、连接状态与 MotoFUN 冲突提示。 */
@Composable
internal fun SymVanScanDialog(
    van: SymVanState,
    onRefresh: () -> Unit,
    onConnect: (SymVanDevice) -> Unit,
    onDisconnect: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val bg = if (dark) Color(0xFF111826) else Color(0xFF151C2A)
    val cardBg = if (dark) Color(0xFF1B2434) else Color(0xFF1E293C)
    val ink = Color(0xFFF0F4FB)
    val sub = Color(0xFFA9B6CC)
    val accent = Color(0xFF7EA6FF)
    val green = Color(0xFF5BDD9A)
    val connected = van.phase == SymVanPhase.STREAMING
    val saved = van.saved

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).background(Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp)
                    .shadow(26.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
                    .clip(RoundedCornerShape(26.dp))
                    .background(bg)
                    .border(1.dp, if (dark) Color(0x2EFFFFFF) else Color(0x24FFFFFF), RoundedCornerShape(26.dp))
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(if (connected) Color(0x331AAD66) else Color(0x2E4B7BF5)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_poster_bluetooth), contentDescription = null,
                            tint = if (connected) green else accent, modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text("车辆蓝牙 · 车况", color = ink, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                        Text("本地 BLE VAN 只读车况", color = sub, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "完成", color = sub, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().height(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        Modifier.size(8.dp).clip(CircleShape)
                            .background(
                                when (van.phase) {
                                    SymVanPhase.STREAMING -> if (van.fresh) green else Color(0xFFE5A024)
                                    SymVanPhase.SCAN, SymVanPhase.CONNECT, SymVanPhase.DISCOVER, SymVanPhase.RECONNECT -> Color(0xFFE5A024)
                                    SymVanPhase.FAILED -> Color(0xFFE06A6A)
                                    SymVanPhase.IDLE -> Color(0xFF8B96AA)
                                }
                            ),
                    )
                    Text(
                        van.status, color = ink, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    if (van.phase == SymVanPhase.FAILED) {
                        Text(
                            "重试", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = onRetry)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                if (saved != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp).height(34.dp)
                            .clip(RoundedCornerShape(12.dp)).background(cardBg).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(saved.name, color = ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(saved.address, color = sub, fontSize = 8.8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Text(
                            if (connected) "断开" else "已保存",
                            color = if (connected) Color(0xFFE06A6A) else sub,
                            fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { if (connected) onDisconnect() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Text(
                    "提示：车机同一时间只接受一个连接，请先退出手机上的 MotoFUN；车机需通电（ON）。",
                    color = sub, fontSize = 9.2.sp, fontWeight = FontWeight.SemiBold, lineHeight = 13.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().height(34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (van.phase == SymVanPhase.SCAN) "正在扫描…" else "附近的车机",
                        color = ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f),
                    )
                    Row(
                        Modifier.height(30.dp).clip(RoundedCornerShape(15.dp)).background(Color(0x2E4B7BF5))
                            .clickable(enabled = van.phase != SymVanPhase.SCAN, onClick = onRefresh)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Refresh, contentDescription = null,
                            tint = accent, modifier = Modifier.size(14.dp),
                        )
                        Text(
                            if (van.phase == SymVanPhase.SCAN) "扫描中" else "重新扫描",
                            color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (van.devices.isEmpty()) {
                        Text(
                            if (van.phase == SymVanPhase.SCAN) "正在搜索附近的 BLE 设备…" else "还没有发现设备，点击「重新扫描」",
                            color = sub, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        )
                    }
                    van.devices.forEach { device ->
                        Row(
                            Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(13.dp))
                                .background(cardBg).clickable(enabled = van.phase != SymVanPhase.CONNECT) { onConnect(device) }
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(device.name, color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(device.address, color = sub, fontSize = 8.8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            Text("连接", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (van.log.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        van.log.last(), color = sub.copy(alpha = 0.75f), fontSize = 8.2.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
