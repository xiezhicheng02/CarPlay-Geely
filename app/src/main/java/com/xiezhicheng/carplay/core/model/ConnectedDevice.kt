package com.xiezhicheng.carplay.core.model

/**
 * 一次「设备接入车机」事件：蓝牙 ACL 连上或 Apple USB 插入。
 * 只描述设备本身，不包含热点信息（热点是车机侧的连接方式）。
 */
data class ConnectedDevice(
    val transport: CarPlayTransportMode,
    val bluetoothAddress: String = "",
    val bluetoothName: String = "",
    val usbVendorId: Int = 0,
    val usbProductId: Int = 0,
    val usbDeviceName: String = "",
    val usbSerial: String = "",
) {
    /** 同一台设备的事件去重键：无线按蓝牙 MAC，有线按 USB 厂商/产品/序列号。 */
    val eventKey: String
        get() = when (transport) {
            CarPlayTransportMode.WIRED -> "usb:$usbVendorId:$usbProductId:${usbSerial.trim()}"
            CarPlayTransportMode.WIRELESS -> "bt:${bluetoothAddress.trim().uppercase()}"
        }

    val isBlank: Boolean
        get() = when (transport) {
            CarPlayTransportMode.WIRED -> usbVendorId == 0
            CarPlayTransportMode.WIRELESS -> bluetoothAddress.isBlank() && bluetoothName.isBlank()
        }
}

/**
 * 判断接入的设备是否为历史已连接设备。
 *
 * - 无线：按蓝牙 MAC 匹配 `connectionHistory` 中的无线记录，或匹配当前已保存的 `bluetoothDeviceInfo.macAddress`。
 * - 有线：按 USB 厂商/产品 ID 匹配，序列号非空时还需一致；或匹配当前已保存的 `usbDeviceInfo`。
 */
object ConnectedDeviceHistory {

    fun isHistorical(
        device: ConnectedDevice,
        history: List<ConnectionHistoryEntry>,
        saved: SettingInfo,
    ): Boolean = when (device.transport) {
        CarPlayTransportMode.WIRELESS -> {
            val mac = device.bluetoothAddress.trim().uppercase()
            if (mac.isEmpty()) {
                false
            } else {
                history.any {
                    it.transport == CarPlayTransportMode.WIRELESS &&
                        it.bluetoothMac.trim().uppercase() == mac
                } || saved.bluetoothDeviceInfo.macAddress.trim().uppercase() == mac
            }
        }
        CarPlayTransportMode.WIRED -> {
            val vendor = device.usbVendorId
            val product = device.usbProductId
            val serial = device.usbSerial.trim()
            fun matches(vendorId: Int, productId: Int, savedSerial: String): Boolean =
                vendorId == vendor && productId == product &&
                    (serial.isEmpty() || savedSerial.trim().isEmpty() || savedSerial.trim() == serial)
            history.any {
                it.transport == CarPlayTransportMode.WIRED &&
                    matches(it.usbVendorId, it.usbProductId, it.usbSerial)
            } || matches(
                saved.usbDeviceInfo.vendorId,
                saved.usbDeviceInfo.productId,
                saved.usbDeviceInfo.serial,
            )
        }
    }
}
