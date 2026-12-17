package com.xiezhicheng.carplay.core.view.home

import com.xiezhicheng.carplay.core.model.BluetoothConnectState
import com.xiezhicheng.carplay.core.model.BluetoothDeviceInfo
import com.xiezhicheng.carplay.core.model.BluetoothMediaInfo
import com.xiezhicheng.carplay.core.model.BluetoothPlayState
import com.xiezhicheng.carplay.core.model.CarPlayAudioInfo
import com.xiezhicheng.carplay.core.model.CarPlayConnectionType
import com.xiezhicheng.carplay.core.model.CarPlayInfo
import com.xiezhicheng.carplay.core.model.CarPlayNavInfo
import com.xiezhicheng.carplay.core.model.CarPlayNavLane
import com.xiezhicheng.carplay.core.model.CarPlayPhoneInfo
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.LocationWeatherInfo
import com.xiezhicheng.carplay.core.model.PlayState
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.model.VehicleState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.time.Instant
import java.time.ZoneId
import org.junit.Test

class HomeUiMapperTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `empty car system renders placeholders and disconnected state`() {
        val state = HomeUiMapper.map(
            carSystem = CarSystemInfo(),
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertFalse(state.carPlay.connected)
        assertEquals("未连接", state.carPlay.statusText)
        assertEquals("--", state.vehicle.stats.first().value)
        assertFalse(state.music.hasMedia)
        assertEquals("暂无媒体", state.music.title)
    }

