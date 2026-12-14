package com.xiezhicheng.carplay.core.data.system

import android.content.Context
import com.xiezhicheng.carplay.core.data.demo.DemoCarData
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow

/**
 * 车机实时状态仓库：统一持有 [CarSystemInfo] 的事实源，并装配各数据源。
 *
 * - [AndroidSystemSource]：显示、定位/天气、蓝牙媒体、媒体会话
 * - [VehicleBridgeSource]：车辆数据（车桥 FX11）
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

    /** 发起 CarPlay 会话（读取 SettingInfo 中的 xcertplay 配置并启动协议栈）。 */
    fun connectCarPlay() = protocolSource.connect()

    /** 断开 CarPlay 会话。 */
    fun disconnectCarPlay() = protocolSource.disconnect()

    fun start() {
        androidSystemSource.startObserve()
        vehicleBridgeSource.startObserve()
    }

    fun stop() {
        androidSystemSource.stopObserve()
        vehicleBridgeSource.stopObserve()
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
