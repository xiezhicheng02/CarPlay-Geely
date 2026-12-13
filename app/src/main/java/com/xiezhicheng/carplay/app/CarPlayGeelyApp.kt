package com.xiezhicheng.carplay.app

import android.app.Application

class CarPlayGeelyApp : Application() {

    /** 应用级容器：进程内唯一，Activity 重建不会重复创建。 */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
