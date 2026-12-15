package com.xiezhicheng.carplay.core.view.projection

import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.shilapi.xcertplay.airplay.AirPlayContact
import com.shilapi.xcertplay.media.CarPlayTouchMapper
import com.xiezhicheng.carplay.core.model.CarPlayRunStatus
import com.xiezhicheng.carplay.core.model.ConnectStepState
import com.xiezhicheng.carplay.core.model.connectProgress
import com.xiezhicheng.carplay.core.model.connectStageLabel
import com.xiezhicheng.carplay.core.model.connectSteps
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.HomeGhostButton
import com.xiezhicheng.carplay.core.view.design.components.HomePrimaryButton
import com.xiezhicheng.carplay.core.view.design.components.HomeProgressBar

/** 投屏页界面状态：会话运行状态 + 主屏画面是否已起流。 */
data class ProjectionUiState(
    val runStatus: CarPlayRunStatus = CarPlayRunStatus(),
    val screenActive: Boolean = false,
)

/** 投屏页交互回调，由宿主 Activity 实现（转发给 CarSystemRepository），Compose 不直接依赖数据层。 */
interface ProjectionActions {
    fun onBack() {}
    fun onDisconnect() {}
    fun onRequestAudioFocus() {}
    fun onSurfaceAvailable(surface: Surface) {}
    fun onSurfaceDestroyed(surface: Surface) {}
    fun onTouch(contacts: List<AirPlayContact>) {}
    /** 当前 CarPlay 主屏流分辨率（宽, 高）；为空时按 1080×2400 估算。 */
    fun mainStreamSize(): Pair<Int, Int>? = null
}

/**
 * CarPlay 投屏页（主屏画面 + 连接中/失败状态）。
 *
 * - 顶部/底部不遮蔽系统状态栏与导航栏：透明系统栏 + 内容按 [WindowInsets.safeDrawing] 避让。
 * - 连接中：显示 loading 环 + 当前阶段标题/消息 + 进度条 + 三步步进（连接手机 → 建立会话 → 显示画面）。
 * - 连接失败：显示失败原因，提供「重试连接」「返回首页」。
 * - 画面：SurfaceView 按主屏流宽高比等比居中（黑边 letterbox），Surface 交给 [ProjectionActions] 绑定到引擎渲染。
 * - 触摸：MotionEvent → [CarPlayTouchMapper] 归一化点 → [ProjectionActions.onTouch] → 引擎 sendTouch。
 * - 返回键或左上角返回仅离开投屏页（保持会话）；「断开连接」才结束 CarPlay 会话。
 */
@Composable
fun CarPlayProjectionScreen(
    state: ProjectionUiState,
    actions: ProjectionActions,
    modifier: Modifier = Modifier,
) {
    val runStatus = state.runStatus
    val connected = runStatus.connected
    LaunchedEffect(connected) {
        if (connected) actions.onRequestAudioFocus()
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶部栏：内容位于 safeDrawing 内，不遮挡状态栏。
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
                        .clickable(onClick = actions::onBack),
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
                if (connected) {
                    HomeGhostButton(
                        text = "断开连接",
                        icon = null,
                        compact = true,
                        onClick = actions::onDisconnect,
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
                        actions = actions,
                        screenActive = state.screenActive,
                        streamSize = actions.mainStreamSize(),
                    )
                } else {
                    ConnectingPanel(
                        runStatus = runStatus,
                        onBack = actions::onBack,
                        onCancel = {
                            actions.onDisconnect()
                            actions.onBack()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectionSurface(
    actions: ProjectionActions,
    screenActive: Boolean,
    streamSize: Pair<Int, Int>?,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val (streamWidth, streamHeight) = streamSize ?: (1080 to 2400)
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
                                actions.onSurfaceAvailable(holder.surface)
                            }

                            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                actions.onSurfaceDestroyed(holder.surface)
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
                            if (contacts.isNotEmpty()) actions.onTouch(contacts)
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
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = HomeTheme.colors.accent,
                            trackColor = Color.White.copy(alpha = 0.16f),
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.height(10.dp))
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
}

/**
 * 连接中 / 失败面板：loading 环 + 阶段标题 + 当前消息 + 进度条与三步步进。
 * 无线 CarPlay 的「等待蓝牙/创建热点」阶段会在消息中给出具体操作提示。
 */
@Composable
private fun ConnectingPanel(
    runStatus: CarPlayRunStatus,
    onBack: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = HomeTheme.colors
    val error = runStatus.error
    val progress = connectProgress(runStatus.stage, connected = false, screenActive = false)
    val steps = connectSteps(runStatus.stage, connected = false, screenActive = false)
    val title = when {
        error -> "连接失败"
        runStatus.connecting -> connectStageLabel(runStatus.stage, connected = false)
        else -> "尚未连接 CarPlay"
    }
    val message = runStatus.message ?: when {
        error -> "请检查车机热点/蓝牙与 iPhone 后重试"
        runStatus.connecting -> "请保持 iPhone 解锁并靠近车机"
        else -> "请先返回首页，连接 iPhone 后再进入投屏"
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .padding(horizontal = 28.dp)
            .widthIn(max = 360.dp),
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(
                    if (error) colors.danger.copy(alpha = 0.16f) else colors.accent.copy(alpha = 0.14f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (error) {
                Text(
                    text = "!",
                    color = colors.danger,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(64.dp),
                    color = colors.accent,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    strokeWidth = 4.dp,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            color = Color.White.copy(alpha = 0.74f),
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
        )
        if (!error) {
            Spacer(Modifier.height(26.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HomeProgressBar(
                    progress = progress.coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxWidth(),
                    height = 4.dp,
                )
                steps.forEach { step ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StepDot(state = step.state)
                        Text(
                            text = step.label,
                            color = when (step.state) {
                                ConnectStepState.DONE -> Color.White.copy(alpha = 0.66f)
                                ConnectStepState.ACTIVE -> Color.White
                                ConnectStepState.PENDING -> Color.White.copy(alpha = 0.40f)
                            },
                            fontSize = 14.sp,
                            fontWeight = if (step.state == ConnectStepState.ACTIVE) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        if (error) {
            HomePrimaryButton(
                text = "返回首页",
                modifier = Modifier.fillMaxWidth(),
                onClick = onBack,
            )
        } else if (!runStatus.connecting) {
            HomeGhostButton(
                text = "返回首页",
                icon = null,
                modifier = Modifier.fillMaxWidth(),
                onClick = onBack,
            )
        } else {
            HomeGhostButton(
                text = "取消连接",
                icon = null,
                modifier = Modifier.fillMaxWidth(),
                onClick = onCancel,
            )
        }
    }
}

@Composable
private fun StepDot(state: ConnectStepState) {
    val colors = HomeTheme.colors
    when (state) {
        ConnectStepState.DONE -> Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "✓", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        ConnectStepState.ACTIVE -> Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
        ConnectStepState.PENDING -> Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f)),
        )
    }
}

private fun statusText(runStatus: CarPlayRunStatus): String = when {
    runStatus.connected -> "已连接"
    runStatus.error -> "连接异常"
    runStatus.connecting -> "正在连接…"
    else -> "未连接"
}
