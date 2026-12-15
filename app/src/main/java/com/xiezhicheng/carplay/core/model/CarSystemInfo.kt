package com.xiezhicheng.carplay.core.model

/**
 * 车机运行时实时状态根对象
 * ⚠️【重要】仅内存持有，禁止持久化；App重启全部重新从系统/车机读取
 */
data class CarSystemInfo(
    //蓝牙连接信息， 普通的蓝牙通道的 媒体信息（未建立CarPlay）
    val bluetoothMediaInfo: BluetoothMediaInfo = BluetoothMediaInfo.Empty,
    //车辆信息， 车速，油耗，转速等等
    val vehicleState: VehicleState = VehicleState.Empty,
    //中控屏的信息
    val mainHubDisplayState: DeviceDisplayState = DeviceDisplayState(displayId = DisplayId.MAIN_HU),
    //仪表屏幕的信息
    val instrumentDisplayState: DeviceDisplayState = DeviceDisplayState(displayId = DisplayId.INSTRUMENT),
    //时间位置天气信息
    val locationWeatherInfo: LocationWeatherInfo = LocationWeatherInfo.Empty,
    //CarPlay完整会话快照
    val carPlayInfo: CarPlayInfo = CarPlayInfo.Empty
) {
    companion object {
        val Empty = CarSystemInfo()
    }
}

/**
 * 蓝牙A2DP+AVRCP的多媒体元数据
 * 场景：仅蓝牙连接播放音乐，CarPlay/iAP2尚未建立
 * ⚠️ iPhone限制：无法获取专辑封面、播放进度(当前位置/总时长)；无标准歌词字段
 * @param title 歌曲标题
 * @param artist 歌手/艺术家
 * @param album 专辑名称
 * @param playState 播放状态：播放/暂停/停止
 */
data class BluetoothMediaInfo(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val playState: BluetoothPlayState = BluetoothPlayState.STOPPED,
    /** 当前播放位置 ms；-1 未知 */
    val positionMs: Long = -1,
    /** 总时长 ms；-1 未知 */
    val durationMs: Long = -1,
    /** 车机媒体音量 0..100；-1 未知 */
    val volumePercent: Int = -1,
    /** 播放速率（1.0 常速），用于两次状态回调之间插值进度 */
    val playbackSpeed: Float = 1f,
    /** positionMs 采样时的墙钟时间（ms）；0 表示未知 */
    val positionUpdatedAtMs: Long = 0L,
    /** 媒体控制器是否可暂停/继续（决定播放按钮可用性） */
    val canPlayPause: Boolean = false,
    /** 是否可切到下一首 / 上一首 */
    val canSkipNext: Boolean = false,
    val canSkipPrevious: Boolean = false,
    /** 是否可拖动进度 */
    val canSeek: Boolean = false,
    /** 可选歌词行（部分车机播放器会给出，可能为空） */
    val lyrics: List<String> = emptyList(),
    /** 专辑封面 PNG 字节（MediaSession 提供时才有），相等性用 artworkHash 判断 */
    val artworkBytes: ByteArray? = null,
    /** artworkBytes 的内容哈希；0 表示无封面 */
    val artworkHash: Int = 0,
    /** 当前媒体是否来自本 app 的 CarPlay MediaSession（iPhone 正在播放）。 */
    val fromCarPlay: Boolean = false,
) {
    companion object {
        val Empty = BluetoothMediaInfo()
    }
}

/**
 * 蓝牙AVRCP播放状态（仅A2DP蓝牙多媒体，未建立CarPlay iAP2会话）
 */
enum class BluetoothPlayState {
    STOPPED,
    PLAYING,
    PAUSED;

    companion object {
        fun fromKey(key: String): BluetoothPlayState {
            return entries.firstOrNull { it.name == key } ?: STOPPED
        }
    }
}

/**
 * 车辆实时状态
 * 全部字段 val，不可变快照；由车机桥实时上报，仅内存持有，不持久化
 * 未知/未获取到使用统一哨兵值 -1
 */
