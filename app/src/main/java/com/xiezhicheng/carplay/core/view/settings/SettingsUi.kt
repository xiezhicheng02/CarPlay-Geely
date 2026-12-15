package com.xiezhicheng.carplay.core.view.settings

import com.xiezhicheng.carplay.core.data.system.ApInterfaceInfo
import com.xiezhicheng.carplay.core.data.system.AppHotspotCredentials
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.ThemeMode

/** 设置页可编辑表单：当前连接设备（手机/蓝牙/USB）与热点配置。 */
data class SettingsForm(
    val deviceName: String = "",
    val bluetoothMac: String = "",
    val transport: CarPlayTransportMode = CarPlayTransportMode.WIRELESS,
    val usbVendorId: String = "",
    val usbProductId: String = "",
    val usbDeviceName: String = "",
    val usbSerial: String = "",
    val hotspotMode: CarPlayHotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
    val hotspotSsid: String = "",
    val hotspotPassword: String = "",
    val hotspotBand: CarPlayHotspotBand = CarPlayHotspotBand.AUTO,
    val hotspotChannel: String = "",
    val hotspotSecurity: CarPlayHotspotSecurity = CarPlayHotspotSecurity.WPA2,
    val hotspotInterfaceName: String = "",
    val hotspotInterfaceCode: String = "",
)

/** 设置页 UI 状态（数据来自 [SettingInfo] + 本机热点探测 + 当前会话实际热点）。 */
data class SettingsUiState(
    val loaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val autoNight: Boolean = false,
    val form: SettingsForm = SettingsForm(),
    val originalForm: SettingsForm? = null,
    val dirty: Boolean = false,
    val history: List<ConnectionHistoryEntry> = emptyList(),
    val probedAp: ApInterfaceInfo? = null,
    val actualHotspot: AppHotspotCredentials? = null,
    val error: String? = null,
    val message: String? = null,
)

/** 设置页回调；由宿主 [com.xiezhicheng.carplay.app.SettingsActivity] 实现。 */
class SettingsCallbacks(
    val onBack: () -> Unit = {},
    val onFormChange: (SettingsForm) -> Unit = {},
    val onSave: () -> Unit = {},
    val onReset: () -> Unit = {},
    val onRefreshProbe: () -> Unit = {},
)

/** 当前配置摘要（只读展示用）。 */
data class SettingsSummary(
    val deviceLine: String,
    val hotspotLine: String,
    val transportLine: String,
)

internal fun SettingInfo.toSettingsForm(): SettingsForm = SettingsForm(
    deviceName = bluetoothDeviceInfo.deviceName,
    bluetoothMac = bluetoothDeviceInfo.macAddress,
    transport = carPlayEngine.transport,
    usbVendorId = usbDeviceInfo.vendorId.takeIf { it != 0 }?.toString().orEmpty(),
    usbProductId = usbDeviceInfo.productId.takeIf { it != 0 }?.toString().orEmpty(),
    usbDeviceName = usbDeviceInfo.deviceName,
    usbSerial = usbDeviceInfo.serial,
    hotspotMode = carPlayEngine.hotspotMode,
    hotspotSsid = carPlayEngine.hotspotSsid,
    hotspotPassword = carPlayEngine.hotspotPassword,
    hotspotBand = carPlayEngine.hotspotBand,
    hotspotChannel = carPlayEngine.hotspotChannel.takeIf { it != 0 }?.toString().orEmpty(),
    hotspotSecurity = carPlayEngine.hotspotSecurity,
    hotspotInterfaceName = carPlayEngine.hotspotInterfaceName,
    hotspotInterfaceCode = carPlayEngine.hotspotInterfaceCode,
)

internal fun SettingInfo.toSummary(): SettingsSummary = SettingsSummary(
    deviceLine = buildList {
        if (bluetoothDeviceInfo.deviceName.isNotBlank()) add(bluetoothDeviceInfo.deviceName)
        if (bluetoothDeviceInfo.macAddress.isNotBlank()) add(bluetoothDeviceInfo.macAddress)
    }.joinToString(" · ").ifBlank { "未记录" },
    hotspotLine = if (carPlayEngine.hotspotMode == CarPlayHotspotMode.MANUAL) {
        buildList {
            add("复用本机热点")
            if (carPlayEngine.hotspotSsid.isNotBlank()) add(carPlayEngine.hotspotSsid)
            add(hotspotBandLabel(carPlayEngine.hotspotBand))
        }.joinToString(" · ")
    } else {
        "自建热点 · 每次重新创建"
    },
    transportLine = if (carPlayEngine.transport == CarPlayTransportMode.WIRED) "USB 有线" else "无线 CarPlay",
)

internal fun hotspotBandLabel(band: CarPlayHotspotBand): String = when (band) {
    CarPlayHotspotBand.AUTO -> "自动"
    CarPlayHotspotBand.GHZ_2_4 -> "2.4 GHz"
    CarPlayHotspotBand.GHZ_5 -> "5 GHz"
}

internal fun hotspotSecurityLabel(security: CarPlayHotspotSecurity): String = when (security) {
    CarPlayHotspotSecurity.OPEN -> "开放"
    CarPlayHotspotSecurity.WPA2 -> "WPA2"
    CarPlayHotspotSecurity.WPA3_TRANSITION -> "WPA2/WPA3"
    CarPlayHotspotSecurity.WPA3 -> "WPA3"
}
