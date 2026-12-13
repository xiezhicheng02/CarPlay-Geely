package com.xiezhicheng.carplay.core.view.home

import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.view.design.components.VehicleStatUi

/**
 * 首页完整 UI 状态。
 *
 * 由 [HomeUiMapper] 从 CarPlayGeely 的实时 Flow 组装；Compose 只读这份状态，
 * 不直接访问 Repository，方便预览与测试。
 */
data class HomeUiState(
    val status: StatusUi = StatusUi(),
    val vehicle: VehicleOverviewUi = VehicleOverviewUi(),
    val carPlay: CarPlayCardUi = CarPlayCardUi(),
    val music: MusicUi = MusicUi(),
)

/** 顶部时间/位置/天气/主题。 */
data class StatusUi(
    val timeText: String = "--:--",
    val dateText: String = "",
    val weekdayText: String = "",
    val cityText: String = "",
    val weatherText: String = "",
    val temperatureText: String = "",
    val themeMode: ThemeMode = ThemeMode.AUTO,
)

/** 车辆概览（6 个指标格）。 */
data class VehicleOverviewUi(
    val stats: List<VehicleStatUi> = emptyList(),
)

/** CarPlay 连接卡片。 */
data class CarPlayCardUi(
    val connected: Boolean = false,
    val statusText: String = "未连接",
    val phoneName: String = "",
    val lastConnectedText: String = "",
    val connectionTypeText: String = "",
    val usbStatusText: String = "未接入",
    val usbHintText: String = "插入数据线即自动连接",
    val wirelessStatusText: String = "未配对",
    val wirelessHintText: String = "首次无线连接需配对蓝牙与热点",
    val wirelessReady: Boolean = false,
    val hintText: String = "首次无线连接需配对蓝牙与热点，之后自动复用",
    val navSync: NavSyncUi = NavSyncUi(),
    val phoneBatteryText: String = "",
    val sessionText: String = "",
    val displayText: String = "",
)

/** 导航同步（副屏/仪表预览）。 */
data class NavSyncUi(
    val title: String = "导航未同步",
    val hint: String = "连接 iPhone 后，手机导航会同步到这里，并投送到仪表屏",
    val synced: Boolean = false,
)

/** 多媒体卡片。 */
data class MusicUi(
    val hasMedia: Boolean = false,
    val title: String = "暂无媒体",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = -1L,
    val durationMs: Long = -1L,
    val volumePercent: Int = -1,
    val canPlayPause: Boolean = false,
    val canSkipNext: Boolean = false,
    val canSkipPrevious: Boolean = false,
    val canSeek: Boolean = false,
    val mediaAccessGranted: Boolean = true,
)
