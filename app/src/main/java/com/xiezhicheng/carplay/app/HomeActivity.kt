package com.xiezhicheng.carplay.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiezhicheng.carplay.core.view.design.CarPlayGeelyTheme
import com.xiezhicheng.carplay.core.view.home.HomeActions
import com.xiezhicheng.carplay.core.view.home.HomeScreen
import com.xiezhicheng.carplay.core.vm.home.HomeViewModel
import com.xiezhicheng.carplay.core.vm.home.HomeViewModelFactory
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 首页宿主：只做三件事——装配数据/ViewModel、驱动主题、实现 [HomeActions] 回调。
 *
 * 所有布局与状态在 `core/view/home`，方便单测与 Compose 预览；协议/设置入口尚未接入，
 * 先用 Toast 占位，后续替换为真实的 CarPlay 会话与设置页。
 */
class HomeActivity : ComponentActivity(), HomeActions {

    private val mediaAccessFlow = MutableStateFlow(false)

    /** 连接成功后自动进入投屏页只触发一次；断开后允许下一次连接再次自动进入。 */
    private var projectionAutoOpened = false


    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    /** 无线 CarPlay 所需运行时权限（蓝牙 + 附近设备 + 定位）。 */
    private val wirelessPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.all { it }) {
                continueWirelessConnect()
            } else {
                toast("需要蓝牙/附近设备/定位权限才能无线连接")
            }
        }

    private val bluetoothEnableLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            continueWirelessConnect()
        }

    private val discoverableLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            toast("配对完成后请再次点击「连接」")
        }

    private val container: AppContainer
        get() = (application as CarPlayGeelyApp).container

    private val carSystem get() = container.carSystem

    private val viewModel: HomeViewModel by viewModels {
        HomeViewModelFactory(
            carSystemFlow = carSystem.carSystemInfo,
            settingsRepository = container.settings,
            actions = this,
            mediaAccessFlow = mediaAccessFlow,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        com.xiezhicheng.carplay.core.data.demo.DemoCarData.enabled =
            intent?.getBooleanExtra("demo", debuggable) ?: debuggable
        mediaAccessFlow.value = carSystem.hasMediaSessionAccess()
        requestLocationPermissionIfNeeded()

        // 连接建立后自动进入投屏页；断开后重置标志，便于下次连接再次自动进入。
        lifecycleScope.launch {
            carSystem.carPlayStatus.collect { status ->
                if (status.connected && !projectionAutoOpened) {
                    projectionAutoOpened = true
                    openProjection()
                } else if (!status.connected) {
                    projectionAutoOpened = false
                }
            }
        }
        // 调试入口：无 iPhone 时验证投屏页布局（adb shell am start ... --ez openProjection true）。
        if (intent?.getBooleanExtra("openProjection", false) == true) {
            projectionAutoOpened = true
            openProjection()
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val runStatus by carSystem.carPlayStatus.collectAsStateWithLifecycle()
            LaunchedEffect(runStatus.message) {
                runStatus.message?.let { toast(it) }
            }
            val themeMode = state.status.themeMode
            val dark = when (themeMode) {
                com.xiezhicheng.carplay.core.model.ThemeMode.DARK -> true
                com.xiezhicheng.carplay.core.model.ThemeMode.LIGHT -> false
                com.xiezhicheng.carplay.core.model.ThemeMode.AUTO -> state.status.autoNight
            }
            CarPlayGeelyTheme(themeMode = themeMode, autoDark = state.status.autoNight) {
                HomeScreen(
                    state = state,
                    actions = this@HomeActivity,
                    onToggleTheme = { viewModel.toggleTheme(currentlyDark = dark) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        carSystem.start()
    }

    private fun openProjection() {
        startActivity(Intent(this, CarPlayProjectionActivity::class.java))
    }

    override fun onOpenProjection() {
        projectionAutoOpened = true
        openProjection()
    }

    override fun onStop() {
        carSystem.stop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // 用户可能刚在系统设置里授予“通知使用权”，回到页面时补一次
        mediaAccessFlow.value = carSystem.hasMediaSessionAccess()
        carSystem.refreshMediaSessions()
    }

    // region HomeActions

    override fun onConnect() {
        lifecycleScope.launch {
            val engine = runCatching { container.settings.settingInfoFlow.first().carPlayEngine }.getOrNull()
            if (engine?.transport == CarPlayTransportMode.WIRELESS) {
                startWirelessConnect()
            } else {
                carSystem.connectCarPlay()
            }
        }
    }

    // region 无线 CarPlay 前置检查（权限 → 蓝牙开启 → iPhone 已配对）

    private fun startWirelessConnect() {
        val missing = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!granted(Manifest.permission.BLUETOOTH_CONNECT)) missing += Manifest.permission.BLUETOOTH_CONNECT
            if (!granted(Manifest.permission.BLUETOOTH_ADVERTISE)) missing += Manifest.permission.BLUETOOTH_ADVERTISE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!granted(Manifest.permission.NEARBY_WIFI_DEVICES)) missing += Manifest.permission.NEARBY_WIFI_DEVICES
        }
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) missing += Manifest.permission.ACCESS_FINE_LOCATION
        if (!granted(Manifest.permission.ACCESS_COARSE_LOCATION)) missing += Manifest.permission.ACCESS_COARSE_LOCATION
        if (missing.isNotEmpty()) {
            wirelessPermissionLauncher.launch(missing.toTypedArray())
            return
        }
        continueWirelessConnect()
    }

    private fun continueWirelessConnect() {
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            toast("此设备不支持蓝牙，无法无线连接")
            return
        }
        if (!adapter.isEnabled) {
            runCatching {
                bluetoothEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }.onFailure {
                toast("请先打开系统蓝牙")
                openBluetoothSettings()
            }
            return
        }
        val bondedIphones = bondedIphones(adapter)
        if (bondedIphones.isEmpty()) {
            guideBluetoothPairing(adapter)
            return
        }
        carSystem.connectCarPlay()
    }

    @SuppressLint("MissingPermission")
    private fun bondedIphones(adapter: BluetoothAdapter): List<String> {
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        return bonded
            .filter { it.bluetoothClass?.deviceClass == BluetoothClass.Device.PHONE_SMART }
            .mapNotNull { runCatching { it.address }.getOrNull() }
    }

    /** 还没有已配对 iPhone：开启 2 分钟可被发现并引导去系统蓝牙配对（iPhone 主动配对需要本机可被发现）。 */
    private fun guideBluetoothPairing(adapter: BluetoothAdapter) {
        toast("请先在系统蓝牙里与 iPhone 配对：已开启 2 分钟可被发现，在 iPhone 蓝牙中搜索这台手机并配对，完成后返回点「连接」")
        val discoverable = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                discoverableLauncher.launch(discoverable)
            } else {
                @Suppress("DEPRECATION")
                startActivity(discoverable)
            }
        }.onFailure {
            openBluetoothSettings()
        }
        // 同时打开系统蓝牙设置，方便确认配对结果
        runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    }

    private fun openBluetoothSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    // endregion

    override fun onOpenSettings() {
        toast("设置页开发中")
    }

    override fun onOpenMediaAccessSettings() {
        carSystem.openMediaSessionAccessSettings()
    }

    override fun onDisconnect() {
        carSystem.disconnectCarPlay()
    }

    override fun onPlayPause() {
        carSystem.togglePlayPause()
    }

    override fun onSkipNext() {
        carSystem.skipNext()
    }

    override fun onSkipPrevious() {
        carSystem.skipPrevious()
    }

    override fun onSeekTo(positionMs: Long) {
        carSystem.seekTo(positionMs)
    }

    override fun onVolumeChange(percent: Int) {
        carSystem.setMediaVolume(percent)
    }

    override fun onCall() {
        toast("电话功能接入中")
    }

    override fun onSiri() {
        toast("Siri 接入中")
    }

    // endregion

    /** 地理编码/天气需要定位权限；未授权时弹系统授权框。 */
    private fun requestLocationPermissionIfNeeded() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) return
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    /** 车机首页全屏显示（隐藏状态栏/导航栏），由界面自己绘制时间与状态。 */
    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }
}
