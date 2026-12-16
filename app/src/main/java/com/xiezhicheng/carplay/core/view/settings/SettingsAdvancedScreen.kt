package com.xiezhicheng.carplay.core.view.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.HomeCard
import com.xiezhicheng.carplay.core.view.design.components.HomeGhostButton
import com.xiezhicheng.carplay.core.view.design.components.HomePrimaryButton
import com.xiezhicheng.carplay.core.view.design.iconVector
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 高级调试页（从新设置主页进入）：查看信息（历史连接记录 + 当前本机热点探测）、可编辑设备/热点配置。
 *
 * 视觉与首页保持一致：同一套 [HomeTheme] 色板/圆角/按钮/输入框样式，同样按 720dp 设计宽度等比缩放，
 * 透明系统栏 + safeDrawing 避让状态栏/导航栏。
 */
@Composable
fun AdvancedSettingsScreen(
    state: SettingsUiState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(listOf(colors.glowTop, colors.background, colors.glowBottom)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.10f),
                        radius = size.minDimension * 0.9f,
                    ),
                    radius = size.minDimension * 0.9f,
                    center = Offset(size.width * 0.88f, size.height * 0.10f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.10f, size.height * 0.92f),
                        radius = size.minDimension * 0.8f,
                    ),
                    radius = size.minDimension * 0.8f,
                    center = Offset(size.width * 0.10f, size.height * 0.92f),
                )
            }
            .safeDrawingPadding()
            .imePadding(),
    ) {
        val baseWidth = 720f
        val scale = (maxWidth.value / baseWidth).coerceIn(0.45f, 1f)
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = baseDensity.density * scale,
                fontScale = baseDensity.fontScale * scale,
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .width(720.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 30.dp, top = 18.dp, end = 30.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AdvancedTopBar(onBack = onBack)
                    if (!state.loaded) {
                        Text(
                            text = "正在加载配置…",
                            color = colors.textSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    } else {
                        DeviceHotspotCard(form = state.form, callbacks = callbacks)
                        CurrentHotspotCard(state = state, callbacks = callbacks)
                        HistoryCard(history = state.history)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HomeGhostButton(
                                text = "还原修改",
                                modifier = Modifier.weight(1f),
                                enabled = state.dirty,
                                onClick = callbacks.onReset,
                            )
                            HomePrimaryButton(
                                text = "保存修改",
                                modifier = Modifier.weight(1f),
                                enabled = state.dirty,
                                onClick = callbacks.onSave,
                            )
                        }
                        state.error?.let { text ->
                            Text(text = text, color = colors.danger, fontSize = 13.sp)
                        }
                        state.message?.let { text ->
                            Text(text = text, color = colors.success, fontSize = 13.sp)
                        }
                        Text(
                            text = "修改只更新本机配置；正在进行的连接不会中断，下次连接生效。",
                            color = colors.textTertiary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedTopBar(onBack: () -> Unit) {
    val colors = HomeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.surfaceMuted)
                .border(1.dp, colors.cardBorder, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "←", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "高级调试与硬件参数", color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(text = "USB VID/PID、蓝牙 MAC 与热点底层信息", color = colors.textSecondary, fontSize = 12.sp)
        }
    }
}
