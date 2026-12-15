package com.xiezhicheng.carplay.core.data.system

import android.content.Context
import android.view.Surface
import com.shilapi.xcertplay.airplay.AirPlayContact
import com.xiezhicheng.carplay.core.data.demo.DemoCarData
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.model.CarPlayRunStatus
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 车机实时状态仓库：统一持有 [CarSystemInfo] 的事实源，并装配各数据源。
 *
 * - [AndroidSystemSource]：显示、定位/天气、蓝牙媒体、媒体会话
 * - [VehicleBridgeSource]：车辆数据（车桥 FX11）
 * - [CarPlayProtocolSource]：CarPlay 协议会话（连接/断开、投屏 Surface、方向盘媒体键与 Siri）
 * - [SteeringKeySource]：方向盘按键（车桥 OneOS 输入服务；仅 CarPlay 会话建立期间订阅）
 *
 * 只在 App 进程内存在一份（见 `AppContainer`）；所有实时数据仅内存持有，不持久化。
 */
class CarSystemRepository(context: Context, private val settings: SettingsRepository) {

    private val appContext = context.applicationContext
    private val mutableCarSystemInfo = MutableStateFlow(CarSystemInfo())

    /** UI/ViewModel 订阅的实时快照流；debug 演示模式下自动回填空字段。 */
    val carSystemInfo: StateFlow<CarSystemInfo> = mutableCarSystemInfo
        .map { info -> if (DemoCarData.enabled) DemoCarData.merge(info) else info }
        .stateIn(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            started = SharingStarted.Eagerly,
            initialValue = CarSystemInfo(),
        )

    private val androidSystemSource = AndroidSystemSource(appContext, mutableCarSystemInfo)
    private val vehicleBridgeSource = VehicleBridgeSource(appContext, mutableCarSystemInfo)

    /** CarPlay 协议运行状态（连接中/已连接/失败提示），由 [CarPlayProtocolSource] 更新。 */
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val protocolSource = CarPlayProtocolSource(appContext, settings, mutableCarSystemInfo, mainScope)
    val carPlayStatus: StateFlow<CarPlayRunStatus> = protocolSource.status

    private val steeringKeySource = SteeringKeySource(
        context = appContext,
        onMediaIndex = { index -> protocolSource.sendSteeringMedia(index) },
        onSiri = { protocolSource.requestSiri() },
    )
    private var steeringJob: Job? = null

    /** 发起 CarPlay 会话（读取 SettingInfo 中的 xcertplay 配置并启动协议栈）。 */
    fun connectCarPlay() = protocolSource.connect()

    /** 断开 CarPlay 会话。 */
    fun disconnectCarPlay() = protocolSource.disconnect()

    /** CarPlay 主屏画面流是否已经起流（投屏页用来显示“等待画面”）。 */
    val carPlayScreenActive: StateFlow<Boolean> = protocolSource.screenActive

    /** 当前 CarPlay 主屏流分辨率（控制器创建前为 null）。 */
    val carPlayMainStreamSize: Pair<Int, Int>? get() = protocolSource.mainStreamSize

    /** 投屏页：Surface 就绪 / 销毁。 */
    fun attachProjectionSurface(surface: Surface) = protocolSource.attachProjectionSurface(surface)
    fun detachProjectionSurface(surface: Surface) = protocolSource.detachProjectionSurface(surface)

    /** 投屏页：请求音频焦点（用户进入投屏页时调用）。 */
    fun requestProjectionAudioFocus() = protocolSource.requestProjectionAudioFocus()

    /** 投屏页：发送归一化触摸点给 CarPlay 会话。 */
    fun sendCarPlayTouch(contacts: List<AirPlayContact>): Boolean = protocolSource.sendTouch(contacts)

    /** 方向盘媒体键转发（PLAY_PAUSE=3 / NEXT=4 / PREVIOUS=5）；无会话返回 false。 */
    fun sendSteeringMedia(index: Int): Boolean = protocolSource.sendSteeringMedia(index)

    /** 唤起 Siri（方向盘麦克风键长按 / 首页 Siri 按钮）；无会话返回 false。 */
    fun requestSiri(): Boolean = protocolSource.requestSiri()

    /**
     * 首页与投屏页会同时处于任务栈中（Home onStart/onStop 与 Projection onStart/onStop 交错）：
     * 用引用计数避免后打开的页面 onStart 在前一页面 onStop 之后被停掉，或投屏页打开时把方向盘按键/数据源停掉。
     * 仅当第一个可见页面出现时启动数据源，最后一个可见页面离开时停止。
     */
    private var activeStarts = 0

    fun start() {
        activeStarts += 1
        if (activeStarts > 1) return
        androidSystemSource.startObserve()
        vehicleBridgeSource.startObserve()
        startSteeringObserve()
    }

    fun stop() {
        if (activeStarts <= 0) return
        activeStarts -= 1
        if (activeStarts > 0) return
        androidSystemSource.stopObserve()
        vehicleBridgeSource.stopObserve()
        stopSteeringObserve()
    }

    /** 方向盘按键只在 CarPlay 会话建立期间订阅（对齐旧 DiPlay：会话结束即释放，其它车机无影响）。 */
    private fun startSteeringObserve() {
        if (steeringJob?.isActive == true) return
        steeringJob = mainScope.launch {
            protocolSource.status.collect { status ->
                if (status.connected) steeringKeySource.start() else steeringKeySource.stop()
            }
        }
    }

    private fun stopSteeringObserve() {
        steeringJob?.cancel()
        steeringJob = null
        steeringKeySource.stop()
    }

    // region 媒体会话

    fun refreshMediaSessions() = androidSystemSource.refreshMediaSessions()
    fun hasMediaSessionAccess(): Boolean = androidSystemSource.hasMediaSessionAccess()
    fun openMediaSessionAccessSettings() = androidSystemSource.openMediaSessionAccessSettings()

    fun togglePlayPause() = androidSystemSource.togglePlayPause()
    fun skipNext() = androidSystemSource.skipNext()
    fun skipPrevious() = androidSystemSource.skipPrevious()
    fun seekTo(positionMs: Long) = androidSystemSource.seekTo(positionMs)
    fun setMediaVolume(percent: Int) = androidSystemSource.setMediaVolume(percent)

    // endregion
}
