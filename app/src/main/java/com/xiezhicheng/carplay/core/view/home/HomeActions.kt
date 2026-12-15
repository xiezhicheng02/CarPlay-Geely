package com.xiezhicheng.carplay.core.view.home

/**
 * 首页可交互动作。由 Activity 实现（媒体/主题/设置/授权），Compose 只调用接口。
 *
 * 默认实现为空，便于预览与 JVM 测试；未接入协议的入口（连接/电话/Siri）在实现里再替换。
 */
interface HomeActions {
    fun onConnect() {}
    fun onOpenProjection() {}
    fun onOpenSettings() {}
    fun onOpenMediaAccessSettings() {}
    fun onDisconnect() {}
    fun onPlayPause() {}
    fun onSkipNext() {}
    fun onSkipPrevious() {}
    fun onSeekTo(positionMs: Long) {}
    fun onVolumeChange(percent: Int) {}
    fun onCall() {}
    fun onSiri() {}
}
