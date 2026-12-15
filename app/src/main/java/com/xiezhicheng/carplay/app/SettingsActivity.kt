package com.xiezhicheng.carplay.app

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.xiezhicheng.carplay.core.model.ConnectedDevice
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.view.design.CarPlayGeelyTheme
import com.xiezhicheng.carplay.core.view.settings.PairedDeviceUi
import com.xiezhicheng.carplay.core.view.settings.SettingsCallbacks
import com.xiezhicheng.carplay.core.view.settings.SettingsScreen
import com.xiezhicheng.carplay.core.vm.settings.SettingsViewModel
import com.xiezhicheng.carplay.core.vm.settings.SettingsViewModelFactory
import kotlinx.coroutines.launch

/**
 * 设置页宿主：只负责窗口/系统栏、页面跳转与连接动作；页面 UI 在 `core/view/settings`，
 * 状态与保存逻辑在 `core/vm/settings`。
 *
 * - 保留系统状态栏/导航栏：透明系统栏 + 内容按 safeDrawing 避让，图标颜色跟随当前主题（亮色用深色图标）。
 * - 主题与首页一致：跟随 `themeMode` / 日出日落 `autoNight`。
 */
class SettingsActivity : ComponentActivity() {

    companion object {
        /** 首页当前会话的手动主题覆盖（ThemeMode.name）；带过来让设置页与首页风格一致（不持久化）。 */
        const val EXTRA_THEME_OVERRIDE = "theme_override"
    }

    private val container: AppContainer
        get() = (application as CarPlayGeelyApp).container

    private val viewModel: SettingsViewModel by viewModels {
        SettingsViewModelFactory(
            settingsRepository = container.settings,
            carSystemFlow = container.carSystem.carSystemInfo,
            carPlayStatusFlow = container.carSystem.carPlayStatus,
            themeOverride = intent.getStringExtra(EXTRA_THEME_OVERRIDE)?.let { name ->
                runCatching { ThemeMode.valueOf(name) }.getOrNull()
            },
        )
    }

    // 注意：必须 lazy——在构造函数里访问 `viewModel` 会在 Activity attach 之前触发 ViewModel 创建而崩溃。
    private val callbacks: SettingsCallbacks by lazy {
        SettingsCallbacks(
            onBack = { finish() },
            onDisconnect = {
                lifecycleScope.launch { runCatching { container.carSystem.disconnectCarPlay() } }
            },
            onConnectDevice = { device ->
                // 强制连接：忽略「自动重连」开关；由首页完成断开当前会话/连接/跳转投屏。
                startActivity(DeviceConnectionContract.actionIntent(this, device.toConnectedDevice(), force = true))
            },
            onRemoveDevice = viewModel::onRemoveDevice,
            onMoveDevice = viewModel::onMoveDevice,
            onToggleAutoReconnect = viewModel::onToggleAutoReconnect,
            onAddDevice = {
                // 回到首页并打开连接向导（选择手机 → 确认热点信息）。
                startActivity(
                    Intent(this, HomeActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        .putExtra("openWizard", true),
                )
                finish()
            },
            onTransportChange = viewModel::onTransportChange,
            onHotspotBandChange = viewModel::onHotspotBandChange,
            onAutoStartChange = viewModel::onAutoStartChange,
            onDisplayModeChange = viewModel::onDisplayModeChange,
            onDrivingPositionChange = viewModel::onDrivingPositionChange,
            onEchoCancellationChange = viewModel::onEchoCancellationChange,
            onFormChange = viewModel::onFormChange,
            onSave = viewModel::save,
            onReset = viewModel::onReset,
            onRefreshProbe = viewModel::refreshProbe,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val dark = when (state.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.AUTO -> state.autoNight
            }
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (dark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                )
            }
            CarPlayGeelyTheme(themeMode = state.themeMode, autoDark = state.autoNight) {
                SettingsScreen(state = state, callbacks = callbacks)
            }
        }
    }
}

private fun PairedDeviceUi.toConnectedDevice(): ConnectedDevice = ConnectedDevice(
    transport = transport,
    bluetoothAddress = bluetoothMac,
    bluetoothName = deviceName,
    usbVendorId = usbVendorId,
    usbProductId = usbProductId,
    usbDeviceName = usbDeviceName,
    usbSerial = usbSerial,
)
