package com.xiezhicheng.carplay.core.view.home

import com.xiezhicheng.carplay.core.model.BluetoothConnectState
import com.xiezhicheng.carplay.core.model.BluetoothDeviceInfo
import com.xiezhicheng.carplay.core.model.BluetoothMediaInfo
import com.xiezhicheng.carplay.core.model.BluetoothPlayState
import com.xiezhicheng.carplay.core.model.CarPlayAudioInfo
import com.xiezhicheng.carplay.core.model.CarPlayConnectionType
import com.xiezhicheng.carplay.core.model.CarPlayInfo
import com.xiezhicheng.carplay.core.model.CarPlayPhoneInfo
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.PlayState
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.model.VehicleState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
                themeMode = ThemeMode.DARK,
                bluetoothDeviceInfo = BluetoothDeviceInfo(
                    macAddress = "AA:BB:CC:DD:EE:FF",
                    deviceName = "iPhone 15 Pro",
                    connectState = BluetoothConnectState.CONNECTED,
                ),
            ),
            nowMs = now,
            mediaAccessGranted = true,
        )

        assertEquals(ThemeMode.DARK, state.status.themeMode)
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
}
