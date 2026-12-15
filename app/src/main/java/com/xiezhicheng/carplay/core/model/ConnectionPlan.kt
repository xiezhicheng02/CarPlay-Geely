package com.xiezhicheng.carplay.core.model

/**
 * 连接计划与热点持久化策略（纯逻辑，JVM 可单测）。
 *
 * - 自建热点（LOCAL_ONLY_HOTSPOT）：每次连接都由系统重新创建，不读取 / 不保存热点信息；
 *   实际 SSID / 密码由系统分配，只作为本次会话信息与历史快照。
 * - 复用本机热点（MANUAL）/ 用户手填：使用上次成功保存的 SSID、密码、频段与网卡信息；
 *   只有连接成功后才保存本次填写的值，下次自动沿用。
 */
object ConnectionPlan {
    /** 复用热点时在表单 / 向导中展示的默认 SSID（仅当没有保存记录时使用）。 */
    const val DEFAULT_HOTSPOT_SSID = "CarPlay-Geely"

    /** 无线自动连接的计划：最终下发给引擎的配置 + 本次是否复用了已保存的本机热点（SSID）。 */
    data class AutoWirelessPlan(
        val engine: CarPlayEngineSettings,
        val reusedSsid: String?,
    )

    /** 自建热点：忽略上次保存的热点信息，按「重新创建」生成连接配置。 */
    fun selfBuild(engine: CarPlayEngineSettings): CarPlayEngineSettings = engine.copy(
        transport = CarPlayTransportMode.WIRELESS,
        hotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
        hotspotSsid = "",
        hotspotPassword = "",
        hotspotBand = CarPlayHotspotBand.AUTO,
        hotspotChannel = 0,
        hotspotSecurity = CarPlayHotspotSecurity.WPA2,
        hotspotInterfaceName = "",
        hotspotInterfaceCode = "",
    )

    /**
     * 复用本机热点：仅在已保存模式为 MANUAL 且 SSID / 密码可用时返回配置。
     * 返回 null 表示不能自动复用，由调用方走向导让用户确认 / 填写。
     */
    fun reuse(engine: CarPlayEngineSettings, existingApName: String = ""): CarPlayEngineSettings? {
        if (engine.hotspotMode != CarPlayHotspotMode.MANUAL) return null
        val ssid = engine.hotspotSsid.trim()
        if (ssid.isEmpty()) return null
        if (!hasUsablePassword(engine)) return null
        return engine.copy(
            transport = CarPlayTransportMode.WIRELESS,
            hotspotMode = CarPlayHotspotMode.MANUAL,
            hotspotSsid = ssid,
            hotspotInterfaceName = existingApName.ifBlank { engine.hotspotInterfaceName },
        )
    }

    /**
     * 历史设备自动连接（蓝牙已连上本机）时的无线计划：
     * 已有本机热点且上次成功配置为「复用本机热点」→ 复用（沿用上次保存的 SSID/密码/网卡）；
     * 否则按「自建热点」重新创建（不读取、不保存热点名称/密码）。
     */
    fun auto(engine: CarPlayEngineSettings, existingApName: String?): AutoWirelessPlan {
        val reuse = if (existingApName != null) reuse(engine, existingApName) else null
        return if (reuse != null) {
            AutoWirelessPlan(engine = reuse, reusedSsid = reuse.hotspotSsid)
        } else {
            AutoWirelessPlan(engine = selfBuild(engine), reusedSsid = null)
        }
    }

    /** 复用模式是否具备可用的 SSID 与密码（开放热点允许空密码）。 */
    fun hasUsablePassword(engine: CarPlayEngineSettings): Boolean {
        if (engine.hotspotSecurity == CarPlayHotspotSecurity.OPEN) return true
        return engine.hotspotPassword.trim().length in 8..63
    }

    /** 用户手填（复用本机热点）：保存用户填写的 SSID / 密码 / 频段 / 网卡；密码未改时保留原安全类型。 */
    fun manual(
        engine: CarPlayEngineSettings,
        ssid: String,
        password: String,
        band: CarPlayHotspotBand,
        interfaceName: String,
        interfaceCode: String,
    ): CarPlayEngineSettings {
        val trimmedSsid = ssid.trim()
        val trimmedPassword = password.trim()
        val security = when {
            trimmedPassword.isEmpty() -> CarPlayHotspotSecurity.OPEN
            trimmedPassword == engine.hotspotPassword.trim() -> engine.hotspotSecurity
            else -> CarPlayHotspotSecurity.WPA2
        }
        return engine.copy(
            transport = CarPlayTransportMode.WIRELESS,
            hotspotMode = CarPlayHotspotMode.MANUAL,
            hotspotSsid = trimmedSsid,
            hotspotPassword = trimmedPassword,
            hotspotBand = band,
            hotspotSecurity = security,
            hotspotInterfaceName = interfaceName.trim(),
            hotspotInterfaceCode = interfaceCode.trim(),
        )
    }

    /**
     * 成功连接后写回 [SettingInfo] 的连接配置：
     * 自建热点清空热点信息（下次重新创建）；复用 / 手填保留保存值。
     */
    fun forPersistence(engine: CarPlayEngineSettings): CarPlayEngineSettings {
        if (engine.transport != CarPlayTransportMode.WIRELESS) return engine
        if (engine.hotspotMode != CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT) return engine
        return engine.copy(
            hotspotSsid = "",
            hotspotPassword = "",
            hotspotBand = CarPlayHotspotBand.AUTO,
            hotspotChannel = 0,
            hotspotSecurity = CarPlayHotspotSecurity.WPA2,
            hotspotInterfaceName = "",
            hotspotInterfaceCode = "",
        )
    }
}
