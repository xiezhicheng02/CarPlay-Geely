package com.xiezhicheng.carplay.core.view.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.view.design.HomeTheme

/** 圆点 + 文案的轻量状态（例如 CarPlay · 未连接）。 */
@Composable
fun DotStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    textColor: Color? = null,
) {
    val colors = HomeTheme.colors
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor ?: colors.success),
        )
        Spacer(Modifier.width(6.dp))
        Text(text = text, color = textColor ?: colors.textSecondary, fontSize = 13.sp)
    }
}

/** 小胶囊徽标（推荐 / 就绪 / 未接入）。 */
@Composable
fun HomePillBadge(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    background: Color? = null,
) {
    val colors = HomeTheme.colors
    val fg = tint ?: colors.accent
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(background ?: fg.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text = text, color = fg, fontSize = 11.sp)
    }
}
