package com.xiezhicheng.carplay.core.view.design

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.xiezhicheng.carplay.core.model.ThemeMode

private fun lightScheme(c: CarPlayGeelyColors) = lightColorScheme(
    primary = c.accent,
    onPrimary = c.surface,
    primaryContainer = c.accentSoft,
    onPrimaryContainer = c.accent,
    background = c.background,
    onBackground = c.textPrimary,
    surface = c.surface,
    onSurface = c.textPrimary,
    surfaceVariant = c.surfaceMuted,
    onSurfaceVariant = c.textSecondary,
    outline = c.divider,
    error = c.danger,
)

private fun darkScheme(c: CarPlayGeelyColors) = darkColorScheme(
    primary = c.accent,
    onPrimary = c.surface,
    primaryContainer = c.accentSoft,
    onPrimaryContainer = c.accent,
    background = c.background,
    onBackground = c.textPrimary,
    surface = c.surface,
    onSurface = c.textPrimary,
    surfaceVariant = c.surfaceMuted,
    onSurfaceVariant = c.textSecondary,
    outline = c.divider,
    error = c.danger,
)

/**
 * 应用主题：只由 [ThemeMode] 决定（默认 AUTO 跟随系统），不启用 Material You 动态取色，
 * 保证车机界面与设计稿一致。
 */
@Composable
fun CarPlayGeelyTheme(
    themeMode: ThemeMode = ThemeMode.AUTO,
    autoDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.AUTO -> autoDark
    }
    val colors = remember(dark) { if (dark) DarkHomeColors else LightHomeColors }
    val scheme = remember(dark) { if (dark) darkScheme(colors) else lightScheme(colors) }

    CompositionLocalProvider(LocalCarPlayGeelyColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = HomeTypography,
            content = content,
        )
    }
}

/** 当前是否暗色（供少数需要布尔值的场景使用）。 */
val isHomeDarkMode: Boolean
    @Composable get() = androidx.compose.foundation.isSystemInDarkTheme() ||
        LocalCarPlayGeelyColors.current === DarkHomeColors

@Suppress("unused")
private fun apiLevelAtLeast31() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
