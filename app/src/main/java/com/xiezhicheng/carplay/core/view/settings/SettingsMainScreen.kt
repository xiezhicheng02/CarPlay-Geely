package com.xiezhicheng.carplay.core.view.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.HomeCard
import com.xiezhicheng.carplay.core.view.design.iconVector

/**
 * 设置主页（按设计稿还原）：
 * 当前连接 / 已配对设备 / 连接与热点配置 / 显示与音频（占位）/ 高级调试与硬件参数入口。
 * 「显示与音频」的三个偏好本版仅页面内切换，不落盘、不改变实际行为。
 */
private const val DESIGN_WIDTH_DP = 720f
private const val SETTINGS_APP_VERSION = "v2.4.1"

@Composable
fun SettingsMainScreen(
    state: SettingsUiState,
    callbacks: SettingsCallbacks,
    onAdvanced: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(colors.glowTop, colors.glowBottom, colors.background),
                    ),
                )
                drawCircle(
                    color = colors.accent.copy(alpha = if (colors.background.luminance() > 0.5f) 0.06f else 0.10f),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * 0.18f, size.height * 0.10f),
                )
                drawCircle(
                    color = colors.accent.copy(alpha = if (colors.background.luminance() > 0.5f) 0.05f else 0.08f),
                    radius = size.width * 0.5f,
                    center = Offset(size.width * 0.92f, size.height * 0.78f),
                )
            }
            .safeDrawingPadding(),
    ) {
        val baseDensity = LocalDensity.current
        val scale = (maxWidth.value / DESIGN_WIDTH_DP).coerceIn(0.45f, 1f)
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = baseDensity.density * scale,
                fontScale = baseDensity.fontScale * scale,
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .width(DESIGN_WIDTH_DP.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 26.dp, top = 12.dp, end = 26.dp, bottom = 30.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SettingsHeader(onBack = callbacks.onBack)
                    if (!state.loaded) {
                        Text(
                            text = "正在加载配置…",
                            color = colors.textSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    } else {
                        CurrentConnectionCard(state.current, callbacks.onDisconnect)
                        PairedDevicesCard(state.pairedDevices, callbacks)
                        ConnectionHotspotCard(state, callbacks)
                        DisplayAudioCard(state, callbacks)
                        AdvancedEntryCard(onClick = onAdvanced)
                        state.error?.let { error ->
                            Text(
                                text = error,
                                color = colors.danger,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    }
                    FooterVersion()
                }
            }
        }
    }
}

@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    val colors = HomeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(colors.surfaceMuted)
                .border(1.dp, colors.cardBorder, RoundedCornerShape(15.dp))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SettingsIcons.ChevronLeft,
                contentDescription = "返回",
                tint = colors.textPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "CarPlay 设置",
                color = colors.textPrimary,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "设备连接与车机设置",
                color = colors.textSecondary,
                fontSize = 13.sp,
            )
        }
    }
}
