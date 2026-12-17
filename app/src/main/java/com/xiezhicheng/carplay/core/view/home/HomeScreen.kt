package com.xiezhicheng.carplay.core.view.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.view.design.CarPlayGeelyTheme
import com.xiezhicheng.carplay.core.view.design.HomeTheme

/**
 * 首页：纯展示 + 回调，不持有业务状态。
 *
 * 设计目标：横屏车机 1440×1920 竖屏也能完整显示（可滚动），所有数据来自 [HomeUiState]。
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
    wizard: ConnectWizardUi? = null,
    wizardCallbacks: ConnectWizardCallbacks = ConnectWizardCallbacks(),
    forgetDialog: ForgetDeviceUi? = null,
    forgetCallbacks: ForgetDeviceCallbacks = ForgetDeviceCallbacks(),
) {
    val colors = HomeTheme.colors

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        listOf(colors.glowTop, colors.background, colors.glowBottom),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.10f),
                        radius = size.minDimension * 0.9f,
                    ),
                    radius = size.minDimension * 0.9f,
                    center = Offset(size.width * 0.88f, size.height * 0.10f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.10f, size.height * 0.92f),
                        radius = size.minDimension * 0.8f,
                    ),
                    radius = size.minDimension * 0.8f,
                    center = Offset(size.width * 0.10f, size.height * 0.92f),
                )
            }
            .safeDrawingPadding(),
    ) {
        // 以 720×960dp 车机竖屏为设计基准；手机竖屏按宽度等比缩小，保证字号/间距不错位。
        val baseWidth = 720f
        val scale = (maxWidth.value / baseWidth).coerceIn(0.45f, 1f)
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = baseDensity.density * scale,
                fontScale = baseDensity.fontScale * scale,
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .width(720.dp)
                        .height(960.dp)
                        .padding(start = 30.dp, top = 24.dp, end = 30.dp, bottom = 40.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        VehicleOverviewCard(
                            status = state.status,
                            overview = state.vehicle,
                            onToggleTheme = onToggleTheme,
                        )
                        CarPlayCard(
                            carPlay = state.carPlay,
                            onOpenSettings = actions::onOpenSettings,
                            onConnect = actions::onConnect,
                            onDisconnect = actions::onDisconnect,
                            onCall = actions::onCall,
                            onSiri = actions::onSiri,
                            onOpenProjection = actions::onOpenProjection,
                            modifier = Modifier.weight(1f),
                            fillHeight = true,
                        )
                        MusicCard(
                            music = state.music,
                            actions = actions,
                            modifier = Modifier.weight(1f),
                            fillHeight = true,
                            onOpenProjection = if (state.carPlay.connected) actions::onOpenProjection else null,
                        )
                    }
                }
                if (wizard != null) {
                    ConnectWizardOverlay(wizard = wizard, callbacks = wizardCallbacks)
                }
                if (forgetDialog != null) {
                    ForgetDeviceOverlay(ui = forgetDialog, callbacks = forgetCallbacks)
                }
            }
        }
    }
}

@Preview(name = "首页 · 亮色（未连接）", widthDp = 720, heightDp = 960)
@Composable
private fun HomeScreenLightPreview() {
    CarPlayGeelyTheme(themeMode = ThemeMode.LIGHT) {
        HomeScreen(
            state = HomeUiState.preview(),
            actions = object : HomeActions {},
            onToggleTheme = {})
    }
}

@Preview(name = "首页 · 暗色（未连接）", widthDp = 720, heightDp = 960)
@Composable
private fun HomeScreenDarkPreview() {
    CarPlayGeelyTheme(themeMode = ThemeMode.DARK) {
        HomeScreen(
            state = HomeUiState.preview(),
            actions = object : HomeActions {},
            onToggleTheme = {})
    }
}
