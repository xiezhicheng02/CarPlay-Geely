package com.xiezhicheng.carplay.core.view.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 首页 ViewModel：把「车机实时数据 + 设置 + 媒体授权」组合成 [HomeUiState]。
 *
 * - 时间每秒刷新一次，仅在界面订阅时运行（WhileSubscribed）。
 * - 主题切换通过 [toggleTheme] 写回 DataStore，由 Activity 重建 Compose 主题。
 */
class HomeViewModel(
    private val carSystemFlow: StateFlow<CarSystemInfo>,
    private val settingsRepository: SettingsRepository,
    val actions: HomeActions,
    private val mediaAccessFlow: StateFlow<Boolean>,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val ticker: Flow<Long> = flow {
        while (true) {
            emit(clock())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        carSystemFlow,
        settingsRepository.settingInfoFlow,
        mediaAccessFlow,
        ticker,
    ) { carSystem, settings, mediaAccess, now ->
        HomeUiMapper.map(
            carSystem = carSystem,
            settings = settings,
            nowMs = now,
            mediaAccessGranted = mediaAccess,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(),
    )

    /**
     * 白天/夜间切换。
     * @param currentlyDark 当前实际呈现的亮度（AUTO 时由系统亮暗决定），保证点击后一定反转。
     */
    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            val current = settingsRepository.settingInfoFlow.first()
            val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
            settingsRepository.saveSettingInfo(current.copy(themeMode = next))
        }
    }
}

class HomeViewModelFactory(
    private val carSystemFlow: StateFlow<CarSystemInfo>,
    private val settingsRepository: SettingsRepository,
    private val actions: HomeActions,
    private val mediaAccessFlow: StateFlow<Boolean>,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}"
        }
        return HomeViewModel(
            carSystemFlow = carSystemFlow,
            settingsRepository = settingsRepository,
            actions = actions,
            mediaAccessFlow = mediaAccessFlow,
        ) as T
    }
}
