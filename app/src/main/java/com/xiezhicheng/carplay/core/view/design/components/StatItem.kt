package com.xiezhicheng.carplay.core.view.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.iconVector

/**
 * 车辆概览里的一个指标：图标 + 标题 + 主数值 + 辅助说明。
 * 数值为空时统一显示 "--"（数据未接入），由 Mapper 决定文案。
 */
@Composable
fun StatItem(
    icon: ImageVector,
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceMuted),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(text = label, color = colors.textSecondary, fontSize = 12.sp, maxLines = 1)
            Text(
                text = value,
                color = colors.textPrimary,
                fontSize = 20.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = caption,
                color = colors.textTertiary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 车辆指标数据（UI 侧）。 */
data class VehicleStatUi(
    val icon: HomeIcon,
    val label: String,
    val value: String,
    val caption: String,
)

/** 车辆指标网格中的一行。 */
@Composable
fun VehicleStatCell(
    stat: VehicleStatUi,
    modifier: Modifier = Modifier,
) {
    StatItem(
        icon = stat.icon.iconVector(),
        label = stat.label,
        value = stat.value,
        caption = stat.caption,
        modifier = modifier,
    )
}
