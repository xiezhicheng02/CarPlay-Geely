package com.xiezhicheng.carplay.core.view.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 30.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HomeStatusBar(
            status = state.status,
            onToggleTheme = onToggleTheme,
        )
        VehicleOverviewCard(overview = state.vehicle, modifier = Modifier.heightIn(min = 176.dp))
        CarPlayCard(
            modifier = Modifier.heightIn(min = 330.dp),
            carPlay = state.carPlay,
            onOpenSettings = actions::onOpenSettings,
            onConnect = actions::onConnect,
            onDisconnect = actions::onDisconnect,
            onCall = actions::onCall,
            onSiri = actions::onSiri,
        )
        MusicCard(
            music = state.music,
            actions = actions,
            modifier = Modifier.heightIn(min = 214.dp),
        )
    }
}

@Preview(name = "首页 · 亮色（未连接）", widthDp = 720, heightDp = 960)
@Composable
private fun HomeScreenLightPreview() {
    CarPlayGeelyTheme(themeMode = ThemeMode.LIGHT) {
        HomeScreen(state = HomeUiState(), actions = object : HomeActions {}, onToggleTheme = {})
    }
}

@Preview(name = "首页 · 暗色（未连接）", widthDp = 720, heightDp = 960)
@Composable
private fun HomeScreenDarkPreview() {
    CarPlayGeelyTheme(themeMode = ThemeMode.DARK) {
        HomeScreen(state = HomeUiState(), actions = object : HomeActions {}, onToggleTheme = {})
    }
}
