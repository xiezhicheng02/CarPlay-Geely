package com.xiezhicheng.carplay.core.view.settings

import com.xiezhicheng.carplay.core.data.system.ApInterfaceInfo
import com.xiezhicheng.carplay.core.data.system.AppHotspotCredentials
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayRunStatus
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.model.isAutoReconnectEnabled
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 「显示与音频」占位项：本版只保存偏好并展示，不改变实际显示/音频行为。 */
enum class ScreenDisplayMode(val label: String) {
    FULLSCREEN("全屏沉浸模式"),
    KEEP_CLIMATE_BAR("保留底部空调栏"),
}

/** 「显示与音频」占位项：驾驶位（左舵/右舵）。 */
enum class DrivingPosition(val label: String) {
    LEFT("左舵驾驶（主驾在左）"),
    RIGHT("右舵驾驶"),
}

/** 设置页可编辑表单（高级调试页）：当前连接设备（手机/蓝牙/USB）与热点配置。 */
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

/** 「当前连接」卡片内容。 */
data class CurrentConnectionUi(
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val deviceName: String = "",
    val transport: CarPlayTransportMode = CarPlayTransportMode.WIRELESS,
    val statusLine: String = "未连接",
)

/** 「已配对设备」列表项：由历史记录 + 自动重连开关 + 当前会话状态计算。 */
data class PairedDeviceUi(
    val key: String,
    val deviceName: String,
    val bluetoothMac: String,
    val transport: CarPlayTransportMode,
    val usbVendorId: Int,
    val usbProductId: Int,
    val usbDeviceName: String,
    val usbSerial: String,
    /** 例：「上次连接：今天 14:20 · 自动重连」 */
    val statusText: String,
    val autoReconnect: Boolean,
    val connected: Boolean,
    val connecting: Boolean,
) {
    val canConnect: Boolean get() = !connected && !connecting
    val transportLabel: String
        get() = if (transport == CarPlayTransportMode.WIRED) "USB 连接" else "无线"
}

/** 设置页 UI 状态（数据来自 [SettingInfo] + 历史记录 + 当前会话状态 + 本机热点探测）。 */
data class SettingsUiState(
    val loaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val autoNight: Boolean = false,
    // 主页（新设计）
    val current: CurrentConnectionUi = CurrentConnectionUi(),
    val pairedDevices: List<PairedDeviceUi> = emptyList(),
    val transportPreference: CarPlayTransportMode = CarPlayTransportMode.WIRELESS,
    val hotspotBandPreference: CarPlayHotspotBand = CarPlayHotspotBand.GHZ_5,
    val autoStartCarPlay: Boolean = true,
    val displayMode: ScreenDisplayMode = ScreenDisplayMode.FULLSCREEN,
    val drivingPosition: DrivingPosition = DrivingPosition.LEFT,
    val echoCancellation: Boolean = true,
    // 高级调试页表单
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
    val onDisconnect: () -> Unit = {},
    val onConnectDevice: (PairedDeviceUi) -> Unit = {},
    val onRemoveDevice: (PairedDeviceUi) -> Unit = {},
    /** 调整历史设备顺序：`delta` 为 -1 上移一位、+1 下移一位。 */
    val onMoveDevice: (PairedDeviceUi, Int) -> Unit = { _, _ -> },
    val onToggleAutoReconnect: (PairedDeviceUi, Boolean) -> Unit = { _, _ -> },
    val onAddDevice: () -> Unit = {},
    val onTransportChange: (CarPlayTransportMode) -> Unit = {},
    val onHotspotBandChange: (CarPlayHotspotBand) -> Unit = {},
    val onAutoStartChange: (Boolean) -> Unit = {},
    val onDisplayModeChange: (ScreenDisplayMode) -> Unit = {},
    val onDrivingPositionChange: (DrivingPosition) -> Unit = {},
    val onEchoCancellationChange: (Boolean) -> Unit = {},
    val onAdvancedBack: () -> Unit = {},
    val onFormChange: (SettingsForm) -> Unit = {},
    val onSave: () -> Unit = {},
    val onReset: () -> Unit = {},
    val onRefreshProbe: () -> Unit = {},
)

/** 当前配置摘要（高级调试页只读展示用）。 */
data class SettingsSummary(
    val deviceLine: String,
    val hotspotLine: String,
    val transportLine: String,
)

