package com.xiezhicheng.carplay.core.view.home

import com.xiezhicheng.carplay.core.model.BluetoothMediaInfo
import com.xiezhicheng.carplay.core.model.Doors
import com.xiezhicheng.carplay.core.model.BluetoothPlayState
import com.xiezhicheng.carplay.core.model.CarPlayAudioInfo
import com.xiezhicheng.carplay.core.model.CarPlayConnectionType
import com.xiezhicheng.carplay.core.model.CarPlayInfo
import com.xiezhicheng.carplay.core.model.CarPlayNavInfo
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.GearPosition
import com.xiezhicheng.carplay.core.model.Lights
import com.xiezhicheng.carplay.core.model.PlayState
import com.xiezhicheng.carplay.core.model.RadarDistances
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.model.TirePressures
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.VehicleState
import com.xiezhicheng.carplay.core.model.Windows
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.components.VehicleStatUi
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * CarSystemInfo + SettingInfo -> HomeUiState。
 *
 * 真实数据优先：字段缺失时返回 "--"，绝不填充假数据。
 * 该对象不依赖 Android 环境，可在 JVM 单测中直接验证。
 */
/** 车辆是否拿到过任何真实信号；全空时首页卡片展示占位但仍占位。 */
private fun VehicleState.hasAnySignal(): Boolean =
    this != VehicleState.Empty && (
        speedKmh != null || rpm != null || totalMileageKm != null || remainRangeKm != null ||
            fuelPercent != null || batteryPercent != null ||
            ambientTemperatureC != null || cabinTemperatureC != null || acTargetTemperatureC != null ||
            gear != GearPosition.UNKNOWN || doorLocked != null || gearStage != null ||
            doors != Doors.EMPTY || windows != Windows.EMPTY || lights != Lights.EMPTY ||
            tires != TirePressures.EMPTY || radars != RadarDistances.EMPTY ||
            mirrorFolded != null || averageFuelConsumptionLPer100Km != null
        )

object HomeUiMapper {

    fun map(
        carSystem: CarSystemInfo,
        settings: SettingInfo,
        nowMs: Long,
        mediaAccessGranted: Boolean,
        /** 当前会话内手动切换的主题；null 表示跟随日出/日落。 */
        themeModeOverride: ThemeMode? = null,
    ): HomeUiState {
        val effectiveNowMs = if (nowMs > 0L) nowMs else System.currentTimeMillis()
        val vehicle = carSystem.vehicleState
        val carPlay = carSystem.carPlayInfo
        val connected = carPlay.isConnection
        val phoneName = carPlay.carPlayPhoneInfo.deviceName
            ?: settings.bluetoothDeviceInfo.deviceName
        val wirelessReady = settings.bluetoothDeviceInfo.connectState ==
            com.xiezhicheng.carplay.core.model.BluetoothConnectState.CONNECTED ||
            settings.bluetoothDeviceInfo.deviceName.isNotBlank()

        return HomeUiState(
            status = mapStatus(carSystem, effectiveNowMs, themeModeOverride),
            vehicle = VehicleOverviewUi(
                stats = mapVehicleStats(vehicle),
                hasData = vehicle.hasAnySignal(),
            ),
            carPlay = mapCarPlay(
                connected = connected,
                connectionType = carPlay.carPlayPhoneInfo.connectionType,
                phoneName = phoneName,
                lastMs = settings.lastCarPlayConnectedAtMs,
                nowMs = effectiveNowMs,
                wirelessReady = wirelessReady,
                connectedAtMs = carPlay.connectedAtMs,
                displayWidth = carPlay.displayWidth,
                displayHeight = carPlay.displayHeight,
                batteryPercent = carPlay.carPlayPhoneInfo.batteryPercent,
                isCharging = carPlay.carPlayPhoneInfo.isCharging,
                nav = carPlay.carPlayNavInfo,
            ),
            music = mapMusic(
                nowMs = effectiveNowMs,
                connected = connected,
                carPlayAudio = carPlay.carPlayAudioInfo,
                bluetoothMedia = carSystem.bluetoothMediaInfo,
                mediaAccessGranted = mediaAccessGranted,
            ),
        )
    }

