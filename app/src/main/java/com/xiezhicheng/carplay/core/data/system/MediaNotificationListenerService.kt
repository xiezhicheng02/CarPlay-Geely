package com.xiezhicheng.carplay.core.data.system

import android.service.notification.NotificationListenerService

/**
 * 媒体会话授权服务
 *
 * 只用于让 App 获得“通知使用权”，从而通过 `MediaSessionManager.getActiveSessions()` 读取
 * 车机上其他音乐 App 的媒体会话（歌名 / 歌手 / 专辑 / 播放状态）。
 *
 * 本服务**不会**读取、存储或上传任何通知内容，也不需要常驻运行；系统只在媒体会话变化时回调
 * `onNotificationPosted`，这里故意不实现它。
 */
class MediaNotificationListenerService : NotificationListenerService()
