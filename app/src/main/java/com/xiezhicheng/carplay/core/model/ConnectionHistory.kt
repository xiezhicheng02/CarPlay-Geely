package com.xiezhicheng.carplay.core.model

import java.util.Base64

/**
 * 一条「成功连接过」的历史设备快照：手机（蓝牙）/ USB / 当时使用的热点配置。
 *
 * 仅用于设置页「查看信息」展示与排查；不参与自动连接判断（自动复用仍以 [SettingInfo] 中的
 * 上次成功配置为准）。每次连接成功时由 [mergeConnectionHistory] 追加/更新并持久化。
 */
data class ConnectionHistoryEntry(
    val deviceName: String = "",
    val bluetoothMac: String = "",
    val transport: CarPlayTransportMode = CarPlayTransportMode.WIRELESS,
    val usbVendorId: Int = 0,
    val usbProductId: Int = 0,
    val usbDeviceName: String = "",
    val usbSerial: String = "",
    val hotspotMode: CarPlayHotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
    val hotspotSsid: String = "",
    val hotspotPassword: String = "",
    val hotspotBand: CarPlayHotspotBand = CarPlayHotspotBand.AUTO,
    val hotspotChannel: Int = 0,
    val hotspotSecurity: CarPlayHotspotSecurity = CarPlayHotspotSecurity.WPA2,
    val hotspotInterfaceName: String = "",
    val hotspotInterfaceCode: String = "",
    val lastConnectedAtMs: Long = 0L,
) {
    /**
     * 设备去重键：同一台设备（无线按蓝牙 MAC，有线按 USB 序列号/VID:PID）只保留一条记录，
     * 再次连接成功时用本次（最后一次）的设备与热点信息覆盖旧记录。
     */
    val deviceKey: String
        get() = when (transport) {
            CarPlayTransportMode.WIRED -> listOf(
                "usb",
                usbVendorId.toString(),
                usbProductId.toString(),
                usbSerial.trim().lowercase(),
                usbDeviceName.trim().lowercase(),
            ).joinToString(":")

            CarPlayTransportMode.WIRELESS -> {
                val mac = bluetoothMac.trim().uppercase()
                if (mac.isNotEmpty()) "bt:$mac" else "bt-name:${deviceName.trim().lowercase()}"
            }
        }

    /** 兼容旧字段名：去重键即设备键。 */
    val key: String get() = deviceKey

    /**
     * 热点名称是否由用户手填：
     * - 复用本机热点（MANUAL）：SSID/密码来自用户输入（或用户在车机上设置的热点），历史里标识「用户手填」；
     * - 自建热点（LOCAL_ONLY）：名称/密码由系统分配，历史里标识「系统分配」；
     * - USB 连接：没有热点，不标识。
     */
    val hotspotNameUserFilled: Boolean
        get() = transport == CarPlayTransportMode.WIRELESS && hotspotMode == CarPlayHotspotMode.MANUAL
}

/**
 * 从一份完整的配置快照生成历史记录（连接成功时调用）。
 * 只记录与本次连接方式对应的设备信息：无线记蓝牙、有线记 USB；避免把上一次另一台手机的信息带进来。
 * 热点字段保留本次实际使用的值（自建热点为系统分配的实际 SSID/密码，标识为「系统分配」）。
 */
fun SettingInfo.toConnectionHistoryEntry(nowMs: Long = System.currentTimeMillis()): ConnectionHistoryEntry {
    val engine = carPlayEngine
    val wired = engine.transport == CarPlayTransportMode.WIRED
    return ConnectionHistoryEntry(
        deviceName = if (wired) {
            usbDeviceInfo.deviceName.ifBlank { bluetoothDeviceInfo.deviceName }
        } else {
            bluetoothDeviceInfo.deviceName
        },
        bluetoothMac = if (wired) "" else bluetoothDeviceInfo.macAddress,
        transport = engine.transport,
        usbVendorId = if (wired) usbDeviceInfo.vendorId else 0,
        usbProductId = if (wired) usbDeviceInfo.productId else 0,
        usbDeviceName = if (wired) usbDeviceInfo.deviceName else "",
        usbSerial = if (wired) usbDeviceInfo.serial else "",
        hotspotMode = engine.hotspotMode,
        hotspotSsid = engine.hotspotSsid,
        hotspotPassword = engine.hotspotPassword,
        hotspotBand = engine.hotspotBand,
        hotspotChannel = engine.hotspotChannel,
        hotspotSecurity = engine.hotspotSecurity,
        hotspotInterfaceName = engine.hotspotInterfaceName,
        hotspotInterfaceCode = engine.hotspotInterfaceCode,
        lastConnectedAtMs = nowMs,
    )
}

