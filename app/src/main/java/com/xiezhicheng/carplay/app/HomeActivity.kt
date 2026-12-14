package com.xiezhicheng.carplay.app

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.os.Bundle
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiezhicheng.carplay.core.view.design.CarPlayGeelyTheme
import com.xiezhicheng.carplay.core.view.home.HomeActions
import com.xiezhicheng.carplay.core.view.home.HomeScreen
import com.xiezhicheng.carplay.core.vm.home.HomeViewModel
import com.xiezhicheng.carplay.core.vm.home.HomeViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 首页宿主：只做三件事——装配数据/ViewModel、驱动主题、实现 [HomeActions] 回调。
 *
 * 所有布局与状态在 `core/view/home`，方便单测与 Compose 预览；协议/设置入口尚未接入，
 * 先用 Toast 占位，后续替换为真实的 CarPlay 会话与设置页。
 */
class HomeActivity : ComponentActivity(), HomeActions {

    private val mediaAccessFlow = MutableStateFlow(false)


    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    private val container: AppContainer
        get() = (application as CarPlayGeelyApp).container

    private val carSystem get() = container.carSystem

    private val viewModel: HomeViewModel by viewModels {
        HomeViewModelFactory(
            carSystemFlow = carSystem.carSystemInfo,
            settingsRepository = container.settings,
            actions = this,
            mediaAccessFlow = mediaAccessFlow,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        com.xiezhicheng.carplay.core.data.demo.DemoCarData.enabled =
            intent?.getBooleanExtra("demo", debuggable) ?: debuggable
        mediaAccessFlow.value = carSystem.hasMediaSessionAccess()
        requestLocationPermissionIfNeeded()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val runStatus by carSystem.carPlayStatus.collectAsStateWithLifecycle()
            LaunchedEffect(runStatus.message) {
                runStatus.message?.let { toast(it) }
            }
            val themeMode = state.status.themeMode
            val dark = when (themeMode) {
                com.xiezhicheng.carplay.core.model.ThemeMode.DARK -> true
                com.xiezhicheng.carplay.core.model.ThemeMode.LIGHT -> false
                com.xiezhicheng.carplay.core.model.ThemeMode.AUTO -> state.status.autoNight
            }
            CarPlayGeelyTheme(themeMode = themeMode, autoDark = state.status.autoNight) {
                HomeScreen(
                    state = state,
                    actions = this@HomeActivity,
                    onToggleTheme = { viewModel.toggleTheme(currentlyDark = dark) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        carSystem.start()
    }

    override fun onStop() {
        carSystem.stop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // 用户可能刚在系统设置里授予“通知使用权”，回到页面时补一次
        mediaAccessFlow.value = carSystem.hasMediaSessionAccess()
        carSystem.refreshMediaSessions()
    }

    // region HomeActions

    override fun onConnect() {
        carSystem.connectCarPlay()
    }

    override fun onOpenSettings() {
        toast("设置页开发中")
    }

    override fun onOpenMediaAccessSettings() {
        carSystem.openMediaSessionAccessSettings()
    }

    override fun onDisconnect() {
        carSystem.disconnectCarPlay()
    }

    override fun onPlayPause() {
        carSystem.togglePlayPause()
    }

    override fun onSkipNext() {
        carSystem.skipNext()
    }

    override fun onSkipPrevious() {
        carSystem.skipPrevious()
    }

    override fun onSeekTo(positionMs: Long) {
        carSystem.seekTo(positionMs)
    }

    override fun onVolumeChange(percent: Int) {
        carSystem.setMediaVolume(percent)
    }

    override fun onCall() {
        toast("电话功能接入中")
    }

    override fun onSiri() {
        toast("Siri 接入中")
    }

    // endregion

    /** 地理编码/天气需要定位权限；未授权时弹系统授权框。 */
    private fun requestLocationPermissionIfNeeded() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) return
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    /** 车机首页全屏显示（隐藏状态栏/导航栏），由界面自己绘制时间与状态。 */
    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }
}