    private fun mapStatus(
        carSystem: CarSystemInfo,
        nowMs: Long,
        themeModeOverride: ThemeMode?,
    ): StatusUi {
        val weather = carSystem.locationWeatherInfo
        val autoNight = resolveNightAt(nowMs, weather.sunriseMs, weather.sunsetMs)
        return StatusUi(
            timeText = HomeTexts.clock(nowMs),
            dateText = HomeTexts.date(nowMs),
            weekdayText = HomeTexts.weekday(nowMs),
            cityText = weather.cityName.orEmpty(),
            weatherText = weather.weatherDesc.orEmpty(),
            temperatureText = weather.temperature?.let { "${it.toInt()}℃" }.orEmpty(),
            themeMode = themeModeOverride ?: ThemeMode.AUTO,
            autoNight = autoNight,
        )
    }

    /**
     * AUTO 主题的昼夜判定：按当日日出/日落本地时间。
     * 日出前或日落后为夜间；当天没有有效日出/日落数据时回退 06:00–18:00。
     */
    fun resolveNightAt(nowMs: Long, sunriseMs: Long, sunsetMs: Long): Boolean {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        fun sameDay(ms: Long) = ms > 0 && Instant.ofEpochMilli(ms).atZone(zone).toLocalDate() == today
        val rise = if (sameDay(sunriseMs)) sunriseMs else today.atTime(6, 0).atZone(zone).toInstant().toEpochMilli()
        val set = if (sameDay(sunsetMs)) sunsetMs else today.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        return nowMs < rise || nowMs >= set
    }

    private fun mapVehicleStats(vehicle: VehicleState): List<VehicleStatUi> = listOf(
        VehicleStatUi(
            icon = HomeIcon.SPEED,
            label = "车速",
            value = HomeTexts.speed(vehicle.speedKmh),
            caption = HomeTexts.speedCaption(vehicle.speedKmh),
        ),
        VehicleStatUi(
            icon = HomeIcon.RPM,
            label = "转速",
            value = HomeTexts.rpm(vehicle.rpm),
            caption = HomeTexts.rpmCaption(vehicle.rpm),
        ),
        VehicleStatUi(
            icon = HomeIcon.RANGE,
            label = "剩余续航",
            value = HomeTexts.range(vehicle.remainRangeKm),
            caption = HomeTexts.fuelCaption(vehicle.fuelPercent),
        ),
        VehicleStatUi(
            icon = HomeIcon.FUEL,
            label = "平均油耗",
            value = HomeTexts.consumption(vehicle.averageFuelConsumptionLPer100Km),
            caption = HomeTexts.consumptionCaption(vehicle.averageFuelConsumptionLPer100Km),
        ),
        VehicleStatUi(
            icon = HomeIcon.MILEAGE,
            label = "总里程",
            value = HomeTexts.mileage(vehicle.totalMileageKm),
            caption = HomeTexts.trip(vehicle.tripMileageKm),
        ),
        VehicleStatUi(
            icon = HomeIcon.WINDOW,
            label = "车窗",
            value = HomeTexts.windowSummary(vehicle.windowSummary),
            caption = HomeTexts.windowCaption(vehicle.windowSummary),
        ),
        VehicleStatUi(
            icon = HomeIcon.AC,
            label = "空调温度",
            value = HomeTexts.acValue(vehicle.acTargetTemperatureC),
            caption = HomeTexts.acCaption(vehicle.acMode, vehicle.acCirculation),
        ),
        VehicleStatUi(
            icon = HomeIcon.LIGHT,
            label = "灯光",
            value = HomeTexts.lightState(vehicle.lightState),
            caption = HomeTexts.lightCaption(vehicle.lightState),
        ),
        VehicleStatUi(
            icon = HomeIcon.TIRE,
            label = "胎压",
            value = HomeTexts.tireSummary(vehicle.tires),
            caption = HomeTexts.tireCaption(vehicle.tires),
        ),
        VehicleStatUi(
            icon = HomeIcon.DOOR,
            label = "车门",
            value = HomeTexts.doors(vehicle.doors),
            caption = HomeTexts.doorsCaption(vehicle.doors, vehicle.doorLocked),
        ),
    )