    @Test
    fun `connected carplay exposes phone audio and session info`() {
        val audio = CarPlayAudioInfo(
            title = "夜空中最亮的星",
            artist = "逃跑计划",
            album = "世界",
            playState = PlayState.PLAYING,
            positionMs = 84_000L,
            durationMs = 238_000L,
            canPause = true,
            canSkipNext = true,
        )
        val carSystem = CarSystemInfo(
            carPlayInfo = CarPlayInfo(
                isConnection = true,
                carPlayPhoneInfo = CarPlayPhoneInfo(
                    deviceName = "iPhone 15 Pro",
                    batteryPercent = 78,
                    isCharging = true,
                    connectionType = CarPlayConnectionType.WIRELESS_BT_WIFI,
                ),
                carPlayAudioInfo = audio,
            ),
        )

        val state = HomeUiMapper.map(
            carSystem = carSystem,
            settings = SettingInfo(lastCarPlayConnectedAtMs = now - 60_000L),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertTrue(state.carPlay.connected)
        assertEquals("投屏中", state.carPlay.statusText)
        assertEquals("iPhone 15 Pro", state.carPlay.phoneName)
        assertTrue(state.music.hasMedia)
        assertEquals("夜空中最亮的星", state.music.title)
        assertTrue(state.music.isPlaying)
        assertEquals(84, state.music.positionMs / 1_000)
    }

    @Test
    fun `bluetooth media fills music card when carplay is disconnected`() {
        val carSystem = CarSystemInfo(
            bluetoothMediaInfo = BluetoothMediaInfo(
                title = "晴天",
                artist = "周杰伦",
                playState = BluetoothPlayState.PLAYING,
                positionMs = 10_000L,
                durationMs = 269_000L,
                volumePercent = 62,
                canPlayPause = true,
            ),
            vehicleState = VehicleState(speedKmh = 68, rpm = 1850),
        )

        val state = HomeUiMapper.map(
            carSystem = carSystem,
            settings = SettingInfo(
                bluetoothDeviceInfo = BluetoothDeviceInfo(
                    macAddress = "AA:BB:CC:DD:EE:FF",
                    deviceName = "iPhone 15 Pro",
                    connectState = BluetoothConnectState.CONNECTED,
                ),
            ),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertEquals(ThemeMode.AUTO, state.status.themeMode)
        assertTrue(state.music.hasMedia)
        assertEquals("晴天", state.music.title)
        assertEquals(62, state.music.volumePercent)
        assertTrue(state.carPlay.wirelessReady)
        assertEquals(10, state.vehicle.stats.size)
    }

    @Test
    fun `playing bluetooth media interpolates progress between session updates`() {
        val media = BluetoothMediaInfo(
            title = "野神",
            artist = "Eon",
            playState = BluetoothPlayState.PLAYING,
            positionMs = 10_000L,
            durationMs = 200_000L,
            positionUpdatedAtMs = now - 5_000L,
            playbackSpeed = 1f,
        )
        val state = HomeUiMapper.map(
            carSystem = CarSystemInfo(bluetoothMediaInfo = media),
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertEquals(15_000L, state.music.positionMs)
        assertTrue(state.music.isPlaying)
    }

    @Test
    fun `paused bluetooth media keeps the reported position`() {
        val media = BluetoothMediaInfo(
            title = "野神",
            artist = "Eon",
            playState = BluetoothPlayState.PAUSED,
            positionMs = 10_000L,
            durationMs = 200_000L,
            positionUpdatedAtMs = now - 5_000L,
            playbackSpeed = 1f,
        )
        val state = HomeUiMapper.map(
            carSystem = CarSystemInfo(bluetoothMediaInfo = media),
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertEquals(10_000L, state.music.positionMs)
        assertFalse(state.music.isPlaying)
    }

    @Test
    fun `auto theme is night before sunrise and after sunset`() {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun at(hour: Int, minute: Int) =
            today.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

        val info = LocationWeatherInfo(cityName = "宁波", sunriseMs = at(6, 30), sunsetMs = at(18, 40))
        fun autoNightAt(ms: Long) = HomeUiMapper.map(
            carSystem = CarSystemInfo(locationWeatherInfo = info),
            settings = SettingInfo(themeMode = ThemeMode.AUTO),
            nowMs = ms,
            mediaAccessGranted = true,
        ).status.autoNight

        assertTrue(autoNightAt(at(5, 0)))
        assertFalse(autoNightAt(at(12, 0)))
        assertTrue(autoNightAt(at(19, 0)))
    }

    @Test
    fun `auto theme falls back to six to eighteen without sun times`() {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun at(hour: Int, minute: Int) =
            today.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

        fun autoNightAt(ms: Long) = HomeUiMapper.map(
            carSystem = CarSystemInfo(),
            settings = SettingInfo(themeMode = ThemeMode.AUTO),
            nowMs = ms,
            mediaAccessGranted = true,
        ).status.autoNight

        assertTrue(autoNightAt(at(5, 0)))
        assertFalse(autoNightAt(at(12, 0)))
        assertTrue(autoNightAt(at(19, 0)))
    }

    @Test
    fun `manual theme override ignores sun times`() {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun at(hour: Int, minute: Int) =
            today.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

        val info = LocationWeatherInfo(cityName = "宁波", sunriseMs = at(6, 30), sunsetMs = at(18, 40))
        val light = HomeUiMapper.map(
            carSystem = CarSystemInfo(locationWeatherInfo = info),
            settings = SettingInfo(),
            nowMs = at(23, 0),
            mediaAccessGranted = true,
            themeModeOverride = ThemeMode.LIGHT,
        ).status
        val dark = HomeUiMapper.map(
            carSystem = CarSystemInfo(locationWeatherInfo = info),
            settings = SettingInfo(),
            nowMs = at(12, 0),
            mediaAccessGranted = true,
            themeModeOverride = ThemeMode.DARK,
        ).status

        assertEquals(ThemeMode.LIGHT, light.themeMode)
        assertEquals(ThemeMode.DARK, dark.themeMode)
    }

    @Test
    fun `stored manual theme does not lock the next launch`() {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun at(hour: Int, minute: Int) =
            today.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

        val info = LocationWeatherInfo(cityName = "宁波", sunriseMs = at(6, 30), sunsetMs = at(18, 40))
        val night = HomeUiMapper.map(
            carSystem = CarSystemInfo(locationWeatherInfo = info),
            settings = SettingInfo(themeMode = ThemeMode.LIGHT),
            nowMs = at(23, 0),
            mediaAccessGranted = true,
        ).status

        assertEquals(ThemeMode.AUTO, night.themeMode)
        assertTrue(night.autoNight)
    }

    @Test
    fun `connected carplay exposes session display battery and connection text`() {
        val carSystem = CarSystemInfo(
            carPlayInfo = CarPlayInfo(
                isConnection = true,
                carPlayPhoneInfo = CarPlayPhoneInfo(
                    deviceName = "小谢的 iPhone",
                    batteryPercent = 78,
                    isCharging = true,
                    connectionType = CarPlayConnectionType.WIRELESS_BT_WIFI,
                ),
                connectedAtMs = now - 42_000L,
                displayWidth = 1280,
                displayHeight = 720,
            ),
        )

        val state = HomeUiMapper.map(
            carSystem = carSystem,
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertEquals("小谢的 iPhone", state.carPlay.phoneName)
        assertEquals("00:42", state.carPlay.sessionText)
        assertEquals("1280×720", state.carPlay.displayText)
        assertEquals("78% · 充电中", state.carPlay.phoneBatteryText)
        assertEquals("无线 CarPlay 已连接", state.carPlay.connectionTypeText)
        assertEquals("投屏中", state.carPlay.statusText)
    }

    @Test
    fun `phone carplay media fills music card with fallback lyric lines`() {
        val artwork = byteArrayOf(1, 2, 3)
        val carSystem = CarSystemInfo(
            carPlayInfo = CarPlayInfo(
                isConnection = true,
                carPlayPhoneInfo = CarPlayPhoneInfo(connectionType = CarPlayConnectionType.WIRELESS_BT_WIFI),
                connectedAtMs = now - 10_000L,
            ),
            bluetoothMediaInfo = BluetoothMediaInfo(
                title = "晴天",
                artist = "周杰伦",
                album = "叶惠美",
                playState = BluetoothPlayState.PLAYING,
                positionMs = 10_000L,
                durationMs = 269_000L,
                volumePercent = 62,
                canPlayPause = true,
                canSkipNext = true,
                canSkipPrevious = true,
                artworkBytes = artwork,
                artworkHash = artwork.contentHashCode(),
                fromCarPlay = true,
            ),
        )

        val state = HomeUiMapper.map(
            carSystem = carSystem,
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertTrue(state.music.hasMedia)
        assertEquals("晴天", state.music.title)
        assertEquals("周杰伦", state.music.artist)
        assertEquals(listOf("专辑 · 叶惠美", "iPhone · CarPlay 音频", "正在播放"), state.music.lyrics)
        assertTrue(state.music.canPlayPause)
        assertTrue(state.music.canSkipNext)
        assertTrue(state.music.canSkipPrevious)
        assertEquals(artwork.toList(), state.music.artwork?.toList())
    }

    @Test
    fun `non carplay bluetooth media keeps lyrics empty instead of fallback`() {
        val carSystem = CarSystemInfo(
            bluetoothMediaInfo = BluetoothMediaInfo(
                title = "晴天",
                artist = "周杰伦",
                playState = BluetoothPlayState.PLAYING,
                canPlayPause = true,
            ),
        )

        val state = HomeUiMapper.map(
            carSystem = carSystem,
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertTrue(state.music.hasMedia)
        assertTrue(state.music.lyrics.isEmpty())
    }

    @Test
    fun `connected carplay with idle iphone shows playable iphone music card`() {
        val carSystem = CarSystemInfo(
            carPlayInfo = CarPlayInfo(
                isConnection = true,
                carPlayPhoneInfo = CarPlayPhoneInfo(connectionType = CarPlayConnectionType.WIRELESS_BT_WIFI),
                connectedAtMs = now - 5_000L,
            ),
            bluetoothMediaInfo = BluetoothMediaInfo(
                playState = BluetoothPlayState.STOPPED,
                volumePercent = 62,
                fromCarPlay = true,
            ),
        )

        val state = HomeUiMapper.map(
            carSystem = carSystem,
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertTrue(state.music.hasMedia)
        assertEquals("iPhone 音乐", state.music.title)
        assertEquals("点按播放开始播放", state.music.artist)
        assertTrue(state.music.canPlayPause)
        assertTrue(state.music.canSkipNext)
        assertTrue(state.music.canSkipPrevious)
        assertTrue(state.music.lyrics.isEmpty())
        assertNull(state.music.artwork)
        assertEquals(62, state.music.volumePercent)
    }

    @Test
    fun `disconnected carplay with empty media shows empty card`() {
        val state = HomeUiMapper.map(
            carSystem = CarSystemInfo(),
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertFalse(state.music.hasMedia)
        assertEquals("暂无媒体", state.music.title)
    }

    @Test
    fun `connected carplay ignores media left over from local source`() {
        val carSystem = CarSystemInfo(
            carPlayInfo = CarPlayInfo(
                isConnection = true,
                carPlayPhoneInfo = CarPlayPhoneInfo(connectionType = CarPlayConnectionType.WIRELESS_BT_WIFI),
                connectedAtMs = now - 5_000L,
            ),
            bluetoothMediaInfo = BluetoothMediaInfo(
                title = "本机歌曲",
                artist = "本机歌手",
                playState = BluetoothPlayState.PLAYING,
                volumePercent = 50,
                canPlayPause = true,
                fromCarPlay = false,
            ),
        )

        val state = HomeUiMapper.map(
            carSystem = carSystem,
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertTrue(state.music.hasMedia)
        assertEquals("iPhone 音乐", state.music.title)
        assertTrue(state.music.canPlayPause)
        assertNull(state.music.artwork)
    }

    @Test
    fun `connected carplay with route guidance fills the navigation panel`() {
        val state = HomeUiMapper.map(
            carSystem = CarSystemInfo(
                carPlayInfo = CarPlayInfo(
                    isConnection = true,
                    carPlayNavInfo = CarPlayNavInfo(
                        hasRoute = true,
                        maneuverType = 1,
                        drivingSide = 0,
                        distanceMeters = 900,
                        road = "新龙大道辅路",
                        remainingMeters = 12_400,
                        remainingSeconds = 24 * 60,
                        arrivalEpochSeconds = 1_700_000_000L,
                        lanes = listOf(
                            CarPlayNavLane(angle = 0, recommended = false),
                            CarPlayNavLane(angle = 0, recommended = true),
                        ),
                    ),
                ),
            ),
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )
        val nav = state.carPlay.navSync
        assertTrue(nav.synced)
        assertTrue(nav.hasRoute)
        assertEquals("左转", nav.actionText)
        assertEquals("\u21B0", nav.arrowGlyph)
        assertEquals("900 m", nav.distanceText)
        assertEquals("新龙大道辅路", nav.road)
        assertEquals(2, nav.lanes.size)
        assertTrue(nav.lanes[1].recommended)
        assertTrue(nav.remainingText.contains("12 km"))
        assertTrue(nav.remainingText.contains("24 分钟"))
    }

    @Test
    fun `connected carplay without route shows navigation waiting hint`() {
        val state = HomeUiMapper.map(
            carSystem = CarSystemInfo(carPlayInfo = CarPlayInfo(isConnection = true)),
            settings = SettingInfo(),
            nowMs = now,
            mediaAccessGranted = true,
        )
        val nav = state.carPlay.navSync
        assertTrue(nav.synced)
        assertFalse(nav.hasRoute)
        assertEquals("导航已同步", nav.title)
        assertTrue(nav.hint.contains("开始导航"))
    }
}
