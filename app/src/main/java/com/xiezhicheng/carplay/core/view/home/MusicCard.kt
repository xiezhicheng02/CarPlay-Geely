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

/** 媒体卡片：左文案/控制，右封面（未连接态显示“暂无媒体”）。 */
@Composable
fun MusicCard(
    music: MusicUi,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
    onOpenProjection: (() -> Unit)? = null,
) {
    val colors = HomeTheme.colors
    var volumeExpanded by remember { mutableStateOf(false) }
    HomeCard(
        modifier = modifier,
        fillHeight = fillHeight,
        padding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        onClick = onOpenProjection,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 标题 / 歌手 / 歌词
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = music.title.ifBlank { "暂无媒体" },
                            color = colors.textPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (music.artist.isNotBlank()) {
                            Text(
                                text = listOf(music.artist, music.album)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                color = colors.textSecondary,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (music.lyrics.isNotEmpty()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Spacer(Modifier.height(2.dp))
                                music.lyrics.take(3).forEachIndexed { index, line ->
                                    Text(
                                        text = line,
                                        color = colors.textTertiary,
                                        fontSize = 13.sp,
                                        fontWeight = if (index == 1) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    // 进度 / 时间
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val progress = if (music.positionMs >= 0 && music.durationMs > 0) {
                            music.positionMs.toFloat() / music.durationMs
                        } else 0f
                        HomeProgressBar(progress = progress, height = 5.dp)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = HomeTexts.mediaDuration(music.positionMs.coerceAtLeast(0)),
                                color = colors.textTertiary,
                                fontSize = 11.sp,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = HomeTexts.mediaDuration(music.durationMs.coerceAtLeast(0)),
                                color = colors.textTertiary,
                                fontSize = 11.sp,
                            )
                        }
                    }

                    // 控制按钮：图标行始终居中；音量滑条以覆盖层出现在图标右侧，不参与布局，
                    // 因此展开/收起滑条不会移动任何按钮。
                    var controlRowWidthPx by remember { mutableIntStateOf(0) }
                    val density = LocalDensity.current
                    Box(
                        // 固定高度：音量滑条（Material Slider 触摸高度 48dp）出现/消失不再改变这一行高度，
                        // 从而不会把上方的进度条、歌词区顶上去。
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier.onGloballyPositioned {
                                controlRowWidthPx = it.size.width
                            },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            HomePlainIconButton(
                                icon = HomeIcon.PREVIOUS.iconVector(),
                                contentDescription = "上一首",
                                enabled = music.hasMedia && music.canSkipPrevious,
                                onClick = actions::onSkipPrevious,
                            )
                            Spacer(Modifier.width(20.dp))
                            HomeCircleIconButton(
                                icon = if (music.isPlaying) HomeIcon.PAUSE.iconVector() else HomeIcon.PLAY.iconVector(),
                                contentDescription = if (music.isPlaying) "暂停" else "播放",
                                size = 42.dp,
                                iconSize = 18.dp,
                                filled = true,
                                enabled = music.hasMedia && music.canPlayPause,
                                onClick = actions::onPlayPause,
                            )
                            Spacer(Modifier.width(20.dp))
                            HomePlainIconButton(
                                icon = HomeIcon.NEXT.iconVector(),
                                contentDescription = "下一首",
                                enabled = music.hasMedia && music.canSkipNext,
                                onClick = actions::onSkipNext,
                            )
                            Spacer(Modifier.width(24.dp))
                            HomePlainIconButton(
                                icon = HomeIcon.VOLUME.iconVector(),
                                contentDescription = if (volumeExpanded) "收起音量" else "音量",
                                enabled = music.hasMedia && music.volumePercent >= 0,
                                onClick = { volumeExpanded = !volumeExpanded },
                            )
                        }
                        if (volumeExpanded && music.hasMedia && music.volumePercent >= 0) {
                            val sliderOffsetX = with(density) {
                                (controlRowWidthPx / 2f).toDp()
                            } + 60.dp
                            Box(
                                modifier = Modifier
                                    .offset(x = sliderOffsetX)
                                    .width(96.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                HomeVolumeSlider(
                                    progress = music.volumePercent / 100f,
                                    onProgressChange = {
                                        actions.onVolumeChange((it * 100).toInt())
                                    },
                                )
                            }
                        }
                    }
                }
                val artworkBitmap = remember(music.artwork) {
                    music.artwork?.let { bytes ->
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                }
                Box(
                    modifier = Modifier
                        .size(188.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(colors.mediaArtStart, colors.mediaArtEnd),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artworkBitmap != null) {
                        Image(
                            bitmap = artworkBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = HomeIcon.MUSIC.iconVector(),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(84.dp),
                        )
                    }
                }
            }
        }
    }
}
