package com.xiezhicheng.carplay.core.model

/**
 * 持久化用户配置信息，App重启后从DataStore读取；
 * ⚠️只存储用户偏好/历史配对配置；实时系统状态放在 CarSystemInfo（内存，不持久化）
 */
data class SettingInfo(
    //主题信息
    val themeMode: ThemeMode = ThemeMode.AUTO,
    //热点信息
    val wifiInfo: WifiInfo = WifiInfo.Empty,
    //蓝牙连接的设备信息， 记录的是上次连接信息，后续的carplay都是使用这个配置的手机进行连接。
    //⚠️此字段为磁盘快照，connectState不代表当前实时蓝牙状态；实时状态查看CarSystemInfo
    val bluetoothDeviceInfo: BluetoothDeviceInfo = BluetoothDeviceInfo.Empty,
    // 上次连接成功时使用的 USB 设备（iPhone）；用于检测到同一设备时直接走上次通道
    val usbDeviceInfo: UsbDeviceInfo = UsbDeviceInfo.Empty,
    /**
     * CarPlay渲染区域配置
     * 注：当前业务仪表屏不运行CarPlay，instrumentAreaConfig保留作为扩展预留，实际业务不会下发给手机
     */
    val mainHubAreaConfig: CarPlayRenderAreaConfig = CarPlayRenderAreaConfig.Empty,
    val instrumentAreaConfig: CarPlayRenderAreaConfig = CarPlayRenderAreaConfig.Empty,
    // 最近一次 CarPlay 会话建立时间（毫秒）；0 表示未知（用于首页“上次连接 · N 天前”）
    val lastCarPlayConnectedAtMs: Long = 0L,
    // 成功连接过的历史设备 + 对应热点快照（最新在前，最多 20 条；用于设置页「已配对设备」与「高级调试与硬件参数」）
    val connectionHistory: List<ConnectionHistoryEntry> = emptyList(),
    // 自动启动 CarPlay：车机启动后自动连接历史最近设备
    val autoStartCarPlay: Boolean = true,
    // 允许自动重连的设备键（ConnectionHistoryEntry.deviceKey）；为空时仅最近设备自动重连
    val autoReconnectKeys: List<String> = emptyList(),
    // 车载热点频段偏好：自建热点时作为热点频段透传给连接配置（5GHz 流畅模式 / 2.4GHz 兼容模式）
    val preferredHotspotBand: CarPlayHotspotBand = CarPlayHotspotBand.GHZ_5,
    // xcertplay 协议栈运行配置（读取/写入 xcertplay 所需参数）
    val carPlayEngine: CarPlayEngineSettings = CarPlayEngineSettings.Default,
    // xcertplay 身份与配对持久化（首次启动自动生成，配对后更新）
    val carPlayIdentity: CarPlayIdentitySettings = CarPlayIdentitySettings.Empty,
) {
    companion object {
        val Empty = SettingInfo(
            themeMode = ThemeMode.AUTO,
            wifiInfo = WifiInfo.Empty,
            bluetoothDeviceInfo = BluetoothDeviceInfo.Empty,
            usbDeviceInfo = UsbDeviceInfo.Empty,
            mainHubAreaConfig = CarPlayRenderAreaConfig.Empty,
            instrumentAreaConfig = CarPlayRenderAreaConfig.Empty,
            lastCarPlayConnectedAtMs = 0L,
            connectionHistory = emptyList(),
            autoStartCarPlay = true,
            autoReconnectKeys = emptyList(),
            preferredHotspotBand = CarPlayHotspotBand.GHZ_5,
            carPlayEngine = CarPlayEngineSettings.Default,
            carPlayIdentity = CarPlayIdentitySettings.Empty
        )
    }
}

enum class ThemeMode {
    LIGHT, DARK, AUTO;

    companion object {
        fun fromKey(key: String): ThemeMode {
            return values().firstOrNull { it.name == key } ?: AUTO
        }
    }
}

/**
 * WiFi连接配置信息
 * @param ssid WiFi热点名称
 * @param password WiFi热点密码
 * @param interfaceName 网卡接口名称，部分车机需要指定网卡，例：wlan0、ap0；为空代表自动选择网卡
 * @param mode WiFi工作模式
 */
