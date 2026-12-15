package com.xiezhicheng.carplay.core.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xiezhicheng.carplay.core.model.BluetoothConnectState
import com.xiezhicheng.carplay.core.model.BluetoothDeviceInfo
import com.xiezhicheng.carplay.core.model.CarPlayEngineSettings
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayIdentitySettings
import com.xiezhicheng.carplay.core.model.CarPlayLockdownRecord
import com.xiezhicheng.carplay.core.model.CarPlayMfiMode
import com.xiezhicheng.carplay.core.model.CarPlayRenderAreaConfig
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectionHistoryCodec
import com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry
import com.xiezhicheng.carplay.core.model.mergeConnectionHistory
import com.xiezhicheng.carplay.core.model.moveConnectionHistory
import com.xiezhicheng.carplay.core.model.promoteConnectionHistory
import com.xiezhicheng.carplay.core.model.upsertConnectionHistory
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.model.UsbDeviceInfo
import com.xiezhicheng.carplay.core.model.WifiInfo
import com.xiezhicheng.carplay.core.model.WifiMode
import java.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "carplay_app_settings")

/**
 * 持久化配置仓库（DataStore 扁平 key）：
 * - 用户偏好：主题、WiFi、蓝牙、CarPlay 渲染区域；
 * - xcertplay 引擎参数（[CarPlayEngineSettings]）与身份/配对/配对记录（[CarPlayIdentitySettings]）。
 */
class SettingsRepository(private val context: Context) {

    //region 用户偏好 Keys
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_WIFI_SSID = stringPreferencesKey("wifi_ssid")
    private val KEY_WIFI_PASSWORD = stringPreferencesKey("wifi_password")
    private val KEY_WIFI_INTERFACE = stringPreferencesKey("wifi_interface")
    private val KEY_WIFI_MODE = stringPreferencesKey("wifi_mode")
    private val KEY_BT_MAC = stringPreferencesKey("bt_mac")
    private val KEY_BT_DEVICE_NAME = stringPreferencesKey("bt_device_name")
    private val KEY_BT_CONNECT_STATE = stringPreferencesKey("bt_connect_state")
    private val KEY_USB_VENDOR = intPreferencesKey("usb_vendor_id")
    private val KEY_USB_PRODUCT = intPreferencesKey("usb_product_id")
    private val KEY_USB_NAME = stringPreferencesKey("usb_device_name")
    private val KEY_USB_SERIAL = stringPreferencesKey("usb_serial")
    private val KEY_MAIN_VP_LEFT = intPreferencesKey("main_vp_left")
    private val KEY_MAIN_VP_TOP = intPreferencesKey("main_vp_top")
    private val KEY_MAIN_VP_WIDTH = intPreferencesKey("main_vp_width")
    private val KEY_MAIN_VP_HEIGHT = intPreferencesKey("main_vp_height")
    private val KEY_MAIN_VP_SYNC_NIGHT = booleanPreferencesKey("main_vp_sync_night")
    private val KEY_LAST_CARPLAY_AT = longPreferencesKey("last_carplay_at")
    private val KEY_CONNECTION_HISTORY = stringPreferencesKey("connection_history")
    private val KEY_AUTO_START_CARPLAY = booleanPreferencesKey("auto_start_carplay")
    private val KEY_AUTO_RECONNECT_KEYS = stringPreferencesKey("auto_reconnect_keys")
    private val KEY_PREFERRED_HOTSPOT_BAND = stringPreferencesKey("preferred_hotspot_band")
    private val KEY_INST_VP_LEFT = intPreferencesKey("inst_vp_left")
    private val KEY_INST_VP_TOP = intPreferencesKey("inst_vp_top")
    private val KEY_INST_VP_WIDTH = intPreferencesKey("inst_vp_width")
    private val KEY_INST_VP_HEIGHT = intPreferencesKey("inst_vp_height")
    private val KEY_INST_VP_SYNC_NIGHT = booleanPreferencesKey("inst_vp_sync_night")
    //endregion