/** 由历史记录 + 自动重连开关 + 当前会话状态计算「已配对设备」列表（历史顺序：最新在前）。 */
internal fun buildPairedDevices(
    info: SettingInfo,
    runStatus: CarPlayRunStatus,
    nowMs: Long,
): List<PairedDeviceUi> {
    val entries = info.connectionHistory.distinctBy { it.deviceKey }
    val firstKey = entries.firstOrNull()?.deviceKey
    return entries.map { entry ->
        PairedDeviceUi(
            key = entry.deviceKey,
            deviceName = entry.deviceName.ifBlank { defaultDeviceName(entry.transport, entry.usbDeviceName) },
            bluetoothMac = entry.bluetoothMac,
            transport = entry.transport,
            usbVendorId = entry.usbVendorId,
            usbProductId = entry.usbProductId,
            usbDeviceName = entry.usbDeviceName,
            usbSerial = entry.usbSerial,
            statusText = pairedStatusText(entry, info.isAutoReconnectEnabled(entry), nowMs),
            autoReconnect = info.isAutoReconnectEnabled(entry),
            connected = runStatus.connected && entry.deviceKey == firstKey,
            connecting = runStatus.connecting && entry.deviceKey == firstKey,
        )
    }
}

/** 「当前连接」卡片：连接状态/设备名/状态行。 */
internal fun buildCurrentConnection(
    info: SettingInfo,
    history: List<ConnectionHistoryEntry>,
    runStatus: CarPlayRunStatus,
    actualHotspot: AppHotspotCredentials?,
): CurrentConnectionUi {
    val first = history.firstOrNull()
    val connected = runStatus.connected
    val connecting = runStatus.connecting
    // 连接/连接中：优先取最近一条历史（即正在连的设备）；否则取当前配置。
    val transport = if (connected || connecting) {
        first?.transport ?: info.carPlayEngine.transport
    } else {
        info.carPlayEngine.transport
    }
    val deviceName = when {
        connected || connecting -> first?.deviceName?.takeIf { it.isNotBlank() }
            ?: info.bluetoothDeviceInfo.deviceName.ifBlank { info.usbDeviceInfo.deviceName }

        else -> info.bluetoothDeviceInfo.deviceName.ifBlank { info.usbDeviceInfo.deviceName }
    }
    // actualHotspot.band 是 engine 的 ManualHotspotBand（AUTO/GHZ_2_4/GHZ_5），此处按 name 映射，避免视图层依赖 engine 类型。
    val bandLabel = when (actualHotspot?.band?.name) {
        "GHZ_5" -> "5GHz 极速"
        "GHZ_2_4" -> "2.4GHz 兼容"
        else -> hotspotBandShortLabel(info.carPlayEngine.hotspotBand)
    }
    val statusLine = when {
        connected && transport == CarPlayTransportMode.WIRED -> "USB 有线连接"
        connected -> "无线 CarPlay 已连接 · $bandLabel"
        connecting -> "正在连接…"
        else -> "未连接"
    }
    return CurrentConnectionUi(
        connected = connected,
        connecting = connecting,
        deviceName = deviceName,
        transport = transport,
        statusLine = statusLine,
    )
}

internal fun pairedStatusText(entry: ConnectionHistoryEntry, autoReconnect: Boolean, nowMs: Long): String {
    val last = formatLastConnected(entry.lastConnectedAtMs, nowMs)
    return if (autoReconnect) "上次连接：$last · 自动重连" else "上次连接：$last"
}

/** 历史时间：今天 HH:mm / M月d日 / yyyy年M月d日 / 未知时间。 */
internal fun formatLastConnected(ms: Long, nowMs: Long): String {
    if (ms <= 0L) return "未知时间"
    val zone = ZoneId.systemDefault()
    val time = Instant.ofEpochMilli(ms).atZone(zone)
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val date: LocalDate = time.toLocalDate()
    return when {
        date == today -> "今天 " + time.format(DateTimeFormatter.ofPattern("HH:mm"))
        date.year == today.year -> "${date.monthValue}月${date.dayOfMonth}日"
        else -> "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    }
}

internal fun defaultDeviceName(transport: CarPlayTransportMode, usbDeviceName: String): String = when (transport) {
    CarPlayTransportMode.WIRED -> usbDeviceName.ifBlank { "USB 设备" }
    CarPlayTransportMode.WIRELESS -> "未命名 iPhone"
}

internal fun hotspotBandShortLabel(band: CarPlayHotspotBand): String = when (band) {
    CarPlayHotspotBand.GHZ_5 -> "5GHz 极速"
    CarPlayHotspotBand.GHZ_2_4 -> "2.4GHz 兼容"
    CarPlayHotspotBand.AUTO -> "自动"
}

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
