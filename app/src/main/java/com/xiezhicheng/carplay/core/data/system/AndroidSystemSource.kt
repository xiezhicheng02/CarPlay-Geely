package com.xiezhicheng.carplay.core.data.system

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Surface
import android.view.WindowInsets
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.xiezhicheng.carplay.core.model.BluetoothMediaInfo
import com.xiezhicheng.carplay.core.model.BluetoothPlayState
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.DeviceDisplayState
import com.xiezhicheng.carplay.core.model.DisplayId
import com.xiezhicheng.carplay.core.model.DisplayOrientation
import com.xiezhicheng.carplay.core.model.SafeInset
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 读取 Android 标准系统 API 数据源
 *
 * 覆盖三类数据：
 * 1. 屏幕信息：主中控屏 + 仪表屏的尺寸 / DPI / 旋转 / 安全区；
 * 2. 定位：经纬度与时间戳（GPS → NETWORK 回退）；
 * 3. 媒体：通过 MediaSessionManager 读取车机当前活跃的媒体会话（歌名 / 歌手 / 专辑 / 播放状态），
 *    并在没有媒体会话时用 A2DP Sink 广播兜底（只能拿到“播放中/未播放”，拿不到元数据）。
 *
 * 说明：
 * - MediaSession 路线需要用户授予“通知使用权”。未授权时 `getActiveSessions` 会抛 SecurityException，
 *   本类会降级到 A2DP 状态，不 crash、不反复刷日志。
 * - 蓝牙媒体信息统一写入 [CarSystemInfo.bluetoothMediaInfo]；建立 CarPlay 会话后由
 *   CarPlayProtocolSource 覆盖（iAP2 元数据更完整）。
 */
/** 音乐卡片音源选择结果（纯逻辑，便于单测） */
internal enum class MediaSourceChoice {
    /** 已连接 CarPlay：只使用引擎的 CarPlay MediaSession（iPhone） */
    CARPLAY,

    /** 未连接 CarPlay：车机本机第三方媒体，按优先级选择 */
    LOCAL_PLAYING,
    LOCAL_CURRENT,
    LOCAL_PAUSED,
    LOCAL_WITH_METADATA,

    /** 没有可用音源 */
    NONE,
}

/**
 * 按 CarPlay 连接状态决定音乐卡片的音源：
 * - 已连接：只选 CarPlay 通道（自身会话），不混入车机本机第三方播放器；
 * - 未连接：只选车机本机媒体（播放中 → 当前会话 → 暂停 → 有元数据），不选 CarPlay 会话。
 */
internal fun chooseMediaSource(
    carPlayConnected: Boolean,
    ownPresent: Boolean,
    localPlaying: Boolean,
    localCurrent: Boolean,
    localPaused: Boolean,
    localWithMetadata: Boolean,
): MediaSourceChoice = if (carPlayConnected) {
    if (ownPresent) MediaSourceChoice.CARPLAY else MediaSourceChoice.NONE
} else when {
    localPlaying -> MediaSourceChoice.LOCAL_PLAYING
    localCurrent -> MediaSourceChoice.LOCAL_CURRENT
    localPaused -> MediaSourceChoice.LOCAL_PAUSED
    localWithMetadata -> MediaSourceChoice.LOCAL_WITH_METADATA
    else -> MediaSourceChoice.NONE
}

