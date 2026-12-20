package com.example.carwithin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 仪表盘配色：深色为深海军蓝 + 蓝白玻璃，浅色为柔和蓝白。
 * 与 iOS 端 DashboardUI.swift 的 token 保持一致。
 */
object DashboardPalette {
    val backgroundTop: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF0E1320) else Color(0xFFE8F0FF)
    val backgroundBottom: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF05060B) else Color(0xFFF7FAFF)
    val glow: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF3861D9) else Color(0xFF739EFF)
    val cardTop: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(37f / 255f, 42f / 255f, 52f / 255f, 0.94f)
        else Color(1f, 1f, 1f, 0.96f)
    val cardBottom: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(19f / 255f, 22f / 255f, 28f / 255f, 0.96f)
        else Color(242f / 255f, 247f / 255f, 1f, 0.96f)
    val cardBorder: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(1f, 1f, 1f, 0.10f)
        else Color(51f / 255f, 82f / 255f, 158f / 255f, 0.12f)
    val primaryText: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0.98f, 0.98f, 0.98f) else Color(0xFF141C33)
    val secondaryText: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0.74f, 0.74f, 0.74f) else Color(0xFF57668A)
    val tertiaryText: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0.55f, 0.55f, 0.55f) else Color(0xFF7A8AA8)
    val accent: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF9EBFFF) else Color(0xFF3866F2)
    val accentStrong: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF739EFF) else Color(0xFF2652E0)
    val greeting: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFD4E3FF) else Color(0xFF294294)
    val pillBackground: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(1f, 1f, 1f, 0.08f)
        else Color(56f / 255f, 92f / 255f, 184f / 255f, 0.08f)
    val statusGreen: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF70F0AD) else Color(0xFF1AAD66)
    val statusOrange: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFFB866) else Color(0xFFD16B14)
    val tabSelectedBackground: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(82f / 255f, 107f / 255f, 184f / 255f, 0.72f)
        else Color(51f / 255f, 92f / 255f, 219f / 255f, 0.14f)
    val tabSelectedBorder: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(148f / 255f, 179f / 255f, 1f, 0.45f)
        else Color(51f / 255f, 92f / 255f, 219f / 255f, 0.28f)
}

@Composable
fun DashboardBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val top = DashboardPalette.backgroundTop
    val bottom = DashboardPalette.backgroundBottom
    val glow = DashboardPalette.glow
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(brush = Brush.verticalGradient(listOf(top, bottom)))
                drawRect(
                    brush = Brush.radialGradient(
                        0f to glow.copy(alpha = if (dark) 0.34f else 0.20f),
                        0.55f to glow.copy(alpha = 0.05f),
                        1f to Color.Transparent,
                        center = Offset(size.width * 0.5f, size.height * 0.15f),
                        radius = size.maxDimension * 0.72f,
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        0f to glow.copy(alpha = if (dark) 0.16f else 0.10f),
                        0.55f to glow.copy(alpha = 0.03f),
                        1f to Color.Transparent,
                        center = Offset(size.width * 0.72f, size.height * 0.82f),
                        radius = size.maxDimension * 0.62f,
                    )
                )
            },
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val top = DashboardPalette.cardTop
    val bottom = DashboardPalette.cardBottom
    val borderColor = DashboardPalette.cardBorder
    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(colors = listOf(top, bottom)), shape)
            .border(1.dp, borderColor, shape),
        content = content,
    )
}

@Composable
fun CardEyebrow(text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 3.dp, height = 14.dp)
                .background(DashboardPalette.accent, RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            color = DashboardPalette.secondaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PrimaryPillButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(30.dp)
    val brush = if (dark) {
        Brush.horizontalGradient(listOf(Color(0xFFF0F7FF), Color(0xFFA8C4FF)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF336BFA), Color(0xFF6B80FA)))
    }
    val contentColor = if (dark) Color(0xFF0D1738) else Color.White
    Box(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(shape)
            .background(brush, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = text,
                color = contentColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun SecondaryPillButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val accent = DashboardPalette.accent
    val background = DashboardPalette.pillBackground
    val border = DashboardPalette.cardBorder
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(background, shape)
            .border(1.dp, border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = text,
                color = accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

data class DashboardTab(val title: String, val icon: ImageVector)

@Composable
fun DashboardTabBar(
    selectedIndex: Int,
    items: List<DashboardTab>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(35.dp)
    val tabShape = RoundedCornerShape(21.dp)
    val top = DashboardPalette.cardTop.copy(alpha = 1f)
    val bottom = DashboardPalette.cardBottom.copy(alpha = 1f)
    val border = DashboardPalette.cardBorder
    val selectedBg = DashboardPalette.tabSelectedBackground
    val selectedBorder = DashboardPalette.tabSelectedBorder
    val accent = DashboardPalette.accent
    val primaryText = DashboardPalette.primaryText
    val secondaryText = DashboardPalette.secondaryText
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(70.dp)
            .shadow(12.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)), shape)
            .border(1.dp, border, shape)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(tabShape)
                    .background(if (selected) selectedBg else Color.Transparent, tabShape)
                    .then(
                        if (selected) Modifier.border(1.dp, selectedBorder, tabShape) else Modifier
                    )
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = if (selected) accent else secondaryText,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.title,
                        color = if (selected) primaryText else secondaryText,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardInfoRow(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val accent = DashboardPalette.accent
    val secondaryText = DashboardPalette.secondaryText
    val primaryText = DashboardPalette.primaryText
    val tertiaryText = DashboardPalette.tertiaryText
    val action = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(action)
            .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            color = secondaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                color = primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 170.dp),
            )
        }
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = tertiaryText,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun DashboardSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val primaryText = DashboardPalette.primaryText
    val secondaryText = DashboardPalette.secondaryText
    val accent = DashboardPalette.accent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = secondaryText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun DashboardStatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color, CircleShape)
    )
}

/** 仪表盘内的小字状态行（左标题 + 右值）。 */
@Composable
fun DashboardStatusRow(title: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = DashboardPalette.secondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = value,
            color = DashboardPalette.primaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
