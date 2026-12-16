package com.xiezhicheng.carplay.core.view.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.ConnectionHistoryEntry
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.HomeCard
import com.xiezhicheng.carplay.core.view.design.components.HomeGhostButton
import com.xiezhicheng.carplay.core.view.design.components.HomePrimaryButton
import com.xiezhicheng.carplay.core.view.design.iconVector
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter


@Composable
internal fun HistoryCard(history: List<ConnectionHistoryEntry>) {
    val colors = HomeTheme.colors
    SettingsSectionCard(
        icon = HomeIcon.SYNC,
        title = "历史连接记录",
        subtitle = "成功连接后自动记录，最新在前 · 每台设备仅保留最后一次 · 共 ${history.size} 条",
    ) {
        if (history.isEmpty()) {
            Text(
                text = "暂无连接记录：成功连接一次 iPhone 后，这里会显示用过的设备与热点。",
                color = colors.textSecondary,
                fontSize = 13.sp,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                history.forEach { entry -> HistoryItem(entry) }
            }
        }
    }
}

@Composable
internal fun HistoryItem(entry: ConnectionHistoryEntry) {
    val colors = HomeTheme.colors
    val wired = entry.transport == CarPlayTransportMode.WIRED
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceMuted)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HomeIcon.PHONE.iconVector(),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.deviceName.ifBlank { "未知设备" },
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    SmallBadge(
                        text = if (wired) "USB" else "无线",
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (wired) {
                        listOf(
                            "USB ${entry.usbDeviceName.ifBlank { "—" }}",
                            "序列号 ${entry.usbSerial.ifBlank { "—" }}",
                        ).joinToString(" · ")
                    } else {
                        "蓝牙 ${entry.bluetoothMac.ifBlank { "—" }}"
                    },
                    color = colors.textTertiary,
                    fontSize = 11.5.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatEpoch(entry.lastConnectedAtMs),
                color = colors.textTertiary,
                fontSize = 11.5.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (wired) {
            Text(
                text = buildList {
                    add("USB 连接")
                    add("VID:PID %04X:%04X".format(entry.usbVendorId, entry.usbProductId))
                    if (entry.bluetoothMac.isNotBlank()) add("蓝牙 ${entry.bluetoothMac}")
                }.joinToString(" · "),
                color = colors.textSecondary,
                fontSize = 12.5.sp,
            )
        } else {
            // 热点名称/密码来源标识：复用本机热点为用户手填（含用户手填/车机热点），自建热点为系统分配。
            val sourceLabel = if (entry.hotspotNameUserFilled) "用户手填" else "系统分配"
            Text(
                text = buildList {
                    add(if (entry.hotspotMode == CarPlayHotspotMode.MANUAL) "复用本机热点" else "自建热点")
                    add("SSID ${entry.hotspotSsid.ifBlank { "—" }}（$sourceLabel）")
                    add("密码 ${entry.hotspotPassword.ifBlank { "—" }}（$sourceLabel）")
                    add(hotspotBandLabel(entry.hotspotBand))
                    add("信道 ${entry.hotspotChannel}")
                    add(hotspotSecurityLabel(entry.hotspotSecurity))
                }.joinToString(" · "),
                color = colors.textSecondary,
                fontSize = 12.5.sp,
            )
            if (entry.hotspotInterfaceName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "AP 网卡 ${entry.hotspotInterfaceName}" + if (entry.hotspotInterfaceCode.isNotBlank()) "（${entry.hotspotInterfaceCode}）" else "",
                    color = colors.textTertiary,
                    fontSize = 11.5.sp,
                )
            }
        }
    }
}
