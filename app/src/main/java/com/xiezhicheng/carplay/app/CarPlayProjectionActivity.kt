package com.xiezhicheng.carplay.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shilapi.xcertplay.media.CarPlayTouchMapper
import com.xiezhicheng.carplay.core.data.system.CarPlayRunStatus
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.view.design.CarPlayGeelyTheme
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.HomeGhostButton

/**
 * CarPlay 投屏页（主屏画面）。
 *
 * - 顶部/底部保留系统状态栏与导航栏：使用透明系统栏 + 内容按 [WindowInsets.safeDrawing] 避让，
 *   状态栏图标保持浅色（深色页面）；内容不会被系统栏遮挡。
 * - 画面：SurfaceView 按 CarPlay 主屏流宽高比等比居中（黑边 letterbox），由 [com.xiezhicheng.carplay.core.data.system.CarSystemRepository]
 *   把 Surface 交给引擎的 [com.shilapi.xcertplay.media.AndroidMediaSink] 渲染。
 * - 触摸：MotionEvent → [CarPlayTouchMapper] 归一化点 → 引擎 [com.shilapi.xcertplay.orchestration.CarPlayController.sendTouch]。
 * - 返回/断开：返回键或左上角返回仅离开投屏页（保持会话）；「断开连接」才结束 CarPlay 会话。
 */
class CarPlayProjectionActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as CarPlayGeelyApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            CarPlayGeelyTheme(themeMode = ThemeMode.DARK, autoDark = true) {
                val runStatus by container.carSystem.carPlayStatus.collectAsStateWithLifecycle()
                val screenActive by container.carSystem.carPlayScreenActive.collectAsStateWithLifecycle()
                ProjectionScreen(
                    runStatus = runStatus,
                    screenActive = screenActive,
                    onBack = { finish() },
                    onDisconnect = { container.carSystem.disconnectCarPlay() },
                    carSystem = container.carSystem,
                    onRequestAudioFocus = { container.carSystem.requestProjectionAudioFocus() },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 进入投屏页时确保系统数据源继续运转（Home 在 onStop 会停，但协议会话在容器层独立运行）。
        container.carSystem.start()
    }

    override fun onStop() {
        container.carSystem.stop()
        super.onStop()
    }
}

@Composable
private fun ProjectionScreen(
    runStatus: CarPlayRunStatus,
    screenActive: Boolean,
    onBack: () -> Unit,
    onDisconnect: () -> Unit,
    carSystem: com.xiezhicheng.carplay.core.data.system.CarSystemRepository,
    onRequestAudioFocus: () -> Unit,
) {
    val colors = HomeTheme.colors
    val connected = runStatus.connected
    LaunchedEffect(connected) {
        if (connected) onRequestAudioFocus()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶部栏：不遮挡状态栏（内容位于 safeDrawing 内），自身为深色半透明。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "←", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "CarPlay 投屏", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = statusText(runStatus),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                    )
                }
                if (connected || runStatus.connecting) {
                    HomeGhostButton(
                        text = "断开连接",
                        icon = null,
                        compact = true,
                        onClick = onDisconnect,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (connected) {
                    ProjectionSurface(
                        carSystem = carSystem,
                        screenActive = screenActive,
                    )
                } else {
                    NotConnectedHint(runStatus = runStatus, onBack = onBack)
                }
            }
        }
    }
}

@Composable
private fun ProjectionSurface(
    carSystem: com.xiezhicheng.carplay.core.data.system.CarSystemRepository,
    screenActive: Boolean,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val streamSize = carSystem.carPlayMainStreamSize ?: (1080 to 2400)
        val (streamWidth, streamHeight) = streamSize
        val rect = remember(constraints.maxWidth, constraints.maxHeight, streamWidth, streamHeight) {
            CarPlayTouchMapper.contentRect(
                viewWidth = constraints.maxWidth,
                viewHeight = constraints.maxHeight,
                streamWidth = streamWidth,
                streamHeight = streamHeight,
            )
        }
        val viewWidthPx = rect[2].toInt().coerceAtLeast(1)
        val viewHeightPx = rect[3].toInt().coerceAtLeast(1)
        Box(
            modifier = Modifier
                .width(with(density) { viewWidthPx.toDp() })
                .height(with(density) { viewHeightPx.toDp() }),
        ) {
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: SurfaceHolder) {
                                carSystem.attachProjectionSurface(holder.surface)
                            }

                            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                carSystem.detachProjectionSurface(holder.surface)
                            }
                        })
                        setOnTouchListener { view, event ->
                            val contacts = runCatching {
                                CarPlayTouchMapper.contacts(
                                    event = event,
                                    viewWidth = view.width.coerceAtLeast(1),
                                    viewHeight = view.height.coerceAtLeast(1),
                                    streamWidth = streamWidth,
                                    streamHeight = streamHeight,
                                )
                            }.getOrDefault(emptyList())
                            if (contacts.isNotEmpty()) carSystem.sendCarPlayTouch(contacts)
                            // 消费所有事件，避免被父容器抢走（多指触摸下滑等 CarPlay 手势依赖完整事件流）。
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (!screenActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "正在等待 CarPlay 画面…",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotConnectedHint(runStatus: CarPlayRunStatus, onBack: () -> Unit) {
    val colors = HomeTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 32.dp),
    ) {
        Text(
            text = if (runStatus.connecting) "正在连接 iPhone…" else "尚未连接 CarPlay",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (runStatus.connecting) {
                runStatus.message ?: "请保持 iPhone 解锁并靠近车机"
            } else {
                runStatus.message ?: "请先返回首页，连接 iPhone 后再进入投屏"
            },
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        HomeGhostButton(
            text = "返回首页",
            icon = null,
            compact = false,
            onClick = onBack,
        )
    }
}

private fun statusText(runStatus: CarPlayRunStatus): String = when {
    runStatus.connected -> "已连接"
    runStatus.connecting -> "正在连接…"
    runStatus.error -> "连接异常"
    else -> "未连接"
}