class AndroidSystemSource(
    private val context: Context,
    private val carSystemMutableFlow: MutableStateFlow<CarSystemInfo>
) {
    private val app = context.applicationContext

    /** DisplayManager / MediaSessionManager 的回调统一挂主线程 */
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 逆地理编码 + 天气（Open-Meteo），由定位回调驱动 */
    private val locationWeather = LocationWeatherSource(app, carSystemMutableFlow)

    // ---------------------------------------------------------------------
    // 屏幕
    // ---------------------------------------------------------------------

    private var displayManager: DisplayManager? = null

    /**
     * 屏幕旋转 / 尺寸 / 安全区变化监听。
     * DisplayManager 的回调需要指定 Handler，这里统一挂主线程。
     */
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            refreshDisplays()
        }

        override fun onDisplayRemoved(displayId: Int) {
            refreshDisplays()
        }

        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                refreshMainDisplay()
            }
            refreshInstrumentDisplay()
        }
    }

    /**
     * 注册 DisplayListener，并立即读取一次主中控屏状态。
     */
    private fun observeDisplay() {
        if (displayManager != null) {
            Log.i(TAG, "observeDisplay: 已注册过屏幕监听，忽略重复调用")
            return
        }
        displayManager = app.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        displayManager?.registerDisplayListener(displayListener, mainHandler)
        refreshDisplays()
    }

    fun stopObserveDisplay() {
        displayManager?.let {
            try {
                it.unregisterDisplayListener(displayListener)
            } catch (_: Exception) {
            }
        }
        displayManager = null
    }

    // ---------------------------------------------------------------------
    // 定位
    // ---------------------------------------------------------------------

    private var locationManager: LocationManager? = null

    private val locationListener: LocationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            // MutableStateFlow.update{} 本身线程安全，这里直接更新
            carSystemMutableFlow.update { old ->
                val info = old.locationWeatherInfo.copy(
                    timestampMs = System.currentTimeMillis(),
                    latitude = location.latitude,
                    longitude = location.longitude
                )
                old.copy(locationWeatherInfo = info)
            }
            locationWeather.onLocation(location.latitude, location.longitude)
        }

        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    /**
     * 监听定位，更新经纬度与时间戳；城市名/地址/天气需要上层逆地理编码或联网接口。
     */
    private fun observeLocation() {
        if (!hasLocationPermission()) {
            Log.w(TAG, "observeLocation: 缺少定位权限，跳过")
            return
        }
        if (locationManager != null) {
            Log.i(TAG, "observeLocation: 已注册过定位监听，忽略重复调用")
            return
        }
        locationManager = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val manager = locationManager ?: return
        // 优先 GPS；不可用则退网络定位
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        for (provider in providers) {
            try {
                if (!manager.isProviderEnabled(provider)) continue
                manager.requestLocationUpdates(
                    provider,
                    LOCATION_INTERVAL_MS,
                    LOCATION_MIN_DISTANCE_M,
                    locationListener
                )
                // 有些车机/手机不会立刻回调，先取一次最后已知位置
                manager.getLastKnownLocation(provider)?.let { location ->
                    locationListener.onLocationChanged(location)
                }
                break
            } catch (e: SecurityException) {
                Log.e(TAG, "observeLocation: 定位权限被拒绝", e)
                return
            } catch (e: IllegalArgumentException) {
                // 设备没有该 provider，换下一个
                Log.w(TAG, "observeLocation: provider 不存在，尝试下一个: $provider", e)
            }
        }
    }

    private fun stopObserveLocation() {
        locationManager?.let {
            try {
                it.removeUpdates(locationListener)
            } catch (_: Exception) {
            }
        }
        locationManager = null
    }

    // ---------------------------------------------------------------------
    // 媒体：MediaSessionManager（主）+ A2DP Sink 广播（兜底）
    // ---------------------------------------------------------------------

    private var mediaSessionManager: MediaSessionManager? = null
    private var mediaController: MediaController? = null
    private var mediaCallbackRegistered = false
    private var mediaAccessWarned = false

    /** 观察 CarPlay 连接状态：连接/断开时重新挑选音乐卡片音源（CarPlay 通道 ↔ 本机媒体） */
    private val mediaScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var carPlayConnectionJob: Job? = null

    private fun observeCarPlayConnection() {
        if (carPlayConnectionJob != null) return
        carPlayConnectionJob = mediaScope.launch {
            carSystemMutableFlow
                .map { it.carPlayInfo.isConnection }
                .distinctUntilChanged()
                .collect { connected ->
                    Log.i(TAG, "CarPlay connection changed: $connected -> refresh media selection")
                    refreshMediaSessions()
                }
        }
    }

    /** 当前活跃媒体会话变化（切歌、换 App、暂停/播放都会回调） */
    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            syncMediaController(controllers ?: emptyList())
        }

    /** 选中会话的元数据 / 状态变化 */
    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishMediaInfo(mediaController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishMediaInfo(mediaController)
        }

        override fun onSessionDestroyed() {
            unbindMediaController()
            carSystemMutableFlow.update { old ->
                old.copy(bluetoothMediaInfo = BluetoothMediaInfo.Empty)
            }
        }
    }

    /** A2DP Sink 广播兜底：只维护播放状态，元数据由 MediaSession 提供 */
    private val a2dpReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            intent ?: return
            // 已有 MediaSession 时以会话为准，忽略 A2DP 状态，避免两路数据互相覆盖
            if (mediaController != null) return

            when (intent.action) {
                ACTION_A2DP_PLAYING -> {
                    val state = intent.getIntExtra("android.bluetooth.profile.extra.STATE", -1)
                    val playState = when (state) {
                        A2DP_STATE_PLAYING -> BluetoothPlayState.PLAYING
                        A2DP_STATE_NOT_PLAYING -> BluetoothPlayState.PAUSED
                        else -> return
                    }
                    updatePlayStateOnly(playState)
                }

                ACTION_A2DP_CONNECTION -> {
                    val state = intent.getIntExtra("android.bluetooth.profile.extra.STATE", -1)
                    if (state == A2DP_STATE_DISCONNECTED) {
                        updatePlayStateOnly(BluetoothPlayState.STOPPED)
                    }
                }
            }
        }
    }
    private var a2dpReceiverRegistered = false

    /** 系统媒体音量变化（硬件键/其它 App 调整）→ 重新发布，保证滑条跟随真实音量 */
    private val volumeReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != ACTION_VOLUME_CHANGED) return
            val controller = mediaController ?: return
            if (intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1) != AudioManager.STREAM_MUSIC) {
                return
            }
            publishMediaInfo(controller)
        }
    }
    private var volumeReceiverRegistered = false

    /**
     * 注册媒体监听：
     * 1. MediaSessionManager（需要通知使用权，能拿到歌名/歌手/专辑）；
     * 2. A2DP Sink 广播（无需额外权限，只能拿到播放/连接状态）。
     */
    private fun observeMedia() {
        observeMediaSessions()
        observeCarPlayConnection()
        registerA2dpReceiver()
        registerVolumeReceiver()
    }

    private fun stopObserveMedia() {
        carPlayConnectionJob?.cancel()
        carPlayConnectionJob = null
        unbindMediaController()
        mediaSessionManager?.let {
            try {
                it.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            } catch (_: Exception) {
            }
        }
        mediaSessionManager = null
        unregisterA2dpReceiver()
        unregisterVolumeReceiver()
    }

    /**
     * 重新读取一次媒体会话。
     * 适用场景：用户刚授予“通知使用权”后回到页面调用，或 onResume 时兜底刷新。
     */
    fun refreshMediaSessions() {
        if (mediaSessionManager == null) {
            observeMediaSessions()
        }
        val manager = mediaSessionManager ?: return
        if (!hasMediaSessionAccess()) return
        try {
            syncMediaController(manager.getActiveSessions(mediaListenerComponent()))
        } catch (e: SecurityException) {
            logMediaAccessMissing(e)
        }
    }

    private fun observeMediaSessions() {
        if (mediaSessionManager != null) return
        mediaSessionManager = app.getSystemService(MediaSessionManager::class.java)
        val manager = mediaSessionManager
        if (manager == null) {
            Log.w(TAG, "observeMediaSessions: 当前设备不支持 MediaSessionManager")
            return
        }
        if (!hasMediaSessionAccess()) {
            logMediaAccessMissing(null)
            return
        }
        try {
            // 必须传入本应用的 NotificationListener 组件；传 null 时系统会要求
            // MEDIA_CONTENT_CONTROL 签名权限并抛 SecurityException（"Missing permission to control media"）。
            manager.addOnActiveSessionsChangedListener(
                sessionsChangedListener,
                mediaListenerComponent(),
                mainHandler,
            )
            syncMediaController(manager.getActiveSessions(mediaListenerComponent()))
        } catch (e: SecurityException) {
            logMediaAccessMissing(e)
        } catch (e: Exception) {
            Log.e(TAG, "observeMediaSessions: 注册媒体会话监听失败", e)
        }
    }

    /**
     * 从活跃会话里挑一个用于展示。
     *
     * 音乐卡片的音源按 CarPlay 连接状态切换（两条链路彼此独立）：
     * - 已连接 CarPlay：只绑定引擎的 CarPlay MediaSession（iPhone 正在播放/空闲），
     *   不再绑定车机本机的第三方播放器；iPhone 空闲时显示可点的「iPhone 音乐」卡；
     * - 未连接 CarPlay：绑定车机本机的第三方媒体（正在播放 → 当前会话 → 暂停 → 有元数据）。
     * 本 app 包名的会话就是引擎的 `CarPlayMediaSessionService`。
     */
    private fun syncMediaController(controllers: List<MediaController>) {
        val ownCarPlay = controllers.firstOrNull { it.packageName == app.packageName }
        val others = controllers.filter { it.packageName != app.packageName }
        val current = mediaController
        val carPlayConnected = carSystemMutableFlow.value.carPlayInfo.isConnection
        val playingOther = others.firstOrNull { isPlaying(it) }
        val currentOther = current?.takeIf { old ->
            old.packageName != app.packageName && controllers.any { it.sessionToken == old.sessionToken }
        }
        val pausedOther = others.firstOrNull { playStateOf(it) == BluetoothPlayState.PAUSED }
        val withMetadata = others.firstOrNull { runCatching { it.metadata != null }.getOrDefault(false) }
        val chosen = when (
            chooseMediaSource(
                carPlayConnected = carPlayConnected,
                ownPresent = ownCarPlay != null,
                localPlaying = playingOther != null,
                localCurrent = currentOther != null,
                localPaused = pausedOther != null,
                localWithMetadata = withMetadata != null,
            )
        ) {
            MediaSourceChoice.CARPLAY -> ownCarPlay
            MediaSourceChoice.LOCAL_PLAYING -> playingOther
            MediaSourceChoice.LOCAL_CURRENT -> currentOther
            MediaSourceChoice.LOCAL_PAUSED -> pausedOther
            MediaSourceChoice.LOCAL_WITH_METADATA -> withMetadata
            MediaSourceChoice.NONE -> null
        }

        if (chosen?.sessionToken == current?.sessionToken) {
            // 同一个会话：只刷新元数据/状态，不重复注册回调
            publishMediaInfo(chosen)
            return
        }
        bindMediaController(chosen)
    }

    private fun bindMediaController(controller: MediaController?) {
        unbindMediaController()
        mediaController = controller
        if (controller == null) {
            carSystemMutableFlow.update { old ->
                old.copy(bluetoothMediaInfo = BluetoothMediaInfo.Empty)
            }
            return
        }
        Log.i(TAG, "bindMediaController: package=${controller.packageName} state=${playStateOf(controller)}")
        // 切换会话时先清掉上一会话的元数据，避免新会话（例如 iPhone 暂无歌曲）沿用旧歌名/封面。
        carSystemMutableFlow.update { old ->
            old.copy(
                bluetoothMediaInfo = BluetoothMediaInfo.Empty.copy(
                    volumePercent = currentMediaVolumePercent(),
                )
            )
        }
        try {
            controller.registerCallback(mediaCallback, mainHandler)
            mediaCallbackRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "bindMediaController: 注册 MediaController 回调失败", e)
        }
        publishMediaInfo(controller)
    }

    private fun unbindMediaController() {
        val controller = mediaController ?: return
        if (mediaCallbackRegistered) {
            try {
                controller.unregisterCallback(mediaCallback)
            } catch (_: Exception) {
            }
            mediaCallbackRegistered = false
        }
        mediaController = null
    }

    /**
     * 把选中会话的元数据写入 `CarSystemInfo.bluetoothMediaInfo`。
     * 注意：iPhone 走普通蓝牙（A2DP/AVRCP）时，部分车机只暴露标题/歌手，不暴露封面与进度。
     */
    private fun publishMediaInfo(controller: MediaController?) {
        if (controller == null) {
            carSystemMutableFlow.update { old ->
                old.copy(bluetoothMediaInfo = BluetoothMediaInfo.Empty)
            }
            return
        }
        val metadata = runCatching { controller.metadata }.getOrNull()
        val playState = playStateOf(controller)
        val ownPackage = controller.packageName == app.packageName

        // 会话存在但没有元数据（iPhone 空闲 / 导航语音 / 提示音 / 来电铃声）：保留上一首的标题，只更新播放状态，
        // 避免界面闪一下 “--”。真正的停止由 onSessionDestroyed + A2DP 断开负责清空。
        // 对引擎的 CarPlay 会话要保留“来自 CarPlay”的标记和可控制性：iPhone 还没播放音乐时，
        // 首页音乐卡仍需显示可点的播放键，点按后经 iAP2 MediaRemote 让 iPhone 开始播放。
        if (metadata == null) {
            val actions = runCatching { controller.playbackState?.actions }.getOrNull() ?: 0L
            val controlsAvailable = ownPackage && actions != 0L
            carSystemMutableFlow.update { old ->
                val merged = mergeMediaMetadata(
                    previous = old.bluetoothMediaInfo,
                    title = "",
                    artist = "",
                    album = "",
                    playState = playState
                )
                old.copy(
                    bluetoothMediaInfo = if (ownPackage) {
                        merged.copy(
                            fromCarPlay = true,
                            volumePercent = currentMediaVolumePercent(),
                            canPlayPause = controlsAvailable,
                            canSkipNext = controlsAvailable,
                            canSkipPrevious = controlsAvailable,
                            canSeek = false,
                        )
                    } else {
                        merged.copy(fromCarPlay = false)
                    }
                )
            }
            return
        }

        val title = metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: ""
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: ""
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""

        val playback = runCatching { controller.playbackState }.getOrNull()
        val durationMs = runCatching {
            metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
        }.getOrDefault(-1L)
        val positionMs = playback?.position?.takeIf { it >= 0L } ?: -1L
        val speed = playback?.playbackSpeed?.takeIf { it > 0f } ?: 1f
        val volume = currentMediaVolumePercent()
        val artworkBytes = readArtwork(metadata)
        val actions = playback?.actions ?: 0L
        // 引擎的 CarPlay 会话把“上一首/下一首”映射成 Media3 的 SEEK_TO_NEXT/PREVIOUS 命令，
        // 旧版 MediaSession 动作位里不一定带 SKIP_TO_NEXT/SKIP_TO_PREVIOUS；只要会话声明了
        // 可用控制（actions 非 0），就按可播放/可切歌处理，避免首页按钮被误判为禁用。
        val ownCarPlaySession = ownPackage
        val controlsAvailable = actions != 0L
        val canPlayPause = if (ownCarPlaySession) {
            controlsAvailable
        } else {
            actions and (
                PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE
                ) != 0L
        }
        val canSkipNext = if (ownCarPlaySession) {
            controlsAvailable
        } else {
            actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L
        }
        val canSkipPrevious = if (ownCarPlaySession) {
            controlsAvailable
        } else {
            actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L
        }
        val canSeek = if (ownCarPlaySession) {
            false
        } else {
            actions and PlaybackState.ACTION_SEEK_TO != 0L
        }

        carSystemMutableFlow.update { old ->
            old.copy(
                bluetoothMediaInfo = mergeMediaMetadata(
                    previous = old.bluetoothMediaInfo,
                    title = title,
                    artist = artist,
                    album = album,
                    playState = playState
                ).copy(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    volumePercent = volume,
                    playbackSpeed = speed,
                    positionUpdatedAtMs = if (positionMs >= 0L) System.currentTimeMillis() else 0L,
                    canPlayPause = canPlayPause,
                    canSkipNext = canSkipNext,
                    canSkipPrevious = canSkipPrevious,
                    canSeek = canSeek,
                    artworkBytes = if (artworkBytes != null) artworkBytes else old.bluetoothMediaInfo.artworkBytes,
                    artworkHash = artworkBytes?.contentHashCode() ?: 0,
                    fromCarPlay = ownCarPlaySession,
                )
            )
        }
    }

    private fun mediaListenerComponent(): ComponentName =
        ComponentName(app, MediaNotificationListenerService::class.java)

    /** 读取封面：优先 Bitmap（ALBUM_ART > ART > DISPLAY_ICON）；Bitmap 为空时回退到封面 URI。 */
    private fun readArtwork(metadata: MediaMetadata): ByteArray? = runCatching {
        val bitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (bitmap != null) {
            val out = java.io.ByteArrayOutputStream()
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            return@runCatching out.toByteArray()
        }
        // 部分播放器只给封面 URI，此时 Bitmap 为空，尝试从 URI 读取原始图片字节。
        val uri = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
        if (!uri.isNullOrBlank()) {
            app.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
                val bytes = input.readBytes()
                if (bytes.isNotEmpty() && bytes.size <= 4 * 1024 * 1024) return@runCatching bytes
            }
        }
        null
    }.getOrNull()

    private fun currentMediaVolumePercent(): Int {
        val audio = app.getSystemService(AudioManager::class.java) ?: return -1
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return -1
        return (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max).roundToInt()
    }

    /** A2DP 兜底：只更新播放状态，保留已有标题（若有） */
    private fun updatePlayStateOnly(playState: BluetoothPlayState) {
        carSystemMutableFlow.update { old ->
            old.copy(bluetoothMediaInfo = old.bluetoothMediaInfo.copy(playState = playState))
        }
    }

    private fun registerVolumeReceiver() {
        if (volumeReceiverRegistered) return
        val filter = IntentFilter(ACTION_VOLUME_CHANGED)
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(volumeReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                app.registerReceiver(volumeReceiver, filter)
            }
            volumeReceiverRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "registerVolumeReceiver: 注册音量广播失败", e)
        }
    }

    private fun unregisterVolumeReceiver() {
        if (!volumeReceiverRegistered) return
        try {
            app.unregisterReceiver(volumeReceiver)
        } catch (_: Exception) {
        }
        volumeReceiverRegistered = false
    }

    private fun registerA2dpReceiver() {
        if (a2dpReceiverRegistered) return
        val filter = IntentFilter(ACTION_A2DP_CONNECTION).apply {
            addAction(ACTION_A2DP_PLAYING)
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(a2dpReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                app.registerReceiver(a2dpReceiver, filter)
            }
            a2dpReceiverRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "registerA2dpReceiver: 注册 A2DP 广播失败", e)
        }
    }

    private fun unregisterA2dpReceiver() {
        if (!a2dpReceiverRegistered) return
        try {
            app.unregisterReceiver(a2dpReceiver)
        } catch (_: Exception) {
        }
        a2dpReceiverRegistered = false
    }

    private fun isPlaying(controller: MediaController): Boolean {
        return playStateOf(controller) == BluetoothPlayState.PLAYING
    }

    private fun playStateOf(controller: MediaController): BluetoothPlayState {
        val state = runCatching { controller.playbackState?.state }.getOrNull()
        return when (state) {
            PlaybackState.STATE_PLAYING,
            PlaybackState.STATE_BUFFERING,
            PlaybackState.STATE_CONNECTING -> BluetoothPlayState.PLAYING

            PlaybackState.STATE_PAUSED,
            PlaybackState.STATE_STOPPED,
            PlaybackState.STATE_NONE -> BluetoothPlayState.PAUSED

            else -> BluetoothPlayState.STOPPED
        }
    }

    /**
     * 是否具备读取活跃媒体会话的权限：
     * - 已授予“通知使用权”（本 App 的 MediaNotificationListenerService 在列表中）；或
     * - 系统签名的 `MEDIA_CONTENT_CONTROL`（普通 App 拿不到）。
     */
    fun hasMediaSessionAccess(): Boolean {
        val notificationAccess = runCatching {
            val enabled = Settings.Secure.getString(
                app.contentResolver,
                "enabled_notification_listeners"
            ) ?: return@runCatching false
            val component = ComponentName(app, MediaNotificationListenerService::class.java)
            enabled.contains(component.flattenToString(), ignoreCase = true)
        }.getOrDefault(false)
        if (notificationAccess) return true

        val mediaContentControl = ContextCompat.checkSelfPermission(
            app,
            "android.permission.MEDIA_CONTENT_CONTROL"
        ) == PackageManager.PERMISSION_GRANTED
        return mediaContentControl
    }

    /** 打开系统的“通知使用权”设置页，让用户给本 App 授权 */
    fun openMediaSessionAccessSettings() {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "openMediaSessionAccessSettings: 无法打开通知使用权设置", e)
        }
    }

    // ---------------------------------------------------------------------
    // 媒体控制（作用于当前绑定的 MediaController）
    // ---------------------------------------------------------------------

    /**
     * 需要时重新拉取活跃会话：CarPlay 会话刚变为 active、或监听回调漏掉时，
     * 按钮已可点但还没绑定 controller，点击前兜底重试一次。
     */
    private fun ensureMediaController(): MediaController? {
        mediaController?.let { return it }
        refreshMediaSessions()
        return mediaController
    }

    /** 播放/暂停切换；无可用控制器时先刷新再忽略 */
    fun togglePlayPause() {
        val controller = ensureMediaController() ?: run {
            Log.w(TAG, "togglePlayPause: 没有可用的媒体会话")
            return
        }
        val state = runCatching { controller.playbackState?.state }.getOrNull()
        val playing = state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_BUFFERING ||
            state == PlaybackState.STATE_CONNECTING
        Log.i(TAG, "togglePlayPause: package=${controller.packageName} state=$state playing=$playing")
        runCatching {
            if (playing) controller.transportControls.pause() else controller.transportControls.play()
        }.onFailure { Log.w(TAG, "togglePlayPause failed", it) }
    }

    fun skipNext() {
        val controller = ensureMediaController() ?: return
        Log.i(TAG, "skipNext: package=${controller.packageName}")
        runCatching { controller.transportControls.skipToNext() }
            .onFailure { Log.w(TAG, "skipNext failed", it) }
    }

    fun skipPrevious() {
        val controller = ensureMediaController() ?: return
        Log.i(TAG, "skipPrevious: package=${controller.packageName}")
        runCatching { controller.transportControls.skipToPrevious() }
            .onFailure { Log.w(TAG, "skipPrevious failed", it) }
    }

    fun seekTo(positionMs: Long) {
        if (positionMs < 0L) return
        val controller = ensureMediaController() ?: return
        runCatching { controller.transportControls.seekTo(positionMs) }
            .onFailure { Log.w(TAG, "seekTo failed", it) }
    }

    fun setMediaVolume(percent: Int) {
        val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (max * percent.coerceIn(0, 100) / 100f).roundToInt()
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
            .onFailure { Log.w(TAG, "setStreamVolume failed", it) }
        // 立即回读一次，避免等待广播造成滑条回跳
        mediaController?.let { publishMediaInfo(it) }
    }

    private fun logMediaAccessMissing(error: Exception?) {
        if (mediaAccessWarned) return
        mediaAccessWarned = true
        if (error == null) {
            Log.w(
                TAG,
                "媒体元数据不可用：未授予通知使用权（Settings > 通知使用权 > CarPlay-Geely），" +
                    "已降级为 A2DP 播放状态"
            )
        } else {
            Log.w(TAG, "媒体元数据不可用：getActiveSessions 被拒绝，已降级为 A2DP 播放状态", error)
        }
    }

    // ---------------------------------------------------------------------
    // 生命周期
    // ---------------------------------------------------------------------

    /** 开始监听（屏幕 + 定位 + 媒体） */
    fun startObserve() {
        observeDisplay()
        observeLocation()
        observeMedia()
    }

    /** 停止监听并释放资源 */
    fun stopObserve() {
        stopObserveDisplay()
        stopObserveLocation()
        stopObserveMedia()
        locationWeather.stop()
    }

    // ---------------------------------------------------------------------
    // 显示信息
    // ---------------------------------------------------------------------

    /**
     * 主动刷新主中控屏 + 仪表屏。
     * 屏幕旋转、分屏、窗口尺寸变化、安全区变化都会触发；public 便于 Activity 的 onConfigurationChanged 强制刷新。
     */
    fun refreshDisplays() {
        refreshMainDisplay()
        refreshInstrumentDisplay()
    }

    /** 主动刷新主中控屏信息 */
    fun refreshMainDisplay() {
        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val state = readDisplayState(defaultDisplay, DisplayId.MAIN_HU)
        carSystemMutableFlow.update { old ->
            old.copy(mainHubDisplayState = state)
        }
    }

    /**
     * 读取仪表屏信息。
     * 车机通常有两块屏：DEFAULT_DISPLAY 是主中控屏，另一块 private display 是仪表屏。
     * 找不到仪表屏（手机 / 模拟器）时写回空状态，避免上层读到旧值。
     */
    private fun refreshInstrumentDisplay() {
        val manager = displayManager ?: return
        val instrumentDisplay = findInstrumentDisplay(manager.displays)
        val state = instrumentDisplay?.let {
            readDisplayState(it, DisplayId.INSTRUMENT)
        } ?: DeviceDisplayState(displayId = DisplayId.INSTRUMENT)

        carSystemMutableFlow.update { old ->
            old.copy(instrumentDisplayState = state)
        }
    }

    /**
     * 在非默认屏里找仪表屏，按优先级：
     * 1) Display.name 命中仪表屏关键字（各车厂命名不同）；
     * 2) FLAG_PRIVATE 的非默认屏（Android Automotive 常把乘客/仪表屏标记为 private）；
     * 3) 任意一块有效且亮着的非默认屏。
     */
    private fun findInstrumentDisplay(displays: Array<Display>): Display? {
        val candidates = displays.filter { it.displayId != Display.DEFAULT_DISPLAY }
        if (candidates.isEmpty()) return null

        candidates.firstOrNull { display ->
            INSTRUMENT_NAME_HINTS.any { hint -> display.name.contains(hint, ignoreCase = true) }
        }?.let { return it }

        candidates.firstOrNull { display ->
            (display.flags and Display.FLAG_PRIVATE) != 0
        }?.let { return it }

        return candidates.firstOrNull { display ->
            display.state == Display.STATE_ON && display.isValid
        }
    }

    /** 单块屏的物理尺寸 / DPI / 旋转 / 安全区快照 */
    @Suppress("DEPRECATION")
    private fun readDisplayState(display: Display, displayId: DisplayId): DeviceDisplayState {
        val displayContext = app.createDisplayContext(display)
        val metrics = DisplayMetrics().also { display.getRealMetrics(it) }
        val bounds = currentWindowBounds(displayContext)

        return DeviceDisplayState(
            displayId = displayId,
            physicalWidth = bounds?.width() ?: metrics.widthPixels,
            physicalHeight = bounds?.height() ?: metrics.heightPixels,
            dpi = if (metrics.densityDpi > 0) metrics.densityDpi
            else displayContext.resources.displayMetrics.densityDpi,
            orientation = display.rotation.toDisplayOrientation(),
            systemSafeInset = currentSafeInset(displayContext)
        )
    }

    /** API30+ 使用 WindowMetrics（displayContext 对应哪块屏就取哪块屏）；低版本返回 null 用 getRealMetrics 兜底 */
    private fun currentWindowBounds(displayContext: Context): Rect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val wm = displayContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            ?: return null
        return wm.currentWindowMetrics.bounds
    }

    /** 系统栏 + 刘海安全区；API30 以下没有标准 API，返回空安全区 */
    private fun currentSafeInset(displayContext: Context): SafeInset {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return SafeInset.Empty
        val wm = displayContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            ?: return SafeInset.Empty
        val insets = wm.currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(WindowInsets.Type.systemBars())
        return SafeInset(
            left = insets.left,
            top = insets.top,
            right = insets.right,
            bottom = insets.bottom
        )
    }

    /** 屏幕旋转方向映射；180° 归为 PORTRAIT（模型里没有“反向竖屏”） */
    private fun Int.toDisplayOrientation(): DisplayOrientation = when (this) {
        Surface.ROTATION_0 -> DisplayOrientation.PORTRAIT
        Surface.ROTATION_90 -> DisplayOrientation.LANDSCAPE
        Surface.ROTATION_180 -> DisplayOrientation.PORTRAIT
        Surface.ROTATION_270 -> DisplayOrientation.LANDSCAPE_REVERSE
        else -> DisplayOrientation.UNKNOWN
    }

    /** 定位权限是否已授予；未授予时不注册监听，避免 SecurityException 与 lint MissingPermission */
    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            app, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            app, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    companion object {
        private const val TAG = "AndroidSystemSource"

        // 系统音量变化广播是 hidden 常量，这里用字面量，避免反射/编译期隐藏 API 引用。
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"

        private const val LOCATION_INTERVAL_MS = 3_000L
        private const val LOCATION_MIN_DISTANCE_M = 10f

        /** A2DP Sink 广播（车机作为接收端）：只能拿到连接/播放状态，不含元数据 */
        private const val ACTION_A2DP_CONNECTION =
            "android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED"
        private const val ACTION_A2DP_PLAYING =
            "android.bluetooth.a2dp-sink.profile.action.PLAYING_STATE_CHANGED"
        private const val A2DP_STATE_DISCONNECTED = 0
        private const val A2DP_STATE_PLAYING = 10
        private const val A2DP_STATE_NOT_PLAYING = 11

        /** 仪表屏常见命名关键字，按需补充车厂私有命名 */
        private val INSTRUMENT_NAME_HINTS = listOf(
            "cluster",
            "instrument",
            "dashboard",
            "gauge",
            "meter",
            "仪表",
        )
    }
}

/**
 * 合并新旧媒体元数据，做“空标题防抖”。
 *
 * 导航语音、提示音、来电铃声等会临时创建一个“有播放状态、没有标题/歌手”的媒体会话；
 * 如果直接用空标题覆盖，界面会闪一下“--”。这里在**标题与歌手都为空**时保留旧值，
 * 仅更新播放状态；部分字段为空时也保留该字段的旧值。
 */
internal fun mergeMediaMetadata(
    previous: BluetoothMediaInfo,
    title: String,
    artist: String,
    album: String,
    playState: BluetoothPlayState
): BluetoothMediaInfo {
    val hasTitle = title.isNotBlank()
    val hasArtist = artist.isNotBlank()

    // 导航语音这类“无标题会话”：不动标题/歌手/专辑，只同步播放状态
    if (!hasTitle && !hasArtist) {
        return previous.copy(playState = playState)
    }

    return previous.copy(
        title = if (hasTitle) title else previous.title,
        artist = if (hasArtist) artist else previous.artist,
        album = album.ifBlank { previous.album },
        playState = playState
    )
}
