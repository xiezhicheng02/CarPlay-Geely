package com.xiezhicheng.carplay.core.view.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.DotStatusBadge
import com.xiezhicheng.carplay.core.view.design.components.HomeCard
import com.xiezhicheng.carplay.core.view.design.components.HomeCircleIconButton
import com.xiezhicheng.carplay.core.view.design.components.HomeGhostButton
import com.xiezhicheng.carplay.core.view.design.components.HomePillBadge
import com.xiezhicheng.carplay.core.view.design.components.HomePlainIconButton
import com.xiezhicheng.carplay.core.view.design.components.HomePrimaryButton
import com.xiezhicheng.carplay.core.view.design.components.HomeProgressBar
import com.xiezhicheng.carplay.core.view.design.components.HomeVolumeSlider
import com.xiezhicheng.carplay.core.view.design.components.TransportTile
import com.xiezhicheng.carplay.core.view.design.components.VehicleStatCell
import com.xiezhicheng.carplay.core.view.design.components.VehicleStatUi
import com.xiezhicheng.carplay.core.view.design.iconVector
import kotlinx.coroutines.delay

/** 顶部时间/日期/位置/天气 + 主题切换。 */
@Composable
fun HomeStatusBar(
    status: StatusUi,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BlinkingClockText(
            timeText = status.timeText,
            color = colors.textPrimary,
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = listOf(status.weekdayText, status.dateText)
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            color = colors.textSecondary,
            fontSize = 14.sp,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        if (status.cityText.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = HomeIcon.LOCATION.iconVector(),
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(text = status.cityText, color = colors.textSecondary, fontSize = 14.sp)
            }
            Spacer(Modifier.width(18.dp))
        }
        if (status.weatherText.isNotBlank() || status.temperatureText.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = HomeIcon.CLOUD.iconVector(),
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = listOf(status.weatherText, status.temperatureText)
                        .filter { it.isNotBlank() }
                        .joinToString(" "),
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.width(18.dp))
        }
        ThemePill(
            themeMode = status.themeMode,
            autoNight = status.autoNight,
            onToggleTheme = onToggleTheme
        )
    }
}

@Composable
private fun ThemePill(themeMode: ThemeMode, autoNight: Boolean, onToggleTheme: () -> Unit) {
    val colors = HomeTheme.colors
    val label = when (themeMode) {
        ThemeMode.LIGHT -> "白天"
        ThemeMode.DARK -> "夜间"
        ThemeMode.AUTO -> if (autoNight) "夜间" else "白天"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            .clickable(onClick = onToggleTheme)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = colors.textSecondary, fontSize = 13.sp)
    }
}

/** 车辆概览：顶部时间/日期/位置/天气 + 6 个指标（两行三列）。 */
@Composable
private fun BlinkingClockText(
    timeText: String,
    color: androidx.compose.ui.graphics.Color,
    fontSize: androidx.compose.ui.unit.TextUnit = 32.sp,
) {
    val parts = timeText.split(":")
    var colonVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            colonVisible = !colonVisible
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        parts.forEachIndexed { index, part ->
            if (index > 0) {
                Text(
                    text = ":",
                    color = color,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.alpha(if (colonVisible) 1f else 0.25f),
                )
            }
            Text(
                text = part,
                color = color,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
