package com.xiezhicheng.carplay.core.view.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.view.design.HomeIcon
import com.xiezhicheng.carplay.core.view.design.iconVector
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.HomeCard
import com.xiezhicheng.carplay.core.view.design.components.HomeGhostButton
import com.xiezhicheng.carplay.core.view.design.components.HomePrimaryButton

/** 连接向导里展示的一台已配对 iPhone。 */
data class ConnectWizardDevice(
    val address: String,
    val name: String,
    val connected: Boolean,
)

/** 连接向导的界面状态：第 0 步选手机，第 1 步确认热点信息。 */
data class ConnectWizardUi(
    val step: Int = 0,
    val devices: List<ConnectWizardDevice> = emptyList(),
    val selectedAddress: String? = null,
    val ssid: String = "CarPlay-Geely",
    val password: String = "carplay1234",
    val band: Int = 0,
    val connectedCount: Int = 0,
    val pairingHint: Boolean = false,
    /** 热点模式：MANUAL=复用本机已开启热点，LOCAL_ONLY=车机自建热点 */
    val mode: String = "LOCAL_ONLY",
    /** 复用的 AP 网卡名称（如 ap0） */
    val interfaceName: String = "",
    /** 复用的 AP 网卡编码（选填） */
    val interfaceCode: String = "",
    /** 探测结果说明（提示文本） */
    val note: String = "",
)

