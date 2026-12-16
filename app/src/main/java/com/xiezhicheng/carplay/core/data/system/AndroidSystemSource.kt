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

 
    private val mediaSource = AndroidMediaSource(app, carSystemMutableFlow)

    // ---------------------------------------------------------------------
    // 生命周期
    // ---------------------------------------------------------------------

    /** 开始监听（屏幕 + 定位 + 媒体） */
    fun startObserve() {
        observeDisplay()
        observeLocation()
        mediaSource.observeMedia()
    }

    /** 停止监听并释放资源 */
    fun stopObserve() {
        stopObserveDisplay()
        stopObserveLocation()
        mediaSource.stopObserveMedia()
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


    // ---------------------------------------------------------------------
    // 媒体（委托 AndroidMediaSource，保持对外 API 不变）
    // ---------------------------------------------------------------------

    fun refreshMediaSessions() = mediaSource.refreshMediaSessions()

    fun hasMediaSessionAccess(): Boolean = mediaSource.hasMediaSessionAccess()

    fun openMediaSessionAccessSettings() = mediaSource.openMediaSessionAccessSettings()

    fun togglePlayPause() = mediaSource.togglePlayPause()

    fun skipNext() = mediaSource.skipNext()

    fun skipPrevious() = mediaSource.skipPrevious()

    fun seekTo(positionMs: Long) = mediaSource.seekTo(positionMs)

    fun setMediaVolume(percent: Int) = mediaSource.setMediaVolume(percent)

    companion object {
        private const val TAG = "AndroidSystemSource"

        private const val LOCATION_INTERVAL_MS = 3_000L
        private const val LOCATION_MIN_DISTANCE_M = 10f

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
