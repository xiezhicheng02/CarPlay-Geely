package com.xiezhicheng.carplay.core.view.home

import com.xiezhicheng.carplay.core.data.demo.DemoCarData
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.SettingInfo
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
) {
    companion object {
        /** 预览/截图用：系统时间 + 演示数据；运行时不使用。 */
        fun preview(nowMs: Long = System.currentTimeMillis()): HomeUiState = HomeUiMapper.map(
            carSystem = DemoCarData.merge(CarSystemInfo()),
            settings = SettingInfo(),
            nowMs = nowMs,
            mediaAccessGranted = false,
        )
    }
}

/** 顶部时间/位置/天气/主题。 */
data class StatusUi(
    val timeText: String = "--:--",
    val dateText: String = "",
    val weekdayText: String = "",
    val cityText: String = "",
    val weatherText: String = "",
    val temperatureText: String = "",
    val themeMode: ThemeMode = ThemeMode.AUTO,
    /** AUTO 模式下按日出/日落判定的结果：true 表示当前应按夜间显示 */
    val autoNight: Boolean = false,
)

/** 车辆概览（6 个指标格）。 */
data class VehicleOverviewUi(
    val stats: List<VehicleStatUi> = emptyList(),
    /** 是否拿到过真实车辆信号；false 时用占位数据但卡片仍占位 */
    val hasData: Boolean = false,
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
    val wirelessHintText: String = "需配对蓝牙与热点",
    val wirelessReady: Boolean = false,
    val hintText: String = "首次无线连接需配对蓝牙与热点，之后自动复用",
    val navSync: NavSyncUi = NavSyncUi(),
    val phoneBatteryText: String = "",
    val sessionText: String = "",
    val displayText: String = "",
)

/** 导航转向类型（由 iAP2 maneuverType 归类）。 */
enum class NavMove {
    STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, SHARP_LEFT, SHARP_RIGHT,
    U_TURN_LEFT, U_TURN_RIGHT, ROUNDABOUT, DESTINATION,
}

/** 一条车道指引的渲染数据。 */
data class NavLaneUi(
    val glyph: String = "↑",
    val recommended: Boolean = false,
)

/** 导航同步（副屏/仪表预览）。 */
data class NavSyncUi(
    val title: String = "导航未同步",
    val hint: String = "连接 iPhone 后，手机导航会同步到这里，并投送到仪表屏",
    val synced: Boolean = false,
    /** 当前是否有转向指引（iPhone 正在导航）。 */
    val hasRoute: Boolean = false,
    val arrowGlyph: String = "↑",
    val actionText: String = "",
    val distanceText: String = "",
    val road: String = "",
    val remainingText: String = "",
    val lanes: List<NavLaneUi> = emptyList(),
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
    /** 专辑封面 PNG 字节（MediaSession 有封面时） */
    val artwork: ByteArray? = null,
    val mediaAccessGranted: Boolean = true,
    val lyrics: List<String> = emptyList(),
)
