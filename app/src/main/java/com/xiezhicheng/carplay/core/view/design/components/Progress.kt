package com.xiezhicheng.carplay.core.view.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xiezhicheng.carplay.core.view.design.HomeTheme

/** 细进度条（媒体播放进度，只读）。 */
@Composable
fun HomeProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
    trackColor: Color? = null,
    progressColor: Color? = null,
) {
    val colors = HomeTheme.colors
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val radius = size.height / 2f
        drawRoundRect(
            color = trackColor ?: colors.divider,
            topLeft = Offset(0f, 0f),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(radius, radius),
        )
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0f) {
            drawRoundRect(
                color = progressColor ?: colors.accent,
                topLeft = Offset(0f, 0f),
                size = Size(size.width * clamped, size.height),
                cornerRadius = CornerRadius(radius, radius),
            )
        }
    }
}

/**
 * 媒体音量条：用 Material3 Slider 但收窄高度/滑块，视觉贴近设计稿的细条。
 */
@Composable
fun HomeVolumeSlider(
    progress: Float,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onProgressChange: (Float) -> Unit,
) {
    val colors = HomeTheme.colors
    Slider(
        value = progress.coerceIn(0f, 1f),
        onValueChange = onProgressChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.divider,
            disabledThumbColor = colors.textTertiary,
            disabledActiveTrackColor = colors.divider,
            disabledInactiveTrackColor = colors.divider,
        ),
    )
}
