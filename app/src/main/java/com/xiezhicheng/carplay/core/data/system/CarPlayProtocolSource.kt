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
import android.view.Surface
import com.shilapi.xcertplay.airplay.AirPlayContact
import com.shilapi.xcertplay.airplay.AirPlayDeviceInfo
import com.shilapi.xcertplay.airplay.AirPlaySession
import com.shilapi.xcertplay.airplay.AirPlaySessionListener
import com.shilapi.xcertplay.airplay.CarPlayMediaEngine
import com.shilapi.xcertplay.airplay.PairingStore
import com.shilapi.xcertplay.media.AndroidMediaSink
import com.shilapi.xcertplay.navigation.CarPlayNavigation
import com.shilapi.xcertplay.navigation.CarPlayNavigationSnapshot
import com.shilapi.xcertplay.navigation.LaneGuidanceLane
import com.shilapi.xcertplay.location.AndroidCarPlayLocationProvider
import com.shilapi.xcertplay.orchestration.CarPlayController
import com.shilapi.xcertplay.orchestration.CarPlayStatus
import com.shilapi.xcertplay.transport.LockdownPairRecord
import com.shilapi.xcertplay.vehicle.VehicleDataConfig
import com.shilapi.xcertplay.vehicle.VehicleLocationProvider
import android.os.SystemClock
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.model.CarPlayAudioInfo
import com.xiezhicheng.carplay.core.model.CarPlayNavInfo
import com.xiezhicheng.carplay.core.model.CarPlayNavLane
import com.xiezhicheng.carplay.core.model.CarPlayConnectStage
import com.xiezhicheng.carplay.core.model.CarPlayConnectionType
import com.xiezhicheng.carplay.core.model.CarPlayRunStatus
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
    private var mediaSink: AndroidMediaSink? = null
    private var audioFocus: AndroidMediaSink.AudioFocusSession? = null
    @Volatile private var projectionSurface: Surface? = null

    /** AirPlay 事件/控制通道是阻塞 socket；所有会话命令串行投递到 IO 线程，避免主线程触网导致会话断开。 */
    private val sessionCommands = Dispatchers.IO.limitedParallelism(1)

    /** 当前活跃的 AirPlay 会话；用于方向盘按键/首页 Siri 按钮直接向会话发 HID/命令（引擎 0 改动）。 */
    @Volatile private var activeSession: AirPlaySession? = null

    private val _screenActive = MutableStateFlow(false)

    /** CarPlay 主屏画面流是否已经起流（供投屏页显示“等待画面”）。 */
    val screenActive: StateFlow<Boolean> = _screenActive.asStateFlow()

    /** 当前 CarPlay 主屏流分辨率；控制器创建前为 null（投屏页用配置值兜底）。 */
    val mainStreamSize: Pair<Int, Int>?
        get() = controller?.mainDisplay?.let { it.widthPixels to it.heightPixels }

    @Volatile private var navLanes: List<CarPlayNavLane> = emptyList()

    /** iAP2 路线指引快照回调（在 iAP2 读线程触发）。 */
    private val navigationListener: (CarPlayNavigationSnapshot) -> Unit = { snapshot ->
        val lanes = navLanes
        carSystemMutableFlow.update { old ->
            old.copy(
                carPlayInfo = old.carPlayInfo.copy(
                    carPlayNavInfo = CarPlayNavInfo(
                        hasRoute = snapshot.hasRoute,
                        maneuverType = snapshot.maneuverType,
                        drivingSide = snapshot.drivingSide,
                        distanceMeters = snapshot.distanceMeters,
                        road = snapshot.road,
                        arrivalEpochSeconds = snapshot.arrivalEpochSeconds,
                        remainingSeconds = snapshot.remainingSeconds,
                        remainingMeters = snapshot.remainingMeters,
                        lanes = lanes,
                    ),
                ),
            )
        }
    }

    /** iAP2 车道指引回调（0x5204）。 */
    private val laneNavigationListener: (List<LaneGuidanceLane>) -> Unit = { lanes ->
        navLanes = lanes.map { CarPlayNavLane(angle = it.angle, recommended = it.recommended) }
        carSystemMutableFlow.update { old ->
            old.copy(
                carPlayInfo = old.carPlayInfo.copy(
                    carPlayNavInfo = old.carPlayInfo.carPlayNavInfo.copy(lanes = navLanes),
                ),
            )
        }
    }

    init {
        CarPlayNavigation.listener = navigationListener
        CarPlayNavigation.laneListener = laneNavigationListener
    }

    private val sessionListener = object : AirPlaySessionListener {
        override fun onSessionActive(session: AirPlaySession) {
            activeSession = session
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

        override fun onDeviceInfo(session: AirPlaySession, info: AirPlayDeviceInfo) {
            carSystemMutableFlow.update { old ->
                val phone = old.carPlayInfo.carPlayPhoneInfo
                old.copy(
                    carPlayInfo = old.carPlayInfo.copy(
                        carPlayPhoneInfo = phone.copy(
                            deviceName = info.name.takeIf { it.isNotBlank() } ?: phone.deviceName,
                            deviceIdentifier = info.deviceId.takeIf { it.isNotBlank() } ?: phone.deviceIdentifier,
                            macAddress = info.wifiMac.takeIf { it.isNotBlank() } ?: phone.macAddress,
                            modelName = info.model.takeIf { it.isNotBlank() } ?: phone.modelName,
                        ),
                    ),
                )
            }
        }

        override fun onSessionEnded(session: AirPlaySession) {
            activeSession = null
            onCarPlayDisconnected()
            releaseHotspot()
            releaseMediaSink()
            _status.value = CarPlayRunStatus(message = "CarPlay 已断开")
        }

        override fun onTransportError(message: String) {
            activeSession = null
            onCarPlayDisconnected()
            cleanupFailedSession()
            _status.value = CarPlayRunStatus(message = "CarPlay 传输错误：$message", error = true)
        }
    }

    /** 建立会话：读取配置 → 映射 → 创建控制器并启动协议栈（失败给出可读状态）。 */
    fun connect() {
        if (controller != null || connectJob?.isActive == true) return
        activeSession = null
        _status.value = CarPlayRunStatus(
            connecting = true,
            message = "正在启动 CarPlay…",
            stage = CarPlayConnectStage.PREPARING,
        )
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
            if (engine.transport == com.xiezhicheng.carplay.core.model.CarPlayTransportMode.WIRELESS) {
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
                _status.value = CarPlayRunStatus(
                    connecting = true,
                    message = "正在创建车机热点…",
                    stage = CarPlayConnectStage.STARTING_HOTSPOT,
                )
                runCatching { withContext(Dispatchers.IO) { hotspot.start() } }
                    .onSuccess { creds ->
                        Log.i(TAG, "app hotspot started ssid=${creds.ssid} band=${creds.band}")
                        _status.value = CarPlayRunStatus(
                            connecting = true,
                            message = "热点已就绪，正在等待 iPhone 加入…",
                            stage = CarPlayConnectStage.WAITING_IPHONE,
                        )
                    }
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
                val focus = AndroidMediaSink.createAudioFocus(context)
                audioFocus = focus
                val sink = AndroidMediaSink(
                    context = context,
                    surface = projectionSurface,
                    videoWidth = launchConfig.airPlayConfig.main.widthPixels,
                    videoHeight = launchConfig.airPlayConfig.main.heightPixels,
                    audioFocus = focus,
                    onScreenStreamActiveChanged = { type, active ->
                        if (type == STREAM_MAIN_SCREEN) _screenActive.value = active
                    },
                )
                mediaSink = sink
                val created = CarPlayController(
                    context = context,
                    config = launchConfig.runtimeConfig,
                    airPlayConfig = launchConfig.airPlayConfig,
                    identity = launchConfig.identity,
                    pairings = pairings,
                    listener = sessionListener,
                    media = CarPlayMediaEngine(sink = sink, microphoneEnabled = false),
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
                created.mainDisplay?.let { display ->
                    carSystemMutableFlow.update { old ->
                        old.copy(
                            carPlayInfo = old.carPlayInfo.copy(
                                displayWidth = display.widthPixels,
                                displayHeight = display.heightPixels,
                            ),
                        )
                    }
                }
                created.start()
                projectionSurface?.let { surface ->
                    sink.setSurface(STREAM_MAIN_SCREEN, surface)
                    runCatching { sink.requestKeyFrame(STREAM_MAIN_SCREEN) }
                }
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
        activeSession = null
        val oldController = controller
        controller = null
        releaseHotspot()
        releaseMediaSink()
        if (oldController != null) {
            scope.launch(Dispatchers.IO) { runCatching { oldController.close() } }
        }
    }

    /** 关闭视频/音频渲染管线（释放解码器、AudioTrack 与音频焦点）。 */
    private fun releaseMediaSink() {
        val old = mediaSink
        mediaSink = null
        audioFocus = null
        _screenActive.value = false
        if (old != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { old.close() }.onFailure { Log.w(TAG, "close media sink failed", it) }
            }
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
                stage = CarPlayConnectStage.WAITING_BLUETOOTH,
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
        activeSession = null
        appHotspot?.stop()
        appHotspot = null
        val current = controller
        controller = null
        releaseMediaSink()
        if (current != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { current.close() }.onFailure { Log.w(TAG, "close controller failed", it) }
            }
        }
        onCarPlayDisconnected()
        _status.value = CarPlayRunStatus(message = "CarPlay 已断开")
    }

    // region 投屏页（Surface / 触摸 / 音频焦点）

    /** 投屏页 Surface 就绪：把 CarPlay 主屏流接到该 Surface，并请求一个关键帧以便尽快出画面。 */
    fun attachProjectionSurface(surface: Surface) {
        projectionSurface = surface
        scope.launch(sessionCommands) {
            val sink = mediaSink ?: return@launch
            runCatching {
                sink.setSurface(STREAM_MAIN_SCREEN, surface)
                sink.requestKeyFrame(STREAM_MAIN_SCREEN)
            }.onFailure { Log.w(TAG, "attach projection surface failed", it) }
        }
    }

    /** 投屏页 Surface 销毁：解除绑定，但不断开 CarPlay 会话。 */
    fun detachProjectionSurface(surface: Surface) {
        if (projectionSurface === surface) projectionSurface = null
        scope.launch(sessionCommands) {
            runCatching { mediaSink?.clearSurface(STREAM_MAIN_SCREEN, surface) }
                .onFailure { Log.w(TAG, "detach projection surface failed", it) }
        }
    }

    /** 用户进入投屏页时请求音频焦点（只在宿主可见时请求）。 */
    fun requestProjectionAudioFocus() {
        audioFocus?.requestFromHost()
    }

    /** 把投屏页的触摸事件（归一化坐标）发送给 CarPlay 会话。 */
    fun sendTouch(contacts: List<AirPlayContact>): Boolean {
        val current = controller ?: return false
        scope.launch(sessionCommands) { runCatching { current.sendTouch(contacts) } }
        return true
    }

    // endregion

    // region 方向盘按键（Geely OneOS，经车桥订阅；引擎 0 改动，只用公开的 AirPlaySession API）

    /** 把方向盘媒体键（PLAY_PAUSE/NEXT/PREVIOUS）转发给当前 AirPlay 会话；无会话返回 false。 */
    fun sendSteeringMedia(index: Int): Boolean {
        val session = activeSession ?: return false
        scope.launch(sessionCommands) { runCatching { session.sendMedia(index) } }
        return true
    }

    /** 唤起当前 CarPlay 会话的 Siri（方向盘麦克风键长按 / 首页 Siri 按钮）；无会话返回 false。 */
    fun requestSiri(): Boolean {
        val session = activeSession ?: return false
        scope.launch(sessionCommands) { runCatching { session.invokeSiri() } }
        return true
    }

    // endregion

    /** CarPlay 会话建立（供后续接入会话回调时复用）。 */
    fun onCarPlayConnected(phoneInfo: CarPlayPhoneInfo) {
        carSystemMutableFlow.update { old ->
            old.copy(
                carPlayInfo = old.carPlayInfo.copy(
                    isConnection = true,
                    carPlayPhoneInfo = phoneInfo,
                    connectedAtMs = System.currentTimeMillis(),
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
        is CarPlayStatus.Failed -> CarPlayRunStatus(
            message = "CarPlay 连接失败：${status.message}",
            error = true,
        )
        is CarPlayStatus.RunningControl, is CarPlayStatus.RunningWireless, is CarPlayStatus.WirelessActive ->
            CarPlayRunStatus(
                connected = true,
                message = "CarPlay 已连接",
                stage = CarPlayConnectStage.CONNECTED,
            )
        is CarPlayStatus.HotspotReady -> CarPlayRunStatus(
            connecting = true,
            message = "热点已就绪（${status.ssid}），等待 iPhone…",
            stage = CarPlayConnectStage.WAITING_IPHONE,
        )
        is CarPlayStatus.DiscoveringMfi -> CarPlayRunStatus(
            connecting = true,
            message = "正在检测 MFi 协处理器…",
            stage = CarPlayConnectStage.PREPARING,
        )
        is CarPlayStatus.WaitingForMfi -> CarPlayRunStatus(
            connecting = true,
            message = "等待 MFi 协处理器连接…",
            stage = CarPlayConnectStage.PREPARING,
        )
        is CarPlayStatus.RequestingMfiPermission -> CarPlayRunStatus(
            connecting = true,
            message = "请允许 USB 设备访问…",
            stage = CarPlayConnectStage.PREPARING,
        )
        is CarPlayStatus.MfiReady -> CarPlayRunStatus(
            connecting = true,
            message = "MFi 已就绪，正在等待 iPhone…",
            stage = CarPlayConnectStage.WAITING_IPHONE,
        )
        is CarPlayStatus.StartingHotspot -> CarPlayRunStatus(
            connecting = true,
            message = "正在创建车机热点…",
            stage = CarPlayConnectStage.STARTING_HOTSPOT,
        )
        is CarPlayStatus.WaitingForPairedIphone -> CarPlayRunStatus(
            connecting = true,
            message = "等待已配对的 iPhone…",
            stage = CarPlayConnectStage.WAITING_BLUETOOTH,
        )
        is CarPlayStatus.ConnectingBluetooth -> CarPlayRunStatus(
            connecting = true,
            message = "正在连接蓝牙…",
            stage = CarPlayConnectStage.WAITING_BLUETOOTH,
        )
        is CarPlayStatus.DiscoveringIphone -> CarPlayRunStatus(
            connecting = true,
            message = "正在检测 iPhone…",
            stage = CarPlayConnectStage.WAITING_IPHONE,
        )
        is CarPlayStatus.WaitingForIphone -> CarPlayRunStatus(
            connecting = true,
            message = "等待 iPhone 接入…",
            stage = CarPlayConnectStage.WAITING_IPHONE,
        )
        is CarPlayStatus.RequestingIphonePermission -> CarPlayRunStatus(
            connecting = true,
            message = "请在 iPhone 上允许 CarPlay…",
            stage = CarPlayConnectStage.WAITING_IPHONE,
        )
        is CarPlayStatus.WaitingForReenumeration, is CarPlayStatus.SelectingConfiguration,
        is CarPlayStatus.OpeningDataPaths, is CarPlayStatus.Pairing, is CarPlayStatus.ConnectingControl,
        is CarPlayStatus.AttachingNetwork -> CarPlayRunStatus(
            connecting = true,
            message = "正在建立 CarPlay 通道…",
            stage = CarPlayConnectStage.STARTING_SESSION,
        )
        is CarPlayStatus.ControlEnded -> CarPlayRunStatus(message = "CarPlay 会话已结束")
    }

    private companion object {
        const val TAG = "CarPlayProtocol"
        const val IPHONE_BLUETOOTH_WAIT_MILLIS = 60_000L

        /** 与引擎 [AndroidMediaSink] 内部一致的主屏流类型（AirPlay stream type 110）。 */
        const val STREAM_MAIN_SCREEN = 110
    }
}
