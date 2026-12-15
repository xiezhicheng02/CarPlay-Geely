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
    /** 去重键：同一手机 + 同一连接方式 + 同一 USB + 同一热点/网卡视为同一条记录。 */
    val key: String
        get() = listOf(
            bluetoothMac,
            transport.name,
            usbSerial,
            hotspotMode.name,
            hotspotSsid,
            hotspotInterfaceName,
        ).joinToString("|")
}

/** 从一份完整的配置快照生成历史记录（连接成功时调用）。 */
fun SettingInfo.toConnectionHistoryEntry(nowMs: Long = System.currentTimeMillis()): ConnectionHistoryEntry {
    val engine = carPlayEngine
    return ConnectionHistoryEntry(
        deviceName = bluetoothDeviceInfo.deviceName,
        bluetoothMac = bluetoothDeviceInfo.macAddress,
        transport = engine.transport,
        usbVendorId = usbDeviceInfo.vendorId,
        usbProductId = usbDeviceInfo.productId,
        usbDeviceName = usbDeviceInfo.deviceName,
        usbSerial = usbDeviceInfo.serial,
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
 * 把一条历史记录合并进列表：同 [ConnectionHistoryEntry.key] 的旧记录替换并置顶，其余保持时间倒序。
 * 最多保留 [max] 条（默认 20）。
 */
fun mergeConnectionHistory(
    history: List<ConnectionHistoryEntry>,
    entry: ConnectionHistoryEntry,
    max: Int = 20,
): List<ConnectionHistoryEntry> {
    val rest = history.filterNot { it.key == entry.key }
    return (listOf(entry) + rest).take(max.coerceAtLeast(1))
}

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
