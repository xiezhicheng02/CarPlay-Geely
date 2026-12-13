package com.xiezhicheng.carplay.app

import android.content.Context
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.data.system.CarSystemRepository

/**
 * 全项目唯一的装配点：只在 `CarPlayGeelyApp.onCreate` 调用一次。
 *
 * App 进程启动时初始化，Activity 重建不会重复执行。
 * 只在 app 装配层定义，DataStore 实例由 [SettingsRepository] 自己持有。
 */
object RepositoryProvider {

    @Volatile
    private var settingsInstance: SettingsRepository? = null

    @Volatile
    private var carSystemInstance: CarSystemRepository? = null

    /** 未初始化直接抛错，避免运行到一半才出现 NullPointerException */
    val settings: SettingsRepository
        get() = settingsInstance
            ?: error("RepositoryProvider 未初始化，请在 Application.onCreate 里调用 init()")

    /** 车机实时状态仓库（显示/媒体/车辆数据） */
    val carSystem: CarSystemRepository
        get() = carSystemInstance
            ?: error("RepositoryProvider 未初始化，请在 Application.onCreate 里调用 init()")

    fun init(context: Context) {
        if (settingsInstance == null) {
            settingsInstance = SettingsRepository(context.applicationContext)
        }
        if (carSystemInstance == null) {
            carSystemInstance = CarSystemRepository(context.applicationContext)
        }
    }
}