data class WifiInfo(
    val ssid: String,
    val password: String,
    val interfaceName: String,
    val mode: WifiMode = WifiMode.AUTO
) {
    companion object {
        val Empty = WifiInfo(
            ssid = "",
            password = "",
            interfaceName = "",
            mode = WifiMode.AUTO
        )
    }
}

/**
 * wifi热点三种模式
 */
enum class WifiMode {
    AUTO, DIRECT, CAR_HOTSPOT;

    companion object {
        fun fromKey(key: String): WifiMode {
            return values().firstOrNull { it.name == key } ?: AUTO
        }
    }
}

/**
 * 蓝牙设备连接状态
 * IDLE：空闲，无设备
 * PAIRED：已配对，未连接
 * CONNECTED：已连接
 */
enum class BluetoothConnectState {
    IDLE, PAIRED, CONNECTED;

    companion object {
        fun fromKey(key: String): BluetoothConnectState {
            return values().firstOrNull { it.name == key } ?: IDLE
        }
    }
}

/**
 * 手机端蓝牙设备信息，记录CarPlay配对手机蓝牙配置
 * @param macAddress 蓝牙硬件MAC地址，唯一标识设备，不可为空
 * @param deviceName 蓝牙设备友好名称（手机显示名称，可变化）
 * @param connectState 当前蓝牙连接状态（持久化快照，非实时）
 */
data class BluetoothDeviceInfo(
    val macAddress: String,
    val deviceName: String,
    val connectState: BluetoothConnectState = BluetoothConnectState.IDLE
) {
    companion object {
        /** 空占位对象，用于无设备时初始化UI状态 */
        val Empty = BluetoothDeviceInfo(
            macAddress = "",
            deviceName = "",
            connectState = BluetoothConnectState.IDLE
        )
    }
}

/**
 * CarPlay 输出视口配置，下发给 iPhone 用于渲染
 * 用户可自定义，持久保存到 SettingInfo
 */
data class CarPlayRenderAreaConfig(
    /** 渲染矩形左 */
    val viewportLeft: Int = 0,
    /** 渲染矩形上 */
    val viewportTop: Int = 0,
    /** 渲染宽度 */
    val viewportWidth: Int = 0,
    /** 渲染高度 */
    val viewportHeight: Int = 0,
    /** 是否同步车机夜间模式给 iPhone */
    val syncNightMode: Boolean = false
) {
    companion object {
        val Empty = CarPlayRenderAreaConfig()
    }
}


// region xcertplay 引擎配置

enum class CarPlayTransportMode { WIRED, WIRELESS }

enum class CarPlayMfiMode { USB_CH341, I2C, REMOTE, LOCAL_FILES }

enum class CarPlayHotspotMode { WIFI_P2P, LOCAL_ONLY_HOTSPOT, MANUAL }

enum class CarPlayHotspotBand { AUTO, GHZ_2_4, GHZ_5 }

enum class CarPlayHotspotSecurity { OPEN, WPA2, WPA3_TRANSITION, WPA3 }

/**
 * xcertplay 协议栈参数（持久化在 SettingInfo / SettingsRepository）。
 * 默认值满足 1.4.2 引擎的构造校验：WIRED + USB/CH341（默认 VID/PID 为常见 CH341 值，实际以实车硬件为准）。
 */
