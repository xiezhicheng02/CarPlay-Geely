package com.xiezhicheng.carplay.core.data.system

import android.content.Context
import com.xiezhicheng.carplay.core.data.demo.DemoCarData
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
 * 只在 App 进程内存在一份（见 `RepositoryProvider`）；所有实时数据仅内存持有，不持久化。
 */
class CarSystemRepository(context: Context) {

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
