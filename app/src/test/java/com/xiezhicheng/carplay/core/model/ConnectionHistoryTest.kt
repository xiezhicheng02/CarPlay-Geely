package com.xiezhicheng.carplay.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionHistoryTest {

    private fun entry(
        name: String = "xiezciPhone",
        mac: String = "78:FB:D8:BB:E6:70",
        ssid: String = "CarPlay-Geely",
        ts: Long = 1_700_000_000_000L,
        transport: CarPlayTransportMode = CarPlayTransportMode.WIRELESS,
        hotspotMode: CarPlayHotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
        interfaceName: String = "",
    ): ConnectionHistoryEntry = ConnectionHistoryEntry(
        deviceName = name,
        bluetoothMac = mac,
        transport = transport,
        usbVendorId = 0x05AC,
        usbProductId = 0x12A8,
        usbDeviceName = "iPhone 15 Pro",
        usbSerial = "SERIAL-1",
        hotspotMode = hotspotMode,
        hotspotSsid = ssid,
        hotspotPassword = "carplay1234",
        hotspotBand = CarPlayHotspotBand.GHZ_5,
        hotspotChannel = 36,
        hotspotSecurity = CarPlayHotspotSecurity.WPA2,
        hotspotInterfaceName = interfaceName,
        hotspotInterfaceCode = "code-1",
        lastConnectedAtMs = ts,
    )

    private fun sampleSetting(nowMs: Long = 1_700_000_000_000L): SettingInfo = SettingInfo(
        bluetoothDeviceInfo = BluetoothDeviceInfo(
            macAddress = "78:FB:D8:BB:E6:70",
            deviceName = "xiezciPhone",
            connectState = BluetoothConnectState.CONNECTED,
        ),
        usbDeviceInfo = UsbDeviceInfo(
            vendorId = 0x05AC,
            productId = 0x12A8,
            deviceName = "iPhone 15 Pro",
            serial = "SERIAL-1",
        ),
        lastCarPlayConnectedAtMs = nowMs,
        carPlayEngine = CarPlayEngineSettings.Default.copy(
            transport = CarPlayTransportMode.WIRELESS,
            hotspotMode = CarPlayHotspotMode.MANUAL,
            hotspotSsid = "CarPlay-Geely",
            hotspotPassword = "carplay1234",
            hotspotBand = CarPlayHotspotBand.GHZ_2_4,
            hotspotChannel = 6,
            hotspotSecurity = CarPlayHotspotSecurity.WPA2,
            hotspotInterfaceName = "ap0",
            hotspotInterfaceCode = "code-1",
        ),
    )

    @Test
    fun toConnectionHistoryEntryForWirelessCopiesBluetoothAndHotspotAndClearsUsb() {
        val e = sampleSetting(nowMs = 1234L).toConnectionHistoryEntry(nowMs = 9999L)

        assertEquals("xiezciPhone", e.deviceName)
        assertEquals("78:FB:D8:BB:E6:70", e.bluetoothMac)
        assertEquals(CarPlayTransportMode.WIRELESS, e.transport)
        // 无线连接只记录蓝牙设备信息，不把上一次 USB 连接的信息带进来。
        assertEquals(0, e.usbVendorId)
        assertEquals(0, e.usbProductId)
        assertEquals("", e.usbDeviceName)
        assertEquals("", e.usbSerial)
        assertEquals(CarPlayHotspotMode.MANUAL, e.hotspotMode)
        assertEquals("CarPlay-Geely", e.hotspotSsid)
        assertEquals("carplay1234", e.hotspotPassword)
        assertEquals(CarPlayHotspotBand.GHZ_2_4, e.hotspotBand)
        assertEquals(6, e.hotspotChannel)
        assertEquals(CarPlayHotspotSecurity.WPA2, e.hotspotSecurity)
        assertEquals("ap0", e.hotspotInterfaceName)
        assertEquals("code-1", e.hotspotInterfaceCode)
        assertEquals(9999L, e.lastConnectedAtMs)
        assertTrue(e.hotspotNameUserFilled)
    }

    @Test
    fun toConnectionHistoryEntryForWiredCopiesUsbAndClearsBluetooth() {
        val wired = sampleSetting(nowMs = 1234L).copy(
            carPlayEngine = CarPlayEngineSettings.Default.copy(
                transport = CarPlayTransportMode.WIRED,
                hotspotMode = CarPlayHotspotMode.MANUAL,
            ),
        )
        val e = wired.toConnectionHistoryEntry(nowMs = 5000L)

        assertEquals("iPhone 15 Pro", e.deviceName)
        assertEquals("", e.bluetoothMac)
        assertEquals(CarPlayTransportMode.WIRED, e.transport)
        assertEquals(0x05AC, e.usbVendorId)
        assertEquals(0x12A8, e.usbProductId)
        assertEquals("iPhone 15 Pro", e.usbDeviceName)
        assertEquals("SERIAL-1", e.usbSerial)
        assertTrue(!e.hotspotNameUserFilled)
    }

    @Test
    fun mergeKeepsNewestFirstAndDeduplicatesSameDevice() {
        val first = entry(ts = 100L)
        val second = entry(name = "iPhone 13", mac = "AA:BB:CC:DD:EE:01", ssid = "Other", ts = 200L)
        val firstAgain = first.copy(lastConnectedAtMs = 300L)

        val merged = mergeConnectionHistory(mergeConnectionHistory(listOf(first), second), firstAgain)

        assertEquals(2, merged.size)
        assertEquals(300L, merged[0].lastConnectedAtMs)
        assertEquals("AA:BB:CC:DD:EE:01", merged[1].bluetoothMac)
    }

    @Test
    fun mergeKeepsOnlyLatestHotspotForSameDevice() {
        val a = entry(ssid = "CarPlay-Geely", hotspotMode = CarPlayHotspotMode.MANUAL, ts = 100L)
        val b = entry(ssid = "Other-Hotspot", hotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT, ts = 200L)

        val merged = mergeConnectionHistory(mergeConnectionHistory(emptyList(), a), b)

        assertEquals(1, merged.size)
        assertEquals("Other-Hotspot", merged[0].hotspotSsid)
        assertEquals(CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT, merged[0].hotspotMode)
        assertEquals(200L, merged[0].lastConnectedAtMs)
        assertTrue(!merged[0].hotspotNameUserFilled)
    }

    @Test
    fun mergeTreatsSameMacWithDifferentTransportAsDifferentDevices() {
        val wireless = entry(ts = 100L)
        val wired = entry(
            transport = CarPlayTransportMode.WIRED,
            mac = "78:FB:D8:BB:E6:70",
            ts = 200L,
        )

        val merged = mergeConnectionHistory(mergeConnectionHistory(emptyList(), wireless), wired)

        assertEquals(2, merged.size)
        assertEquals("bt:78:FB:D8:BB:E6:70", merged[1].deviceKey)
    }

    @Test
    fun hotspotNameUserFilledOnlyForWirelessManualMode() {
        assertTrue(
            entry(hotspotMode = CarPlayHotspotMode.MANUAL).hotspotNameUserFilled,
        )
        assertTrue(
            !entry(hotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT).hotspotNameUserFilled,
        )
        assertTrue(
            !entry(transport = CarPlayTransportMode.WIRED, hotspotMode = CarPlayHotspotMode.MANUAL).hotspotNameUserFilled,
        )
    }

    @Test
    fun mergeCapsHistoryLength() {
        val items = (0 until 25).map { i ->
            entry(name = "Phone $i", mac = "AA:BB:CC:DD:EE:%02X".format(i), ssid = "AP-$i", ts = i.toLong())
        }
        val merged = items.fold(emptyList<ConnectionHistoryEntry>()) { acc, e -> mergeConnectionHistory(acc, e) }

        assertEquals(20, merged.size)
        assertEquals("AP-24", merged.first().hotspotSsid)
    }

    @Test
    fun codecRoundTripsUnicodeAndSpecialCharacters() {
        val original = listOf(
            entry(name = "小谢的 iPhone", ssid = "CarPlay-热点|5G", mac = "78:FB:D8:BB:E6:70", ts = 1_700_000_000_123L),
            entry(
                name = "iPhone 13",
                mac = "AA:BB:CC:DD:EE:01",
                ssid = "CarPlay-Geely",
                ts = 1_700_000_001_000L,
                transport = CarPlayTransportMode.WIRED,
                hotspotMode = CarPlayHotspotMode.MANUAL,
                interfaceName = "ap0",
            ),
        )

        val decoded = ConnectionHistoryCodec.decode(ConnectionHistoryCodec.encode(original))

        assertEquals(original, decoded)
    }

    @Test
    fun codecDecodesEmptyAndCorruptInputSafely() {
        assertTrue(ConnectionHistoryCodec.decode("").isEmpty())
        assertTrue(ConnectionHistoryCodec.decode("garbage").isEmpty())
        assertTrue(ConnectionHistoryCodec.decode("v1\nnot-a-valid-line").isEmpty())
        assertEquals("", ConnectionHistoryCodec.encode(emptyList()))
    }

    @Test
    fun forgetSavedDeviceKeepsConnectionHistory() {
        val e = entry()
        val setting = sampleSetting().copy(connectionHistory = listOf(e))

        val forgotten = setting.forgetSavedDevice()

        assertEquals(listOf(e), forgotten.connectionHistory)
    }
}
