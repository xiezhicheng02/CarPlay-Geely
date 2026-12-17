package com.xiezhicheng.carplay.core.model

/**
 * CarPlay 会话运行时快照
 * 全部 val，仅内存持有，不持久化；CarPlay断开赋值为 Empty
 */
data class CarPlayInfo(
    val isConnection: Boolean = false,
    val carPlayPhoneInfo: CarPlayPhoneInfo = CarPlayPhoneInfo.Empty,
    val carPlayAudioInfo: CarPlayAudioInfo = CarPlayAudioInfo.Empty,
    /** iAP2 导航指引（0x5201/0x5202/0x5204）快照；无导航时为空。 */
    val carPlayNavInfo: CarPlayNavInfo = CarPlayNavInfo.Empty,
    /** 本次会话建立时间（墙钟毫秒，用于首页“本次会话”时长）；0 表示未知。 */
    val connectedAtMs: Long = 0L,
    /** 当前主屏流分辨率（控制器创建后回填，用于首页“投屏画面”）；0 表示未知。 */
    val displayWidth: Int = 0,
    val displayHeight: Int = 0,
) {
    companion object {
        val Empty = CarPlayInfo()
    }
}

/**
 * CarPlay 导航指引快照（iAP2 0x5201 RouteGuidanceUpdate / 0x5202 ManeuverUpdate /
 * 0x5204 LaneGuidanceInfoUpdate）。全部 val，仅内存持有，不持久化。
 */
data class CarPlayNavInfo(
    /** 是否有当前转向指引（maneuverType != null）。 */
    val hasRoute: Boolean = false,
    /** Apple RouteGuidanceManeuverType；null 无指引。 */
    val maneuverType: Int? = null,
    /** 靠左/靠右通行（环岛/掉头方向）。 */
    val drivingSide: Int = 0,
    /** 距下一动作的距离（米）。 */
    val distanceMeters: Int = 0,
    /** 下一动作后的道路名。 */
    val road: String = "",
    /** 预计到达时间（epoch 秒）。 */
    val arrivalEpochSeconds: Long? = null,
    /** 剩余行驶时间（秒）。 */
    val remainingSeconds: Long? = null,
    /** 剩余行驶距离（米）。 */
    val remainingMeters: Long? = null,
    /** 车道指引条（0 直行，正右负左）。 */
    val lanes: List<CarPlayNavLane> = emptyList(),
) {
    companion object {
        val Empty = CarPlayNavInfo()
    }
}

/** 一条车道指引。 */
data class CarPlayNavLane(
    val angle: Int = 0,
    val recommended: Boolean = false,
)

/**
 * CarPlay 音频会话信息
 * 全部 val，不可变快照；实时更新，仅内存持有，不持久化
 * 字段含义参考 CarPlay Audio / MediaSession 回调
 */
data class CarPlayAudioInfo(
    // ===== 媒体基础信息 =====
    /** 歌曲标题，null 未知 */
    val title: String? = null,
    /** 艺术家，null 未知 */
    val artist: String? = null,
    /** 专辑名称，null 未知 */
    val album: String? = null,
    /** 专辑封面图 url / contentUri，null 无 */
    val artUri: String? = null,

    // ===== 播放进度 =====
    /** 当前播放位置，毫秒；-1 未知 */
    val positionMs: Long = -1,
    /** 总时长，毫秒；-1 未知 */
    val durationMs: Long = -1,

    // ===== 播放状态 =====
    val playState: PlayState = PlayState.UNKNOWN,
    /** 是否支持暂停 */
    val canPause: Boolean = false,
    /** 是否支持上一曲 */
    val canSkipPrev: Boolean = false,
    /** 是否支持下一曲 */
    val canSkipNext: Boolean = false,
    /** 是否支持进度拖动 seek */
    val canSeek: Boolean = false,

    // ===== 播放模式 =====
    val repeatMode: RepeatMode = RepeatMode.UNKNOWN,
    val shuffleMode: ShuffleMode = ShuffleMode.UNKNOWN,

    // ===== 音量 =====
    /** 手机侧媒体音量 0～100；-1 未知 */
    val mediaVolume: Int = -1,
    /** 是否静音 */
    val isMuted: Boolean = false,

    // ===== 音频路由 & 会话信息 =====
    /** 音频路由名称，例如 iPhone、CarPlay 蓝牙/USB */
    val audioRouteName: String? = null,
    /** 音频来源 App 名称（QQ音乐、Apple Music 等），null 未知 */
    val sourceAppName: String? = null,
    /** 来源 App 的包名 / bundleId，null 未知 */
    val sourceAppId: String? = null,

    // ===== 附加标记 =====
    /** 是否为广告 */
    val isAd: Boolean = false,
    /** 是否是直播流（无固定时长） */
    val isLiveStream: Boolean = false
) {
    companion object {
        val Empty = CarPlayAudioInfo()
    }
}

enum class PlayState {
    UNKNOWN, PLAYING, PAUSED, STOPPED, BUFFERING
}

enum class RepeatMode {
    UNKNOWN, OFF, REPEAT_ONE,    // 单曲循环
    REPEAT_ALL     // 列表循环
}

enum class ShuffleMode {
    UNKNOWN, OFF, ON
}

/**
 * CarPlay 连接的 iPhone 基础设备信息
 * 全部 val，不可变快照；实时更新，仅内存持有，不持久化
 * ⚠️会话连接状态统一由外层 CarPlayInfo.isConnection 判断，本类不再保存会话状态
 */
data class CarPlayPhoneInfo(
    /** 手机设备名称，例如 "张三的 iPhone"，null 未知 */
    val deviceName: String? = null,
    /** 设备唯一标识（CarPlay 会话标识 / 设备 UUID），null 未知 */
    val deviceIdentifier: String? = null,
    /** 蓝牙 MAC 地址，null 未知 */
    val macAddress: String? = null,
    /** iOS 系统版本，例如 18.2，null 未知 */
    val osVersion: String? = null,
    /** 设备型号，例如 iPhone 15 Pro，null 未知 */
    val modelName: String? = null,

    /** 电池电量百分比 0～100；-1 代表未知 */
    val batteryPercent: Int = -1,
    /** 是否正在充电 */
    val isCharging: Boolean = false,

    /** 信号强度（蜂窝），0~5，-1 未知 */
    val cellularSignalLevel: Int = -1,
    /** Wi‑Fi 信号强度，0~5，-1 未知 */
    val wifiSignalLevel: Int = -1,

    /** 连接方式 */
    val connectionType: CarPlayConnectionType = CarPlayConnectionType.UNKNOWN
) {
    companion object {
        val Empty = CarPlayPhoneInfo()
    }
}

enum class CarPlayConnectionType {
    UNKNOWN, WIRED_USB, WIRELESS_BT_WIFI
}