/**
 * 把一条历史记录合并进列表：同 [ConnectionHistoryEntry.deviceKey]（同一台设备）的旧记录被本次覆盖并置顶，
 * 即每台设备只保留最后一次连接成功时的设备与热点信息；其余保持时间倒序，最多保留 [max] 条（默认 20）。
 */
fun mergeConnectionHistory(
    history: List<ConnectionHistoryEntry>,
    entry: ConnectionHistoryEntry,
    max: Int = 20,
): List<ConnectionHistoryEntry> {
    val rest = history.filterNot { it.deviceKey == entry.deviceKey }
    return (listOf(entry) + rest).take(max.coerceAtLeast(1))
}

/**
 * 连接成功时更新历史：同一台设备已存在则**原位替换**（保留用户在设置页调整的顺序），
 * 新设备才插到最前；不改变其它设备的相对顺序。
 */
fun upsertConnectionHistory(
    history: List<ConnectionHistoryEntry>,
    entry: ConnectionHistoryEntry,
    max: Int = 20,
): List<ConnectionHistoryEntry> {
    val index = history.indexOfFirst { it.deviceKey == entry.deviceKey }
    return if (index >= 0) {
        history.toMutableList().apply { set(index, entry) }
    } else {
        (listOf(entry) + history).take(max.coerceAtLeast(1))
    }
}

/**
 * 是否允许该历史设备自动重连（设置页「已配对设备」开关）：
 * - 显式配置了 [SettingInfo.autoReconnectKeys] 时按列表判断；
 * - 未配置（老版本升级/新安装）时默认仅最近一次成功连接的设备自动重连。
 */
fun SettingInfo.isAutoReconnectEnabled(entry: ConnectionHistoryEntry): Boolean {
    val keys = autoReconnectKeys
    return if (keys.isEmpty()) {
        connectionHistory.firstOrNull()?.deviceKey == entry.deviceKey
    } else {
        entry.deviceKey in keys
    }
}

/**
 * 按设置页顺序挑选「当前已连接本机蓝牙」的第一台历史设备（无线 CarPlay 直连用）：
 * - 只匹配 [CarPlayTransportMode.WIRELESS] 且蓝牙 MAC 在 [connectedBluetoothMacs] 中的记录；
 * - 顺序即设置页「已配对设备」顺序（历史列表顺序）；多台历史设备同时连接时取最靠前的一台。
 */
fun pickConnectedHistoryDevice(
    history: List<ConnectionHistoryEntry>,
    connectedBluetoothMacs: Set<String>,
): ConnectionHistoryEntry? {
    val connected = connectedBluetoothMacs.map { it.trim().uppercase() }.toSet()
    if (connected.isEmpty()) return null
    return history.firstOrNull { entry ->
        entry.transport == CarPlayTransportMode.WIRELESS &&
            entry.hotspotMode.let { true } &&
            entry.bluetoothMac.trim().uppercase() in connected
    }
}

/** 按历史快照还原本次直连的引擎配置（热点复用/自建策略由 [ConnectionPlan.auto] 决定）。 */
fun ConnectionHistoryEntry.toEngineConfig(base: CarPlayEngineSettings): CarPlayEngineSettings {
    if (transport != CarPlayTransportMode.WIRELESS) return base.copy(transport = transport)
    return base.copy(
        transport = CarPlayTransportMode.WIRELESS,
        hotspotMode = hotspotMode,
        hotspotSsid = hotspotSsid,
        hotspotPassword = hotspotPassword,
        hotspotBand = hotspotBand,
        hotspotChannel = hotspotChannel,
        hotspotSecurity = hotspotSecurity,
        hotspotInterfaceName = hotspotInterfaceName,
        hotspotInterfaceCode = hotspotInterfaceCode,
    )
}

