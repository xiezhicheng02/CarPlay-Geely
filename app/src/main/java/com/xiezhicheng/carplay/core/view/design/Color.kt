package com.xiezhicheng.carplay.core.view.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 设计系统色板。
 *
 * 取值来自首页设计稿（亮色/暗色两套），业务代码禁止直接写 Color(0x...)，
 * 一律通过 [CarPlayGeelyColors] 获取，方便后续换肤/多品牌。
 */
data class CarPlayGeelyColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val surfaceElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentPressed: Color,
    val accentSoft: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val divider: Color,
    val navPanel: Color,
    val mediaArtStart: Color,
    val mediaArtEnd: Color,
    val shadow: Color,
    val cardBorder: Color,
    val glowTop: Color,
    val glowBottom: Color,
)

val LightHomeColors = CarPlayGeelyColors(
    background = Color(0xFFEDF2F9),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF4F7FB),
    surfaceElevated = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF1A2434),
    textSecondary = Color(0xFF66758A),
    textTertiary = Color(0xFF97A5B8),
    accent = Color(0xFF4A8CF7),
    accentPressed = Color(0xFF2F6FE0),
    accentSoft = Color(0xFFE7EFFC),
    success = Color(0xFF2E9E6B),
    warning = Color(0xFFE7A23B),
    danger = Color(0xFFE05A5A),
    divider = Color(0xFFE6EBF3),
    navPanel = Color(0xFFE8F0FB),
    mediaArtStart = Color(0xFF5E9BFF),
    mediaArtEnd = Color(0xFF3F7DF0),
    shadow = Color(0x1A0B1B33),
    cardBorder = Color(0x0F16203A),
    glowTop = Color(0xFFE4EDFB),
    glowBottom = Color(0xFFD6E5FA),
)

val DarkHomeColors = CarPlayGeelyColors(
    background = Color(0xFF0B0F1A),
    surface = Color(0xFF151B2A),
    surfaceMuted = Color(0xFF1B2333),
    surfaceElevated = Color(0xFF1F2737),
    textPrimary = Color(0xFFF2F5FB),
    textSecondary = Color(0xFFA9B6CC),
    textTertiary = Color(0xFF7D8CA6),
    accent = Color(0xFF5B9BFF),
    accentPressed = Color(0xFF3F7DE0),
    accentSoft = Color(0xFF1E2C47),
    success = Color(0xFF3ACB8B),
    warning = Color(0xFFF0B45A),
    danger = Color(0xFFF06A6A),
    divider = Color(0xFF232C40),
    navPanel = Color(0xFF1A263E),
    mediaArtStart = Color(0xFF3A6BD6),
    mediaArtEnd = Color(0xFF24428F),
    shadow = Color(0x66000000),
    cardBorder = Color(0x14FFFFFF),
    glowTop = Color(0xFF0D1729),
    glowBottom = Color(0xFF16305A),
)

val LocalCarPlayGeelyColors = staticCompositionLocalOf { LightHomeColors }

object HomeTheme {
    val colors: CarPlayGeelyColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCarPlayGeelyColors.current
}
