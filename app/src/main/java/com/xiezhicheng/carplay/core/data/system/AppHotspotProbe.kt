package com.xiezhicheng.carplay.core.data.system

import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

/** 本机当前处于开启状态的 AP 网卡信息（如 ap0）。 */
data class ApInterfaceInfo(
    val name: String,
    val hostAddress: String,
    val hardwareAddress: String?,
)

/**
 * 探测本机热点：查找处于 up 状态且带 site-local IPv4 的 AP 网卡（ap0 / softap0 / wifiap0）。
 * 说明：Android 未对第三方 App 开放读取系统 SoftAP 的 SSID/密码，热点名称/密码来自上次连接成功的保存值，
 * 读不到时由连接向导让用户手动填写。
 */
object AppHotspotProbe {

    fun probe(): ApInterfaceInfo? = runCatching { findApInterface() }.getOrNull()

    /**
     * Linux 网卡名不含空格：Android 的 Wi-Fi AP 网卡是 `ap0`/`wifiap0`/`softap0`
     * （高通/小米多为 `ap0`，部分机型为 `wifiap0`）。前缀匹配前先小写。
     */
    internal fun isApInterfaceName(name: String): Boolean {
        val normalized = name.lowercase()
        return normalized.startsWith("ap") ||
            normalized.startsWith("softap") ||
            normalized.startsWith("wifiap")
    }

    private fun findApInterface(): ApInterfaceInfo? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return null
        for (ni in Collections.list(interfaces)) {
            if (!isApInterfaceName(ni.name)) continue
            if (!ni.isUp || ni.isLoopback) continue
            val addresses = Collections.list(ni.inetAddresses)
            val v4 = addresses.filterIsInstance<Inet4Address>().firstOrNull { it.isSiteLocalAddress } ?: continue
            val hw = runCatching {
                ni.hardwareAddress?.joinToString(":") { b -> "%02x".format(b) }
            }.getOrNull()
            return ApInterfaceInfo(
                name = ni.name,
                hostAddress = v4.hostAddress.orEmpty(),
                hardwareAddress = hw,
            )
        }
        return null
    }
}
