package com.xiezhicheng.carplay.core.data.demo

import com.xiezhicheng.carplay.core.model.AcCirculation
import com.xiezhicheng.carplay.core.model.AcMode
import com.xiezhicheng.carplay.core.model.BluetoothMediaInfo
import com.xiezhicheng.carplay.core.model.BluetoothPlayState
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.Doors
import com.xiezhicheng.carplay.core.model.GearPosition
import com.xiezhicheng.carplay.core.model.Lights
import com.xiezhicheng.carplay.core.model.LocationWeatherInfo
import com.xiezhicheng.carplay.core.model.TirePressures
import com.xiezhicheng.carplay.core.model.VehicleState
import com.xiezhicheng.carplay.core.model.Windows

/**
 * 设计联调用的模拟数据。
 *
 * 只在 debug 构建里由 [com.xiezhicheng.carplay.app.HomeActivity] 合并进数据流：
 * 真实数据源已经给出的字段优先保留，缺失时用这里的样例补齐，避免首页出现大片 `--`。
 * release 构建不会注入。
 */
object DemoCarData {

    /** 是否启用演示数据回填：debug 默认开，可用 Intent extra `demo=false` 关闭。 */
    @Volatile
    var enabled: Boolean = false

    val vehicleState: VehicleState = VehicleState(
        speedKmh = 68,
        totalMileageKm = 12486,
        tripMileageKm = 32.6f,
        remainRangeKm = 486,
        fuelPercent = 62,
        rpm = 1850,
        gear = GearPosition.D,
        ambientTemperatureC = 12f,
        cabinTemperatureC = 22.5f,
        acTargetTemperatureC = 22.5f,
        acMode = AcMode.AUTO,
        acCirculation = AcCirculation.INNER,
        doorLocked = true,
        doors = Doors(
            frontLeftOpen = false,
            frontRightOpen = false,
            rearLeftOpen = false,
            rearRightOpen = false,
        ),
        windows = Windows(
            frontLeftOpen = false,
            frontRightOpen = false,
            rearLeftOpen = false,
            rearRightOpen = false,
        ),
        lights = Lights(
            highBeamOn = false,
            lowBeamOn = true,
            positionLightOn = true,
            rearFogLightOn = false,
        ),
        tires = TirePressures(
            frontLeftKpa = 235f,
            frontRightKpa = 236f,
            rearLeftKpa = 234f,
            rearRightKpa = 235f,
        ),
        averageFuelConsumptionLPer100Km = 7.8f,
    )

    val mediaInfo: BluetoothMediaInfo = BluetoothMediaInfo(
        title = "夜空中最亮的星",
        artist = "逃跑计划",
        album = "世界",
        playState = BluetoothPlayState.PLAYING,
        positionMs = 84_000L,
        durationMs = 238_000L,
        volumePercent = 62,
        canPlayPause = true,
        lyrics = listOf(
                "我祈祷拥有一颗透明的心灵",
                "和会流泪的眼睛",
                "给我再去相信的勇气",
                "越过谎言去拥抱你",
            ),
    )

    val locationWeatherInfo: LocationWeatherInfo = LocationWeatherInfo(
        cityName = "宁波",
        weatherDesc = "多云",
        temperature = 10f,
        humidity = 62,
    )

    /**
     * 真实字段优先：车辆全空时使用样例。
     *
     * 媒体卡片不再用演示歌曲占位：没有真实媒体时展示「暂无媒体」，避免出现可点击但无响应的假播放按钮。
     */
    fun merge(info: CarSystemInfo): CarSystemInfo {
        val vehicle = if (info.vehicleState == VehicleState.Empty) vehicleState else info.vehicleState
        val media = info.bluetoothMediaInfo
        val weather = if (info.locationWeatherInfo == LocationWeatherInfo.Empty) {
            locationWeatherInfo
        } else {
            info.locationWeatherInfo
        }
        if (vehicle === info.vehicleState &&
            media === info.bluetoothMediaInfo &&
            weather === info.locationWeatherInfo
        ) {
            return info
        }
        return info.copy(
            vehicleState = vehicle,
            bluetoothMediaInfo = media,
            locationWeatherInfo = weather,
        )
    }
}
