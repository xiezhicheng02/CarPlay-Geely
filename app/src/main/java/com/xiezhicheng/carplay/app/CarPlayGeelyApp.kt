package com.xiezhicheng.carplay.app

import android.app.Application

class CarPlayGeelyApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // 进程启动只执行 1 次；Activity 重建不会再跑这里
        RepositoryProvider.init(this)
    }
}
