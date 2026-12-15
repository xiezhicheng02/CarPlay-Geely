package com.xiezhicheng.carplay.core.data.system

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import com.shilapi.xcertplay.airplay.AirPlaySession
import com.shilapi.xcertplay.airplay.AirPlaySessionListener
import com.shilapi.xcertplay.airplay.CarPlayMediaEngine
import com.shilapi.xcertplay.airplay.MediaSink
import com.shilapi.xcertplay.airplay.PairingStore
import com.shilapi.xcertplay.location.AndroidCarPlayLocationProvider
import com.shilapi.xcertplay.orchestration.CarPlayController
import com.shilapi.xcertplay.orchestration.CarPlayStatus
import com.shilapi.xcertplay.transport.LockdownPairRecord
import com.shilapi.xcertplay.vehicle.VehicleDataConfig
import com.shilapi.xcertplay.vehicle.VehicleLocationProvider
import android.os.SystemClock
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.model.CarPlayAudioInfo
import com.xiezhicheng.carplay.core.model.CarPlayConnectionType
import com.xiezhicheng.carplay.core.model.CarPlayInfo
import com.xiezhicheng.carplay.core.model.CarPlayPhoneInfo
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 面向 UI 的 CarPlay 协议运行状态。 */
data class CarPlayRunStatus(
    val connecting: Boolean = false,
    val connected: Boolean = false,
    val message: String? = null,
    val error: Boolean = false,
)

/**
 * CarPlay 协议数据源：把 xcertplay 1.4.2 的 [CarPlayController] 接入 Home 的 [CarSystemInfo]。
 *
 * - 配置：从 [SettingsRepository] 读取 [com.xiezhicheng.carplay.core.model.SettingInfo]，
 *   经 [CarPlayConfigMapper] 映射成引擎需要的 RuntimeConfig / AirPlayConfig / 身份与配对；
 * - 身份：首次运行生成 Ed25519 身份并回写；配对记录 / Apple 配对记录持久化到 DataStore；
 * - 状态：生命周期与错误通过 [status] 暴露给 UI（HomeActivity Toast）。
 */
