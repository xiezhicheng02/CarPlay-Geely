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
    HomeCard(
        modifier = modifier,
        fillHeight = fillHeight,
        onClick = if (carPlay.connected) onOpenProjection else null,
    ) {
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
            Text(
                text = "CarPlay",
                color = colors.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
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
            HomeGhostButton(
                text = "设置",
                icon = HomeIcon.SETTINGS.iconVector(),
                onClick = onOpenSettings
            )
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
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight(),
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