data class CarPlayEngineSettings(
    val transport: CarPlayTransportMode = CarPlayTransportMode.WIRELESS,
    val mfiMode: CarPlayMfiMode = CarPlayMfiMode.LOCAL_FILES,
    val ch341VendorId: Int = 0x1a86,
    val ch341ProductId: Int = 0x5512,
    /** CH341 MFi 复位 GPIO（D0..D5），-1 表示未配置 */
    val ch341MfiResetGpio: Int = -1,
    val i2cPath: String = "",
    val remoteMfiServer: String = "",
    val remoteMfiToken: String = "",
    val localMfiCertificateUri: String = "",
    val localMfiPrivateKeyUri: String = "",
    val hostMac: String = "02:00:00:00:00:02",
    val linkLocal: String = "fe80::2",
    val availableCurrentMilliAmps: Int = 2400,
    val label: String = "CarPlay-Geely",
    val hostName: String = "carplay-geely",
    val deviceName: String = "CarPlay-Geely",
    val modelName: String = "CarPlayGeely",
    val manufacturer: String = "CarPlayGeely",
    /** 序列号；空则使用派生的 DIPLAY-<id> */
    val serialNumber: String = "",
    val firmwareVersion: String = "1.0.0",
    val hardwareVersion: String = "1.0",
    val carPlayUsbInterfaceNumber: Int = 3,
    val rightHandDrive: Boolean = false,
    val hevc: Boolean = false,
    val locationReportingEnabled: Boolean = false,
    val wifiHighPerformanceEnabled: Boolean = true,
    val hotspotMode: CarPlayHotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
    val hotspotSsid: String = "",
    val hotspotPassword: String = "",
    val hotspotBand: CarPlayHotspotBand = CarPlayHotspotBand.AUTO,
    val hotspotChannel: Int = 0,
    val hotspotSecurity: CarPlayHotspotSecurity = CarPlayHotspotSecurity.WPA2,
    /** 复用现有热点时的 AP 网卡名称（如 ap0；MANUAL 模式可选，留空由引擎自动探测） */
    val hotspotInterfaceName: String = "",
    /** AP 网卡编码（选填，仅记录/诊断用） */
    val hotspotInterfaceCode: String = "",
    val fps: Int = 60,
) {
    companion object {
        val Default = CarPlayEngineSettings()
    }
}

/** Apple 配对记录（LockdownPairRecord 的持久化形式；PEM 以 Base64 存储）。 */
data class CarPlayLockdownRecord(
    val hostId: String = "",
    val systemBuid: String = "",
    val wifiMacAddress: String = "",
    val devicePublicKeyPem: String = "",
    val deviceCertificatePem: String = "",
    val hostPrivateKeyPem: String = "",
    val hostCertificatePem: String = "",
    val rootPrivateKeyPem: String = "",
    val rootCertificatePem: String = "",
)

/** xcertplay 身份（Ed25519 长期身份）与已配对控制器列表。 */
data class CarPlayIdentitySettings(
    val pairingId: String = "",
    val privateKeyBase64: String = "",
    val publicKeyBase64: String = "",
    /** controllerId -> longTermPublicKey(Base64) */
    val pairings: Map<String, String> = emptyMap(),
    val lockdownRecord: CarPlayLockdownRecord? = null,
) {
    companion object {
        val Empty = CarPlayIdentitySettings()
    }
}
// endregion

/** 上次连接成功使用的 USB 设备（iPhone）信息；用于自动识别同一设备。 */
data class UsbDeviceInfo(
    val vendorId: Int = 0,
    val productId: Int = 0,
    val deviceName: String = "",
    val serial: String = "",
) {
    val isPresent: Boolean
        get() = vendorId != 0 || productId != 0 || deviceName.isNotBlank() || serial.isNotBlank()

    companion object {
        val Empty = UsbDeviceInfo()
    }
}

/**
 * 忘记已保存的设备配置（热点复用失败回退"从头开始"）：
 * 清除上次手机（蓝牙）、USB 设备、热点信息与 CarPlay 配对记录（pairings/lockdown），
 * 保留主题/渲染区域、MFi 身份密钥（pairingId/privateKey/publicKey）与引擎其余参数。
 */
fun SettingInfo.forgetSavedDevice(): SettingInfo {
    val resetEngine = carPlayEngine.copy(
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
    return copy(
        bluetoothDeviceInfo = BluetoothDeviceInfo.Empty,
        usbDeviceInfo = UsbDeviceInfo.Empty,
        lastCarPlayConnectedAtMs = 0L,
        carPlayEngine = resetEngine,
        carPlayIdentity = carPlayIdentity.copy(
            pairings = emptyMap(),
            lockdownRecord = null,
        ),
    )
}