/** 把 [deviceKey] 对应的历史设备上移/下移 [delta] 位（越界收敛到首/尾；其它设备相对顺序不变）。 */
fun moveConnectionHistory(
    history: List<ConnectionHistoryEntry>,
    deviceKey: String,
    delta: Int,
): List<ConnectionHistoryEntry> {
    val index = history.indexOfFirst { it.deviceKey == deviceKey }
    if (index < 0 || delta == 0) return history
    val target = (index + delta).coerceIn(0, history.lastIndex)
    if (target == index) return history
    return history.toMutableList().apply { add(target, removeAt(index)) }
}

/** 把 [deviceKey] 对应的历史设备置顶（最后断开 CarPlay 的 iPhone 默认排最前）。 */
fun promoteConnectionHistory(
    history: List<ConnectionHistoryEntry>,
    deviceKey: String,
): List<ConnectionHistoryEntry> = moveConnectionHistory(history, deviceKey, -history.size)

/**
 * 历史记录编解码（纯 Kotlin，JVM 可单测；字段用 URL-safe Base64 编码，避免分隔符/中文转义问题）。
 * 行格式：`字段|字段|...`；首行版本号 `v1`。
 */
object ConnectionHistoryCodec {
    private const val VERSION = "v1"
    private const val SEP = "|"
    private const val FIELD_COUNT = 16

    fun encode(history: List<ConnectionHistoryEntry>): String {
        if (history.isEmpty()) return ""
        return buildList {
            add(VERSION)
            history.forEach { e ->
                add(
                    listOf(
                        b64(e.deviceName),
                        b64(e.bluetoothMac),
                        e.transport.name,
                        e.usbVendorId.toString(),
                        e.usbProductId.toString(),
                        b64(e.usbDeviceName),
                        b64(e.usbSerial),
                        e.hotspotMode.name,
                        b64(e.hotspotSsid),
                        b64(e.hotspotPassword),
                        e.hotspotBand.name,
                        e.hotspotChannel.toString(),
                        e.hotspotSecurity.name,
                        b64(e.hotspotInterfaceName),
                        b64(e.hotspotInterfaceCode),
                        e.lastConnectedAtMs.toString(),
                    ).joinToString(SEP),
                )
            }
        }.joinToString("\n")
    }

    fun decode(raw: String): List<ConnectionHistoryEntry> {
        if (raw.isBlank()) return emptyList()
        val lines = raw.split("\n")
        if (lines.firstOrNull()?.trim() != VERSION) return emptyList()
        return lines.drop(1).mapNotNull { line ->
            runCatching {
                val p = line.split(SEP)
                if (p.size != FIELD_COUNT) return@runCatching null
                ConnectionHistoryEntry(
                    deviceName = unb64(p[0]),
                    bluetoothMac = unb64(p[1]),
                    transport = CarPlayTransportMode.entries.firstOrNull { it.name == p[2] }
                        ?: CarPlayTransportMode.WIRELESS,
                    usbVendorId = p[3].toIntOrNull() ?: 0,
                    usbProductId = p[4].toIntOrNull() ?: 0,
                    usbDeviceName = unb64(p[5]),
                    usbSerial = unb64(p[6]),
                    hotspotMode = CarPlayHotspotMode.entries.firstOrNull { it.name == p[7] }
                        ?: CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
                    hotspotSsid = unb64(p[8]),
                    hotspotPassword = unb64(p[9]),
                    hotspotBand = CarPlayHotspotBand.entries.firstOrNull { it.name == p[10] }
                        ?: CarPlayHotspotBand.AUTO,
                    hotspotChannel = p[11].toIntOrNull() ?: 0,
                    hotspotSecurity = CarPlayHotspotSecurity.entries.firstOrNull { it.name == p[12] }
                        ?: CarPlayHotspotSecurity.WPA2,
                    hotspotInterfaceName = unb64(p[13]),
                    hotspotInterfaceCode = unb64(p[14]),
                    lastConnectedAtMs = p[15].toLongOrNull() ?: 0L,
                )
            }.getOrNull()
        }
    }

    private fun b64(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun unb64(value: String): String = runCatching {
        String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
    }.getOrDefault("")
}
