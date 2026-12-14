package com.xiezhicheng.carplay.app

import android.content.Context
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.data.system.CarSystemRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 应用级依赖容器：进程启动时创建一次，随 [CarPlayGeelyApp] 存活。
 *
 * 仓库在这里统一装配；Activity/ViewModel 只通过容器取实例，避免全局单例散落。
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 持久化设置（DataStore）；构造后立即预热一次，启动即可用缓存值渲染首页。 */
    val settings: SettingsRepository = SettingsRepository(appContext)

    /** 车机实时状态（显示/定位天气/蓝牙媒体/车辆数据）。 */
    val carSystem: CarSystemRepository = CarSystemRepository(appContext, settings)

    init {
        appScope.launch {
            runCatching {
                settings.migrateToOfflineWirelessIfNeeded()
                settings.settingInfoFlow.first()
            }
        }
    }
}
