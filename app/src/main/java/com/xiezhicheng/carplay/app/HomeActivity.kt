package com.xiezhicheng.carplay.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiezhicheng.carplay.core.view.design.CarPlayGeelyTheme
import com.xiezhicheng.carplay.core.view.home.HomeActions
import com.xiezhicheng.carplay.core.view.home.HomeScreen
import com.xiezhicheng.carplay.core.vm.home.HomeViewModel
import com.xiezhicheng.carplay.core.vm.home.HomeViewModelFactory
import com.xiezhicheng.carplay.core.model.BluetoothConnectState
import com.xiezhicheng.carplay.core.model.BluetoothDeviceInfo
import com.xiezhicheng.carplay.core.model.CarPlayEngineSettings
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.SettingInfo
import com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry
import com.xiezhicheng.carplay.core.model.pickConnectedHistoryDevice
import com.xiezhicheng.carplay.core.model.toConnectionHistoryEntry
import com.xiezhicheng.carplay.core.model.toEngineConfig
import com.xiezhicheng.carplay.core.model.UsbDeviceInfo
import com.xiezhicheng.carplay.core.data.system.AppCarPlayHotspot
import com.xiezhicheng.carplay.core.data.system.AppHotspotProbe
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectionPlan
import com.xiezhicheng.carplay.core.model.ConnectedDevice
import com.xiezhicheng.carplay.core.model.ConnectedDeviceHistory
import com.xiezhicheng.carplay.core.model.forgetSavedDevice
import com.xiezhicheng.carplay.core.model.isAutoReconnectEnabled
import com.xiezhicheng.carplay.core.data.system.ApInterfaceInfo
import kotlinx.coroutines.withTimeoutOrNull
import com.shilapi.xcertplay.orchestration.ManualHotspotBand
import com.shilapi.xcertplay.orchestration.ManualHotspotSecurity
import com.xiezhicheng.carplay.core.view.home.ConnectWizardCallbacks
import com.xiezhicheng.carplay.core.view.home.ConnectWizardDevice
import com.xiezhicheng.carplay.core.view.home.ConnectWizardUi
import com.xiezhicheng.carplay.core.view.home.ForgetDeviceCallbacks
import com.xiezhicheng.carplay.core.view.home.ForgetDeviceUi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    /** 连接向导（弹窗）状态；null 表示不显示。 */
    private var wizard by mutableStateOf<ConnectWizardUi?>(null)

    /** 复用失败确认弹窗状态；null 表示不显示。 */
    private var forgetDialog by mutableStateOf<ForgetDeviceUi?>(null)

    /** 本次连接若为自动复用上次配置，记录用于失败时的「忘记设备」确认。 */
    private var reuseAttempt: ForgetDeviceUi? = null

    /** 回滚配置的异步任务；确认「忘记设备」前先等它落盘，避免旧配置覆盖清空结果。 */
    private var rollbackJob: Job? = null

    /** 设备接入事件（蓝牙 ACL / Apple USB）待处理；由 onNewIntent/onResume 触发。 */
    private var pendingConnectedDevice: ConnectedDevice? = null

    /** 自动接入去重：同一设备短时间内重复事件只处理一次（Receiver + Activity 可能各收到一次）。 */
    private var lastAutoConnectKey: String? = null
    private var lastAutoConnectAtMs = 0L

    /** 本次设备接入是否强制连接（设置页「连接」/自动启动）：为 true 时忽略「自动重连」开关。 */
    private var pendingForceConnect = false

    /** 首次 onResume 是否已尝试「自动启动 CarPlay」。 */
    private var autoStartAttempted = false

    /** 设置页「+ 添加新设备」请求：首页恢复时打开连接向导。 */
    private var pendingOpenWizard = false

    private val forgetCallbacks = ForgetDeviceCallbacks(
        onConfirm = { confirmForgetDevice() },
        onCancel = { forgetDialog = null },
    )

    private val wizardCallbacks = ConnectWizardCallbacks(
        onSelect = { device -> wizard = wizard?.copy(selectedAddress = device.address) },
        onNext = { wizard = wizard?.copy(step = 1) },
        onBack = { wizard = wizard?.copy(step = 0) },
        onSsidChange = { value -> wizard = wizard?.copy(ssid = value) },
        onPasswordChange = { value -> wizard = wizard?.copy(password = value) },
        onBandChange = { value -> wizard = wizard?.copy(band = value) },
        onInterfaceNameChange = { value -> wizard = wizard?.copy(interfaceName = value) },
        onInterfaceCodeChange = { value -> wizard = wizard?.copy(interfaceCode = value) },
        onConfirm = { confirmWizard() },
        onCancel = { wizard = null },
    )


    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            // 首次授权后，之前因缺权限而挂起的设备接入事件可以继续处理。
            processPendingConnectedDevice()
        }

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

    /** 待生效配置：连接成功前先写入 DataStore 供协议栈读取；失败时回滚，成功后才保留。 */
    private var pendingPrevious: PendingConfig? = null
    private var pendingTarget: PendingConfig? = null
    private var pendingActive = false

    /** 本次会话是否曾经连上过（用于断开时把最后断开 CarPlay 的设备置顶到设置页最前）。 */
    private var wasConnected = false

    /** 最近一次成功连接的设备键（`bt:<MAC>` / `usb:...`），断开时据此置顶历史。 */
    private var lastSessionDeviceKey: String? = null

    private data class PendingConfig(
        val engine: CarPlayEngineSettings,
        val bluetooth: BluetoothDeviceInfo,
        val usb: UsbDeviceInfo,
    )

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
        // 设备接入拉起首页：记录本次接入的设备，onResume 时判断是否历史设备并自动连接。
        pendingConnectedDevice = DeviceConnectionContract.fromIntent(intent)
        pendingForceConnect = DeviceConnectionContract.isForce(intent)
        pendingOpenWizard = intent?.getBooleanExtra("openWizard", false) == true
        autoStartAttempted = savedInstanceState != null

        // 连接建立后自动进入投屏页；断开后重置标志，便于下次连接再次自动进入。
        // 同时负责“仅成功后保存配置”：connected 提交，error 回滚到连接前的配置。
        lifecycleScope.launch {
            carSystem.carPlayStatus.collect { status ->
                if (status.connected) {
                    wasConnected = true
                    commitPendingConfig()
                    reuseAttempt = null
                    // 连上 CarPlay 后首页也要持有音频焦点：车机才会把音源切到 CarPlay。
                    // 投屏页可见时 CarPlayProjectionActivity.onRequestAudioFocus 也会再请求一次（幂等）。
                    carSystem.requestProjectionAudioFocus()
                } else {
                    if (wasConnected) {
                        // 会话结束（断开/失败）：把最后断开 CarPlay 的手机置顶到设置页「已配对设备」最前。
                        wasConnected = false
                        val key = lastSessionDeviceKey
                        lastSessionDeviceKey = null
                        if (key != null) {
                            lifecycleScope.launch {
                                runCatching { container.settings.promoteHistoryDevice(key) }
                            }
                        }
                    }
                    if (status.error) {
                        rollbackPendingConfig()
                        val failedReuse = reuseAttempt
                        reuseAttempt = null
                        if (failedReuse != null) {
                            // 自动复用上次配置失败：回退到「从头开始/忘记该设备」，先弹窗让用户确认。
                            forgetDialog = failedReuse
                        }
                    }
                }
                if (status.connected && !projectionAutoOpened) {
                    projectionAutoOpened = true
                    openProjection()
                } else if (!status.connected && !status.connecting) {
                    // 只有真正结束连接（断开/失败）才允许下次连接再次自动进入投屏页；
                    // 连接中 connected=false 不能重置，否则 RunningWireless 到达时会重复打开一次投屏页。
                    projectionAutoOpened = false
                }
            }
        }
        // 调试入口：无 iPhone 时验证投屏页布局（adb shell am start ... --ez openProjection true）。
        if (intent?.getBooleanExtra("openProjection", false) == true) {
            projectionAutoOpened = true
            openProjection()
        }
        // 调试入口：注入/清空历史连接记录样例，用于预览设置页「历史连接记录」列表
        // （adb shell am start ... --ez seedHistory true / --ez clearHistory true）。
        if (intent?.getBooleanExtra("seedHistory", false) == true) {
            lifecycleScope.launch {
                container.settings.saveConnectionHistory(
                    com.xiezhicheng.carplay.core.data.demo.DebugSeed.sampleHistory(),
                )
            }
        }
        if (intent?.getBooleanExtra("clearHistory", false) == true) {
            lifecycleScope.launch {
                container.settings.saveConnectionHistory(emptyList())
            }
        }
        // 调试入口：预览「忘记设备」确认弹窗（adb shell am start ... --ez showForget true）。
        if (intent?.getBooleanExtra("showForget", false) == true) {
            forgetDialog = ForgetDeviceUi(
                deviceName = "xiezciPhone",
                hotspotSsid = "CarPlay-Geely",
                mode = "MANUAL",
                message = "复用本机热点「CarPlay-Geely」连接失败",
            )
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val runStatus by carSystem.carPlayStatus.collectAsStateWithLifecycle()
            // 连接过程中的阶段文案已显示在连接页，不再用 Toast 重复；只在结束/失败/断开时提示。
            LaunchedEffect(runStatus.message, runStatus.connecting) {
                if (!runStatus.connecting) runStatus.message?.let { toast(it) }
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
                    wizard = wizard,
                    wizardCallbacks = wizardCallbacks,
                    forgetDialog = forgetDialog,
                    forgetCallbacks = forgetCallbacks,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        carSystem.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == DeviceConnectionContract.ACTION_DEVICE_CONNECTED) {
            pendingConnectedDevice = DeviceConnectionContract.fromIntent(intent)
            pendingForceConnect = DeviceConnectionContract.isForce(intent)
            processPendingConnectedDevice()
        }
        if (intent.getBooleanExtra("openWizard", false)) {
            pendingOpenWizard = true
        }
    }

    /**
     * 处理设备接入：新设备只展示首页；历史已连接设备则自动开始连接并进入 CarPlay 页（展示 loading/进度）。
     * 正在连接或已连接时忽略新的接入事件，避免打断会话。
     */
    private fun processPendingConnectedDevice() {
        val device = pendingConnectedDevice ?: return
        pendingConnectedDevice = null
        val force = pendingForceConnect
        pendingForceConnect = false
        val now = SystemClock.elapsedRealtime()
        if (!force && device.eventKey == lastAutoConnectKey && now - lastAutoConnectAtMs < 2_500L) return
        lastAutoConnectKey = device.eventKey
        lastAutoConnectAtMs = now
        lifecycleScope.launch {
            val status = carSystem.carPlayStatus.value
            if (status.connected || status.connecting) {
                if (!force) return@launch
                // 用户明确在设置页点了另一台设备的「连接」：先断开当前会话，再连接新设备。
                runCatching { carSystem.disconnectCarPlay() }
                withTimeoutOrNull(6_000L) {
                    carSystem.carPlayStatus.first { !it.connected && !it.connecting }
                }
            }
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull() ?: return@launch
            if (!ConnectedDeviceHistory.isHistorical(device, info.connectionHistory, info)) {
                // 新设备（未在历史记录里）：只拉起首页，不自动连接（设置页强制连接时也需是历史设备）。
                return@launch
            }
            val entry = when (device.transport) {
                CarPlayTransportMode.WIRELESS -> info.connectionHistory.firstOrNull {
                    it.transport == CarPlayTransportMode.WIRELESS &&
                        it.bluetoothMac.trim().equals(device.bluetoothAddress.trim(), ignoreCase = true)
                }

                CarPlayTransportMode.WIRED -> info.connectionHistory.firstOrNull {
                    it.transport == CarPlayTransportMode.WIRED &&
                        it.usbVendorId == device.usbVendorId && it.usbProductId == device.usbProductId &&
                        (device.usbSerial.isBlank() || it.usbSerial.isBlank() || it.usbSerial == device.usbSerial)
                }
            }
            if (entry != null && !force && !info.isAutoReconnectEnabled(entry)) {
                // 该设备的「自动重连」已关闭：设备接入只拉起首页，不自动连接。
                return@launch
            }
            when (device.transport) {
                CarPlayTransportMode.WIRED -> {
                    val usb = UsbDeviceInfo(
                        vendorId = device.usbVendorId,
                        productId = device.usbProductId,
                        deviceName = device.usbDeviceName,
                        serial = device.usbSerial,
                    )
                    beginConnect(
                        info = info,
                        engine = info.carPlayEngine.copy(transport = CarPlayTransportMode.WIRED),
                        btDevice = null,
                        usbDevice = usb,
                    )
                }

                CarPlayTransportMode.WIRELESS -> {
                    if (wirelessPermissionMissing().isNotEmpty()) return@launch
                    val adapter = getSystemService(BluetoothManager::class.java)?.adapter ?: return@launch
                    if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return@launch
                    val btDevice = bondedPhones(adapter)
                        .firstOrNull { it.address.equals(device.bluetoothAddress, ignoreCase = true) }
                        ?: return@launch
                    val existingAp = withContext(Dispatchers.IO) { AppHotspotProbe.probe() }
                    val plan = ConnectionPlan.auto(
                        info.carPlayEngine.copy(
                            transport = CarPlayTransportMode.WIRELESS,
                            hotspotBand = info.preferredHotspotBand,
                        ),
                        existingAp?.name,
                    )
                    beginConnect(
                        info = info,
                        engine = plan.engine,
                        btDevice = btDevice,
                    )
                }
            }
        }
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
        processPendingConnectedDevice()
        if (pendingOpenWizard) {
            pendingOpenWizard = false
            openAddDeviceWizard()
        }
        maybeAutoStartCarPlay()
    }

    /**
     * 自动启动 CarPlay：Activity 首次 onResume 且没有设备接入事件时，按设置自动连接历史最近一次设备。
     * 有线仅在对应 Apple USB 设备已插入时才自动连接；断开后不再自动重连（用户可手动连接）。
     */
    private fun maybeAutoStartCarPlay() {
        if (autoStartAttempted) return
        autoStartAttempted = true
        if (pendingConnectedDevice != null) return
        val status = carSystem.carPlayStatus.value
        if (status.connected || status.connecting) return
        lifecycleScope.launch {
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull() ?: return@launch
            if (!info.autoStartCarPlay) return@launch
            val history = info.connectionHistory
            val first = history.firstOrNull() ?: return@launch
            val entry = if (first.transport == CarPlayTransportMode.WIRED) {
                first
            } else {
                // 无线：按设置页「已配对设备」顺序，取第一台当前已连上本机蓝牙的历史设备。
                val adapter = getSystemService(BluetoothManager::class.java)?.adapter
                val connectedMacs = if (adapter == null) {
                    emptySet()
                } else {
                    bondedPhones(adapter).filter { isPhoneConnected(adapter, it) }.map { it.address }.toSet()
                }
                pickConnectedHistoryDevice(history, connectedMacs) ?: return@launch
            }
            if (entry.transport == CarPlayTransportMode.WIRED) {
                val attached = appleIphoneUsbDevices().any {
                    it.vendorId == entry.usbVendorId && it.productId == entry.usbProductId
                }
                if (!attached) return@launch
            } else {
                // 无线自动连接要求目标设备当前已连上本机蓝牙；否则会停在「等待 iPhone 蓝牙连接」页，
                // 用户看到的就是卡在连接中。没有蓝牙连接时留在首页，等用户主动连接或设备接入广播触发。
                val adapter = getSystemService(BluetoothManager::class.java)?.adapter ?: return@launch
                val address = entry.bluetoothMac
                if (address.isBlank()) return@launch
                val btDevice = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return@launch
                if (!isPhoneConnected(adapter, btDevice)) return@launch
            }
            val device = ConnectedDevice(
                transport = entry.transport,
                bluetoothAddress = entry.bluetoothMac,
                bluetoothName = entry.deviceName,
                usbVendorId = entry.usbVendorId,
                usbProductId = entry.usbProductId,
                usbDeviceName = entry.usbDeviceName,
                usbSerial = entry.usbSerial,
            )
            if (device.isBlank) return@launch
            pendingConnectedDevice = device
            pendingForceConnect = true
            processPendingConnectedDevice()
        }
    }

    // region HomeActions

    /** Apple 的 USB 厂商 ID；只有 Apple 设备才视为 iPhone（排除行车记录仪等其他 USB 设备）。 */
    private val appleUsbVendorId = 0x05AC

    override fun onConnect() {
        lifecycleScope.launch {
            wizard = null
            forgetDialog = null
            reuseAttempt = null
            if (pendingActive) rollbackPendingConfig()
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull()
            val preferred = info?.carPlayEngine?.transport ?: CarPlayTransportMode.WIRELESS
            // 连接方式偏好：USB 有线连接时只认 Apple USB；未插线给出提示，不悄悄改成无线。
            if (preferred == CarPlayTransportMode.WIRED) {
                val iphone = appleIphoneUsbDevices().firstOrNull()
                if (iphone == null || info == null) {
                    toast("未检测到 USB 连接的 iPhone；请插入数据线，或在设置中切换为「无线 CarPlay」")
                    return@launch
                }
                val usb = UsbDeviceInfo(
                    vendorId = iphone.vendorId,
                    productId = iphone.productId,
                    deviceName = runCatching { iphone.productName }.getOrNull().orEmpty(),
                    serial = runCatching { iphone.serialNumber }.getOrNull().orEmpty(),
                )
                toast("检测到 iPhone USB，使用 USB 通道连接")
                beginConnect(
                    info = info,
                    engine = info.carPlayEngine.copy(transport = CarPlayTransportMode.WIRED),
                    btDevice = null,
                    usbDevice = usb,
                )
                return@launch
            }
            // 无线 CarPlay：探测本机热点，复用或自建；否则向导 + 手动配置兜底。
            startWirelessConnect()
        }
    }

    private fun appleIphoneUsbDevices(): List<UsbDevice> =
        runCatching {
            getSystemService(UsbManager::class.java)?.deviceList?.values
                ?.filter { it.vendorId == appleUsbVendorId }
                ?: emptyList()
        }.getOrDefault(emptyList())

    // region 无线 CarPlay 前置检查（权限 → 蓝牙开启 → 热点探测 → 上次手机/向导）

    /** 无线 CarPlay 所需运行时权限里尚未授予的部分。 */
    private fun wirelessPermissionMissing(): List<String> {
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
        return missing
    }

    private fun startWirelessConnect() {
        val missing = wirelessPermissionMissing()
        if (missing.isNotEmpty()) {
            wirelessPermissionLauncher.launch(missing.toTypedArray())
            return
        }
        continueWirelessConnect()
    }

    private fun continueWirelessConnect() {
        lifecycleScope.launch {
            val adapter = getSystemService(BluetoothManager::class.java)?.adapter
            if (adapter == null) {
                toast("此设备不支持蓝牙，无法无线连接")
                return@launch
            }
            if (!adapter.isEnabled) {
                runCatching {
                    bluetoothEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                }.onFailure {
                    toast("请先打开系统蓝牙")
                    openBluetoothSettings()
                }
                return@launch
            }
            val phones = bondedPhones(adapter)
            if (phones.isEmpty()) {
                guideBluetoothPairing(adapter)
                return@launch
            }
            val connected = phones.filter { isPhoneConnected(adapter, it) }
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull()
            val engine = (info?.carPlayEngine ?: CarPlayEngineSettings.Default)
                .copy(transport = CarPlayTransportMode.WIRELESS)
            val bandPreference = info?.preferredHotspotBand ?: CarPlayHotspotBand.GHZ_5
            val lastMac = info?.bluetoothDeviceInfo?.macAddress.orEmpty()
            val last = phones.firstOrNull { it.address == lastMac }
            val connectedLast = last != null && connected.any { it.address == last.address }

            // 第二步：探测本机是否存在开启中的热点（AP 网卡）。
            // 自建热点：不保存/不读取热点信息，每次都重新创建；
            // 复用本机热点 / 用户手填：使用上次成功保存的 SSID 与密码（系统不允许读取他人热点密码）。
            val existingAp = withContext(Dispatchers.IO) { AppHotspotProbe.probe() }

            // (a) 蓝牙已连接的手机中存在历史设备：按设置页「已配对设备」顺序选第一台直接连接，
            // 不再弹出「选择手机 / 确认热点信息」向导；用该历史快照里的热点配置决定复用还是自建。
            val pickedEntry = pickConnectedHistoryDevice(
                info?.connectionHistory.orEmpty(),
                connected.map { it.address }.toSet(),
            )
            val directDevice = pickedEntry?.let { entry ->
                phones.firstOrNull { it.address.equals(entry.bluetoothMac, ignoreCase = true) }
            } ?: last?.takeIf { connectedLast }
            if (directDevice != null) {
                val engineForDevice = pickedEntry?.toEngineConfig(engine) ?: engine
                val plan = ConnectionPlan.auto(engineForDevice, existingAp?.name)
                val name = displayName(directDevice)
                val reusedSsid = plan.reusedSsid
                if (reusedSsid != null) {
                    toast("复用本机热点「$reusedSsid」，使用上次连接的手机「$name」")
                    beginConnect(
                        info = info ?: SettingInfo.Empty,
                        engine = plan.engine,
                        btDevice = directDevice,
                        reuse = ForgetDeviceUi(
                            deviceName = name,
                            hotspotSsid = reusedSsid,
                            mode = "MANUAL",
                            message = "复用本机热点「$reusedSsid」连接失败",
                        ),
                    )
                } else {
                    toast("使用上次连接的手机「$name」，车机将重新创建自建热点")
                    beginConnect(
                        info = info ?: SettingInfo.Empty,
                        engine = plan.engine,
                        btDevice = directDevice,
                        reuse = ForgetDeviceUi(
                            deviceName = name,
                            hotspotSsid = "",
                            mode = "LOCAL_ONLY",
                            message = "使用上次连接的手机「$name」并自建热点失败",
                        ),
                    )
                }
                return@launch
            }

            // (b) 没有已连蓝牙的历史设备：从头走连接向导：选手机 → 确认热点信息（复用/自建/手动配置兜底）。
            wizard = buildConnectWizard(existingAp, phones, connected, last, engine, bandPreference)
        }
    }

    /** 构造「选择手机 → 确认热点信息」向导（连接流程与设置页「+ 添加新设备」共用）。 */
    private fun buildConnectWizard(
        existingAp: ApInterfaceInfo?,
        phones: List<BluetoothDevice>,
        connected: List<BluetoothDevice>,
        last: BluetoothDevice?,
        engine: CarPlayEngineSettings,
        bandPreference: CarPlayHotspotBand,
    ): ConnectWizardUi {
        val noAp = existingAp == null
        val note = if (noAp) {
            "未检测到本机热点（无 AP 网卡/热点未开启）：车机将自建热点（LocalOnlyHotspot），每次连接由系统重新创建，实际名称/密码以系统启动后为准，无需填写。"
        } else {
            "检测到本机热点 AP 网卡 ${existingAp.name}（${existingAp.hostAddress}）：将复用该热点；系统不允许读取热点密码，请核对/填写上次保存的 SSID 与密码（可修改，成功后记住）。"
        }
        return ConnectWizardUi(
            step = 0,
            devices = phones.map { device ->
                ConnectWizardDevice(
                    address = device.address,
                    name = displayName(device),
                    connected = connected.any { it.address == device.address },
                )
            },
            selectedAddress = last?.address,
            ssid = when {
                noAp -> ""
                else -> engine.hotspotSsid.ifBlank { ConnectionPlan.DEFAULT_HOTSPOT_SSID }
            },
            password = when {
                noAp -> ""
                else -> engine.hotspotPassword
            },
            band = when (if (noAp) bandPreference else engine.hotspotBand) {
                CarPlayHotspotBand.GHZ_2_4 -> 1
                CarPlayHotspotBand.GHZ_5 -> 2
                else -> 0
            },
            connectedCount = connected.size,
            mode = if (noAp) "LOCAL_ONLY" else "MANUAL",
            interfaceName = existingAp?.name.orEmpty(),
            interfaceCode = engine.hotspotInterfaceCode,
            note = note,
        )
    }

    /** 设置页「+ 添加新设备」：重新探测后打开连接向导（从步骤 1 开始选择手机）。 */
    private fun openAddDeviceWizard() {
        lifecycleScope.launch {
            val adapter = getSystemService(BluetoothManager::class.java)?.adapter
            if (adapter == null || !runCatching { adapter.isEnabled }.getOrDefault(false)) {
                toast("请先打开系统蓝牙")
                return@launch
            }
            val phones = bondedPhones(adapter)
            if (phones.isEmpty()) {
                guideBluetoothPairing(adapter)
                return@launch
            }
            val connected = phones.filter { isPhoneConnected(adapter, it) }
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull()
            val engine = (info?.carPlayEngine ?: CarPlayEngineSettings.Default)
                .copy(transport = CarPlayTransportMode.WIRELESS)
            val bandPreference = info?.preferredHotspotBand ?: CarPlayHotspotBand.GHZ_5
            val last = phones.firstOrNull { it.address == info?.bluetoothDeviceInfo?.macAddress.orEmpty() }
            val existingAp = withContext(Dispatchers.IO) { AppHotspotProbe.probe() }
            wizard = buildConnectWizard(existingAp, phones, connected, last, engine, bandPreference)
        }
    }

    @SuppressLint("MissingPermission")
    private fun bondedPhones(adapter: BluetoothAdapter): List<BluetoothDevice> {
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        return bonded.filter { it.bluetoothClass?.deviceClass == BluetoothClass.Device.PHONE_SMART }
    }

    @SuppressLint("MissingPermission")
    private fun displayName(device: BluetoothDevice): String =
        runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "iPhone"

    /** 当前是否已连接：优先反射 isConnected，其次看 HEADSET/A2DP 代理的已连接设备。 */
    @SuppressLint("MissingPermission")
    private fun isPhoneConnected(adapter: BluetoothAdapter, device: BluetoothDevice): Boolean {
        runCatching {
            val method = BluetoothDevice::class.java.getMethod("isConnected")
            if (method.invoke(device) == true) return true
        }
        val manager = getSystemService(BluetoothManager::class.java)
        listOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP).forEach { profile ->
            val hit = runCatching {
                manager?.getConnectedDevices(profile)?.any { it.address == device.address } == true
            }.getOrDefault(false)
            if (hit) return true
        }
        return false
    }

    /** 向导第 2 步确认：按探测结果生成复用/自建/手动配置，然后连接。 */
    private fun confirmWizard() {
        val current = wizard ?: return
        val address = current.selectedAddress ?: return
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter ?: return
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return
        val manual = current.mode == "MANUAL"
        val ssid = current.ssid.trim()
        val password = current.password.trim()
        if (manual && ssid.isBlank()) {
            toast("请填写热点名称")
            return
        }
        if (password.isNotEmpty() && password.length !in 8..63) {
            toast("热点密码需为 8–63 位")
            return
        }
        val band = when (current.band) {
            1 -> CarPlayHotspotBand.GHZ_2_4
            2 -> CarPlayHotspotBand.GHZ_5
            else -> CarPlayHotspotBand.AUTO
        }
        lifecycleScope.launch {
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull() ?: return@launch
            wizard = null
            val engine = if (manual) {
                // 复用本机热点 / 用户手填：保存用户填写的 SSID、密码、频段与网卡，下次自动沿用。
                ConnectionPlan.manual(
                    engine = info.carPlayEngine.copy(transport = CarPlayTransportMode.WIRELESS),
                    ssid = ssid,
                    password = password,
                    band = band,
                    interfaceName = current.interfaceName,
                    interfaceCode = current.interfaceCode,
                )
            } else {
                // 自建热点：不保存热点名称/密码，每次连接由系统重新创建；频段使用设置页偏好。
                ConnectionPlan.selfBuild(
                    info.carPlayEngine.copy(
                        transport = CarPlayTransportMode.WIRELESS,
                        hotspotBand = info.preferredHotspotBand,
                    ),
                )
            }
            beginConnect(
                info = info,
                engine = engine,
                btDevice = device,
                // 向导里选择「复用本机热点」也属于复用上次/现有热点配置：失败时提示忘记该设备。
                reuse = if (manual) {
                    ForgetDeviceUi(
                        deviceName = displayName(device),
                        hotspotSsid = ssid,
                        mode = "MANUAL",
                        message = "复用本机热点「$ssid」连接失败",
                    )
                } else {
                    null
                },
            )
        }
    }

    /** 复用失败确认：删除无法复用的设备/热点/配对配置（从头开始），然后重新走连接探测。 */
    private fun confirmForgetDevice() {
        forgetDialog = null
        reuseAttempt = null
        lifecycleScope.launch {
            // 先等回滚落盘，避免旧配置在清空之后覆盖回来。
            runCatching { rollbackJob?.join() }
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull() ?: return@launch
            runCatching { container.settings.saveSettingInfo(info.forgetSavedDevice()) }
            onConnect()
        }
    }

    /** 先把待用配置写入 DataStore（协议栈读取），记录旧快照；连接成功才保留，失败/异常回滚。 */
    private fun beginConnect(
        info: SettingInfo,
        engine: CarPlayEngineSettings,
        btDevice: BluetoothDevice? = null,
        usbDevice: UsbDeviceInfo? = null,
        reuse: ForgetDeviceUi? = null,
    ) {
        reuseAttempt = reuse
        lifecycleScope.launch {
            val repo = container.settings
            val bt = btDevice?.let {
                BluetoothDeviceInfo(
                    macAddress = it.address,
                    deviceName = displayName(it),
                    connectState = BluetoothConnectState.CONNECTED,
                )
            } ?: info.bluetoothDeviceInfo
            val usb = usbDevice ?: info.usbDeviceInfo
            pendingPrevious = PendingConfig(info.carPlayEngine, info.bluetoothDeviceInfo, info.usbDeviceInfo)
            pendingTarget = PendingConfig(engine, bt, usb)
            pendingActive = true
            // 记录本次会话设备键（与 ConnectionHistoryEntry.deviceKey 一致），断开时据此置顶历史。
            lastSessionDeviceKey = when (engine.transport) {
                CarPlayTransportMode.WIRED -> ConnectionHistoryEntry(
                    transport = CarPlayTransportMode.WIRED,
                    usbVendorId = usb.vendorId,
                    usbProductId = usb.productId,
                    usbDeviceName = usb.deviceName,
                    usbSerial = usb.serial,
                ).deviceKey

                CarPlayTransportMode.WIRELESS -> bt?.macAddress
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "bt:${it.trim().uppercase()}" }
            }
            runCatching {
                repo.saveSettingInfo(info.copy(carPlayEngine = engine, bluetoothDeviceInfo = bt, usbDeviceInfo = usb))
            }
            // 立即进入 CarPlay 页展示连接 loading/进度；连接成功后页面自然切到画面。
            projectionAutoOpened = true
            openProjection()
            carSystem.connectCarPlay()
        }
    }

    /** 只有连接成功时才保留待用配置。 */
    private fun commitPendingConfig() {
        if (!pendingActive) return
        val target = pendingTarget ?: return
        pendingActive = false
        pendingPrevious = null
        pendingTarget = null
        lifecycleScope.launch {
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull() ?: return@launch
            runCatching {
                // 自建热点不落盘热点信息（下次重新创建）；复用/手填保存用户的 SSID/密码。
                val persisted = ConnectionPlan.forPersistence(target.engine)
                val historyEngine = engineWithActualHotspot(target.engine)
                val saved = info.copy(
                    carPlayEngine = persisted,
                    bluetoothDeviceInfo = target.bluetooth,
                    usbDeviceInfo = target.usb,
                )
                container.settings.saveSettingInfo(saved)
                // 历史记录保留本次实际使用的热点信息（自建热点为系统分配的实际 SSID/密码）；
                // 已有设备原位更新，保持用户在设置页调整的顺序（不把连接动作当成置顶）。
                container.settings.upsertConnectionHistory(
                    saved.copy(carPlayEngine = historyEngine).toConnectionHistoryEntry(),
                )
            }
        }
    }

    /** 生成本次连接的「实际热点」快照：仅用于历史记录；自建热点不写回 SettingInfo 供下次复用。 */
    private fun engineWithActualHotspot(engine: CarPlayEngineSettings): CarPlayEngineSettings {
        val actual = AppCarPlayHotspot.lastCredentials ?: return engine
        if (engine.transport != CarPlayTransportMode.WIRELESS) return engine
        if (engine.hotspotMode != CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT) return engine
        return engine.copy(
            hotspotSsid = actual.ssid,
            hotspotPassword = actual.passphrase,
            hotspotBand = when (actual.band) {
                ManualHotspotBand.AUTO -> CarPlayHotspotBand.AUTO
                ManualHotspotBand.GHZ_2_4 -> CarPlayHotspotBand.GHZ_2_4
                ManualHotspotBand.GHZ_5 -> CarPlayHotspotBand.GHZ_5
            },
            hotspotChannel = actual.channel,
            hotspotSecurity = when (actual.security) {
                ManualHotspotSecurity.OPEN -> CarPlayHotspotSecurity.OPEN
                ManualHotspotSecurity.WPA2 -> CarPlayHotspotSecurity.WPA2
                ManualHotspotSecurity.WPA3_TRANSITION -> CarPlayHotspotSecurity.WPA3_TRANSITION
                ManualHotspotSecurity.WPA3 -> CarPlayHotspotSecurity.WPA3
            },
        )
    }

    /** 连接失败/出错时回滚到连接前的配置快照。 */
    private fun rollbackPendingConfig() {
        if (!pendingActive) return
        val previous = pendingPrevious ?: return
        pendingActive = false
        pendingPrevious = null
        pendingTarget = null
        rollbackJob = lifecycleScope.launch {
            val info = runCatching { container.settings.settingInfoFlow.first() }.getOrNull() ?: return@launch
            runCatching {
                container.settings.saveSettingInfo(
                    info.copy(
                        carPlayEngine = previous.engine,
                        bluetoothDeviceInfo = previous.bluetooth,
                        usbDeviceInfo = previous.usb,
                    ),
                )
            }
        }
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
        val intent = Intent(this, SettingsActivity::class.java)
        viewModel.themeOverrideOrNull()?.let { override ->
            intent.putExtra(SettingsActivity.EXTRA_THEME_OVERRIDE, override.name)
        }
        startActivity(intent)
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
        if (!carSystem.requestSiri()) toast("CarPlay 未连接，无法唤起 Siri")
    }

    // endregion

    /** 地理编码/天气需要定位权限；蓝牙设备接入识别需要 BLUETOOTH_CONNECT（Android 12+）。未授权时弹系统授权框。 */
    private fun requestLocationPermissionIfNeeded() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        val permissions = buildList {
            if (fine != PackageManager.PERMISSION_GRANTED && coarse != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !granted(Manifest.permission.BLUETOOTH_CONNECT)) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        if (permissions.isEmpty()) return
        locationPermissionLauncher.launch(permissions.toTypedArray())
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