/** 连接向导回调；由宿主 [com.xiezhicheng.carplay.app.HomeActivity] 实现。 */
class ConnectWizardCallbacks(
    val onSelect: (ConnectWizardDevice) -> Unit = {},
    val onNext: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onSsidChange: (String) -> Unit = {},
    val onPasswordChange: (String) -> Unit = {},
    val onBandChange: (Int) -> Unit = {},
    val onInterfaceNameChange: (String) -> Unit = {},
    val onInterfaceCodeChange: (String) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

/**
 * 连接向导弹窗：全屏遮罩 + 居中卡片。
 * 第 1 步从已配对 iPhone 里选一台；第 2 步确认热点名称/密码/频段后开始连接。
 */
@Composable
fun ConnectWizardOverlay(
    wizard: ConnectWizardUi,
    callbacks: ConnectWizardCallbacks,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
    val selected = wizard.devices.firstOrNull { it.address == wizard.selectedAddress }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(enabled = true, onClick = {})
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        HomeCard(
            modifier = Modifier
                .width(480.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable(enabled = true, onClick = {}),
            padding = androidx.compose.foundation.layout.PaddingValues(24.dp),
            shapeRadius = 24.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = if (wizard.step == 0) "选择 iPhone" else if (wizard.mode == "MANUAL") "确认热点信息" else "确认连接",
                        color = colors.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "第 ${wizard.step + 1} 步，共 2 步",
                        color = colors.textTertiary,
                        fontSize = 13.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceMuted)
                        .clickable(onClick = callbacks.onCancel),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "✕", color = colors.textSecondary, fontSize = 16.sp)
                }
            }
            Spacer(Modifier.height(18.dp))

            if (wizard.step == 0) {
                StepChoosePhone(wizard, callbacks)
            } else {
                StepConfirmHotspot(wizard, callbacks, selected)
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (wizard.step == 0) {
                    HomeGhostButton(
                        text = "取消",
                        modifier = Modifier.weight(1f),
                        onClick = callbacks.onCancel,
                    )
                    HomePrimaryButton(
                        text = "下一步",
                        modifier = Modifier.weight(1f),
                        enabled = wizard.selectedAddress != null,
                        onClick = callbacks.onNext,
                    )
                } else {
                    HomeGhostButton(
                        text = "上一步",
                        modifier = Modifier.weight(1f),
                        onClick = callbacks.onBack,
                    )
                    HomePrimaryButton(
                        text = "开始连接",
                        modifier = Modifier.weight(1f),
                        onClick = callbacks.onConfirm,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepChoosePhone(wizard: ConnectWizardUi, callbacks: ConnectWizardCallbacks) {
    val colors = HomeTheme.colors
    Text(
        text = if (wizard.connectedCount > 0) {
            "选择要连接的 iPhone（已连接的会优先使用）"
        } else {
            "当前没有已连接的手机：请先在 iPhone 蓝牙设置里连接本机，再重试"
        },
        color = colors.textSecondary,
        fontSize = 14.sp,
    )
    Spacer(Modifier.height(12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        wizard.devices.forEach { device ->
            val isSelected = device.address == wizard.selectedAddress
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) colors.accentSoft else colors.surfaceMuted)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) colors.accent else colors.divider,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clickable { callbacks.onSelect(device) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = HomeIcon.PHONE.iconVector(),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = device.name, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (device.connected) "已连接" else "未连接",
                        color = if (device.connected) colors.success else colors.textTertiary,
                        fontSize = 12.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .border(2.dp, if (isSelected) colors.accent else colors.textTertiary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepConfirmHotspot(
    wizard: ConnectWizardUi,
    callbacks: ConnectWizardCallbacks,
    selected: ConnectWizardDevice?,
) {
    val colors = HomeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceMuted)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = HomeIcon.PHONE.iconVector(),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = selected?.name ?: "未选择手机",
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (selected?.connected == true) "蓝牙已连接" else "蓝牙未连接",
            color = if (selected?.connected == true) colors.success else colors.warning,
            fontSize = 12.sp,
        )
    }
    Spacer(Modifier.height(16.dp))
    if (wizard.mode == "MANUAL") {
        Text(text = "热点名称", color = colors.textSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        WizardTextField(
            value = wizard.ssid,
            onValueChange = callbacks.onSsidChange,
            placeholder = "CarPlay-Geely",
        )
        Spacer(Modifier.height(12.dp))
        Text(text = "热点密码（8–63 位）", color = colors.textSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        WizardTextField(
            value = wizard.password,
            onValueChange = callbacks.onPasswordChange,
            placeholder = "carplay1234",
        )
        Spacer(Modifier.height(12.dp))
        Text(text = "频段", color = colors.textSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("自动", "2.4 GHz", "5 GHz").forEachIndexed { index, label ->
                val isSelected = wizard.band == index
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) colors.accentSoft else colors.surfaceMuted)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) colors.accent else colors.divider,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable { callbacks.onBandChange(index) }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) colors.accent else colors.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    } else {
        Text(
            text = "车机将自建热点（LocalOnlyHotspot）：每次连接由系统重新创建，名称与密码由系统分配，无需填写。",
            color = colors.textTertiary,
            fontSize = 13.sp,
        )
    }
    if (wizard.mode == "MANUAL") {
        Spacer(Modifier.height(12.dp))
        Text(text = "AP 网卡名称（如 ap0，可留空自动探测）", color = colors.textSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        WizardTextField(
            value = wizard.interfaceName,
            onValueChange = callbacks.onInterfaceNameChange,
            placeholder = "ap0",
        )
        Spacer(Modifier.height(12.dp))
        Text(text = "网卡编码（选填）", color = colors.textSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        WizardTextField(
            value = wizard.interfaceCode,
            onValueChange = callbacks.onInterfaceCodeChange,
            placeholder = "选填",
        )
    }
    Spacer(Modifier.height(12.dp))
    Text(
        text = wizard.note.ifBlank {
            "车机将自建热点（LocalOnlyHotspot）：每次连接由系统重新创建；实际名称/密码以系统启动后的热点为准，无线 CarPlay 期间 iPhone 会自动加入该热点。"
        },
        color = colors.textTertiary,
        fontSize = 12.sp,
    )
}

@Composable
private fun WizardTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val colors = HomeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceMuted)
            .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = colors.textTertiary, fontSize = 15.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = colors.textPrimary, fontSize = 15.sp),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
