package com.xiezhicheng.carplay.core.vm.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.view.home.HomeActions
import com.xiezhicheng.carplay.core.view.home.HomeUiMapper
import com.xiezhicheng.carplay.core.view.home.HomeTexts
import com.xiezhicheng.carplay.core.view.home.HomeUiState
import com.xiezhicheng.carplay.core.view.home.StatusUi
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * 首页 ViewModel：把「车机实时数据 + 设置 + 媒体授权」组合成 [HomeUiState]。
 *
 * - 时间每秒刷新一次，仅在界面订阅时运行（WhileSubscribed）。
 * - 主题默认跟随日出/日落；[toggleTheme] 只在当前会话内覆盖，不写入 DataStore，
 *   因此每次打开应用都会先按时间重新判定主题。
 */
class HomeViewModel(
    private val carSystemFlow: Flow<CarSystemInfo>,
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

    /** 当前会话的手动主题覆盖；null = 跟随日出/日落。 */
    private val themeOverride = MutableStateFlow<ThemeMode?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        carSystemFlow,
        settingsRepository.settingInfoFlow,
        mediaAccessFlow,
        themeOverride,
        ticker,
    ) { carSystem, settings, mediaAccess, override, now ->
        HomeUiMapper.map(
            carSystem = carSystem,
            settings = settings,
            nowMs = now,
            mediaAccessGranted = mediaAccess,
            themeModeOverride = override,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(
            status = StatusUi(
                timeText = HomeTexts.clock(clock()),
                // 首帧先用时间回退判断，避免夜间启动时闪一下浅色；日出/日落数据到达后再校正。
                autoNight = HomeTexts.fallbackNight(clock()),
            ),
        ),
    )

    /**
     * 白天/夜间切换（仅本次运行生效，下次打开仍按日出/日落判定）。
     * @param currentlyDark 当前实际呈现的亮度，保证点击后一定反转。
     */
    fun toggleTheme(currentlyDark: Boolean) {
        themeOverride.value = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
    }

    /** 当前会话的手动主题覆盖（null = 跟随日出/日落）；打开设置页时带过去以保持风格一致。 */
    fun themeOverrideOrNull(): ThemeMode? = themeOverride.value
}