class CarPlayProtocolSource(
    private val context: Context,
    private val settings: SettingsRepository,
    private val carSystemMutableFlow: MutableStateFlow<CarSystemInfo>,
    private val scope: CoroutineScope,
) {
    private val _status = MutableStateFlow(CarPlayRunStatus())
    val status: StateFlow<CarPlayRunStatus> = _status.asStateFlow()

    private var controller: CarPlayController? = null
    private var connectJob: Job? = null
    private var currentLockdown: LockdownPairRecord? = null
    private var lastTransportWireless: Boolean = false
    private var appHotspot: AppCarPlayHotspot? = null

    private val sessionListener = object : AirPlaySessionListener {
        override fun onSessionActive(session: AirPlaySession) {
            val phone = CarPlayPhoneInfo(
                deviceName = "iPhone",
                deviceIdentifier = session.controllerId,
                connectionType = if (lastTransportWireless) {
                    CarPlayConnectionType.WIRELESS_BT_WIFI
                } else {
                    CarPlayConnectionType.WIRED_USB
                },
            )
            onCarPlayConnected(phone)
            _status.value = CarPlayRunStatus(connected = true, message = "CarPlay 已连接")
            scope.launch {
                runCatching {
                    settings.saveLastCarPlayConnectedAt(System.currentTimeMillis())
                }
            }
        }

        override fun onSessionEnded(session: AirPlaySession) {
            onCarPlayDisconnected()
            releaseHotspot()
            _status.value = CarPlayRunStatus(message = "CarPlay 已断开")
        }

        override fun onTransportError(message: String) {
            onCarPlayDisconnected()
            cleanupFailedSession()
            _status.value = CarPlayRunStatus(message = "CarPlay 传输错误：$message", error = true)
        }
    }

    /** 建立会话：读取配置 → 映射 → 创建控制器并启动协议栈（失败给出可读状态）。 */
    fun connect() {
        if (controller != null || connectJob?.isActive == true) return
        _status.value = CarPlayRunStatus(connecting = true, message = "正在启动 CarPlay…")
        connectJob = scope.launch {
            val info = runCatching { withContext(Dispatchers.IO) { settings.settingInfoFlow.first() } }
                .getOrElse { error ->
                    _status.value = CarPlayRunStatus(message = "读取 CarPlay 配置失败：${error.message}", error = true)
                    return@launch
                }
            var identitySettings = info.carPlayIdentity
            var identity = CarPlayConfigMapper.identityFromSettings(identitySettings)
            if (identity == null) {
                identity = com.shilapi.xcertplay.airplay.AirPlayIdentity.generate()
                identitySettings = identitySettings.copy(
                    pairingId = identity.pairingId,
                    privateKeyBase64 = CarPlayConfigMapper.encode(identity.privateKey),
                    publicKeyBase64 = CarPlayConfigMapper.encode(identity.publicKey),
                )
                runCatching { withContext(Dispatchers.IO) { settings.saveCarPlayIdentity(identitySettings) } }
                    .onFailure { Log.w(TAG, "persist identity failed", it) }
            }
            val engine = info.carPlayEngine
            if (engine.transport == com.xiezhicheng.carplay.core.model.CarPlayTransportMode.WIRELESS &&
                engine.hotspotMode == com.xiezhicheng.carplay.core.model.CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT
            ) {
                // 先等 iPhone 蓝牙连上本机（CarPlay 无线需要 iPhone 先与本机建立蓝牙连接，再开 RFCOMM/iAP2）。
                if (!awaitIphoneBluetooth()) {
                    val name = localBluetoothName()
                    Log.w(TAG, "iphone bluetooth not connected; abort wireless connect")
                    _status.value = CarPlayRunStatus(
                        message = "iPhone 蓝牙未连接：请先在 iPhone 的蓝牙设置里连接「$name」，再点连接",
                        error = true,
                    )
                    return@launch
                }
                Log.i(TAG, "iphone bluetooth connected")
            }
            val appHotspotCredentials = if (
                engine.transport == com.xiezhicheng.carplay.core.model.CarPlayTransportMode.WIRELESS &&
                engine.hotspotMode == com.xiezhicheng.carplay.core.model.CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT
            ) {
                val hotspot = AppCarPlayHotspot(context)
                appHotspot = hotspot
                runCatching { withContext(Dispatchers.IO) { hotspot.start() } }
                    .onSuccess { creds -> Log.i(TAG, "app hotspot started ssid=${creds.ssid} band=${creds.band}") }
                    .getOrElse { error ->
                        Log.e(TAG, "start app hotspot failed", error)
                        hotspot.stop()
                        appHotspot = null
                        _status.value = CarPlayRunStatus(
                            message = "启动车载热点失败：${error.message ?: error.javaClass.simpleName}",
                            error = true,
                        )
                        return@launch
                    }
            } else {
                null
            }
            val launchConfig = runCatching {
                CarPlayConfigMapper.map(
                    context,
                    info.copy(carPlayIdentity = identitySettings),
                    identity,
                    appHotspotCredentials,
                )
            }.getOrElse { error ->
                Log.e(TAG, "map carplay config failed", error)
                appHotspot?.stop()
                appHotspot = null
                _status.value = CarPlayRunStatus(
                    message = "CarPlay 配置错误：${error.message ?: error.javaClass.simpleName}",
                    error = true,
                )
                return@launch
            }
            val pairings = PairingStore(onSave = { identifier, key ->
                scope.launch {
                    runCatching { settings.saveCarPlayPairing(identifier, CarPlayConfigMapper.encode(key)) }
                        .onFailure { Log.w(TAG, "persist pairing failed", it) }
                }
            })
            launchConfig.pairings.forEach { (identifier, encoded) ->
                runCatching { CarPlayConfigMapper.decode(encoded)?.let { pairings.save(identifier, it) } }
            }
            currentLockdown = launchConfig.lockdown?.let { CarPlayConfigMapper.restoreLockdown(it) }
            lastTransportWireless = launchConfig.runtimeConfig.transport == com.shilapi.xcertplay.orchestration.CarPlayTransport.WIRELESS
            val locationProvider = if (launchConfig.runtimeConfig.locationReportingEnabled) {
                VehicleLocationProvider(
                    source = AndroidCarPlayLocationProvider(context, precise = true),
                    config = VehicleDataConfig(),
                    elapsedRealtimeMillis = SystemClock::elapsedRealtime,
                )
            } else {
                null
            }
            runCatching {
                val created = CarPlayController(
                    context = context,
                    config = launchConfig.runtimeConfig,
                    airPlayConfig = launchConfig.airPlayConfig,
                    identity = launchConfig.identity,
                    pairings = pairings,
                    listener = sessionListener,
                    media = CarPlayMediaEngine(sink = NoOpMediaSink, microphoneEnabled = false),
                    reportStatus = { newStatus ->
                        _status.value = describe(newStatus)
                        Log.i(TAG, "engine status=$newStatus -> ${_status.value.message}")
                        if (newStatus is CarPlayStatus.Failed) {
                            cleanupFailedSession()
                        }
                    },
                    loadPairRecord = { currentLockdown },
                    savePairRecord = { record ->
                        currentLockdown = record
                        scope.launch {
                            runCatching { settings.saveCarPlayLockdownRecord(CarPlayConfigMapper.toLockdownRecord(record)) }
                                .onFailure { Log.w(TAG, "persist lockdown failed", it) }
                        }
                    },
                    clearPairRecord = {
                        currentLockdown = null
                        scope.launch { runCatching { settings.saveCarPlayLockdownRecord(null) } }
                    },
                    locationProvider = locationProvider,
                    vehicleStatusProvider = null,
                )
                controller = created
                created.start()
            }.onFailure { error ->
                Log.e(TAG, "start controller failed", error)
                appHotspot?.stop()
                appHotspot = null
                _status.value = CarPlayRunStatus(message = "CarPlay 启动失败：${error.message ?: error.javaClass.simpleName}", error = true)
            }
        }
    }

    /** Failed 状态后释放控制器与热点，允许用户再次点击「连接」重试。 */
    private fun cleanupFailedSession() {
        val oldController = controller
        controller = null
        releaseHotspot()
        if (oldController != null) {
            scope.launch(Dispatchers.IO) { runCatching { oldController.close() } }
        }
    }

    private fun releaseHotspot() {
        val old = appHotspot
        appHotspot = null
        if (old != null) {
            scope.launch(Dispatchers.IO) { runCatching { old.stop() } }
        }
    }

    /** 等 iPhone 与本机蓝牙建立连接（CarPlay 无线前置条件），最多 60 秒；期间通过 status 提示用户。 */
    private suspend fun awaitIphoneBluetooth(): Boolean {
        val deadline = SystemClock.elapsedRealtime() + IPHONE_BLUETOOTH_WAIT_MILLIS
        while (SystemClock.elapsedRealtime() < deadline) {
            if (isIphoneBluetoothConnected()) return true
            _status.value = CarPlayRunStatus(
                connecting = true,
                message = "等待 iPhone 连接本机蓝牙（${localBluetoothName()}）…",
            )
            delay(1_000L)
        }
        return isIphoneBluetoothConnected()
    }

    @SuppressLint("MissingPermission")
    private fun isIphoneBluetoothConnected(): Boolean {
        val manager = context.getSystemService(BluetoothManager::class.java) ?: return false
        val adapter = runCatching { manager.adapter }.getOrNull() ?: return false
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return false
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
            .filter { runCatching { it.bluetoothClass?.deviceClass == BluetoothClass.Device.PHONE_SMART }.getOrDefault(false) }
        if (bonded.isEmpty()) return false
        val connected = buildSet {
            for (profile in intArrayOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP)) {
                runCatching { manager.getConnectedDevices(profile) }.getOrNull().orEmpty()
                    .forEach { d -> runCatching { d.address }.getOrNull()?.let(::add) }
            }
            for (d in bonded) {
                val linked = runCatching {
                    BluetoothDevice::class.java.getMethod("isConnected").invoke(d) as? Boolean == true
                }.getOrDefault(false)
                if (linked) runCatching { d.address }.getOrNull()?.let(::add)
            }
        }
        return bonded.any { d -> runCatching { d.address }.getOrNull() in connected }
    }

    @SuppressLint("MissingPermission")
    private fun localBluetoothName(): String {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        return runCatching { adapter?.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "本机蓝牙"
    }

    /** 停止会话并释放控制器资源。 */
    fun disconnect() {
        connectJob?.cancel()
        connectJob = null
        appHotspot?.stop()
        appHotspot = null
        val current = controller
        controller = null
        if (current != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { current.close() }.onFailure { Log.w(TAG, "close controller failed", it) }
            }
        }
        onCarPlayDisconnected()
        _status.value = CarPlayRunStatus(message = "CarPlay 已断开")
    }

    /** CarPlay 会话建立（供后续接入会话回调时复用）。 */
    fun onCarPlayConnected(phoneInfo: CarPlayPhoneInfo) {
        carSystemMutableFlow.update { old ->
            old.copy(
                carPlayInfo = old.carPlayInfo.copy(
                    isConnection = true,
                    carPlayPhoneInfo = phoneInfo,
                ),
            )
        }
    }

    /** CarPlay 媒体元数据 / 播放状态变化。 */
    fun onCarPlayAudioChanged(audioInfo: CarPlayAudioInfo) {
        carSystemMutableFlow.update { old ->
            old.copy(carPlayInfo = old.carPlayInfo.copy(carPlayAudioInfo = audioInfo))
        }
    }

    /** CarPlay 会话断开，全部重置为 Empty。 */
    fun onCarPlayDisconnected() {
        carSystemMutableFlow.update { old -> old.copy(carPlayInfo = CarPlayInfo.Empty) }
    }

    private fun describe(status: CarPlayStatus): CarPlayRunStatus = when (status) {
        is CarPlayStatus.Failed -> CarPlayRunStatus(message = "CarPlay 连接失败：${status.message}", error = true)
        is CarPlayStatus.RunningControl, is CarPlayStatus.RunningWireless, is CarPlayStatus.WirelessActive ->
            CarPlayRunStatus(connected = true, message = "CarPlay 已连接")
        is CarPlayStatus.HotspotReady -> CarPlayRunStatus(connecting = true, message = "热点已就绪（${status.ssid}），等待 iPhone…")
        is CarPlayStatus.DiscoveringMfi -> CarPlayRunStatus(connecting = true, message = "正在检测 MFi 协处理器…")
        is CarPlayStatus.WaitingForMfi -> CarPlayRunStatus(connecting = true, message = "等待 MFi 协处理器连接…")
        is CarPlayStatus.RequestingMfiPermission -> CarPlayRunStatus(connecting = true, message = "请允许 USB 设备访问…")
        is CarPlayStatus.MfiReady -> CarPlayRunStatus(connecting = true, message = "MFi 已就绪，正在等待 iPhone…")
        is CarPlayStatus.StartingHotspot -> CarPlayRunStatus(connecting = true, message = "正在启动车载热点…")
        is CarPlayStatus.WaitingForPairedIphone -> CarPlayRunStatus(connecting = true, message = "等待已配对的 iPhone…")
        is CarPlayStatus.ConnectingBluetooth -> CarPlayRunStatus(connecting = true, message = "正在连接蓝牙…")
        is CarPlayStatus.DiscoveringIphone -> CarPlayRunStatus(connecting = true, message = "正在检测 iPhone…")
        is CarPlayStatus.WaitingForIphone -> CarPlayRunStatus(connecting = true, message = "等待 iPhone 接入…")
        is CarPlayStatus.RequestingIphonePermission -> CarPlayRunStatus(connecting = true, message = "请在 iPhone 上允许 CarPlay…")
        is CarPlayStatus.WaitingForReenumeration, is CarPlayStatus.SelectingConfiguration,
        is CarPlayStatus.OpeningDataPaths, is CarPlayStatus.Pairing, is CarPlayStatus.ConnectingControl,
        is CarPlayStatus.AttachingNetwork -> CarPlayRunStatus(connecting = true, message = "正在建立 CarPlay 通道…")
        is CarPlayStatus.ControlEnded -> CarPlayRunStatus(message = "CarPlay 会话已结束")
    }

    private object NoOpMediaSink : MediaSink

    private companion object {
        const val TAG = "CarPlayProtocol"
        const val IPHONE_BLUETOOTH_WAIT_MILLIS = 60_000L
    }
}