    private fun mapCarPlay(
        connected: Boolean,
        connectionType: CarPlayConnectionType,
        phoneName: String,
        lastMs: Long,
        nowMs: Long,
        wirelessReady: Boolean,
        connectedAtMs: Long,
        displayWidth: Int,
        displayHeight: Int,
        batteryPercent: Int,
        isCharging: Boolean,
        nav: CarPlayNavInfo,
    ): CarPlayCardUi {
        val wired = connected && connectionType == CarPlayConnectionType.WIRED_USB
        val wireless = connected && connectionType == CarPlayConnectionType.WIRELESS_BT_WIFI
        val connectionTypeText = when {
            !connected -> ""
            wired -> "USB 有线 CarPlay 已连接"
            wireless -> "无线 CarPlay 已连接"
            else -> "CarPlay 已连接"
        }
        val batteryText = when {
            !connected || batteryPercent < 0 -> ""
            isCharging -> "${batteryPercent}% · 充电中"
            else -> "${batteryPercent}%"
        }
        val sessionText = if (connected && connectedAtMs > 0L) {
            formatSessionDuration((nowMs - connectedAtMs).coerceAtLeast(0L))
        } else {
            ""
        }
        val displayText = if (connected && displayWidth > 0 && displayHeight > 0) {
            "${displayWidth}×${displayHeight}"
        } else {
            ""
        }
        return CarPlayCardUi(
            connected = connected,
            statusText = HomeTexts.carPlayStatus(connected),
            phoneName = phoneName,
            lastConnectedText = if (connected) "" else HomeTexts.lastConnected(phoneName, lastMs, nowMs),
            connectionTypeText = connectionTypeText,
            usbStatusText = if (wired) "已接入" else "未接入",
            usbHintText = if (wired) "USB 连接 · 正在投屏" else "插入数据线即自动连接",
            wirelessStatusText = when {
                wireless -> "已连接"
                wirelessReady -> "已配对"
                else -> "未配对"
            },
            wirelessHintText = if (wireless) "无线连接 · 正在投屏" else "已配对 $phoneName".takeIf {
                wirelessReady && phoneName.isNotBlank()
            } ?: "需配对蓝牙与热点",
            wirelessReady = wirelessReady,
            hintText = if (connected) {
                "断开会自动重连最近一次使用的设备"
            } else {
                "首次无线连接需配对蓝牙与热点，之后自动复用"
            },
            navSync = when {
                !connected -> NavSyncUi(
                    title = "导航未同步",
                    hint = "连接 iPhone 后，手机导航会同步到这里，并投送到仪表屏",
                    synced = false,
                )
                nav.hasRoute -> {
                    val move = navMove(nav.maneuverType, nav.drivingSide)
                    NavSyncUi(
                        title = nav.road.ifBlank { HomeTexts.navAction(move) },
                        hint = "",
                        synced = true,
                        hasRoute = true,
                        arrowGlyph = HomeTexts.navArrowGlyph(move),
                        actionText = HomeTexts.navAction(move),
                        distanceText = HomeTexts.navDistance(nav.distanceMeters),
                        road = nav.road,
                        remainingText = HomeTexts.navRemaining(
                            meters = nav.remainingMeters ?: 0L,
                            seconds = nav.remainingSeconds,
                            arrivalEpochSeconds = nav.arrivalEpochSeconds,
                        ),
                        lanes = nav.lanes.map { lane ->
                            NavLaneUi(glyph = HomeTexts.navLaneGlyph(lane.angle), recommended = lane.recommended)
                        },
                    )
                }
                else -> NavSyncUi(
                    title = "导航已同步",
                    hint = "在 iPhone 地图或导航 App 开始导航后，这里会显示下一步指引",
                    synced = true,
                )
            },
            phoneBatteryText = batteryText,
            sessionText = sessionText,
            displayText = displayText,
        )
    }

    /** Apple RouteGuidanceManeuverType → 首页转向类型（分组沿用旧 DiPlay NavigationWidget）。 */
    private fun navMove(type: Int?, drivingSide: Int): NavMove = when (type) {
        1, 20 -> NavMove.LEFT
        2, 21 -> NavMove.RIGHT
        47 -> NavMove.SHARP_LEFT
        48 -> NavMove.SHARP_RIGHT
        13, 22, 49, 52 -> NavMove.SLIGHT_LEFT
        14, 23, 50, 53 -> NavMove.SLIGHT_RIGHT
        4, 18, 19, 26 -> if (drivingSide == 1) NavMove.U_TURN_RIGHT else NavMove.U_TURN_LEFT
        6, 7, in 28..46 -> NavMove.ROUNDABOUT
        10, 12, 24, 25, 27 -> NavMove.DESTINATION
        else -> NavMove.STRAIGHT
    }