data class VehicleState(
    /** 车速 km/h；null 未知 */
    val speedKmh: Int? = null,
    /** 总里程 km；null 未知 */
    val totalMileageKm: Int? = null,
    /** 本次行程里程 km；null 未知（博越 L FX11 未提供） */
    val tripMileageKm: Float? = null,
    /** 剩余续航 km；null 未知 */
    val remainRangeKm: Int? = null,
    /** 油量百分比 0~100；null 未知 */
    val fuelPercent: Int? = null,
    /** 动力电池电量百分比 0~100；null 未知（燃油车为空） */
    val batteryPercent: Int? = null,
    /** 发动机转速 rpm；null 未知 */
    val rpm: Int? = null,
    /** 挡位（PRND） */
    val gear: GearPosition = GearPosition.UNKNOWN,
    /** 变速箱挡位级别（原始值） */
    val gearStage: Int? = null,
    /** 车外温度 ℃ */
    val ambientTemperatureC: Float? = null,
    /** 车内温度 ℃ */
    val cabinTemperatureC: Float? = null,
    /** 空调设定温度 ℃；FX11 无设定值信号，保持 null */
    val acTargetTemperatureC: Float? = null,
    /** 空调模式：自动 / 手动；null 未知 */
    val acMode: AcMode? = null,
    /** 空调循环模式：内循环 / 外循环；null 未知 */
    val acCirculation: AcCirculation? = null,
    /** 车门锁：true 已上锁，false 未上锁，null 未知 */
    val doorLocked: Boolean? = null,
    /** 四门开闭状态 */
    val doors: Doors = Doors.EMPTY,
    /** 四窗开闭状态 */
    val windows: Windows = Windows.EMPTY,
    /** 灯光状态（远光/近光/示宽/后雾/转向） */
    val lights: Lights = Lights.EMPTY,
    /** 四轮胎压（kPa） */
    val tires: TirePressures = TirePressures.EMPTY,
    /** 泊车雷达距离（cm） */
    val radars: RadarDistances = RadarDistances.EMPTY,
    /** 后视镜折叠：true 已折叠，null 未知 */
    val mirrorFolded: Boolean? = null,
    /** 平均油耗 L/100km；FX11 无信号，null 未知 */
    val averageFuelConsumptionLPer100Km: Float? = null,
    /** 方向盘按键原始值（保留给按键学习） */
    val steeringButton: Int? = null,
) {
    /** 车窗汇总：全部关闭 / 部分开启 / 未知 */
    val windowSummary: WindowSummary get() = windows.summary()

    /** 灯光汇总状态 */
    val lightState: LightState get() = lights.summary()

    companion object {
        val Empty = VehicleState()
    }
}

/** PRND 挡位；车桥原始码 0=P / 1=R / 2=N / 3=D */
enum class GearPosition {
    UNKNOWN,
    P,
    R,
    N,
    D;

    companion object {
        fun fromCode(code: Int): GearPosition = when (code) {
            0 -> P
            1 -> R
            2 -> N
            3 -> D
            else -> UNKNOWN
        }
    }
}

/** 四门状态；null 表示该门信号未知 */
data class Doors(
    val frontLeftOpen: Boolean? = null,
    val frontRightOpen: Boolean? = null,
    val rearLeftOpen: Boolean? = null,
    val rearRightOpen: Boolean? = null,
) {
    /** 任意车门打开；全部未知返回 null */
    val anyOpen: Boolean?
        get() {
            val known = listOf(frontLeftOpen, frontRightOpen, rearLeftOpen, rearRightOpen).filterNotNull()
            return if (known.isEmpty()) null else known.any { it }
        }

    companion object {
        val EMPTY = Doors()
    }
}

/** 四窗状态；null 表示该窗信号未知 */
data class Windows(
    val frontLeftOpen: Boolean? = null,
    val frontRightOpen: Boolean? = null,
    val rearLeftOpen: Boolean? = null,
    val rearRightOpen: Boolean? = null,
) {
    fun summary(): WindowSummary {
        val known = listOf(frontLeftOpen, frontRightOpen, rearLeftOpen, rearRightOpen).filterNotNull()
        return when {
            known.isEmpty() -> WindowSummary.UNKNOWN
            known.any { it } -> WindowSummary.PARTIALLY_OPEN
            known.size < 4 -> WindowSummary.UNKNOWN
            else -> WindowSummary.ALL_CLOSED
        }
    }

    companion object {
        val EMPTY = Windows()
    }
}

