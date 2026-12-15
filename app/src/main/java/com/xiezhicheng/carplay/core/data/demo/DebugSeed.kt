package com.xiezhicheng.carplay.core.data.demo

import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry

/**
 * 仅调试用的样例数据（`adb shell am start ... --ez seedHistory true`），
 * 用于在没有真实连接记录时预览「历史连接记录」列表布局。
 */
object DebugSeed {
    fun sampleHistory(nowMs: Long = System.currentTimeMillis()): List<ConnectionHistoryEntry> = listOf(
        ConnectionHistoryEntry(
            deviceName = "xiezciPhone",
            bluetoothMac = "78:FB:D8:BB:E6:70",
            transport = CarPlayTransportMode.WIRELESS,
            hotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
            hotspotSsid = "CarPlay-Geely",
            hotspotPassword = "carplay1234",
            hotspotBand = CarPlayHotspotBand.GHZ_5,
            hotspotChannel = 36,
            hotspotSecurity = CarPlayHotspotSecurity.WPA2,
            lastConnectedAtMs = nowMs - 10 * 60_000L,
        ),
        ConnectionHistoryEntry(
            deviceName = "iPhone 13",
            bluetoothMac = "AA:BB:CC:DD:EE:01",
            transport = CarPlayTransportMode.WIRED,
            usbVendorId = 0x05AC,
            usbProductId = 0x12A8,
            usbDeviceName = "iPhone 13",
            usbSerial = "F2LX9000ABCD",
            hotspotMode = CarPlayHotspotMode.MANUAL,
            hotspotSsid = "MyCarHotspot",
            hotspotPassword = "12345678",
            hotspotBand = CarPlayHotspotBand.GHZ_2_4,
            hotspotChannel = 6,
            hotspotSecurity = CarPlayHotspotSecurity.WPA2,
            hotspotInterfaceName = "ap0",
            hotspotInterfaceCode = "wlan0",
            lastConnectedAtMs = nowMs - 26 * 60 * 60_000L,
        ),
        ConnectionHistoryEntry(
            deviceName = "小谢的 iPhone",
            bluetoothMac = "78:FB:D8:BB:E6:70",
            transport = CarPlayTransportMode.WIRELESS,
            hotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
            hotspotSsid = "CarPlay-Geely",
            hotspotPassword = "carplay1234",
            hotspotBand = CarPlayHotspotBand.GHZ_2_4,
            hotspotChannel = 6,
            hotspotSecurity = CarPlayHotspotSecurity.WPA2,
            lastConnectedAtMs = nowMs - 3 * 24 * 60 * 60_000L,
        ),
    )
}
