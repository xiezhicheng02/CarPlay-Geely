package com.xiezhicheng.carplay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xiezhicheng.carplay.core.data.system.AndroidSystemSource
import com.xiezhicheng.carplay.core.data.system.VehicleBridgeSource
import com.xiezhicheng.carplay.core.model.BluetoothMediaInfo
import com.xiezhicheng.carplay.core.model.BluetoothPlayState
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.VehicleState
import com.xiezhicheng.carplay.core.model.WindowSummary
import com.xiezhicheng.carplay.core.view.design.CarPlayGeelyTheme
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 首屏页面
 *
 * 目前作为 `AndroidSystemSource` 的联调界面：展示车机当前媒体信息（歌名 / 歌手 / 播放状态），
 * 未授予“通知使用权”时给出入口。
 */
class HomeActivity : ComponentActivity() {

    private val systemFlow = MutableStateFlow(CarSystemInfo())
    private lateinit var systemSource: AndroidSystemSource
    private lateinit var vehicleSource: VehicleBridgeSource

    private var hasMediaAccess by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        systemSource = AndroidSystemSource(applicationContext, systemFlow)
        vehicleSource = VehicleBridgeSource(applicationContext, systemFlow)
        hasMediaAccess = systemSource.hasMediaSessionAccess()

        setContent {
            CarPlayGeelyTheme {
                val systemInfo by systemFlow.collectAsState()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    HomeContent(
                        media = systemInfo.bluetoothMediaInfo,
                        vehicle = systemInfo.vehicleState,
                        hasMediaAccess = hasMediaAccess,
                        onRequestMediaAccess = systemSource::openMediaSessionAccessSettings,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        systemSource.startObserve()
        vehicleSource.startObserve()
    }

    override fun onResume() {
        super.onResume()
        // 用户可能刚在系统设置里授予“通知使用权”，回到页面时补一次
        hasMediaAccess = systemSource.hasMediaSessionAccess()
        systemSource.refreshMediaSessions()
    }

    override fun onStop() {
        systemSource.stopObserve()
        vehicleSource.stopObserve()
        super.onStop()
    }
}

@Composable
private fun HomeContent(
    media: BluetoothMediaInfo,
    vehicle: VehicleState,
    hasMediaAccess: Boolean,
    onRequestMediaAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(24.dp)) {
        Text(text = "车机媒体", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = media.title.ifBlank { "暂无媒体" },
            style = MaterialTheme.typography.titleLarge
        )
        if (media.artist.isNotBlank()) {
            Text(
                text = media.artist,
                style = MaterialTheme.typography.bodyLarge
            )
        }
        Text(
            text = when (media.playState) {
                BluetoothPlayState.PLAYING -> "播放中"
                BluetoothPlayState.PAUSED -> "已暂停"
                BluetoothPlayState.STOPPED -> "未播放"
            },
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "车辆信息", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "车速 ${vehicle.speedKmh?.let { "$it km/h" } ?: "--"} · 转速 ${vehicle.rpm?.let { "$it rpm" } ?: "--"}",
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            text = "挡位 ${vehicle.gear.name} · 车门 ${vehicle.doors.anyOpen?.let { if (it) "有车门未关" else "已关闭" } ?: "未知"}",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = "车窗 ${when (vehicle.windowSummary) {
                WindowSummary.ALL_CLOSED -> "全部关闭"
                WindowSummary.PARTIALLY_OPEN -> "部分开启"
                WindowSummary.UNKNOWN -> "未知"
            }} · 灯光 ${vehicle.lightState.name}",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = "胎压 ${vehicle.tires.frontLeftKpa?.let { "%.0f kPa".format(it) } ?: "--"}（左前）· 车外 ${vehicle.ambientTemperatureC?.let { "%.1f℃".format(it) } ?: "--"}",
            style = MaterialTheme.typography.bodyMedium
        )

        if (!hasMediaAccess) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "读取歌名需要“通知使用权”（只读媒体会话，不读取通知内容）",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onRequestMediaAccess) {
                Text(text = "授予通知使用权")
            }
        }
    }
}
