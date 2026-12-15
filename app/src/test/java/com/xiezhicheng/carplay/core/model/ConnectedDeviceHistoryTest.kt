package com.xiezhicheng.carplay.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 设备接入事件（蓝牙 ACL / USB 插入）是否为「历史已连接设备」的判定测试。 */
class ConnectedDeviceHistoryTest {

    private fun wirelessDevice(mac: String, name: String = "xiezciPhone") = ConnectedDevice(
        transport = CarPlayTransportMode.WIRELESS,
        bluetoothAddress = mac,
        bluetoothName = name,
    )

    private fun usbDevice(
        vendor: Int = 0x05AC,
        product: Int = 0x12A8,
        serial: String = "F2LX9000ABCD",
        name: String = "iPhone 13",
    ) = ConnectedDevice(
        transport = CarPlayTransportMode.WIRED,
        usbVendorId = vendor,
        usbProductId = product,
        usbDeviceName = name,
        usbSerial = serial,
    )

    private fun historyWireless(mac: String) = ConnectionHistoryEntry(
        deviceName = "old",
        bluetoothMac = mac,
        transport = CarPlayTransportMode.WIRELESS,
    )

    private fun historyWired(serial: String = "F2LX9000ABCD") = ConnectionHistoryEntry(
        deviceName = "iPhone 13",
        transport = CarPlayTransportMode.WIRED,
        usbVendorId = 0x05AC,
        usbProductId = 0x12A8,
        usbDeviceName = "iPhone 13",
        usbSerial = serial,
    )

    @Test
    fun wirelessDeviceInHistoryIsHistorical_caseInsensitiveMac() {
        val saved = SettingInfo.Empty
        assertTrue(
            ConnectedDeviceHistory.isHistorical(
                wirelessDevice("78:FB:D8:BB:E6:70"),
                listOf(historyWireless("78:fb:d8:bb:e6:70")),
                saved,
            ),
        )
    }

    @Test
    fun wirelessDeviceUnknownIsNotHistorical() {
        val saved = SettingInfo.Empty
        assertFalse(
            ConnectedDeviceHistory.isHistorical(
                wirelessDevice("11:22:33:44:55:66"),
                listOf(historyWireless("78:FB:D8:BB:E6:70")),
                saved,
            ),
        )
    }

    @Test
    fun wirelessDeviceFallsBackToSavedBluetoothInfo() {
        val saved = SettingInfo.Empty.copy(
            bluetoothDeviceInfo = BluetoothDeviceInfo(
                macAddress = "78:FB:D8:BB:E6:70",
                deviceName = "xiezciPhone",
            ),
        )
        assertTrue(
            ConnectedDeviceHistory.isHistorical(
                wirelessDevice("78:FB:D8:BB:E6:70"),
                history = emptyList(),
                saved = saved,
            ),
        )
    }

    @Test
    fun wirelessDeviceWithBlankMacIsNeverHistorical() {
        val saved = SettingInfo.Empty.copy(
            bluetoothDeviceInfo = BluetoothDeviceInfo(macAddress = "", deviceName = "xiezciPhone"),
        )
        assertFalse(
            ConnectedDeviceHistory.isHistorical(
                wirelessDevice("", name = "xiezciPhone"),
                history = emptyList(),
                saved = saved,
            ),
        )
    }

    @Test
    fun wiredDeviceMatchesHistoryByVendorProductAndSerial() {
        val saved = SettingInfo.Empty
        assertTrue(
            ConnectedDeviceHistory.isHistorical(
                usbDevice(),
                listOf(historyWired()),
                saved,
            ),
        )
    }

    @Test
    fun wiredDeviceWithDifferentProductIsNotHistorical() {
        val saved = SettingInfo.Empty
        assertFalse(
            ConnectedDeviceHistory.isHistorical(
                usbDevice(product = 0x12A9),
                listOf(historyWired()),
                saved,
            ),
        )
    }

    @Test
    fun wiredDeviceWithDifferentSerialIsNotHistorical() {
        val saved = SettingInfo.Empty
        assertFalse(
            ConnectedDeviceHistory.isHistorical(
                usbDevice(serial = "OTHER-SERIAL"),
                listOf(historyWired(serial = "F2LX9000ABCD")),
                saved,
            ),
        )
    }

    @Test
    fun wiredDeviceWithBlankSerialMatchesByVendorProduct() {
        val saved = SettingInfo.Empty
        assertTrue(
            ConnectedDeviceHistory.isHistorical(
                usbDevice(serial = ""),
                listOf(historyWired()),
                saved,
            ),
        )
    }

    @Test
    fun wiredDeviceFallsBackToSavedUsbInfo() {
        val saved = SettingInfo.Empty.copy(
            usbDeviceInfo = UsbDeviceInfo(
                vendorId = 0x05AC,
                productId = 0x12A8,
                deviceName = "iPhone 13",
                serial = "F2LX9000ABCD",
            ),
        )
        assertTrue(
            ConnectedDeviceHistory.isHistorical(
                usbDevice(),
                history = emptyList(),
                saved = saved,
            ),
        )
    }

    @Test
    fun deviceEventKeyNormalizesMacAndTransport() {
        val a = wirelessDevice("78:fb:d8:bb:e6:70")
        val b = wirelessDevice("78:FB:D8:BB:E6:70", name = "other")
        assertTrue(a.eventKey == b.eventKey)
        assertTrue(a.eventKey != usbDevice().eventKey)
    }

    @Test
    fun blankDeviceDetection() {
        assertTrue(wirelessDevice("", "").isBlank)
        assertTrue(usbDevice(vendor = 0).isBlank)
        assertFalse(wirelessDevice("78:FB:D8:BB:E6:70").isBlank)
        assertFalse(usbDevice().isBlank)
    }
}
