package com.xiezhicheng.carplay.core.view.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.HomeCard
import com.xiezhicheng.carplay.core.view.design.iconVector

/**
 * 设置主页（按设计稿还原）：
 * 当前连接 / 已配对设备 / 连接与热点配置 / 显示与音频（占位）/ 高级调试与硬件参数入口。
 * 「显示与音频」的三个偏好本版仅页面内切换，不落盘、不改变实际行为。
 */
private const val DESIGN_WIDTH_DP = 720f
private const val SETTINGS_APP_VERSION = "v2.4.1"

@Composable
fun SettingsMainScreen(
    state: SettingsUiState,
    callbacks: SettingsCallbacks,
    onAdvanced: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(colors.glowTop, colors.glowBottom, colors.background),
                    ),
                )
                drawCircle(
                    color = colors.accent.copy(alpha = if (colors.background.luminance() > 0.5f) 0.06f else 0.10f),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * 0.18f, size.height * 0.10f),
                )
                drawCircle(
                    color = colors.accent.copy(alpha = if (colors.background.luminance() > 0.5f) 0.05f else 0.08f),
                    radius = size.width * 0.5f,
                    center = Offset(size.width * 0.92f, size.height * 0.78f),
                )
            }
            .safeDrawingPadding(),
    ) {
        val baseDensity = LocalDensity.current
        val scale = (maxWidth.value / DESIGN_WIDTH_DP).coerceIn(0.45f, 1f)
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = baseDensity.density * scale,
                fontScale = baseDensity.fontScale * scale,
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .width(DESIGN_WIDTH_DP.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 26.dp, top = 12.dp, end = 26.dp, bottom = 30.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SettingsHeader(onBack = callbacks.onBack)
                    if (!state.loaded) {
                        Text(
                            text = "正在加载配置…",
                            color = colors.textSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    } else {
                        CurrentConnectionCard(state.current, callbacks.onDisconnect)
                        PairedDevicesCard(state.pairedDevices, callbacks)
                        ConnectionHotspotCard(state, callbacks)
                        DisplayAudioCard(state, callbacks)
                        AdvancedEntryCard(onClick = onAdvanced)
                        state.error?.let { error ->
                            Text(
                                text = error,
                                color = colors.danger,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    }
                    FooterVersion()
                }
            }
        }
    }
}

@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    val colors = HomeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(colors.surfaceMuted)
                .border(1.dp, colors.cardBorder, RoundedCornerShape(15.dp))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SettingsIcons.ChevronLeft,
                contentDescription = "返回",
                tint = colors.textPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "CarPlay 设置",
                color = colors.textPrimary,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "设备连接与车机设置",
                color = colors.textSecondary,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun CurrentConnectionCard(current: CurrentConnectionUi, onDisconnect: () -> Unit) {
    val colors = HomeTheme.colors
    HomeCard(padding = PaddingValues(horizontal = 20.dp, vertical = 15.dp), shapeRadius = 22.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = HomeIcon.PHONE.iconVector(),
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "当前连接",
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(13.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.surfaceMuted)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HomeIcon.PHONE.iconVector(),
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(25.dp),
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = current.deviceName.ifBlank { "未连接设备" },
                    color = colors.textPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    current.connected -> colors.success
                                    current.connecting -> colors.warning
                                    else -> colors.textTertiary
                                },
                            ),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = current.statusLine,
                        color = if (current.connected) colors.success else colors.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            DisconnectChip(enabled = current.connected, onClick = onDisconnect)
        }
    }
}

@Composable
private fun DisconnectChip(enabled: Boolean, onClick: () -> Unit) {
    val colors = HomeTheme.colors
    val tint = if (enabled) colors.danger else colors.textTertiary
    Box(
        modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(tint.copy(alpha = 0.10f))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = SettingsIcons.Unlink,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(text = "断开连接", color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PairedDevicesCard(devices: List<PairedDeviceUi>, callbacks: SettingsCallbacks) {
    val colors = HomeTheme.colors
    HomeCard(padding = PaddingValues(horizontal = 20.dp, vertical = 15.dp), shapeRadius = 22.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "已配对设备",
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceMuted)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = devices.size.toString(),
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (devices.isEmpty()) {
            Text(
                text = "暂无已配对设备；成功连接一次 iPhone 后会自动出现在这里。",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(vertical = 10.dp),
            )
        } else {
            devices.forEachIndexed { index, device ->
                if (index > 0) RowDivider()
                PairedDeviceRow(device, index, devices.lastIndex, callbacks)
            }
        }
        RowDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = callbacks.onAddDevice)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = SettingsIcons.Plus,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = "添加新设备", color = colors.textSecondary, fontSize = 14.sp)
        }
    }
}

