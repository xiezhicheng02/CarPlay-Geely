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

@Composable
fun VehicleOverviewCard(
    status: StatusUi,
    overview: VehicleOverviewUi,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    val colors = HomeTheme.colors
    HomeCard(
        modifier = modifier,
        fillHeight = fillHeight,
        padding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 24.dp,
            vertical = 12.dp
        ),
    ) {
        Column(
            modifier = if (fillHeight) Modifier.fillMaxHeight() else Modifier,
            verticalArrangement = if (fillHeight) Arrangement.SpaceBetween else Arrangement.spacedBy(
                8.dp
            ),
        ) {
            HomeStatusBar(status = status, onToggleTheme = onToggleTheme)
            // 默认一屏展示三列信息（每列两项），更多内容左右翻页。
            val pages =
                if (overview.stats.isEmpty()) listOf(emptyList()) else overview.stats.chunked(6)
            val pagerState = rememberPagerState(pageCount = { pages.size })
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                ) { page ->
                    val chunk = pages[page]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        repeat(3) { column ->
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val first = chunk.getOrNull(column * 2)
                                val second = chunk.getOrNull(column * 2 + 1)
                                if (first != null) {
                                    VehicleStatCell(
                                        stat = first,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(68.dp),
                                    )
                                } else {
                                    Spacer(Modifier
                                        .fillMaxWidth()
                                        .height(68.dp))
                                }
                                if (second != null) {
                                    VehicleStatCell(
                                        stat = second,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(68.dp),
                                    )
                                } else {
                                    Spacer(Modifier
                                        .fillMaxWidth()
                                        .height(68.dp))
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    repeat(pages.size) { index ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(if (index == pagerState.currentPage) 7.dp else 5.dp)
                                .background(
                                    color = if (index == pagerState.currentPage) colors.accent else colors.divider,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }
        }
    }
}

/** CarPlay 连接卡片：头部 + 导航同步预览 + 手机/传输方式。 */

/** 供预览/测试使用的空指标占位。 */
@Composable
fun VehicleStatsPreview(stats: List<VehicleStatUi>) {
    Box(modifier = Modifier.fillMaxSize()) {
        VehicleOverviewCard(
            status = StatusUi(),
            overview = VehicleOverviewUi(stats = stats),
            onToggleTheme = {},
        )
    }
}

@Suppress("unused")
@Composable
private fun PillPreview() {
    HomePillBadge(text = "就绪")
}

@Suppress("unused")
@Composable
private fun EmptyCardPreview() {
    HomeCard { Spacer(Modifier.height(8.dp)) }
}
