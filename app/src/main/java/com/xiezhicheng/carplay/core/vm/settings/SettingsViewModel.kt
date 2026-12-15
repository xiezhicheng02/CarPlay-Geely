package com.xiezhicheng.carplay.core.vm.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.data.system.AppCarPlayHotspot
import com.xiezhicheng.carplay.core.data.system.AppHotspotProbe
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.model.UsbDeviceInfo
import com.xiezhicheng.carplay.core.view.home.HomeUiMapper
import com.xiezhicheng.carplay.core.view.settings.SettingsForm
import com.xiezhicheng.carplay.core.view.settings.SettingsUiState
import com.xiezhicheng.carplay.core.view.settings.toSettingsForm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 设置页 ViewModel：读取 [SettingInfo] → 可编辑表单；保存时只更新设备/热点字段
 * （主题、MFi 身份、配对记录、历史列表不动）。
 *
 * - 历史记录来自 `SettingInfo.connectionHistory`（成功连接时由首页写入）。
 * - 当前热点信息来自 [AppHotspotProbe]（本机 AP 网卡探测）与 [AppCarPlayHotspot.lastCredentials]（本次自建热点实际凭据）。
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val carSystemFlow: Flow<CarSystemInfo>,
    private val themeOverride: ThemeMode? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private data class Internal(
        val loaded: Boolean = false,
        val form: SettingsForm = SettingsForm(),
        val original: SettingsForm = SettingsForm(),
        val history: List<com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry> = emptyList(),
        val themeMode: ThemeMode = ThemeMode.AUTO,
        val autoNight: Boolean = false,
        val probedAp: com.xiezhicheng.carplay.core.data.system.ApInterfaceInfo? = null,
        val actualHotspot: com.xiezhicheng.carplay.core.data.system.AppHotspotCredentials? = null,
        val error: String? = null,
        val message: String? = null,
    )

    private val internal = MutableStateFlow(Internal())

    val uiState: StateFlow<SettingsUiState> = internal
        .map { s ->
            SettingsUiState(
                loaded = s.loaded,
                themeMode = themeOverride ?: s.themeMode,
                autoNight = s.autoNight,
                form = s.form,
                originalForm = if (s.loaded) s.original else null,
                dirty = s.loaded && s.form != s.original,
                history = s.history,
                probedAp = s.probedAp,
                actualHotspot = s.actualHotspot,
                error = s.error,
                message = s.message,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), SettingsUiState())

    init {
        viewModelScope.launch {
            settingsRepository.settingInfoFlow.collect { info ->
                internal.update { cur ->
                    if (!cur.loaded) {
                        val form = info.toSettingsForm()
                        cur.copy(
                            loaded = true,
                            form = form,
                            original = form,
                            history = info.connectionHistory,
                            themeMode = info.themeMode,
                            probedAp = AppHotspotProbe.probe(),
                            actualHotspot = AppCarPlayHotspot.lastCredentials,
                        )
                    } else {
                        cur.copy(history = info.connectionHistory, themeMode = info.themeMode)
                    }
                }
            }
        }
        viewModelScope.launch {
            carSystemFlow.collect { carSystem ->
                val weather = carSystem.locationWeatherInfo
                val autoNight = HomeUiMapper.resolveNightAt(clock(), weather.sunriseMs, weather.sunsetMs)
                internal.update { it.copy(autoNight = autoNight) }
            }
        }
    }

    fun onFormChange(form: SettingsForm) {
        internal.update { it.copy(form = form, error = null, message = null) }
    }

    fun onReset() {
        internal.update { it.copy(form = it.original, error = null, message = null) }
    }

    fun refreshProbe() {
        internal.update {
            it.copy(
                probedAp = AppHotspotProbe.probe(),
                actualHotspot = AppCarPlayHotspot.lastCredentials,
                error = null,
                message = "已刷新本机热点探测",
            )
        }
    }

    fun save() {
        val cur = internal.value
        if (!cur.loaded) return
        val form = cur.form
        val error = validate(form)
        if (error != null) {
            internal.update { it.copy(error = error, message = null) }
            return
        }
        internal.update { it.copy(error = null, message = null) }
        viewModelScope.launch {
            val info = runCatching { settingsRepository.settingInfoFlow.first() }.getOrNull()
            if (info == null) {
                internal.update { it.copy(error = "读取配置失败，请重试") }
                return@launch
            }
            val saved = info.applyForm(form)
            runCatching { settingsRepository.saveSettingInfo(saved) }
                .onSuccess {
                    internal.update {
                        it.copy(
                            original = form,
                            form = form,
                            message = "已保存",
                        )
                    }
                }
                .onFailure { e ->
                    internal.update { it.copy(error = "保存失败：${e.message ?: "未知错误"}") }
                }
        }
    }

    private fun validate(form: SettingsForm): String? {
        val mac = form.bluetoothMac.trim()
        if (mac.isNotEmpty() && !MAC_REGEX.matches(mac)) {
            return "蓝牙 MAC 格式应为 AA:BB:CC:DD:EE:FF"
        }
        val usbFields = listOf("USB 厂商 ID" to form.usbVendorId, "USB 产品 ID" to form.usbProductId)
        usbFields.forEach { (label, value) ->
            val text = value.trim()
            if (text.isNotEmpty()) {
                val number = text.toIntOrNull()
                if (number == null || number !in 0..0xFFFF) return "$label 应为 0–65535 的整数"
            }
        }
        // 自建热点由系统每次重新创建，不保存/不校验热点信息。
        if (form.hotspotMode == CarPlayHotspotMode.MANUAL) {
            val ssid = form.hotspotSsid.trim()
            if (ssid.isNotEmpty() && ssid.length > 32) return "热点名称最长 32 个字符"
            val password = form.hotspotPassword
            if (form.hotspotSecurity != CarPlayHotspotSecurity.OPEN && password.length !in 8..63) {
                return "热点密码应为 8–63 位（开放热点请选择「开放」）"
            }
            val channelText = form.hotspotChannel.trim()
            val channel = channelText.toIntOrNull() ?: 0
            if (channelText.isNotEmpty() && channel !in 0..165) return "信道应为 0–165（0 表示自动）"
            if (channel != 0) {
                when (form.hotspotBand) {
                    CarPlayHotspotBand.GHZ_2_4 -> if (channel !in 1..13) return "2.4 GHz 信道应为 1–13（0 表示自动）"
                    CarPlayHotspotBand.GHZ_5 -> if (channel !in 36..165) return "5 GHz 信道应为 36–165（0 表示自动）"
                    CarPlayHotspotBand.AUTO -> Unit
                }
            }
        }
        return null
    }

    private fun SettingInfo.applyForm(form: SettingsForm): SettingInfo {
        // 自建热点不保存热点信息（下次连接重新创建）；复用/手填保存用户填写的 SSID 与密码。
        val reuse = form.hotspotMode == CarPlayHotspotMode.MANUAL
        return copy(
            bluetoothDeviceInfo = bluetoothDeviceInfo.copy(
                deviceName = form.deviceName.trim(),
                macAddress = form.bluetoothMac.trim().uppercase(),
            ),
            usbDeviceInfo = UsbDeviceInfo(
                vendorId = form.usbVendorId.trim().toIntOrNull() ?: 0,
                productId = form.usbProductId.trim().toIntOrNull() ?: 0,
                deviceName = form.usbDeviceName.trim(),
                serial = form.usbSerial.trim(),
            ),
            carPlayEngine = carPlayEngine.copy(
                transport = form.transport,
                hotspotMode = form.hotspotMode,
                hotspotSsid = if (reuse) form.hotspotSsid.trim() else "",
                hotspotPassword = if (reuse && form.hotspotSecurity != CarPlayHotspotSecurity.OPEN) form.hotspotPassword else "",
                hotspotBand = if (reuse) form.hotspotBand else CarPlayHotspotBand.AUTO,
                hotspotChannel = if (reuse) form.hotspotChannel.trim().toIntOrNull() ?: 0 else 0,
                hotspotSecurity = if (reuse) form.hotspotSecurity else CarPlayHotspotSecurity.WPA2,
                hotspotInterfaceName = if (reuse) form.hotspotInterfaceName.trim() else "",
                hotspotInterfaceCode = if (reuse) form.hotspotInterfaceCode.trim() else "",
            ),
        )
    }

    companion object {
        private val MAC_REGEX = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")
    }
}

/** 设置页 ViewModel 工厂（由 [com.xiezhicheng.carplay.app.SettingsActivity] 使用）。 */
class SettingsViewModelFactory(
    private val settingsRepository: SettingsRepository,
    private val carSystemFlow: Flow<CarSystemInfo>,
    private val themeOverride: ThemeMode? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        SettingsViewModel(settingsRepository, carSystemFlow, themeOverride) as T
}