@Composable
private fun PairedDeviceRow(
    device: PairedDeviceUi,
    index: Int,
    lastIndex: Int,
    callbacks: SettingsCallbacks,
) {
    val colors = HomeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(colors.surfaceMuted)
                .border(1.dp, colors.cardBorder, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = HomeIcon.PHONE.iconVector(),
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = device.deviceName,
                color = colors.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = device.statusText,
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (device.autoReconnect || device.connected) {
            MiniSwitch(
                checked = device.autoReconnect,
                onCheckedChange = { callbacks.onToggleAutoReconnect(device, it) },
            )
        } else {
            ConnectOutlineButton(
                enabled = device.canConnect,
                onClick = { callbacks.onConnectDevice(device) },
            )
        }
        Spacer(Modifier.width(2.dp))
        if (lastIndex > 0) {
            Column(verticalArrangement = Arrangement.Center) {
                OrderArrow(
                    icon = SettingsIcons.ArrowUp,
                    description = "上移",
                    enabled = index > 0,
                    onClick = { callbacks.onMoveDevice(device, -1) },
                )
                OrderArrow(
                    icon = SettingsIcons.ArrowDown,
                    description = "下移",
                    enabled = index < lastIndex,
                    onClick = { callbacks.onMoveDevice(device, 1) },
                )
            }
        }
        Spacer(Modifier.width(1.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .clickable(onClick = { callbacks.onRemoveDevice(device) }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SettingsIcons.Trash,
                contentDescription = "删除设备",
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun OrderArrow(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = HomeTheme.colors
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) colors.accent else colors.textTertiary.copy(alpha = 0.35f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ConnectOutlineButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = HomeTheme.colors
    val tint = if (enabled) colors.accent else colors.textTertiary
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceMuted)
            .border(1.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "连接", color = tint, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ConnectionHotspotCard(state: SettingsUiState, callbacks: SettingsCallbacks) {
    val colors = HomeTheme.colors
    HomeCard(padding = PaddingValues(horizontal = 20.dp, vertical = 15.dp), shapeRadius = 22.dp) {
        Text(
            text = "连接与热点配置",
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        RowDivider()
        SettingRow(label = "连接方式") {
            SegmentedControl(
                options = listOf("无线 CarPlay", "USB 有线连接"),
                selectedIndex = if (state.transportPreference == CarPlayTransportMode.WIRED) 1 else 0,
                onSelect = { index ->
                    callbacks.onTransportChange(
                        if (index == 0) CarPlayTransportMode.WIRELESS else CarPlayTransportMode.WIRED,
                    )
                },
                modifier = Modifier.width(320.dp),
            )
        }
        RowDivider()
        SettingRow(label = "车载热点频段") {
            SegmentedControl(
                options = listOf("5GHz 流畅模式（推荐）", "2.4GHz 兼容模式"),
                selectedIndex = if (state.hotspotBandPreference == CarPlayHotspotBand.GHZ_2_4) 1 else 0,
                onSelect = { index ->
                    callbacks.onHotspotBandChange(
                        if (index == 0) CarPlayHotspotBand.GHZ_5 else CarPlayHotspotBand.GHZ_2_4,
                    )
                },
                modifier = Modifier.width(320.dp),
            )
        }
        RowDivider()
        SettingRow(label = "自动启动 CarPlay", subtitle = "车机启动后自动连接上次设备") {
            MiniSwitch(checked = state.autoStartCarPlay, onCheckedChange = callbacks.onAutoStartChange)
        }
    }
}

@Composable
private fun DisplayAudioCard(state: SettingsUiState, callbacks: SettingsCallbacks) {
    val colors = HomeTheme.colors
    HomeCard(padding = PaddingValues(horizontal = 20.dp, vertical = 15.dp), shapeRadius = 22.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "显示与音频",
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(8.dp))
            Text(text = "占位 · 暂未生效", color = colors.textTertiary, fontSize = 11.sp)
        }
        Spacer(Modifier.height(6.dp))
        RowDivider()
        SettingRow(label = "屏幕显示模式") {
            SegmentedControl(
                options = ScreenDisplayMode.entries.map { it.label },
                selectedIndex = state.displayMode.ordinal,
                onSelect = { callbacks.onDisplayModeChange(ScreenDisplayMode.entries[it]) },
                modifier = Modifier.width(320.dp),
            )
        }
        RowDivider()
        SettingRow(label = "驾驶位设置") {
            SegmentedControl(
                options = DrivingPosition.entries.map { it.label },
                selectedIndex = state.drivingPosition.ordinal,
                onSelect = { callbacks.onDrivingPositionChange(DrivingPosition.entries[it]) },
                modifier = Modifier.width(320.dp),
            )
        }
        RowDivider()
        SettingRow(label = "通话回声消除", subtitle = "优化车载麦克风通话音质") {
            MiniSwitch(checked = state.echoCancellation, onCheckedChange = callbacks.onEchoCancellationChange)
        }
    }
}

@Composable
private fun AdvancedEntryCard(onClick: () -> Unit) {
    val colors = HomeTheme.colors
    HomeCard(padding = PaddingValues(horizontal = 18.dp, vertical = 13.dp), shapeRadius = 22.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceMuted)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SettingsIcons.Lock,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "高级调试与硬件参数",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "USB VID/PID、蓝牙 MAC 与热点底层信息",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            Icon(
                imageVector = HomeIcon.CHEVRON_RIGHT.iconVector(),
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun SettingRow(
    label: String,
    subtitle: String? = null,
    trailing: @Composable () -> Unit,
) {
    val colors = HomeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(text = subtitle, color = colors.textSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        trailing()
    }
}

@Composable
private fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(colors.surfaceMuted)
            .border(1.dp, colors.cardBorder, shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, text ->
            val selected = index == selectedIndex
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) colors.accent else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = SettingsIcons.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = text,
                    color = if (selected) Color.White else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MiniSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .width(46.dp)
            .height(28.dp)
            .clip(shape)
            .background(if (checked) colors.accent else colors.surfaceMuted)
            .border(1.dp, if (checked) Color.Transparent else colors.divider, shape)
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
    ) {
        Box(
            modifier = Modifier
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
private fun RowDivider() {
    val colors = HomeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.divider),
    )
}

@Composable
private fun FooterVersion() {
    val colors = HomeTheme.colors
    Text(
        text = "软件版本 $SETTINGS_APP_VERSION · 已启用智能连接优化",
        color = colors.textTertiary,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
    )
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
