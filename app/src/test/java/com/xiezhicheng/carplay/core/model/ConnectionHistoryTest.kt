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

    @Test
    fun pickConnectedHistoryDevicePicksFirstConnectedInHistoryOrder() {
        val first = entry(name = "A", mac = "AA:BB:CC:DD:EE:01")
        val second = entry(name = "B", mac = "AA:BB:CC:DD:EE:02")
        val third = entry(name = "C", mac = "AA:BB:CC:DD:EE:03")
        val history = listOf(first, second, third)

        // 第一台未连、第二和第三都连上：按历史顺序选第二台（而不是最后连接的 third）。
        val picked = pickConnectedHistoryDevice(
            history,
            setOf("AA:BB:CC:DD:EE:03", "aa:bb:cc:dd:ee:02"),
        )
        assertEquals("AA:BB:CC:DD:EE:02", picked?.bluetoothMac)

        // 第一台也连上时选第一台。
        val pickedFirst = pickConnectedHistoryDevice(
            history,
            setOf("AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02"),
        )
        assertEquals("AA:BB:CC:DD:EE:01", pickedFirst?.bluetoothMac)

        // 没有已连历史设备 / 有已连设备但不在历史里：返回 null（走向导）。
        assertTrue(pickConnectedHistoryDevice(history, emptySet()) == null)
        assertTrue(pickConnectedHistoryDevice(history, setOf("FF:FF:FF:FF:FF:FF")) == null)
    }

    @Test
    fun pickConnectedHistoryDeviceIgnoresWiredEntries() {
        val wired = entry(name = "USB iPhone", mac = "", transport = CarPlayTransportMode.WIRED)
        val wireless = entry(name = "无线 iPhone", mac = "AA:BB:CC:DD:EE:01")
        val picked = pickConnectedHistoryDevice(
            listOf(wired, wireless),
            setOf("AA:BB:CC:DD:EE:01"),
        )
        assertEquals("AA:BB:CC:DD:EE:01", picked?.bluetoothMac)
    }

    @Test
    fun moveConnectionHistorySwapsNeighboursAndClampsAtEdges() {
        val a = entry(name = "A", mac = "AA:BB:CC:DD:EE:01")
        val b = entry(name = "B", mac = "AA:BB:CC:DD:EE:02")
        val c = entry(name = "C", mac = "AA:BB:CC:DD:EE:03")
        val history = listOf(a, b, c)

        val movedUp = moveConnectionHistory(history, b.deviceKey, -1)
        assertEquals(listOf("AA:BB:CC:DD:EE:02", "AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:03"), movedUp.map { it.bluetoothMac })

        val movedDown = moveConnectionHistory(history, b.deviceKey, +1)
        assertEquals(listOf("AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:03", "AA:BB:CC:DD:EE:02"), movedDown.map { it.bluetoothMac })

        // 越界收敛：首行上移、末行下移、未知设备、delta=0 均保持原顺序。
        assertEquals(history, moveConnectionHistory(history, a.deviceKey, -1))
        assertEquals(history, moveConnectionHistory(history, c.deviceKey, +1))
        assertEquals(history, moveConnectionHistory(history, "bt:missing", +1))
        assertEquals(history, moveConnectionHistory(history, b.deviceKey, 0))
    }

    @Test
    fun promoteConnectionHistoryMovesDeviceToFront() {
        val a = entry(name = "A", mac = "AA:BB:CC:DD:EE:01")
        val b = entry(name = "B", mac = "AA:BB:CC:DD:EE:02")
        val c = entry(name = "C", mac = "AA:BB:CC:DD:EE:03")
        val history = listOf(a, b, c)

        val promoted = promoteConnectionHistory(history, c.deviceKey)

        assertEquals(listOf("AA:BB:CC:DD:EE:03", "AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02"), promoted.map { it.bluetoothMac })
        // 已在最前 / 不存在的设备不改顺序。
        assertEquals(listOf(c, a, b).map { it.deviceKey }, promoteConnectionHistory(listOf(c, a, b), c.deviceKey).map { it.deviceKey })
        assertEquals(history.map { it.deviceKey }, promoteConnectionHistory(history, "bt:missing").map { it.deviceKey })
    }

    @Test
    fun upsertConnectionHistoryReplacesInPlaceAndPreservesUserOrder() {
        val a = entry(name = "A", mac = "AA:BB:CC:DD:EE:01", ts = 100L)
        val b = entry(name = "B", mac = "AA:BB:CC:DD:EE:02", ts = 200L)
        val c = entry(name = "C", mac = "AA:BB:CC:DD:EE:03", ts = 300L)
        val history = listOf(a, b, c)

        // 已有设备：原位更新，不置顶（保留用户在设置页调整的顺序）。
        val updated = upsertConnectionHistory(history, b.copy(hotspotSsid = "New-SSID", lastConnectedAtMs = 999L))
        assertEquals(listOf("AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02", "AA:BB:CC:DD:EE:03"), updated.map { it.bluetoothMac })
        assertEquals("New-SSID", updated[1].hotspotSsid)
        assertEquals(999L, updated[1].lastConnectedAtMs)

        // 新设备：插到最前。
        val d = entry(name = "D", mac = "AA:BB:CC:DD:EE:04", ts = 400L)
        val inserted = upsertConnectionHistory(history, d)
        assertEquals(listOf("AA:BB:CC:DD:EE:04", "AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02", "AA:BB:CC:DD:EE:03"), inserted.map { it.bluetoothMac })
    }

    @Test
    fun toEngineConfigUsesHistorySnapshotForWirelessAndKeepsBaseForWired() {
        val base = CarPlayEngineSettings.Default.copy(
            transport = CarPlayTransportMode.WIRELESS,
            hotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
            hotspotSsid = "base-ssid",
        )
        val manual = entry(
            ssid = "Reuse-5G",
            hotspotMode = CarPlayHotspotMode.MANUAL,
            interfaceName = "ap0",
        )
        val wireless = manual.toEngineConfig(base)
        assertEquals(CarPlayHotspotMode.MANUAL, wireless.hotspotMode)
        assertEquals("Reuse-5G", wireless.hotspotSsid)
        assertEquals("carplay1234", wireless.hotspotPassword)
        assertEquals("ap0", wireless.hotspotInterfaceName)
        assertEquals(CarPlayTransportMode.WIRELESS, wireless.transport)

        val wiredEntry = entry(name = "USB iPhone", mac = "", transport = CarPlayTransportMode.WIRED)
        val wired = wiredEntry.toEngineConfig(base)
        assertEquals(CarPlayTransportMode.WIRED, wired.transport)
        // 有线不覆盖无线热点字段。
        assertEquals("base-ssid", wired.hotspotSsid)
    }
}
