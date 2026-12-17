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
internal fun NavSyncPanel(nav: NavSyncUi, modifier: Modifier = Modifier) {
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
        if (nav.hasRoute) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(colors.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = nav.arrowGlyph,
                            color = colors.accent,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = listOf(nav.actionText, nav.distanceText)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        if (nav.road.isNotBlank()) {
                            Text(
                                text = nav.road,
                                color = colors.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (nav.lanes.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        nav.lanes.forEach { lane ->
                            Text(
                                text = lane.glyph,
                                color = if (lane.recommended) colors.accent else colors.textTertiary,
                                fontSize = 18.sp,
                                fontWeight = if (lane.recommended) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                if (nav.remainingText.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = nav.remainingText,
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
        } else {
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
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
internal fun IdleConnectPanel(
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
                    Text(
                        text = carPlay.lastConnectedText,
                        color = colors.textTertiary,
                        fontSize = 12.sp
                    )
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
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = onConnect,
            )
            TransportTile(
                icon = HomeIcon.WIFI.iconVector(),
                title = "无线 CarPlay",
                statusText = carPlay.wirelessStatusText,
                hintText = carPlay.wirelessHintText,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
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
internal fun ConnectedPhonePanel(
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
                    Text(
                        text = carPlay.connectionTypeText,
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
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
            HomeGhostButton(
                text = "电话",
                icon = HomeIcon.PHONE.iconVector(),
                compact = true,
                onClick = onCall
            )
            Spacer(Modifier.width(6.dp))
            HomeGhostButton(
                text = "Siri",
                icon = HomeIcon.MUSIC.iconVector(),
                compact = true,
                onClick = onSiri
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenProjection),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ConnectedInfoTile(
                "手机电量",
                carPlay.phoneBatteryText.ifBlank { "--" },
                Modifier.weight(1f)
            )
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
        Text(
            text = value,
            color = colors.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
