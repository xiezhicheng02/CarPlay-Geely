package com.xiezhicheng.carplay.core.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xiezhicheng.carplay.core.model.BluetoothConnectState
import com.xiezhicheng.carplay.core.model.BluetoothDeviceInfo
import com.xiezhicheng.carplay.core.model.CarPlayRenderAreaConfig
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.model.WifiInfo
import com.xiezhicheng.carplay.core.model.WifiMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "carplay_app_settings")

class SettingsRepository(private val context: Context) {

    //region Preference Keys 全部扁平定义
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")

    // WifiInfo
    private val KEY_WIFI_SSID = stringPreferencesKey("wifi_ssid")
    private val KEY_WIFI_PASSWORD = stringPreferencesKey("wifi_password")
    private val KEY_WIFI_INTERFACE = stringPreferencesKey("wifi_interface")
    private val KEY_WIFI_MODE = stringPreferencesKey("wifi_mode")

    // BluetoothDeviceInfo
    private val KEY_BT_MAC = stringPreferencesKey("bt_mac")
    private val KEY_BT_DEVICE_NAME = stringPreferencesKey("bt_device_name")
    private val KEY_BT_CONNECT_STATE = stringPreferencesKey("bt_connect_state")

    // mainHubAreaConfig CarPlayRenderAreaConfig
    private val KEY_MAIN_VP_LEFT = intPreferencesKey("main_vp_left")
    private val KEY_MAIN_VP_TOP = intPreferencesKey("main_vp_top")
    private val KEY_MAIN_VP_WIDTH = intPreferencesKey("main_vp_width")
    private val KEY_MAIN_VP_HEIGHT = intPreferencesKey("main_vp_height")
    private val KEY_MAIN_VP_SYNC_NIGHT = booleanPreferencesKey("main_vp_sync_night")

    // 最近一次 CarPlay 会话时间
    private val KEY_LAST_CARPLAY_AT = longPreferencesKey("last_carplay_at")

    // instrumentAreaConfig CarPlayRenderAreaConfig
    private val KEY_INST_VP_LEFT = intPreferencesKey("inst_vp_left")
    private val KEY_INST_VP_TOP = intPreferencesKey("inst_vp_top")
    private val KEY_INST_VP_WIDTH = intPreferencesKey("inst_vp_width")
    private val KEY_INST_VP_HEIGHT = intPreferencesKey("inst_vp_height")
    private val KEY_INST_VP_SYNC_NIGHT = booleanPreferencesKey("inst_vp_sync_night")
    //endregion

