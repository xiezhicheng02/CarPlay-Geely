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

/**
 * 设置页：查看信息（历史连接记录 + 当前本机热点探测）、可编辑设备/热点配置、界面设置预留。
 *
 * 视觉与首页保持一致：同一套 [HomeTheme] 色板/圆角/按钮/输入框样式，同样按 720dp 设计宽度等比缩放，
 * 透明系统栏 + safeDrawing 避让状态栏/导航栏。
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    callbacks: SettingsCallbacks,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(listOf(colors.glowTop, colors.background, colors.glowBottom)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.10f),
                        radius = size.minDimension * 0.9f,
                    ),
                    radius = size.minDimension * 0.9f,
                    center = Offset(size.width * 0.88f, size.height * 0.10f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.10f, size.height * 0.92f),
                        radius = size.minDimension * 0.8f,
                    ),
                    radius = size.minDimension * 0.8f,
                    center = Offset(size.width * 0.10f, size.height * 0.92f),
                )
            }
            .safeDrawingPadding()
            .imePadding(),
    ) {
        val baseWidth = 720f
        val scale = (maxWidth.value / baseWidth).coerceIn(0.45f, 1f)
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = baseDensity.density * scale,
                fontScale = baseDensity.fontScale * scale,
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .width(720.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 30.dp, top = 18.dp, end = 30.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SettingsTopBar(onBack = callbacks.onBack)
                    if (!state.loaded) {
                        Text(
                            text = "正在加载配置…",
                            color = colors.textSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    } else {
                        DeviceHotspotCard(form = state.form, callbacks = callbacks)
                        CurrentHotspotCard(state = state, callbacks = callbacks)
                        HistoryCard(history = state.history)
                        InterfaceSettingsCard()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HomeGhostButton(
                                text = "还原修改",
                                modifier = Modifier.weight(1f),
                                enabled = state.dirty,
                                onClick = callbacks.onReset,
                            )
                            HomePrimaryButton(
                                text = "保存修改",
                                modifier = Modifier.weight(1f),
                                enabled = state.dirty,
                                onClick = callbacks.onSave,
                            )
                        }
                        state.error?.let { text ->
                            Text(text = text, color = colors.danger, fontSize = 13.sp)
                        }
                        state.message?.let { text ->
                            Text(text = text, color = colors.success, fontSize = 13.sp)
                        }
                        Text(
                            text = "修改只更新本机配置；正在进行的连接不会中断，下次连接生效。",
                            color = colors.textTertiary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
    val colors = HomeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.surfaceMuted)
                .border(1.dp, colors.cardBorder, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "←", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "设置", color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(text = "设备、热点与界面", color = colors.textSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: HomeIcon,
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = HomeTheme.colors
    HomeCard(
        modifier = Modifier.fillMaxWidth(),
        padding = PaddingValues(20.dp),
        shapeRadius = 24.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon.iconVector(),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(text = subtitle, color = colors.textTertiary, fontSize = 12.sp)
                }
            }
            if (trailing != null) trailing()
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun DeviceHotspotCard(form: SettingsForm, callbacks: SettingsCallbacks) {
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
private fun CurrentHotspotCard(state: SettingsUiState, callbacks: SettingsCallbacks) {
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

@Composable
private fun HistoryCard(history: List<ConnectionHistoryEntry>) {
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
private fun HistoryItem(entry: ConnectionHistoryEntry) {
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

@Composable
private fun InterfaceSettingsCard() {
    val colors = HomeTheme.colors
    SettingsSectionCard(
        icon = HomeIcon.SETTINGS,
        title = "界面设置",
        subtitle = "显示界面相关设置（预留）",
    ) {
        InfoRow("显示界面设置", "预留 · 即将支持", valueColor = colors.textTertiary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "预留：显示布局、明暗主题联动、首页卡片与车辆信息展示等显示界面设置，当前版本暂未开放。",
            color = colors.textTertiary,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("显示布局", "明暗主题", "首页卡片").forEach { label ->
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceMuted)
                        .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "$label · 即将支持", color = colors.textTertiary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = HomeTheme.colors
    Text(text = text, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun FieldLabel(text: String) {
    val colors = HomeTheme.colors
    Text(text = text, color = colors.textSecondary, fontSize = 12.sp)
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    numeric: Boolean = false,
) {
    val colors = HomeTheme.colors
    Column(modifier = modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceMuted)
                .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = colors.textTertiary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ChipRow(
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
) {
    val colors = HomeTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { index, (label, selected) ->
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) colors.accentSoft else colors.surfaceMuted)
                    .border(
                        width = 1.dp,
                        color = if (selected) colors.accent else colors.divider,
                        shape = RoundedCornerShape(11.dp),
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) colors.accent else colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color = HomeTheme.colors.textPrimary,
) {
    val colors = HomeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 13.sp,
            modifier = Modifier.weight(0.44f),
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.56f),
        )
    }
}

@Composable
private fun SmallBadge(text: String) {
    val colors = HomeTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.accentSoft)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text = text, color = colors.accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Divider() {
    val colors = HomeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.divider),
    )
}

private fun formatEpoch(ms: Long): String {
    if (ms <= 0L) return "—"
    return runCatching {
        Instant.ofEpochMilli(ms)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
    }.getOrDefault("—")
}
