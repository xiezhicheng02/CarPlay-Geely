package com.xiezhicheng.carplay.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shilapi.xcertplay.airplay.AirPlayContact
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.view.design.CarPlayGeelyTheme
import com.xiezhicheng.carplay.core.view.projection.CarPlayProjectionScreen
import com.xiezhicheng.carplay.core.view.projection.ProjectionActions
import com.xiezhicheng.carplay.core.vm.projection.ProjectionViewModel
import com.xiezhicheng.carplay.core.vm.projection.ProjectionViewModelFactory

/**
 * CarPlay 投屏页宿主：只负责窗口/系统栏设置与把 [ProjectionActions] 转发到
 * [com.xiezhicheng.carplay.core.data.system.CarSystemRepository]；
 * 页面 UI 与状态在 `core/view/projection`，状态合成在 `core/vm/projection`。
 *
 * - 顶部/底部保留系统状态栏与导航栏：透明系统栏 + 内容在 safeDrawing 内避让。
 * - 返回键或左上角返回仅离开投屏页（保持会话）；「断开连接」才结束 CarPlay 会话。
 */
class CarPlayProjectionActivity : ComponentActivity(), ProjectionActions {

    private val container: AppContainer
        get() = (application as CarPlayGeelyApp).container

    private val carSystem get() = container.carSystem

    private val viewModel: ProjectionViewModel by viewModels {
        ProjectionViewModelFactory(
            runStatus = carSystem.carPlayStatus,
            screenActive = carSystem.carPlayScreenActive,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            CarPlayGeelyTheme(themeMode = ThemeMode.DARK, autoDark = true) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                CarPlayProjectionScreen(state = state, actions = this)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 进入投屏页时确保系统数据源继续运转（Home 在 onStop 会停，但协议会话在容器层独立运行）。
        carSystem.start()
    }

    override fun onStop() {
        carSystem.stop()
        super.onStop()
    }

    // region ProjectionActions

    override fun onBack() = finish()

    override fun onDisconnect() = carSystem.disconnectCarPlay()

    override fun onRequestAudioFocus() = carSystem.requestProjectionAudioFocus()

    override fun onSurfaceAvailable(surface: Surface) = carSystem.attachProjectionSurface(surface)

    override fun onSurfaceDestroyed(surface: Surface) = carSystem.detachProjectionSurface(surface)

    override fun onTouch(contacts: List<AirPlayContact>) {
        carSystem.sendCarPlayTouch(contacts)
    }

    override fun mainStreamSize(): Pair<Int, Int>? = carSystem.carPlayMainStreamSize

    // endregion
}
