package com.xiezhicheng.carplay.core.view.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.model.ThemeMode
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import kotlinx.coroutines.delay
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
        ThemePill(themeMode = status.themeMode, autoNight = status.autoNight, onToggleTheme = onToggleTheme)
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
        padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = if (fillHeight) Modifier.fillMaxHeight() else Modifier,
            verticalArrangement = if (fillHeight) Arrangement.SpaceBetween else Arrangement.spacedBy(8.dp),
        ) {
            HomeStatusBar(status = status, onToggleTheme = onToggleTheme)
            // 默认一屏展示三列信息（每列两项），更多内容左右翻页。
            val pages = if (overview.stats.isEmpty()) listOf(emptyList()) else overview.stats.chunked(6)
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
                                    Spacer(Modifier.fillMaxWidth().height(68.dp))
                                }
                                if (second != null) {
                                    VehicleStatCell(
                                        stat = second,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(68.dp),
                                    )
                                } else {
                                    Spacer(Modifier.fillMaxWidth().height(68.dp))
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
@Composable
fun CarPlayCard(
    carPlay: CarPlayCardUi,
    onOpenSettings: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onCall: () -> Unit,
    onSiri: () -> Unit,
    onOpenProjection: () -> Unit = {},
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    val colors = HomeTheme.colors
    HomeCard(modifier = modifier, fillHeight = fillHeight) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HomeIcon.CARPLAY.iconVector(),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(text = "CarPlay", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            DotStatusBadge(
                text = carPlay.statusText,
                dotColor = if (carPlay.connected) colors.success else colors.warning,
            )
            Spacer(Modifier.weight(1f))
            if (carPlay.connected) {
                HomeGhostButton(
                    text = "断开连接",
                    icon = HomeIcon.PHONE.iconVector(),
                    onClick = onDisconnect,
                )
                Spacer(Modifier.width(10.dp))
            }
            HomeGhostButton(text = "设置", icon = HomeIcon.SETTINGS.iconVector(), onClick = onOpenSettings)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.weight(1f) else Modifier.height(IntrinsicSize.Min)),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NavSyncPanel(
                nav = carPlay.navSync,
                modifier = Modifier.weight(0.9f).fillMaxHeight(),
            )
            if (carPlay.connected) {
                ConnectedPhonePanel(
                    carPlay = carPlay,
                    onCall = onCall,
                    onSiri = onSiri,
                    onOpenProjection = onOpenProjection,
                    modifier = Modifier.weight(1.25f),
                    stretch = fillHeight,
                )
            } else {
                IdleConnectPanel(
                    carPlay = carPlay,
                    onConnect = onConnect,
                    modifier = Modifier.weight(1.25f),
                    stretch = fillHeight,
                )
            }
        }
    }
}

@Composable
private fun NavSyncPanel(nav: NavSyncUi, modifier: Modifier = Modifier) {
    val colors = HomeTheme.colors
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceMuted)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = HomeIcon.SYNC.iconVector(),
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(text = "导航同步 · 仪表屏副屏预览", color = colors.textTertiary, fontSize = 12.sp)
        }
        Spacer(Modifier.weight(1f))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (nav.synced) {
                Text(
                    text = nav.title,
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = nav.hint,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = HomeIcon.SYNC.iconVector(),
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = nav.title,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = nav.hint,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun IdleConnectPanel(
    carPlay: CarPlayCardUi,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier,
    stretch: Boolean = false,
) {
    val colors = HomeTheme.colors
    Column(
        modifier = if (stretch) modifier.fillMaxHeight() else modifier,
        verticalArrangement = Arrangement.Top,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HomeIcon.PHONE.iconVector(),
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = carPlay.phoneName.ifBlank { "未连接 iPhone" },
                    color = colors.textPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (carPlay.lastConnectedText.isNotBlank()) {
                    Text(text = carPlay.lastConnectedText, color = colors.textTertiary, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        HomePrimaryButton(
            text = "连接",
            icon = HomeIcon.WIFI.iconVector(),
            trailingText = "USB 优先",
            onClick = onConnect,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TransportTile(
                icon = HomeIcon.USB.iconVector(),
                title = "USB 数据线",
                statusText = carPlay.usbStatusText,
                hintText = carPlay.usbHintText,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onConnect,
            )
            TransportTile(
                icon = HomeIcon.WIFI.iconVector(),
                title = "无线 CarPlay",
                statusText = carPlay.wirelessStatusText,
                hintText = carPlay.wirelessHintText,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                highlighted = carPlay.wirelessReady,
                onClick = onConnect,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = HomeIcon.INFO.iconVector(),
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(text = carPlay.hintText, color = colors.textTertiary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ConnectedPhonePanel(
    carPlay: CarPlayCardUi,
    onCall: () -> Unit,
    onSiri: () -> Unit,
    onOpenProjection: () -> Unit,
    modifier: Modifier = Modifier,
    stretch: Boolean = false,
) {
    val colors = HomeTheme.colors
    Column(
        modifier = if (stretch) modifier.fillMaxHeight() else modifier,
        verticalArrangement = if (stretch) Arrangement.SpaceBetween else Arrangement.Top,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 手机信息区（名称 + 连接方式）点击直接进入投屏页。
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenProjection)
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    text = carPlay.phoneName.ifBlank { "iPhone" },
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (carPlay.connectionTypeText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = carPlay.connectionTypeText, color = colors.textSecondary, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.width(8.dp))
            HomeGhostButton(
                text = "投屏",
                icon = HomeIcon.CARPLAY.iconVector(),
                compact = true,
                onClick = onOpenProjection,
            )
            Spacer(Modifier.width(6.dp))
            HomeGhostButton(text = "电话", icon = HomeIcon.PHONE.iconVector(), compact = true, onClick = onCall)
            Spacer(Modifier.width(6.dp))
            HomeGhostButton(text = "Siri", icon = HomeIcon.MUSIC.iconVector(), compact = true, onClick = onSiri)
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenProjection),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ConnectedInfoTile("手机电量", carPlay.phoneBatteryText.ifBlank { "--" }, Modifier.weight(1f))
            ConnectedInfoTile("本次会话", carPlay.sessionText.ifBlank { "--" }, Modifier.weight(1f))
            ConnectedInfoTile("投屏画面", carPlay.displayText.ifBlank { "--" }, Modifier.weight(1f))
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = HomeIcon.INFO.iconVector(),
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(text = carPlay.hintText, color = colors.textTertiary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ConnectedInfoTile(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = HomeTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceMuted)
            .padding(14.dp),
    ) {
        Text(text = label, color = colors.textTertiary, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text(text = value, color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 媒体卡片：左文案/控制，右封面（未连接态显示“暂无媒体”）。 */
@Composable
fun MusicCard(
    music: MusicUi,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    val colors = HomeTheme.colors
    var volumeExpanded by remember { mutableStateOf(false) }
    HomeCard(
        modifier = modifier,
        fillHeight = fillHeight,
        padding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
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