    //region xcertplay 引擎配置 Keys
    private val KEY_CP_TRANSPORT = stringPreferencesKey("cp_transport")
    private val KEY_CP_MFI_MODE = stringPreferencesKey("cp_mfi_mode")
    private val KEY_CP_CH341_VENDOR = intPreferencesKey("cp_ch341_vendor")
    private val KEY_CP_CH341_PRODUCT = intPreferencesKey("cp_ch341_product")
    private val KEY_CP_CH341_RESET_GPIO = intPreferencesKey("cp_ch341_reset_gpio")
    private val KEY_CP_I2C_PATH = stringPreferencesKey("cp_i2c_path")
    private val KEY_CP_REMOTE_MFI_SERVER = stringPreferencesKey("cp_remote_mfi_server")
    private val KEY_CP_REMOTE_MFI_TOKEN = stringPreferencesKey("cp_remote_mfi_token")
    private val KEY_CP_LOCAL_CERT_URI = stringPreferencesKey("cp_local_cert_uri")
    private val KEY_CP_LOCAL_KEY_URI = stringPreferencesKey("cp_local_key_uri")
    private val KEY_CP_OFFLINE_MIGRATED = booleanPreferencesKey("cp_offline_wireless_migrated")
    private val KEY_CP_HOST_MAC = stringPreferencesKey("cp_host_mac")
    private val KEY_CP_LINK_LOCAL = stringPreferencesKey("cp_link_local")
    private val KEY_CP_AVAILABLE_CURRENT = intPreferencesKey("cp_available_current")
    private val KEY_CP_LABEL = stringPreferencesKey("cp_label")
    private val KEY_CP_HOST_NAME = stringPreferencesKey("cp_host_name")
    private val KEY_CP_DEVICE_NAME = stringPreferencesKey("cp_device_name")
    private val KEY_CP_MODEL_NAME = stringPreferencesKey("cp_model_name")
    private val KEY_CP_MANUFACTURER = stringPreferencesKey("cp_manufacturer")
    private val KEY_CP_SERIAL_NUMBER = stringPreferencesKey("cp_serial_number")
    private val KEY_CP_FIRMWARE_VERSION = stringPreferencesKey("cp_firmware_version")
    private val KEY_CP_HARDWARE_VERSION = stringPreferencesKey("cp_hardware_version")
    private val KEY_CP_USB_INTERFACE = intPreferencesKey("cp_usb_interface")
    private val KEY_CP_RIGHT_HAND_DRIVE = booleanPreferencesKey("cp_right_hand_drive")
    private val KEY_CP_HEVC = booleanPreferencesKey("cp_hevc")
    private val KEY_CP_LOCATION_REPORTING = booleanPreferencesKey("cp_location_reporting")
    private val KEY_CP_WIFI_HIGH_PERF = booleanPreferencesKey("cp_wifi_high_perf")
    private val KEY_CP_HOTSPOT_MODE = stringPreferencesKey("cp_hotspot_mode")
    private val KEY_CP_HOTSPOT_SSID = stringPreferencesKey("cp_hotspot_ssid")
    private val KEY_CP_HOTSPOT_PASSWORD = stringPreferencesKey("cp_hotspot_password")
    private val KEY_CP_HOTSPOT_BAND = stringPreferencesKey("cp_hotspot_band")
    private val KEY_CP_HOTSPOT_CHANNEL = intPreferencesKey("cp_hotspot_channel")
    private val KEY_CP_HOTSPOT_SECURITY = stringPreferencesKey("cp_hotspot_security")
    private val KEY_CP_HOTSPOT_INTERFACE = stringPreferencesKey("cp_hotspot_interface")
    private val KEY_CP_HOTSPOT_IFACE_CODE = stringPreferencesKey("cp_hotspot_iface_code")
    private val KEY_CP_FPS = intPreferencesKey("cp_fps")
    //endregion

    //region xcertplay 身份/配对 Keys
    private val KEY_CP_IDENTITY_PAIRING_ID = stringPreferencesKey("cp_identity_pairing_id")
    private val KEY_CP_IDENTITY_PRIVATE_KEY = stringPreferencesKey("cp_identity_private_key")
    private val KEY_CP_IDENTITY_PUBLIC_KEY = stringPreferencesKey("cp_identity_public_key")
    private val KEY_CP_PAIRINGS = stringPreferencesKey("cp_pairings")
    private val KEY_CP_LOCKDOWN_HOST_ID = stringPreferencesKey("cp_lockdown_host_id")
    private val KEY_CP_LOCKDOWN_SYSTEM_BUID = stringPreferencesKey("cp_lockdown_system_buid")
    private val KEY_CP_LOCKDOWN_WIFI_MAC = stringPreferencesKey("cp_lockdown_wifi_mac")
    private val KEY_CP_LOCKDOWN_DEVICE_PUB = stringPreferencesKey("cp_lockdown_device_pub")
    private val KEY_CP_LOCKDOWN_DEVICE_CERT = stringPreferencesKey("cp_lockdown_device_cert")
    private val KEY_CP_LOCKDOWN_HOST_PRIV = stringPreferencesKey("cp_lockdown_host_priv")
    private val KEY_CP_LOCKDOWN_HOST_CERT = stringPreferencesKey("cp_lockdown_host_cert")
    private val KEY_CP_LOCKDOWN_ROOT_PRIV = stringPreferencesKey("cp_lockdown_root_priv")
    private val KEY_CP_LOCKDOWN_ROOT_CERT = stringPreferencesKey("cp_lockdown_root_cert")
    //endregion

