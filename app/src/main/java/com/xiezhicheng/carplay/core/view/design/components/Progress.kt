package com.xiezhicheng.carplay.core.view.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeVolumeSlider(
    progress: Float,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onProgressChange: (Float) -> Unit,
) {
    val colors = HomeTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Slider(
        value = progress.coerceIn(0f, 1f),
        onValueChange = onProgressChange,
        modifier = modifier,
        enabled = enabled,
        interactionSource = interaction,
        thumb = {
            SliderDefaults.Thumb(
                interactionSource = interaction,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    disabledThumbColor = colors.textTertiary,
                ),
                enabled = enabled,
                thumbSize = DpSize(12.dp, 12.dp),
            )
        },
        track = { state ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(colors.divider),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(state.value.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(if (enabled) colors.accent else colors.textTertiary),
                )
            }
        },
    )
}
