package com.xiezhicheng.carplay.core.view.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiezhicheng.carplay.core.view.design.HomeTheme
import com.xiezhicheng.carplay.core.view.design.components.HomeCard

/**
 * 「上次保存的设备/热点配置无法复用」时的确认弹窗状态。
 *
 * @param deviceName 上次保存的手机名称（为空显示"未记录"）
 * @param hotspotSsid 上次保存的复用热点 SSID（车机自建热点时为空）
 * @param mode MANUAL=复用本机热点；LOCAL_ONLY=车机自建热点
 * @param message 失败原因/补充说明（可空）
 */
data class ForgetDeviceUi(
    val deviceName: String = "",
    val hotspotSsid: String = "",
    val mode: String = "MANUAL",
    val message: String = "",
)

/** 忘记设备确认弹窗回调；由宿主 [com.xiezhicheng.carplay.app.HomeActivity] 实现。 */
class ForgetDeviceCallbacks(
    val onConfirm: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

/**
 * 复用失败回退确认：删除无法复用的设备/热点配置并从头重新连接。
 * 全屏遮罩 + 居中卡片，样式与 [ConnectWizardOverlay] 保持一致。
 */
@Composable
fun ForgetDeviceOverlay(
    ui: ForgetDeviceUi,
    callbacks: ForgetDeviceCallbacks,
    modifier: Modifier = Modifier,
) {
    val colors = HomeTheme.colors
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
            padding = PaddingValues(24.dp),
            shapeRadius = 24.dp,
        ) {
            Text(
                text = "删除无法复用的配置？",
                color = colors.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "上次保存的连接配置无法复用，可能是手机或热点已发生变化：",
                color = colors.textSecondary,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceMuted)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                DetailRow(label = "手机", value = ui.deviceName.ifBlank { "未记录" })
                Spacer(Modifier.height(6.dp))
                DetailRow(
                    label = "热点",
                    value = when {
                        ui.hotspotSsid.isNotBlank() -> ui.hotspotSsid
                        ui.mode == "LOCAL_ONLY" -> "车机自建热点"
                        else -> "未记录"
                    },
                )
                Spacer(Modifier.height(6.dp))
                DetailRow(
                    label = "方式",
                    value = if (ui.mode == "MANUAL") "复用本机热点" else "车机自建热点",
                )
            }
            if (ui.message.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(text = ui.message, color = colors.textTertiary, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "删除后会清空上次的手机、USB 热点与配对信息，需要重新选择手机并配置热点，从头开始连接。",
                color = colors.textSecondary,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceMuted)
                        .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                        .clickable(onClick = callbacks.onCancel),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "取消",
                        color = colors.textSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.danger)
                        .clickable(onClick = callbacks.onConfirm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "删除并重新连接",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = HomeTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = colors.textTertiary, fontSize = 13.sp, modifier = Modifier.width(44.dp))
        Text(text = value, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