    /** 组装完成的 SettingInfo Flow。 */
    val settingInfoFlow: Flow<SettingInfo> = context.settingsDataStore.data
        .map { prefs -> readInfo(prefs) }

    private fun readInfo(prefs: Preferences): SettingInfo {
        val wifiInfo = WifiInfo(
            ssid = prefs[KEY_WIFI_SSID] ?: "",
            password = prefs[KEY_WIFI_PASSWORD] ?: "",
            interfaceName = prefs[KEY_WIFI_INTERFACE] ?: "",
            mode = WifiMode.fromKey(prefs[KEY_WIFI_MODE] ?: ""),
        )
        val btDeviceInfo = BluetoothDeviceInfo(
            macAddress = prefs[KEY_BT_MAC] ?: "",
            deviceName = prefs[KEY_BT_DEVICE_NAME] ?: "",
            connectState = BluetoothConnectState.fromKey(prefs[KEY_BT_CONNECT_STATE] ?: ""),
        )
        val mainHubAreaConfig = CarPlayRenderAreaConfig(
            viewportLeft = prefs[KEY_MAIN_VP_LEFT] ?: 0,
            viewportTop = prefs[KEY_MAIN_VP_TOP] ?: 0,
            viewportWidth = prefs[KEY_MAIN_VP_WIDTH] ?: 0,
            viewportHeight = prefs[KEY_MAIN_VP_HEIGHT] ?: 0,
            syncNightMode = prefs[KEY_MAIN_VP_SYNC_NIGHT] ?: false,
        )
        val instrumentAreaConfig = CarPlayRenderAreaConfig(
            viewportLeft = prefs[KEY_INST_VP_LEFT] ?: 0,
            viewportTop = prefs[KEY_INST_VP_TOP] ?: 0,
            viewportWidth = prefs[KEY_INST_VP_WIDTH] ?: 0,
            viewportHeight = prefs[KEY_INST_VP_HEIGHT] ?: 0,
            syncNightMode = prefs[KEY_INST_VP_SYNC_NIGHT] ?: false,
        )
        val d = CarPlayEngineSettings.Default
        val engine = CarPlayEngineSettings(
            transport = CarPlayTransportMode.entries.firstOrNull { it.name == prefs[KEY_CP_TRANSPORT] } ?: d.transport,
            mfiMode = CarPlayMfiMode.entries.firstOrNull { it.name == prefs[KEY_CP_MFI_MODE] } ?: d.mfiMode,
            ch341VendorId = prefs[KEY_CP_CH341_VENDOR] ?: d.ch341VendorId,
            ch341ProductId = prefs[KEY_CP_CH341_PRODUCT] ?: d.ch341ProductId,
            ch341MfiResetGpio = prefs[KEY_CP_CH341_RESET_GPIO] ?: d.ch341MfiResetGpio,
            i2cPath = prefs[KEY_CP_I2C_PATH] ?: d.i2cPath,
            remoteMfiServer = prefs[KEY_CP_REMOTE_MFI_SERVER] ?: d.remoteMfiServer,
            remoteMfiToken = prefs[KEY_CP_REMOTE_MFI_TOKEN] ?: d.remoteMfiToken,
            localMfiCertificateUri = prefs[KEY_CP_LOCAL_CERT_URI] ?: d.localMfiCertificateUri,
            localMfiPrivateKeyUri = prefs[KEY_CP_LOCAL_KEY_URI] ?: d.localMfiPrivateKeyUri,
            hostMac = prefs[KEY_CP_HOST_MAC] ?: d.hostMac,
            linkLocal = prefs[KEY_CP_LINK_LOCAL] ?: d.linkLocal,
            availableCurrentMilliAmps = prefs[KEY_CP_AVAILABLE_CURRENT] ?: d.availableCurrentMilliAmps,
            label = prefs[KEY_CP_LABEL] ?: d.label,
            hostName = prefs[KEY_CP_HOST_NAME] ?: d.hostName,
            deviceName = prefs[KEY_CP_DEVICE_NAME] ?: d.deviceName,
            modelName = prefs[KEY_CP_MODEL_NAME] ?: d.modelName,
            manufacturer = prefs[KEY_CP_MANUFACTURER] ?: d.manufacturer,
            serialNumber = prefs[KEY_CP_SERIAL_NUMBER] ?: d.serialNumber,
            firmwareVersion = prefs[KEY_CP_FIRMWARE_VERSION] ?: d.firmwareVersion,
            hardwareVersion = prefs[KEY_CP_HARDWARE_VERSION] ?: d.hardwareVersion,
            carPlayUsbInterfaceNumber = prefs[KEY_CP_USB_INTERFACE] ?: d.carPlayUsbInterfaceNumber,
            rightHandDrive = prefs[KEY_CP_RIGHT_HAND_DRIVE] ?: d.rightHandDrive,
            hevc = prefs[KEY_CP_HEVC] ?: d.hevc,
            locationReportingEnabled = prefs[KEY_CP_LOCATION_REPORTING] ?: d.locationReportingEnabled,
            wifiHighPerformanceEnabled = prefs[KEY_CP_WIFI_HIGH_PERF] ?: d.wifiHighPerformanceEnabled,
            hotspotMode = CarPlayHotspotMode.entries.firstOrNull { it.name == prefs[KEY_CP_HOTSPOT_MODE] } ?: d.hotspotMode,
            hotspotSsid = prefs[KEY_CP_HOTSPOT_SSID] ?: d.hotspotSsid,
            hotspotPassword = prefs[KEY_CP_HOTSPOT_PASSWORD] ?: d.hotspotPassword,
            hotspotBand = CarPlayHotspotBand.entries.firstOrNull { it.name == prefs[KEY_CP_HOTSPOT_BAND] } ?: d.hotspotBand,
            hotspotChannel = prefs[KEY_CP_HOTSPOT_CHANNEL] ?: d.hotspotChannel,
            hotspotSecurity = CarPlayHotspotSecurity.entries.firstOrNull { it.name == prefs[KEY_CP_HOTSPOT_SECURITY] } ?: d.hotspotSecurity,
            hotspotInterfaceName = prefs[KEY_CP_HOTSPOT_INTERFACE] ?: d.hotspotInterfaceName,
            hotspotInterfaceCode = prefs[KEY_CP_HOTSPOT_IFACE_CODE] ?: d.hotspotInterfaceCode,
            fps = prefs[KEY_CP_FPS] ?: d.fps,
        )
        val record = if (!prefs[KEY_CP_LOCKDOWN_HOST_ID].isNullOrBlank()) {
            CarPlayLockdownRecord(
                hostId = prefs[KEY_CP_LOCKDOWN_HOST_ID] ?: "",
                systemBuid = prefs[KEY_CP_LOCKDOWN_SYSTEM_BUID] ?: "",
                wifiMacAddress = prefs[KEY_CP_LOCKDOWN_WIFI_MAC] ?: "",
                devicePublicKeyPem = prefs[KEY_CP_LOCKDOWN_DEVICE_PUB] ?: "",
                deviceCertificatePem = prefs[KEY_CP_LOCKDOWN_DEVICE_CERT] ?: "",
                hostPrivateKeyPem = prefs[KEY_CP_LOCKDOWN_HOST_PRIV] ?: "",
                hostCertificatePem = prefs[KEY_CP_LOCKDOWN_HOST_CERT] ?: "",
                rootPrivateKeyPem = prefs[KEY_CP_LOCKDOWN_ROOT_PRIV] ?: "",
                rootCertificatePem = prefs[KEY_CP_LOCKDOWN_ROOT_CERT] ?: "",
            )
        } else null
        val identity = CarPlayIdentitySettings(
            pairingId = prefs[KEY_CP_IDENTITY_PAIRING_ID] ?: "",
            privateKeyBase64 = prefs[KEY_CP_IDENTITY_PRIVATE_KEY] ?: "",
            publicKeyBase64 = prefs[KEY_CP_IDENTITY_PUBLIC_KEY] ?: "",
            pairings = decodePairings(prefs[KEY_CP_PAIRINGS] ?: ""),
            lockdownRecord = record,
        )
        val usbDeviceInfo = UsbDeviceInfo(
            vendorId = prefs[KEY_USB_VENDOR] ?: 0,
            productId = prefs[KEY_USB_PRODUCT] ?: 0,
            deviceName = prefs[KEY_USB_NAME] ?: "",
            serial = prefs[KEY_USB_SERIAL] ?: "",
        )
        return SettingInfo(
            themeMode = ThemeMode.fromKey(prefs[KEY_THEME_MODE] ?: ""),
            wifiInfo = wifiInfo,
            bluetoothDeviceInfo = btDeviceInfo,
            usbDeviceInfo = usbDeviceInfo,
            mainHubAreaConfig = mainHubAreaConfig,
            instrumentAreaConfig = instrumentAreaConfig,
            lastCarPlayConnectedAtMs = prefs[KEY_LAST_CARPLAY_AT] ?: 0L,
            connectionHistory = ConnectionHistoryCodec.decode(prefs[KEY_CONNECTION_HISTORY] ?: ""),
            autoStartCarPlay = prefs[KEY_AUTO_START_CARPLAY] ?: true,
            autoReconnectKeys = decodeReconnectKeys(prefs[KEY_AUTO_RECONNECT_KEYS] ?: ""),
            preferredHotspotBand = CarPlayHotspotBand.entries.firstOrNull {
                it.name == prefs[KEY_PREFERRED_HOTSPOT_BAND]
            } ?: CarPlayHotspotBand.GHZ_5,
            carPlayEngine = engine,
            carPlayIdentity = identity,
        )
    }

