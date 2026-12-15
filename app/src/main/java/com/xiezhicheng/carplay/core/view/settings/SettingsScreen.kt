package com.xiezhicheng.carplay.core.view.settings

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * 设置页入口：主页（[SettingsMainScreen]）→ 高级调试与硬件参数（[AdvancedSettingsScreen]）。
 * 两个页面各自维护 720dp 画布缩放与背景；高级页属于同一 Activity 内的二级页面，系统返回键回到主页。
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    callbacks: SettingsCallbacks,
    modifier: Modifier = Modifier,
) {
    var page by rememberSaveable { mutableIntStateOf(PAGE_MAIN) }
    BackHandler(enabled = page == PAGE_ADVANCED) { page = PAGE_MAIN }
    when (page) {
        PAGE_ADVANCED -> AdvancedSettingsScreen(
            state = state,
            callbacks = callbacks,
            onBack = { page = PAGE_MAIN },
            modifier = modifier,
        )

        else -> SettingsMainScreen(
            state = state,
            callbacks = callbacks,
            onAdvanced = { page = PAGE_ADVANCED },
            modifier = modifier,
        )
    }
}

private const val PAGE_MAIN = 0
private const val PAGE_ADVANCED = 1
