package com.example.carwithin.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** 应用级明暗：由首页主题（暗黑风格）驱动；未显式指定时沿用系统深色模式。 */
val LocalAppDark = staticCompositionLocalOf<Boolean?> { null }

@Composable
fun isAppDarkTheme(): Boolean = LocalAppDark.current ?: isSystemInDarkTheme()

// 深色沿用深海军蓝 + 浅蓝强调色；浅色对应柔和浅蓝白（与 iOS 端 Dashboard 配色一致）。
private val Light = lightColorScheme(
    primary = Color(0xFF3866F2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF162A66),
    background = Color(0xFFE8F0FF),
    onBackground = Color(0xFF141C33),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141C33),
    surfaceVariant = Color(0xFFF1F5FF),
    onSurfaceVariant = Color(0xFF57668A),
    outline = Color(0xFFB8C6E2),
    outlineVariant = Color(0xFFD6E0F5),
    secondary = Color(0xFF294294),
    onSecondary = Color.White,
    tertiary = Color(0xFF2652E0),
    onTertiary = Color.White,
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9EBFFF),
    onPrimary = Color(0xFF0D1738),
    primaryContainer = Color(0xFF263C72),
    onPrimaryContainer = Color(0xFFD4E3FF),
    background = Color(0xFF0E1320),
    onBackground = Color(0xFFFAFCFF),
    surface = Color(0xFF252A34),
    onSurface = Color(0xFFF7FAFF),
    surfaceVariant = Color(0xFF1E2431),
    onSurfaceVariant = Color(0xFFBCC4D4),
    outline = Color(0xFF3A4359),
    outlineVariant = Color(0xFF2A3245),
    secondary = Color(0xFF739EFF),
    onSecondary = Color(0xFF0D1738),
    tertiary = Color(0xFFD4E3FF),
    onTertiary = Color(0xFF0D1738),
)

@Composable
fun CarWithinTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppDark provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) Dark else Light,
            typography = Typography,
        ) {
            // 让未显式指定颜色的 Text / Icon 继承明暗对应的内容色，避免暗底出现黑字。
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                content()
            }
        }
    }
}
