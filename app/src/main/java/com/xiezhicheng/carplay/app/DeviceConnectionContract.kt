package com.xiezhicheng.carplay.app

import android.content.Context
import android.content.Intent
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectedDevice

/** 设备接入（蓝牙 ACL 连接 / Apple USB 插入）→ 拉起首页 的 Intent 契约。 */
object DeviceConnectionContract {
    const val ACTION_DEVICE_CONNECTED = "com.xiezhicheng.carplay.action.DEVICE_CONNECTED"
    const val EXTRA_TRANSPORT = "device_transport"
    const val EXTRA_BLUETOOTH_ADDRESS = "device_bluetooth_address"
    const val EXTRA_BLUETOOTH_NAME = "device_bluetooth_name"
    const val EXTRA_USB_VENDOR_ID = "device_usb_vendor_id"
    const val EXTRA_USB_PRODUCT_ID = "device_usb_product_id"
    const val EXTRA_USB_NAME = "device_usb_name"
    const val EXTRA_USB_SERIAL = "device_usb_serial"

    /**
     * 强制连接：用于设置页「连接」等用户明确发起的动作。
     * 为 true 时忽略「自动重连」开关判断（历史校验仍生效）。
     */
    const val EXTRA_FORCE = "device_force_connect"

    /** 构造「设备已接入」的首页启动 Intent；强制连接时传 force = true。 */
    fun actionIntent(context: Context, device: ConnectedDevice, force: Boolean = false): Intent =
        Intent(context, HomeActivity::class.java).apply {
            action = ACTION_DEVICE_CONNECTED
            putExtra(EXTRA_TRANSPORT, device.transport.name)
            putExtra(EXTRA_BLUETOOTH_ADDRESS, device.bluetoothAddress)
            putExtra(EXTRA_BLUETOOTH_NAME, device.bluetoothName)
            putExtra(EXTRA_USB_VENDOR_ID, device.usbVendorId)
            putExtra(EXTRA_USB_PRODUCT_ID, device.usbProductId)
            putExtra(EXTRA_USB_NAME, device.usbDeviceName)
            putExtra(EXTRA_USB_SERIAL, device.usbSerial)
            putExtra(EXTRA_FORCE, force)
        }

    /** 本次启动/接入事件是否强制连接。 */
    fun isForce(intent: Intent?): Boolean = intent?.getBooleanExtra(EXTRA_FORCE, false) == true

    /** 从 Intent 还原设备；非本契约或设备为空时返回 null。 */
    fun fromIntent(intent: Intent?): ConnectedDevice? {
        if (intent == null || intent.action != ACTION_DEVICE_CONNECTED) return null
        val transport = runCatching {
            CarPlayTransportMode.valueOf(intent.getStringExtra(EXTRA_TRANSPORT) ?: "")
        }.getOrNull() ?: return null
        val device = ConnectedDevice(
            transport = transport,
            bluetoothAddress = intent.getStringExtra(EXTRA_BLUETOOTH_ADDRESS).orEmpty(),
            bluetoothName = intent.getStringExtra(EXTRA_BLUETOOTH_NAME).orEmpty(),
            usbVendorId = intent.getIntExtra(EXTRA_USB_VENDOR_ID, 0),
            usbProductId = intent.getIntExtra(EXTRA_USB_PRODUCT_ID, 0),
            usbDeviceName = intent.getStringExtra(EXTRA_USB_NAME).orEmpty(),
            usbSerial = intent.getStringExtra(EXTRA_USB_SERIAL).orEmpty(),
        )
        return device.takeUnless { it.isBlank }
    }
}