    /** 保存完整 SettingInfo（含引擎参数；身份/配对/配对记录由专用方法维护，不在此写入）。 */
    suspend fun saveSettingInfo(info: SettingInfo) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = info.themeMode.name
            prefs[KEY_WIFI_SSID] = info.wifiInfo.ssid
            prefs[KEY_WIFI_PASSWORD] = info.wifiInfo.password
            prefs[KEY_WIFI_INTERFACE] = info.wifiInfo.interfaceName
            prefs[KEY_WIFI_MODE] = info.wifiInfo.mode.name
            prefs[KEY_BT_MAC] = info.bluetoothDeviceInfo.macAddress
            prefs[KEY_BT_DEVICE_NAME] = info.bluetoothDeviceInfo.deviceName
            prefs[KEY_BT_CONNECT_STATE] = info.bluetoothDeviceInfo.connectState.name
            prefs[KEY_USB_VENDOR] = info.usbDeviceInfo.vendorId
            prefs[KEY_USB_PRODUCT] = info.usbDeviceInfo.productId
            prefs[KEY_USB_NAME] = info.usbDeviceInfo.deviceName
            prefs[KEY_USB_SERIAL] = info.usbDeviceInfo.serial
            prefs[KEY_MAIN_VP_LEFT] = info.mainHubAreaConfig.viewportLeft
            prefs[KEY_MAIN_VP_TOP] = info.mainHubAreaConfig.viewportTop
            prefs[KEY_MAIN_VP_WIDTH] = info.mainHubAreaConfig.viewportWidth
            prefs[KEY_MAIN_VP_HEIGHT] = info.mainHubAreaConfig.viewportHeight
            prefs[KEY_MAIN_VP_SYNC_NIGHT] = info.mainHubAreaConfig.syncNightMode
            prefs[KEY_LAST_CARPLAY_AT] = info.lastCarPlayConnectedAtMs
            prefs[KEY_AUTO_START_CARPLAY] = info.autoStartCarPlay
            prefs[KEY_AUTO_RECONNECT_KEYS] = encodeReconnectKeys(info.autoReconnectKeys)
            prefs[KEY_PREFERRED_HOTSPOT_BAND] = info.preferredHotspotBand.name
            prefs[KEY_INST_VP_LEFT] = info.instrumentAreaConfig.viewportLeft
            prefs[KEY_INST_VP_TOP] = info.instrumentAreaConfig.viewportTop
            prefs[KEY_INST_VP_WIDTH] = info.instrumentAreaConfig.viewportWidth
            prefs[KEY_INST_VP_HEIGHT] = info.instrumentAreaConfig.viewportHeight
            prefs[KEY_INST_VP_SYNC_NIGHT] = info.instrumentAreaConfig.syncNightMode
            writeEngine(prefs, info.carPlayEngine)
        }
    }

    private fun writeEngine(prefs: MutablePreferences, e: CarPlayEngineSettings) {
        prefs[KEY_CP_TRANSPORT] = e.transport.name
        prefs[KEY_CP_MFI_MODE] = e.mfiMode.name
        prefs[KEY_CP_CH341_VENDOR] = e.ch341VendorId
        prefs[KEY_CP_CH341_PRODUCT] = e.ch341ProductId
        prefs[KEY_CP_CH341_RESET_GPIO] = e.ch341MfiResetGpio
        prefs[KEY_CP_I2C_PATH] = e.i2cPath
        prefs[KEY_CP_REMOTE_MFI_SERVER] = e.remoteMfiServer
        prefs[KEY_CP_REMOTE_MFI_TOKEN] = e.remoteMfiToken
        prefs[KEY_CP_LOCAL_CERT_URI] = e.localMfiCertificateUri
        prefs[KEY_CP_LOCAL_KEY_URI] = e.localMfiPrivateKeyUri
        prefs[KEY_CP_HOST_MAC] = e.hostMac
        prefs[KEY_CP_LINK_LOCAL] = e.linkLocal
        prefs[KEY_CP_AVAILABLE_CURRENT] = e.availableCurrentMilliAmps
        prefs[KEY_CP_LABEL] = e.label
        prefs[KEY_CP_HOST_NAME] = e.hostName
        prefs[KEY_CP_DEVICE_NAME] = e.deviceName
        prefs[KEY_CP_MODEL_NAME] = e.modelName
        prefs[KEY_CP_MANUFACTURER] = e.manufacturer
        prefs[KEY_CP_SERIAL_NUMBER] = e.serialNumber
        prefs[KEY_CP_FIRMWARE_VERSION] = e.firmwareVersion
        prefs[KEY_CP_HARDWARE_VERSION] = e.hardwareVersion
        prefs[KEY_CP_USB_INTERFACE] = e.carPlayUsbInterfaceNumber
        prefs[KEY_CP_RIGHT_HAND_DRIVE] = e.rightHandDrive
        prefs[KEY_CP_HEVC] = e.hevc
        prefs[KEY_CP_LOCATION_REPORTING] = e.locationReportingEnabled
        prefs[KEY_CP_WIFI_HIGH_PERF] = e.wifiHighPerformanceEnabled
        prefs[KEY_CP_HOTSPOT_MODE] = e.hotspotMode.name
        prefs[KEY_CP_HOTSPOT_SSID] = e.hotspotSsid
        prefs[KEY_CP_HOTSPOT_PASSWORD] = e.hotspotPassword
        prefs[KEY_CP_HOTSPOT_BAND] = e.hotspotBand.name
        prefs[KEY_CP_HOTSPOT_CHANNEL] = e.hotspotChannel
        prefs[KEY_CP_HOTSPOT_SECURITY] = e.hotspotSecurity.name
        prefs[KEY_CP_HOTSPOT_INTERFACE] = e.hotspotInterfaceName
        prefs[KEY_CP_HOTSPOT_IFACE_CODE] = e.hotspotInterfaceCode
        prefs[KEY_CP_FPS] = e.fps
    }

    /** 仅更新引擎配置。 */
    suspend fun saveCarPlayEngine(engine: CarPlayEngineSettings) {
        context.settingsDataStore.edit { writeEngine(it, engine) }
    }

    /** 保存身份（首次生成或重建后调用）。 */
    suspend fun saveCarPlayIdentity(identity: CarPlayIdentitySettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_CP_IDENTITY_PAIRING_ID] = identity.pairingId
            prefs[KEY_CP_IDENTITY_PRIVATE_KEY] = identity.privateKeyBase64
            prefs[KEY_CP_IDENTITY_PUBLIC_KEY] = identity.publicKeyBase64
        }
    }

    /** 写入一条已配对控制器记录。 */
    suspend fun saveCarPlayPairing(identifier: String, publicKeyBase64: String) {
        context.settingsDataStore.edit { prefs ->
            val current = decodePairings(prefs[KEY_CP_PAIRINGS] ?: "")
            prefs[KEY_CP_PAIRINGS] = encodePairings(current + (identifier to publicKeyBase64))
        }
    }

    /** 保存或清除 Apple 配对记录（锁屏配对）。 */
    suspend fun saveCarPlayLockdownRecord(record: CarPlayLockdownRecord?) {
        context.settingsDataStore.edit { prefs ->
            if (record == null) {
                prefs.remove(KEY_CP_LOCKDOWN_HOST_ID)
                prefs.remove(KEY_CP_LOCKDOWN_SYSTEM_BUID)
                prefs.remove(KEY_CP_LOCKDOWN_WIFI_MAC)
                prefs.remove(KEY_CP_LOCKDOWN_DEVICE_PUB)
                prefs.remove(KEY_CP_LOCKDOWN_DEVICE_CERT)
                prefs.remove(KEY_CP_LOCKDOWN_HOST_PRIV)
                prefs.remove(KEY_CP_LOCKDOWN_HOST_CERT)
                prefs.remove(KEY_CP_LOCKDOWN_ROOT_PRIV)
                prefs.remove(KEY_CP_LOCKDOWN_ROOT_CERT)
            } else {
                prefs[KEY_CP_LOCKDOWN_HOST_ID] = record.hostId
                prefs[KEY_CP_LOCKDOWN_SYSTEM_BUID] = record.systemBuid
                prefs[KEY_CP_LOCKDOWN_WIFI_MAC] = record.wifiMacAddress
                prefs[KEY_CP_LOCKDOWN_DEVICE_PUB] = record.devicePublicKeyPem
                prefs[KEY_CP_LOCKDOWN_DEVICE_CERT] = record.deviceCertificatePem
                prefs[KEY_CP_LOCKDOWN_HOST_PRIV] = record.hostPrivateKeyPem
                prefs[KEY_CP_LOCKDOWN_HOST_CERT] = record.hostCertificatePem
                prefs[KEY_CP_LOCKDOWN_ROOT_PRIV] = record.rootPrivateKeyPem
                prefs[KEY_CP_LOCKDOWN_ROOT_CERT] = record.rootCertificatePem
            }
        }
    }

    /** 更新“上次连接时间”（毫秒），用于首页“上次连接 · N 天前”。 */
    suspend fun saveLastCarPlayConnectedAt(timestampMs: Long) {
        context.settingsDataStore.edit { prefs -> prefs[KEY_LAST_CARPLAY_AT] = timestampMs }
    }

    /**
     * 追加/更新一条成功连接的历史记录（同设备去重，最多 20 条，最新在前）。
     * 新设备首次成功连接后默认加入自动重连列表（后续可在设置页关闭）。
     */
    suspend fun appendConnectionHistory(entry: ConnectionHistoryEntry) {
        context.settingsDataStore.edit { prefs ->
            val current = ConnectionHistoryCodec.decode(prefs[KEY_CONNECTION_HISTORY] ?: "")
            prefs[KEY_CONNECTION_HISTORY] = ConnectionHistoryCodec.encode(mergeConnectionHistory(current, entry))
            val keys = decodeReconnectKeys(prefs[KEY_AUTO_RECONNECT_KEYS] ?: "")
            if (entry.deviceKey !in keys) {
                prefs[KEY_AUTO_RECONNECT_KEYS] = encodeReconnectKeys(keys + entry.deviceKey)
            }
        }
    }

    /** 保存「自动启动 CarPlay」开关。 */
    suspend fun saveAutoStartCarPlay(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[KEY_AUTO_START_CARPLAY] = enabled }
    }

    /** 保存允许自动重连的设备键列表。 */
    suspend fun saveAutoReconnectKeys(keys: List<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUTO_RECONNECT_KEYS] = encodeReconnectKeys(keys)
        }
    }

    /** 保存车载热点频段偏好（自建热点使用）。 */
    suspend fun savePreferredHotspotBand(band: CarPlayHotspotBand) {
        context.settingsDataStore.edit { prefs -> prefs[KEY_PREFERRED_HOTSPOT_BAND] = band.name }
    }

    private fun decodeReconnectKeys(raw: String): List<String> =
        raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    private fun encodeReconnectKeys(keys: List<String>): String =
        keys.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")

    /** 覆盖写入历史记录（设置页编辑后保存）。 */
    /**
     * 连接成功时更新历史：同一台设备原位替换（保留用户在设置页调整的顺序），新设备插到最前；
     * 与 [appendConnectionHistory] 的「置顶合并」不同，避免连接动作打乱用户排序。
     */
    suspend fun upsertConnectionHistory(entry: ConnectionHistoryEntry) {
        context.settingsDataStore.edit { prefs ->
            val current = ConnectionHistoryCodec.decode(prefs[KEY_CONNECTION_HISTORY] ?: "")
            prefs[KEY_CONNECTION_HISTORY] = ConnectionHistoryCodec.encode(upsertConnectionHistory(current, entry))
        }
    }

    suspend fun saveConnectionHistory(history: List<ConnectionHistoryEntry>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_CONNECTION_HISTORY] = ConnectionHistoryCodec.encode(history)
        }
    }

    /** 删除一台已配对/历史设备（同时从自动重连列表移除）；其它设置保持不变。 */
    suspend fun removeHistoryDevice(deviceKey: String) {
        context.settingsDataStore.edit { prefs ->
            val current = ConnectionHistoryCodec.decode(prefs[KEY_CONNECTION_HISTORY] ?: "")
            prefs[KEY_CONNECTION_HISTORY] =
                ConnectionHistoryCodec.encode(current.filterNot { it.deviceKey == deviceKey })
            val keys = decodeReconnectKeys(prefs[KEY_AUTO_RECONNECT_KEYS] ?: "")
            prefs[KEY_AUTO_RECONNECT_KEYS] = encodeReconnectKeys(keys.filterNot { it == deviceKey })
        }
    }

    /** 设置某台历史设备的「自动重连」开关（其它设备保持不变）。 */
    suspend fun setAutoReconnect(deviceKey: String, enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            val history = ConnectionHistoryCodec.decode(prefs[KEY_CONNECTION_HISTORY] ?: "")
            val stored = decodeReconnectKeys(prefs[KEY_AUTO_RECONNECT_KEYS] ?: "")
            // 兼容旧数据：列表为空时默认只有最新设备自动重连；首次切换时把其它设备也显式写入。
            val base = if (stored.isEmpty()) history.map { it.deviceKey } else stored
            val updated = if (enabled) (base + deviceKey).distinct() else base.filterNot { it == deviceKey }
            prefs[KEY_AUTO_RECONNECT_KEYS] = encodeReconnectKeys(updated)
        }
    }

    /** 调整某台历史设备的顺序（上移/下移一位；`delta` 为负数上移、正数下移），用于设置页「已配对设备」排序。 */
    suspend fun moveHistoryDevice(deviceKey: String, delta: Int) {
        context.settingsDataStore.edit { prefs ->
            val current = ConnectionHistoryCodec.decode(prefs[KEY_CONNECTION_HISTORY] ?: "")
            prefs[KEY_CONNECTION_HISTORY] =
                ConnectionHistoryCodec.encode(moveConnectionHistory(current, deviceKey, delta))
        }
    }

    /** 把某台历史设备移到最前（最后断开 CarPlay 的 iPhone 默认排最前）。 */
    suspend fun promoteHistoryDevice(deviceKey: String) {
        context.settingsDataStore.edit { prefs ->
            val current = ConnectionHistoryCodec.decode(prefs[KEY_CONNECTION_HISTORY] ?: "")
            prefs[KEY_CONNECTION_HISTORY] =
                ConnectionHistoryCodec.encode(promoteConnectionHistory(current, deviceKey))
        }
    }

    /**
     * 一次性迁移到「离线 MFi 身份 + 无线 CarPlay」（DiPlay 同方案）：旧配置默认是有线 CH341 + WiFi P2P。
     * 只在首次执行；之后用户在设置里改的值保持不变。
     */
    suspend fun migrateToOfflineWirelessIfNeeded() {
        context.settingsDataStore.edit { prefs ->
            if (prefs[KEY_CP_OFFLINE_MIGRATED] == true) return@edit
            prefs[KEY_CP_TRANSPORT] = CarPlayTransportMode.WIRELESS.name
            prefs[KEY_CP_MFI_MODE] = CarPlayMfiMode.LOCAL_FILES.name
            prefs[KEY_CP_HOTSPOT_MODE] = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT.name
            prefs[KEY_CP_LOCAL_CERT_URI] = ""
            prefs[KEY_CP_LOCAL_KEY_URI] = ""
            prefs[KEY_CP_OFFLINE_MIGRATED] = true
        }
    }

    /** 恢复全部配置为默认值（含身份与配对）。 */
    suspend fun resetAllSettings() {
        context.settingsDataStore.edit { it.clear() }
    }

    private fun decodePairings(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val url = Base64.getUrlDecoder()
        return raw.split("\n").mapNotNull { line ->
            val idx = line.indexOf(':')
            if (idx <= 0) return@mapNotNull null
            val id = runCatching { String(url.decode(line.substring(0, idx)), Charsets.UTF_8) }.getOrNull()
                ?: return@mapNotNull null
            id to line.substring(idx + 1)
        }.toMap()
    }

    private fun encodePairings(map: Map<String, String>): String {
        val url = Base64.getUrlEncoder().withoutPadding()
        return map.entries.joinToString("\n") { (id, key) ->
            url.encodeToString(id.toByteArray(Charsets.UTF_8)) + ":" + key
        }
    }
}
