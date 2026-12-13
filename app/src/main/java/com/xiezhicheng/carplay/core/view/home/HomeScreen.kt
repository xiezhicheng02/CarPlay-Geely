package com.xiezhicheng.carplay.core.view.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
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
) {
    val colors = HomeTheme.colors
    val vehicleExpanded = !state.vehicle.hasData
    val musicExpanded = !state.music.hasMedia
    val carPlayExpanded = !vehicleExpanded && !musicExpanded

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 30.dp, vertical = 16.dp),
    ) {
        HomeStatusBar(
            status = state.status,
            onToggleTheme = onToggleTheme,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VehicleOverviewCard(
                overview = state.vehicle,
                modifier = if (vehicleExpanded) Modifier.weight(1f) else Modifier,
                fillHeight = vehicleExpanded,
            )
            CarPlayCard(
                carPlay = state.carPlay,
                onOpenSettings = actions::onOpenSettings,
                onConnect = actions::onConnect,
                onDisconnect = actions::onDisconnect,
                onCall = actions::onCall,
                onSiri = actions::onSiri,
                modifier = if (carPlayExpanded) Modifier.weight(1f) else Modifier,
                fillHeight = carPlayExpanded,
            )
            MusicCard(
                music = state.music,
                actions = actions,
                modifier = if (musicExpanded) Modifier.weight(1f) else Modifier,
                fillHeight = musicExpanded,
            )
        }
    }
}

@Preview(name = "首页 · 亮色（未连接）", widthDp = 720, heightDp = 960)
@Composable
private fun HomeScreenLightPreview() {
    CarPlayGeelyTheme(themeMode = ThemeMode.LIGHT) {
        HomeScreen(state = HomeUiState.preview(), actions = object : HomeActions {}, onToggleTheme = {})
    }
}

@Preview(name = "首页 · 暗色（未连接）", widthDp = 720, heightDp = 960)
@Composable
private fun HomeScreenDarkPreview() {
    CarPlayGeelyTheme(themeMode = ThemeMode.DARK) {
        HomeScreen(state = HomeUiState.preview(), actions = object : HomeActions {}, onToggleTheme = {})
    }
}
