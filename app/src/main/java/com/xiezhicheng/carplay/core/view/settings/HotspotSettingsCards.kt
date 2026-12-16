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
internal fun DeviceHotspotCard(form: SettingsForm, callbacks: SettingsCallbacks) {
    val colors = HomeTheme.colors
    SettingsSectionCard(
        icon = HomeIcon.PHONE,
        title = "设备与热点",
        subtitle = "可编辑当前连接的设备与热点配置",
    ) {
        SectionLabel("设备信息")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FormField(
                label = "设备名称",
                value = form.deviceName,
                placeholder = "如 iPhone 15 Pro",
                modifier = Modifier.weight(1f),
                onValueChange = { callbacks.onFormChange(form.copy(deviceName = it)) },
            )
            FormField(
                label = "蓝牙 MAC",
                value = form.bluetoothMac,
                placeholder = "AA:BB:CC:DD:EE:FF",
                modifier = Modifier.weight(1f),
                onValueChange = { callbacks.onFormChange(form.copy(bluetoothMac = it)) },
            )
        }
        Spacer(Modifier.height(12.dp))
        FieldLabel("连接方式")
        Spacer(Modifier.height(6.dp))
        ChipRow(
            options = listOf(
                "无线 CarPlay" to (form.transport == CarPlayTransportMode.WIRELESS),
                "USB 有线" to (form.transport == CarPlayTransportMode.WIRED),
            ),
            onSelect = { index ->
                callbacks.onFormChange(
                    form.copy(
                        transport = if (index == 0) CarPlayTransportMode.WIRELESS else CarPlayTransportMode.WIRED,
                    ),
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FormField(
                label = "USB 厂商 ID",
                value = form.usbVendorId,
                placeholder = "如 1452",
                numeric = true,
                modifier = Modifier.weight(1f),
                onValueChange = { callbacks.onFormChange(form.copy(usbVendorId = it)) },
            )
            FormField(
                label = "USB 产品 ID",
                value = form.usbProductId,
                placeholder = "如 4768",
                numeric = true,
                modifier = Modifier.weight(1f),
                onValueChange = { callbacks.onFormChange(form.copy(usbProductId = it)) },
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FormField(
                label = "USB 设备名称",
                value = form.usbDeviceName,
                placeholder = "如 iPhone",
                modifier = Modifier.weight(1f),
                onValueChange = { callbacks.onFormChange(form.copy(usbDeviceName = it)) },
            )
            FormField(
                label = "USB 序列号",
                value = form.usbSerial,
                placeholder = "选填",
                modifier = Modifier.weight(1f),
                onValueChange = { callbacks.onFormChange(form.copy(usbSerial = it)) },
            )
        }

        Spacer(Modifier.height(16.dp))
        Divider()
        Spacer(Modifier.height(14.dp))

        SectionLabel("热点信息")
        FieldLabel("热点模式")
        Spacer(Modifier.height(6.dp))
        ChipRow(
            options = listOf(
                "自建热点" to (form.hotspotMode == CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT),
                "复用本机热点" to (form.hotspotMode == CarPlayHotspotMode.MANUAL),
            ),
            onSelect = { index ->
                callbacks.onFormChange(
                    form.copy(
                        hotspotMode = if (index == 0) {
                            CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT
                        } else {
                            CarPlayHotspotMode.MANUAL
                        },
                    ),
                )
            },
        )
        if (form.hotspotMode == CarPlayHotspotMode.MANUAL) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FormField(
                    label = "热点名称（用户手填）",
                    value = form.hotspotSsid,
                    placeholder = "留空使用默认 CarPlay-Geely",
                    modifier = Modifier.weight(1f),
                    onValueChange = { callbacks.onFormChange(form.copy(hotspotSsid = it)) },
                )
                FormField(
                    label = "热点密码（用户手填）",
                    value = form.hotspotPassword,
                    placeholder = "8–63 位，留空使用默认 carplay1234",
                    modifier = Modifier.weight(1f),
                    onValueChange = { callbacks.onFormChange(form.copy(hotspotPassword = it)) },
                )
            }
            Spacer(Modifier.height(12.dp))
            FieldLabel("频段")
            Spacer(Modifier.height(6.dp))
            ChipRow(
                options = listOf(
                    "自动" to (form.hotspotBand == CarPlayHotspotBand.AUTO),
                    "2.4 GHz" to (form.hotspotBand == CarPlayHotspotBand.GHZ_2_4),
                    "5 GHz" to (form.hotspotBand == CarPlayHotspotBand.GHZ_5),
                ),
                onSelect = { index ->
                    callbacks.onFormChange(
                        form.copy(
                            hotspotBand = when (index) {
                                1 -> CarPlayHotspotBand.GHZ_2_4
                                2 -> CarPlayHotspotBand.GHZ_5
                                else -> CarPlayHotspotBand.AUTO
                            },
                        ),
                    )
                },
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FormField(
                    label = "信道（0 = 自动）",
                    value = form.hotspotChannel,
                    placeholder = "0",
                    numeric = true,
                    modifier = Modifier.weight(1f),
                    onValueChange = { callbacks.onFormChange(form.copy(hotspotChannel = it)) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel("安全类型")
                    Spacer(Modifier.height(6.dp))
                    ChipRow(
                        options = listOf(
                            "WPA2" to (form.hotspotSecurity == CarPlayHotspotSecurity.WPA2),
                            "WPA3" to (form.hotspotSecurity == CarPlayHotspotSecurity.WPA3),
                            "WPA2/WPA3" to (form.hotspotSecurity == CarPlayHotspotSecurity.WPA3_TRANSITION),
                            "开放" to (form.hotspotSecurity == CarPlayHotspotSecurity.OPEN),
                        ),
                        onSelect = { index ->
                            callbacks.onFormChange(
                                form.copy(
                                    hotspotSecurity = when (index) {
                                        1 -> CarPlayHotspotSecurity.WPA3
                                        2 -> CarPlayHotspotSecurity.WPA3_TRANSITION
                                        3 -> CarPlayHotspotSecurity.OPEN
                                        else -> CarPlayHotspotSecurity.WPA2
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FormField(
                    label = "AP 网卡名称（复用本机热点时填写）",
                    value = form.hotspotInterfaceName,
                    placeholder = "如 ap0，可留空自动探测",
                    modifier = Modifier.weight(1f),
                    onValueChange = { callbacks.onFormChange(form.copy(hotspotInterfaceName = it)) },
                )
                FormField(
                    label = "AP 网卡编码（选填）",
                    value = form.hotspotInterfaceCode,
                    placeholder = "选填",
                    modifier = Modifier.weight(1f),
                    onValueChange = { callbacks.onFormChange(form.copy(hotspotInterfaceCode = it)) },
                )
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "自建热点由系统在每次连接时重新创建，名称/密码/频段/信道由系统分配，无需填写，也不会保存；实际名称与密码以系统启动后的热点为准。",
                color = colors.textTertiary,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (form.hotspotMode == CarPlayHotspotMode.MANUAL) {
                "复用本机热点：请填写当前热点的名称与密码（首次成功后会被记住，下次自动沿用）；AP 网卡可留空自动探测。"
            } else {
                "自建热点：每次连接都会重新创建，热点信息不保存；无线 CarPlay 期间 iPhone 会自动加入系统热点。"
            },
            color = colors.textTertiary,
            fontSize = 12.sp,
        )
    }
}

@Composable
internal fun CurrentHotspotCard(state: SettingsUiState, callbacks: SettingsCallbacks) {
    val colors = HomeTheme.colors
    val probed = state.probedAp
    val actual = state.actualHotspot
    SettingsSectionCard(
        icon = HomeIcon.WIFI,
        title = "当前热点信息",
        subtitle = "APP 实时探测的本机热点",
        trailing = {
            HomeGhostButton(text = "刷新探测", icon = null, compact = true, onClick = callbacks.onRefreshProbe)
        },
    ) {
        InfoRow("探测到的 AP 网卡", probed?.name ?: "未探测到 AP 网卡")
        InfoRow("探测 IP 地址", probed?.hostAddress ?: "—")
        InfoRow("探测 MAC 地址", probed?.hardwareAddress ?: "—")
        val saved = state.originalForm
        val savedMode = saved?.hotspotMode
        val savedSsid = saved?.hotspotSsid.orEmpty()
        val savedBand = saved?.hotspotBand ?: CarPlayHotspotBand.AUTO
        InfoRow(
            "当前热点模式",
            when (savedMode) {
                CarPlayHotspotMode.MANUAL -> "复用本机热点 / 用户手填"
                CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT -> "自建热点（LocalOnlyHotspot）"
                null -> "—"
                else -> "—"
            },
        )
        InfoRow(
            "已保存热点",
            if (savedMode == CarPlayHotspotMode.MANUAL) {
                listOf(
                    "${savedSsid.ifBlank { "—" }}（用户手填）",
                    hotspotBandLabel(savedBand),
                ).joinToString(" · ")
            } else {
                "自建热点 · 每次重新创建"
            },
        )
        InfoRow(
            "本次实际热点",
            if (actual == null) {
                "本次未启动自建热点"
            } else {
                listOf(
                    actual.ssid,
                    "密码 ${actual.passphrase}",
                    hotspotBandLabel(
                        when (actual.band) {
                            com.shilapi.xcertplay.orchestration.ManualHotspotBand.AUTO -> CarPlayHotspotBand.AUTO
                            com.shilapi.xcertplay.orchestration.ManualHotspotBand.GHZ_2_4 -> CarPlayHotspotBand.GHZ_2_4
                            com.shilapi.xcertplay.orchestration.ManualHotspotBand.GHZ_5 -> CarPlayHotspotBand.GHZ_5
                        },
                    ),
                    "信道 ${actual.channel}",
                ).joinToString(" · ")
            },
            valueColor = if (actual != null) colors.success else colors.textSecondary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "说明：Android 不向第三方应用开放读取系统热点的 SSID/密码（复用本机热点时），因此已保存/实际值来自本机配置与本次自建热点。",
            color = colors.textTertiary,
            fontSize = 12.sp,
        )
    }
}
