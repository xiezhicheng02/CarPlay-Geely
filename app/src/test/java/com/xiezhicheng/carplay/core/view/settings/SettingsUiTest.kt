package com.xiezhicheng.carplay.core.view.settings

import com.shilapi.xcertplay.orchestration.ManualHotspotBand
import com.shilapi.xcertplay.orchestration.ManualHotspotSecurity
import com.xiezhicheng.carplay.core.data.system.AppHotspotCredentials
import com.xiezhicheng.carplay.core.model.BluetoothDeviceInfo
import com.xiezhicheng.carplay.core.model.BluetoothConnectState
import com.xiezhicheng.carplay.core.model.CarPlayEngineSettings
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayRunStatus
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.UsbDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SettingsUiTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun entry(
        name: String,
        mac: String,
        ts: Long,
        transport: CarPlayTransportMode = CarPlayTransportMode.WIRELESS,
        hotspotMode: CarPlayHotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
        ssid: String = "",
        usbSerial: String = "",
    ): ConnectionHistoryEntry = ConnectionHistoryEntry(
        deviceName = name,
        bluetoothMac = mac,
        transport = transport,
        usbVendorId = 0x05AC,
        usbProductId = 0x12A8,
        usbDeviceName = if (transport == CarPlayTransportMode.WIRED) "iPhone 13" else "iPhone 15 Pro",
        usbSerial = usbSerial,
        hotspotMode = hotspotMode,
        hotspotSsid = ssid,
        hotspotPassword = "",
        hotspotBand = CarPlayHotspotBand.GHZ_5,
        hotspotChannel = 36,
        hotspotSecurity = CarPlayHotspotSecurity.WPA2,
        hotspotInterfaceName = "",
        hotspotInterfaceCode = "",
        lastConnectedAtMs = ts,
    )

    @Test
    fun `paired devices keep history order and default newest to auto reconnect`() {
        val now = at(2023, 11, 15, 12, 0)
        val newer = entry("xiezciPhone", "78:FB:D8:BB:E6:70", ts = now)
        val older = entry("备用机 iPhone", "AA:BB:CC:DD:EE:02", ts = at(2023, 12, 10, 9, 30))
        val info = SettingInfo(connectionHistory = listOf(newer, older))

        val devices = buildPairedDevices(info, CarPlayRunStatus(), now)

        assertEquals(listOf("xiezciPhone", "备用机 iPhone"), devices.map { it.deviceName })
        assertTrue(devices[0].autoReconnect)
        assertEquals("上次连接：今天 12:00 · 自动重连", devices[0].statusText)
        assertFalse(devices[1].autoReconnect)
        assertEquals("上次连接：12月10日", devices[1].statusText)
    }

    @Test
    fun `explicit auto reconnect keys are honoured`() {
        val now = at(2023, 11, 15, 12, 0)
        val first = entry("xiezciPhone", "78:FB:D8:BB:E6:70", now)
        val second = entry("iPhone 13", "AA:BB:CC:DD:EE:01", now, transport = CarPlayTransportMode.WIRED)
        val info = SettingInfo(
            connectionHistory = listOf(first, second),
            autoReconnectKeys = listOf(second.deviceKey),
        )

        val devices = buildPairedDevices(info, CarPlayRunStatus(), now)

        assertFalse(devices[0].autoReconnect)
        assertTrue(devices[1].autoReconnect)
    }

    @Test
    fun `connected wireless connection shows recent device and actual hotspot band`() {
        val now = at(2023, 11, 15, 12, 0)
        val phone = entry("xiezciPhone", "78:FB:D8:BB:E6:70", now, transport = CarPlayTransportMode.WIRELESS)
        val info = SettingInfo(
            bluetoothDeviceInfo = BluetoothDeviceInfo(deviceName = "旧名字", macAddress = "78:FB:D8:BB:E6:70", connectState = BluetoothConnectState.CONNECTED),
            connectionHistory = listOf(phone),
            carPlayEngine = CarPlayEngineSettings.Default.copy(transport = CarPlayTransportMode.WIRED),
        )
        val current = buildCurrentConnection(
            info = info,
            history = info.connectionHistory,
            runStatus = CarPlayRunStatus(connected = true),
            actualHotspot = AppHotspotCredentials(
                ssid = "AndroidShare_9150",
                passphrase = "gtydstcaagzbhz9",
                band = ManualHotspotBand.GHZ_5,
                channel = 36,
                security = ManualHotspotSecurity.WPA2,
            ),
        )

        assertTrue(current.connected)
        assertEquals(CarPlayTransportMode.WIRELESS, current.transport)
        assertEquals("xiezciPhone", current.deviceName)
        assertEquals("无线 CarPlay 已连接 · 5GHz 极速", current.statusLine)
    }

    @Test
    fun `wired connection reports usb status and falls back to saved band`() {
        val now = at(2023, 11, 15, 12, 0)
        val usb = entry("iPhone 13", "", now, transport = CarPlayTransportMode.WIRED, usbSerial = "F2LX9000ABCD")
        val info = SettingInfo(
            usbDeviceInfo = UsbDeviceInfo(vendorId = 0x05AC, productId = 0x12A8, deviceName = "iPhone 13", serial = "F2LX9000ABCD"),
            connectionHistory = listOf(usb),
            carPlayEngine = CarPlayEngineSettings.Default.copy(transport = CarPlayTransportMode.WIRED),
        )
        val current = buildCurrentConnection(info, info.connectionHistory, CarPlayRunStatus(connected = true), actualHotspot = null)

        assertEquals(CarPlayTransportMode.WIRED, current.transport)
        assertEquals("iPhone 13", current.deviceName)
        assertEquals("USB 有线连接", current.statusLine)
    }

    @Test
    fun `disconnected connection shows saved device and not connected`() {
        val info = SettingInfo(
            bluetoothDeviceInfo = BluetoothDeviceInfo(deviceName = "xiezciPhone", macAddress = "78:FB:D8:BB:E6:70", connectState = BluetoothConnectState.PAIRED),
            carPlayEngine = CarPlayEngineSettings.Default.copy(transport = CarPlayTransportMode.WIRELESS),
        )

        val current = buildCurrentConnection(info, emptyList(), CarPlayRunStatus(), actualHotspot = null)

        assertFalse(current.connected)
        assertEquals("xiezciPhone", current.deviceName)
        assertEquals("未连接", current.statusLine)
        assertEquals(CarPlayTransportMode.WIRELESS, current.transport)
    }

    @Test
    fun `last connected time falls back to absolute date or unknown`() {
        val now = at(2023, 11, 15, 12, 0)
        assertEquals("今天 09:05", formatLastConnected(at(2023, 11, 15, 9, 5), now))
        assertEquals("12月10日", formatLastConnected(at(2023, 12, 10, 9, 30), now))
        assertEquals("2022年12月10日", formatLastConnected(at(2022, 12, 10, 9, 30), now))
        assertEquals("未知时间", formatLastConnected(0L, now))
    }

    @Test
    fun `default device name falls back by transport`() {
        assertEquals("iPhone 13", defaultDeviceName(CarPlayTransportMode.WIRED, "iPhone 13"))
        assertEquals("USB 设备", defaultDeviceName(CarPlayTransportMode.WIRED, ""))
        assertEquals("未命名 iPhone", defaultDeviceName(CarPlayTransportMode.WIRELESS, "iPhone 13"))
    }
}