    /** 本次会话时长：不足 1 小时显示 mm:ss，否则 hh:mm:ss。 */
    private fun formatSessionDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }

    /** 两次 MediaSession 回调之间按播放速率插值，避免进度条卡住。 */
    private fun bluetoothPositionMs(media: BluetoothMediaInfo, nowMs: Long): Long {
        val base = media.positionMs
        if (base < 0L) return base
        if (media.playState != BluetoothPlayState.PLAYING) return base
        if (media.positionUpdatedAtMs <= 0L) return base
        val elapsed = (nowMs - media.positionUpdatedAtMs).coerceAtLeast(0L)
        val interpolated = base + (elapsed * media.playbackSpeed).toLong()
        return if (media.durationMs > 0L) interpolated.coerceAtMost(media.durationMs) else interpolated
    }

    private fun mapMusic(
        nowMs: Long,
        connected: Boolean,
        carPlayAudio: CarPlayAudioInfo,
        bluetoothMedia: BluetoothMediaInfo,
        mediaAccessGranted: Boolean,
    ): MusicUi {
        val hasCarPlayMedia = connected && !carPlayAudio.title.isNullOrBlank()
        // 连接 CarPlay 后音乐卡只绑定 CarPlay 的音频媒体：连接前遗留的本机媒体（fromCarPlay=false）一律忽略，
        // 没有 CarPlay 媒体时回退到「iPhone 音乐」空闲卡。
        val hasBluetoothMedia = !hasCarPlayMedia && bluetoothMedia.title.isNotBlank() &&
            (!connected || bluetoothMedia.fromCarPlay)

        if (hasCarPlayMedia) {
            return MusicUi(
                hasMedia = true,
                title = carPlayAudio.title.orEmpty(),
                artist = carPlayAudio.artist.orEmpty(),
                album = carPlayAudio.album.orEmpty(),
                isPlaying = carPlayAudio.playState == PlayState.PLAYING,
                positionMs = carPlayAudio.positionMs,
                durationMs = carPlayAudio.durationMs,
                volumePercent = carPlayAudio.mediaVolume,
                canPlayPause = carPlayAudio.canPause,
                canSkipNext = carPlayAudio.canSkipNext,
                canSkipPrevious = carPlayAudio.canSkipPrev,
                canSeek = carPlayAudio.canSeek,
                mediaAccessGranted = true,
            )
        }

        if (hasBluetoothMedia) {
            // iPhone 通过 CarPlay 播放时 iAP2 不提供歌词；“歌词区域”用歌曲元数据兜底，避免空着。
            val fallbackLyrics = if (connected && bluetoothMedia.fromCarPlay && bluetoothMedia.lyrics.isEmpty()) {
                buildList {
                    if (bluetoothMedia.album.isNotBlank()) add("专辑 · ${bluetoothMedia.album}")
                    add("iPhone · CarPlay 音频")
                    add(if (bluetoothMedia.playState == BluetoothPlayState.PLAYING) "正在播放" else "已暂停")
                }.take(3)
            } else {
                emptyList()
            }
            return MusicUi(
                hasMedia = true,
                title = bluetoothMedia.title,
                artist = bluetoothMedia.artist,
                album = bluetoothMedia.album,
                isPlaying = bluetoothMedia.playState == BluetoothPlayState.PLAYING,
                positionMs = bluetoothPositionMs(bluetoothMedia, nowMs),
                durationMs = bluetoothMedia.durationMs,
                volumePercent = bluetoothMedia.volumePercent,
                canPlayPause = bluetoothMedia.canPlayPause,
                canSkipNext = bluetoothMedia.canSkipNext,
                canSkipPrevious = bluetoothMedia.canSkipPrevious,
                canSeek = bluetoothMedia.canSeek,
                mediaAccessGranted = true,
                lyrics = bluetoothMedia.lyrics.ifEmpty { fallbackLyrics },
                artwork = bluetoothMedia.artworkBytes,
            )
        }

        // CarPlay 已连接但 iPhone 还没开始播放（CarPlay 会话空闲、无标题）：
        // 显示一张可点的「iPhone 音乐」卡；点播放键经 CarPlay 会话发 iAP2 MediaRemote PLAY，
        // 让 iPhone 开始播放，播放后标题/封面/进度由会话元数据自动填充。
        if (connected) {
            return MusicUi(
                hasMedia = true,
                title = "iPhone 音乐",
                artist = "点按播放开始播放",
                isPlaying = false,
                positionMs = -1L,
                durationMs = -1L,
                volumePercent = bluetoothMedia.volumePercent,
                canPlayPause = true,
                canSkipNext = true,
                canSkipPrevious = true,
                canSeek = false,
                mediaAccessGranted = true,
            )
        }

        return MusicUi(hasMedia = false, mediaAccessGranted = mediaAccessGranted)
    }
}