    /**
     * 向外输出组装完成的 SettingInfo，持久化配置Flow
     */
    val settingInfoFlow: Flow<SettingInfo> = context.settingsDataStore.data
        .map { prefs ->
            // ========== 解析 ThemeMode ==========
            val themeModeStr = prefs[KEY_THEME_MODE]
            val themeMode = ThemeMode.fromKey(themeModeStr ?: "")

            // ========== 解析 WifiInfo ==========
            val wifiSsid = prefs[KEY_WIFI_SSID] ?: ""
            val wifiPwd = prefs[KEY_WIFI_PASSWORD] ?: ""
            val wifiIf = prefs[KEY_WIFI_INTERFACE] ?: ""
            val wifiModeStr = prefs[KEY_WIFI_MODE]
            val wifiMode = WifiMode.fromKey(wifiModeStr ?: "")
            val wifiInfo = WifiInfo(
                ssid = wifiSsid,
                password = wifiPwd,
                interfaceName = wifiIf,
                mode = wifiMode
            )

            // ========== 解析 BluetoothDeviceInfo ==========
            val btMac = prefs[KEY_BT_MAC] ?: ""
            val btDevName = prefs[KEY_BT_DEVICE_NAME] ?: ""
            val btConnStateStr = prefs[KEY_BT_CONNECT_STATE]
            val btConnState = BluetoothConnectState.fromKey(btConnStateStr ?: "")
            val btDeviceInfo = BluetoothDeviceInfo(
                macAddress = btMac,
                deviceName = btDevName,
                connectState = btConnState
            )

            // ========== 最近一次 CarPlay 会话 ==========
            val lastCarPlayAt = prefs[KEY_LAST_CARPLAY_AT] ?: 0L

            // ========== mainHubAreaConfig ==========
            val mainVpLeft = prefs[KEY_MAIN_VP_LEFT] ?: 0
            val mainVpTop = prefs[KEY_MAIN_VP_TOP] ?: 0
            val mainVpW = prefs[KEY_MAIN_VP_WIDTH] ?: 0
            val mainVpH = prefs[KEY_MAIN_VP_HEIGHT] ?: 0
            val mainSyncNight = prefs[KEY_MAIN_VP_SYNC_NIGHT] ?: false
            val mainHubAreaConfig = CarPlayRenderAreaConfig(
                viewportLeft = mainVpLeft,
                viewportTop = mainVpTop,
                viewportWidth = mainVpW,
                viewportHeight = mainVpH,
                syncNightMode = mainSyncNight
            )

            // ========== instrumentAreaConfig ==========
            val instVpLeft = prefs[KEY_INST_VP_LEFT] ?: 0
            val instVpTop = prefs[KEY_INST_VP_TOP] ?: 0
            val instVpW = prefs[KEY_INST_VP_WIDTH] ?: 0
            val instVpH = prefs[KEY_INST_VP_HEIGHT] ?: 0
            val instSyncNight = prefs[KEY_INST_VP_SYNC_NIGHT] ?: false
            val instrumentAreaConfig = CarPlayRenderAreaConfig(
                viewportLeft = instVpLeft,
                viewportTop = instVpTop,
                viewportWidth = instVpW,
                viewportHeight = instVpH,
                syncNightMode = instSyncNight
            )

            SettingInfo(
                themeMode = themeMode,
                wifiInfo = wifiInfo,
                bluetoothDeviceInfo = btDeviceInfo,
                mainHubAreaConfig = mainHubAreaConfig,
                instrumentAreaConfig = instrumentAreaConfig,
                lastCarPlayConnectedAtMs = lastCarPlayAt
            )
        }

    /**
     * 保存完整SettingInfo对象到DataStore
     */
    suspend fun saveSettingInfo(info: SettingInfo) {
        context.settingsDataStore.edit { prefs ->
            // ThemeMode
            prefs[KEY_THEME_MODE] = info.themeMode.name

            // WifiInfo
            prefs[KEY_WIFI_SSID] = info.wifiInfo.ssid
            prefs[KEY_WIFI_PASSWORD] = info.wifiInfo.password
            prefs[KEY_WIFI_INTERFACE] = info.wifiInfo.interfaceName
            prefs[KEY_WIFI_MODE] = info.wifiInfo.mode.name

            // BluetoothDeviceInfo
            prefs[KEY_BT_MAC] = info.bluetoothDeviceInfo.macAddress
            prefs[KEY_BT_DEVICE_NAME] = info.bluetoothDeviceInfo.deviceName
            prefs[KEY_BT_CONNECT_STATE] = info.bluetoothDeviceInfo.connectState.name

            // mainHubAreaConfig
            prefs[KEY_MAIN_VP_LEFT] = info.mainHubAreaConfig.viewportLeft
            prefs[KEY_MAIN_VP_TOP] = info.mainHubAreaConfig.viewportTop
            prefs[KEY_MAIN_VP_WIDTH] = info.mainHubAreaConfig.viewportWidth
            prefs[KEY_MAIN_VP_HEIGHT] = info.mainHubAreaConfig.viewportHeight
            prefs[KEY_MAIN_VP_SYNC_NIGHT] = info.mainHubAreaConfig.syncNightMode

            prefs[KEY_LAST_CARPLAY_AT] = info.lastCarPlayConnectedAtMs

            // instrumentAreaConfig
            prefs[KEY_INST_VP_LEFT] = info.instrumentAreaConfig.viewportLeft
            prefs[KEY_INST_VP_TOP] = info.instrumentAreaConfig.viewportTop
            prefs[KEY_INST_VP_WIDTH] = info.instrumentAreaConfig.viewportWidth
            prefs[KEY_INST_VP_HEIGHT] = info.instrumentAreaConfig.viewportHeight
            prefs[KEY_INST_VP_SYNC_NIGHT] = info.instrumentAreaConfig.syncNightMode
        }
    }

    /**
     * 恢复全部配置为默认值，写入 SettingInfo.Empty
     */
    suspend fun resetAllSettings() {
        saveSettingInfo(SettingInfo.Empty)
    }
}