/** 灯光状态；null 表示对应信号未知 */
data class Lights(
    val highBeamOn: Boolean? = null,
    val lowBeamOn: Boolean? = null,
    val positionLightOn: Boolean? = null,
    val rearFogLightOn: Boolean? = null,
    val leftIndicatorOn: Boolean? = null,
    val rightIndicatorOn: Boolean? = null,
) {
    fun summary(): LightState {
        val high = highBeamOn
        val low = lowBeamOn
        val position = positionLightOn
        return when {
            high == true -> LightState.HIGH_BEAM
            low == true -> LightState.LOW_BEAM
            position == true -> LightState.PARKING_LIGHT
            listOf(high, low, position).all { it == false } -> LightState.OFF
            else -> LightState.UNKNOWN
        }
    }

    companion object {
        val EMPTY = Lights()
    }
}

/** 四轮胎压，单位 kPa；null 表示未知 */
data class TirePressures(
    val frontLeftKpa: Float? = null,
    val frontRightKpa: Float? = null,
    val rearLeftKpa: Float? = null,
    val rearRightKpa: Float? = null,
) {
    companion object {
        val EMPTY = TirePressures()
    }
}

/** 泊车雷达距离，单位 cm；null 表示未知 */
data class RadarDistances(
    val frontLeftCm: Int? = null,
    val frontRightCm: Int? = null,
    val rearLeftOuterCm: Int? = null,
    val rearLeftInnerCm: Int? = null,
    val rearRightInnerCm: Int? = null,
    val rearRightOuterCm: Int? = null,
) {
    companion object {
        val EMPTY = RadarDistances()
    }
}

enum class AcMode {
    AUTO, MANUAL
}

enum class AcCirculation {
    INNER, OUTER
}

enum class WindowSummary {
    UNKNOWN,
    ALL_CLOSED,       // 全部关闭
    PARTIALLY_OPEN    // 部分车窗/天窗打开
}

enum class LightState {
    UNKNOWN,
    OFF,
    PARKING_LIGHT,    // 示宽灯
    LOW_BEAM,         // 近光灯
    HIGH_BEAM,        // 远光灯
    AUTO_LOW_BEAM     // 自动大灯，近光点亮
}

/**
 * 单块屏幕硬件实时状态
 */
data class DeviceDisplayState(
    val displayId: DisplayId = DisplayId.UNKNOWN,
    val physicalWidth: Int = 0,
    val physicalHeight: Int = 0,
    val dpi: Int = 0,
    val orientation: DisplayOrientation = DisplayOrientation.UNKNOWN,
    val systemSafeInset: SafeInset = SafeInset.Empty
) {
    companion object {
        val Empty = DeviceDisplayState()
    }
}

enum class DisplayId {
    UNKNOWN,
    MAIN_HU,    // 主中控屏
    INSTRUMENT  // 仪表屏
}

enum class DisplayOrientation {
    UNKNOWN,
    PORTRAIT,
    LANDSCAPE,
    LANDSCAPE_REVERSE
}

data class SafeInset(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
) {
    companion object {
        val Empty = SafeInset()
    }
}

/**
 * 位置、天气、节日快照
 * 时间只保留时间戳，UI展示层自行格式化日期、星期、农历
 * ⚠️节日信息非系统原生获取，需要本地节日库或者联网接口
 */
data class LocationWeatherInfo(
    /** 基准时间戳（ms），UI 层自行格式化日期、星期、农历 */
    val timestampMs: Long = -1,
    // 位置
    val longitude: Double? = null,
    val latitude: Double? = null,
    val cityName: String? = null,
    val address: String? = null,
    // 天气
    val weatherDesc: String? = null,
    val temperature: Float? = null,
    val tempMin: Float? = null,
    val tempMax: Float? = null,
    val humidity: Int = -1,
    val weatherIconKey: String? = null,
    /** 当日日出/日落（本地时间戳 ms），-1 表示未知 */
    val sunriseMs: Long = -1,
    val sunsetMs: Long = -1,
    // 节日
    val festivalName: String? = null
) {
    companion object {
        val Empty = LocationWeatherInfo()
    }
}
