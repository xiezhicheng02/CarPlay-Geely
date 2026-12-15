package com.xiezhicheng.carplay.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Parcelable
import android.util.Log
import androidx.core.content.ContextCompat
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectedDevice

/**
 * 设备接入监听：
 * - 蓝牙 ACL 连上（iPhone 连上本机蓝牙）→ 拉起首页；
 * - Apple USB（vendor 0x05AC）插入 → 拉起首页。
 *
 * 拉起首页时带上设备信息；HomeActivity 判断是否历史已连接设备，历史设备会自动连接并进入 CarPlay 页。
 */
class DeviceConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val device = runCatching { deviceFrom(context, intent) }.getOrNull() ?: return
        Log.i(TAG, "device attached: ${device.transport} key=${device.eventKey}")
        val launch = DeviceConnectionContract.actionIntent(context, device).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { context.startActivity(launch) }
            .onFailure { Log.w(TAG, "launch HomeActivity from receiver failed", it) }
    }

    @SuppressLint("MissingPermission")
    private fun deviceFrom(context: Context, intent: Intent): ConnectedDevice? {
        return when (intent.action) {
            UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                val usb = intent.parcelable<UsbDevice>(UsbManager.EXTRA_DEVICE) ?: return null
                if (usb.vendorId != APPLE_USB_VENDOR_ID) return null
                ConnectedDevice(
                    transport = CarPlayTransportMode.WIRED,
                    usbVendorId = usb.vendorId,
                    usbProductId = usb.productId,
                    usbDeviceName = usb.productName ?: "iPhone",
                    usbSerial = usb.serialNumber.orEmpty(),
                )
            }

            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                // Android 12+ 读取设备信息需要 BLUETOOTH_CONNECT；未授权时无法判断是否 iPhone，不拉起首页。
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    Log.i(TAG, "bluetooth acl connected but BLUETOOTH_CONNECT not granted; ignored")
                    return null
                }
                val bt = intent.parcelable<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return null
                val majorClass = runCatching { bt.bluetoothClass?.majorDeviceClass }.getOrNull()
                // 只关心手机（iPhone），忽略耳机/车机等其它蓝牙设备。
                if (majorClass != null && majorClass != BluetoothClass.Device.Major.PHONE) return null
                ConnectedDevice(
                    transport = CarPlayTransportMode.WIRELESS,
                    bluetoothAddress = runCatching { bt.address }.getOrNull().orEmpty(),
                    bluetoothName = runCatching { bt.name }.getOrNull().orEmpty(),
                )
            }

            else -> null
        }
    }

    private inline fun <reified T : Parcelable> Intent.parcelable(name: String): T? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(name, T::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableExtra(name) as? T
        }

    private companion object {
        const val TAG = "DeviceConnection"
        const val APPLE_USB_VENDOR_ID = 0x05AC
    }
}
