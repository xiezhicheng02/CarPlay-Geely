package com.xiezhicheng.carplay.core.data.system

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 读取Android标准系统API数据源
 * 屏幕信息、普通蓝牙A2DP媒体、定位位置
 */
class AndroidSystemSource(
    private val context: Context,
    private val carSystemMutableFlow: MutableStateFlow<CarSystemInfo>,
    private val scope: CoroutineScope
) {

    private val mainHandler = Handler(Looper.getMainLooper())

    /** 屏幕旋转/尺寸变化监听：只在主中控屏(DEFAULT_DISPLAY)变化时刷新 */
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

    private var displayManager: DisplayManager? = null
    private var locationListener: LocationListener? = null
    private var bluetoothMediaReceiver: BroadcastReceiver? = null
    private var bluetoothReceiverRegistered = false

    /** 开启监听 */
    fun startObserve() {
        observeDisplay()
        observeLocation()
        observeBluetoothA2dpMedia()
    }

    /** 停止监听，释放资源 */
    fun stopObserve() {
        displayManager?.let {
            try {
                it.unregisterDisplayListener(displayListener)
            } catch (_: Exception) {
            }
        }
        displayManager = null

        locationListener?.let {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            try {
                lm?.removeUpdates(it)
            } catch (_: Exception) {
            }
        }
        locationListener = null

        if (bluetoothReceiverRegistered) {
            bluetoothMediaReceiver?.let {
                try {
                    context.unregisterReceiver(it)
                } catch (_: Exception) {
                }
            }
            bluetoothReceiverRegistered = false
        }
        bluetoothMediaReceiver = null
    }

    /**
     * 注册 DisplayListener（含屏幕旋转），并立即读取一次主中控屏状态。
     * 注意：DisplayManager 的回调需要 Handler 指定线程，挂主线程即可。
     */
    private fun observeDisplay() {
        //获取系统中的屏幕服务，
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return

        if (displayManager !== dm) {
            displayManager?.let {
                try {
                    it.unregisterDisplayListener(displayListener)
                } catch (_: Exception) {
                }
            }
            displayManager = dm
            dm.registerDisplayListener(displayListener, mainHandler)
        }

        refreshDisplays()
    }

    /**
     * 主动刷新主中控屏 + 仪表屏；屏幕旋转、分屏/窗口尺寸变化、安全区变化都会走这里。
     * public 便于外部（如 Activity 的 onConfigurationChanged）按需强制刷新。
     */
    fun refreshDisplays() {
        refreshMainDisplay()
        refreshInstrumentDisplay()
    }

    /**
     * 主动刷新主中控屏信息；屏幕旋转、分屏/窗口尺寸变化、安全区变化都会走这里。
     * public 便于外部（如 Activity 的 onConfigurationChanged）按需强制刷新。
     */
    fun refreshMainDisplay() {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
        val defaultDisplay = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return

        val state = readDisplayState(defaultDisplay, DisplayId.MAIN_HU)

        carSystemMutableFlow.update { old ->
            old.copy(mainHubDisplayState = state)
        }
    }

    /**
     * 读取仪表屏信息。
     * 车机通常有两块屏：DEFAULT_DISPLAY 是主中控屏，另一块 private display 是仪表屏。
     * 找不到仪表屏（手机/模拟器）时写回空状态，避免上层读到旧值。
     */
    private fun refreshInstrumentDisplay() {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
        val instrumentDisplay = findInstrumentDisplay(dm.displays)
        val state = instrumentDisplay?.let {
            readDisplayState(it, DisplayId.INSTRUMENT)
        } ?: DeviceDisplayState(displayId = DisplayId.INSTRUMENT)

        carSystemMutableFlow.update { old ->
            old.copy(instrumentDisplayState = state)
        }
    }

    /**
     * 在非默认屏里找仪表屏，按优先级：
     * 1) Display.name 命中仪表屏关键字（各车厂命名不同，如 "cluster"/"instrument"/"dashboard"）
     * 2) FLAG_PRIVATE 的非默认屏（Android Automotive 常把乘客/仪表屏标记为 private）
     * 3) 任意一块有效且亮着的非默认屏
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

    /** 单块屏的物理尺寸/DPI/旋转/安全区快照 */
    @Suppress("DEPRECATION")
    private fun readDisplayState(display: Display, displayId: DisplayId): DeviceDisplayState {
        val displayContext = context.createDisplayContext(display)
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


    /** API30+ 使用 WindowMetrics（displayContext 对应哪块屏就取哪块屏）；低版本返回 null 走 getRealMetrics 兜底 */
    private fun currentWindowBounds(displayContext: Context): Rect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val wm = displayContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return null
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

    /** 屏幕旋转方向映射；180° 竖屏模型里没有“反向竖屏”，统一归为 PORTRAIT */
    private fun Int.toDisplayOrientation(): DisplayOrientation = when (this) {
        Surface.ROTATION_0 -> DisplayOrientation.PORTRAIT
        Surface.ROTATION_90 -> DisplayOrientation.LANDSCAPE
        Surface.ROTATION_180 -> DisplayOrientation.PORTRAIT
        Surface.ROTATION_270 -> DisplayOrientation.LANDSCAPE_REVERSE
        else -> DisplayOrientation.UNKNOWN
    }

    /** 监听定位，更新经纬度时间戳；城市地址需要上层逆地理编码 */
    private fun observeLocation() {
        if (locationListener != null) return
        if (!hasLocationPermission()) return
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                scope.launch(Dispatchers.IO) {
                    carSystemMutableFlow.update { old ->
                        val lw = old.locationWeatherInfo.copy(
                            timestampMs = System.currentTimeMillis(),
                            latitude = location.latitude,
                            longitude = location.longitude
                        )
                        old.copy(locationWeatherInfo = lw)
                    }
                }
            }

            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        locationListener = listener

        // 无权限或设备无 GPS 时忽略；GPS 不可用则尝试网络定位
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        for (provider in providers) {
            try {
                if (!lm.isProviderEnabled(provider)) continue
                lm.requestLocationUpdates(provider, LOCATION_INTERVAL_MS, LOCATION_MIN_DISTANCE_M, listener)
                break
            } catch (_: SecurityException) {
                return
            } catch (_: IllegalArgumentException) {
                // 设备没有该 provider，换下一个
            }
        }
    }

    /** 定位权限是否已授予；未授予时不注册监听，避免 SecurityException 与 lint MissingPermission */
    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * 监听普通蓝牙A2DP AVRCP媒体广播
     * 注意：仅未建立CarPlay会话；CarPlay媒体由CarPlayProtocolSource处理
     */
    private fun observeBluetoothA2dpMedia() {
        if (bluetoothMediaReceiver != null) return
        // 示例：实际项目替换为真实蓝牙AVRCP广播解析逻辑
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                intent ?: return
                // 这里解析系统蓝牙广播，组装 BluetoothMediaInfo
                val newMedia = BluetoothMediaInfo(
                    title = intent.getStringExtra("title") ?: "",
                    artist = intent.getStringExtra("artist") ?: "",
                    album = intent.getStringExtra("album") ?: "",
                    playState = BluetoothPlayState.PLAYING
                )
                carSystemMutableFlow.update { old ->
                    old.copy(bluetoothMediaInfo = newMedia)
                }
            }
        }
        bluetoothMediaReceiver = receiver

        // TODO 接入真实 AVRCP Action 后改为 context.registerReceiver(receiver, filter)
        // 例：registerReceiverCompat(receiver, buildAvrcpIntentFilter())
    }

    companion object {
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
