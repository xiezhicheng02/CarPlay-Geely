package com.xiezhicheng.carplay.core.data.system

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.shilapi.xcertplay.vehicle.api.VehicleBridgeClient
import com.shilapi.xcertplay.vehicle.api.profile.VehicleField
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.model.VehicleState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * 【厂商私有桥接数据源】
 *
 * 通过 [VehicleBridgeClient] 绑定独立安装的车辆数据桥 APK
 * （`com.geely.desktop.vehicle.bridge`），按 1s 轮询已配置车型的属性，
 * 归一化后映射为 [VehicleState] 写入 [carSystemMutableFlow]。
 *
 * - 未安装/未授权/未配置车型：桥调用失败 → 车辆状态置空，界面显示“未知”；
 * - 读取在 IO 线程，AIDL 契约要求不得在主线程调用；
 * - 仅内存持有，不持久化。
 */
class VehicleBridgeSource(
    context: Context,
    private val carSystemMutableFlow: MutableStateFlow<CarSystemInfo>,
) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    @Volatile
    private var client: VehicleBridgeClient? = null

    @Volatile
    private var lastErrorMessage: String? = null

    fun startObserve() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            var consecutiveFailures = 0
            while (isActive) {
                runCatching { pollOnce() }
                    .onSuccess {
                        consecutiveFailures = 0
                        lastErrorMessage = null
                    }
                    .onFailure { error ->
                        consecutiveFailures += 1
                        val message = error.message ?: error.javaClass.simpleName
                        if (message != lastErrorMessage) {
                            Log.w(TAG, "vehicle bridge unavailable: $message")
                            lastErrorMessage = message
                        }
                        if (consecutiveFailures == 1) onVehicleBridgeDisconnect()
                    }
                val backoff = if (consecutiveFailures == 0) {
                    POLL_INTERVAL_MS
                } else {
                    (POLL_INTERVAL_MS shl (consecutiveFailures - 1).coerceAtMost(4))
                        .coerceAtMost(MAX_BACKOFF_MS)
                }
                delay(backoff.milliseconds)
            }
        }
    }

    fun stopObserve() {
        pollJob?.cancel()
        pollJob = null
        client?.let { bridge ->
            scope.launch { runCatching { bridge.close() } }
        }
        client = null
    }

    private fun pollOnce() {
        val bridge = client ?: VehicleBridgeClient(appContext).also { created ->
            client = created
            ensureFx11Profile(created)
        }
        val response = bridge.readProperties(FIELD_NAMES)
        check(response.getInt("schema") == 1) { "车辆数据桥版本不兼容" }
        val values = response.getBundle("values") ?: Bundle()
        val states = response.getBundle("states") ?: Bundle()
        val readings = VehicleField.entries.associateWith { field ->
            if (states.getString(field.name) == READ_OK) {
                (values.get(field.name) as? Number)?.toDouble()
            } else {
                null
            }
        }
        onVehicleStateUpdate(VehicleStateMapper.map(readings))
    }

    /** 首次连接时若车桥还没有车型配置，自动写入博越 L FX11 预设，避免所有属性读不到。 */
    private fun ensureFx11Profile(bridge: VehicleBridgeClient) {
        runCatching {
            if (bridge.activeProfile() != null) return
            val presets = bridge.presets()
            val profile = presets.firstOrNull { it.model.contains("FX11", ignoreCase = true) }
                ?: presets.firstOrNull()
            if (profile != null) {
                bridge.saveProfile(profile)
                Log.i(TAG, "saved vehicle profile: ${profile.model}")
            }
        }.onFailure { Log.w(TAG, "no vehicle profile available: ${it.message}") }
    }

    /** 车机桥上报车辆状态（由轮询或 AIDL 回调调用） */
    fun onVehicleStateUpdate(newVehicleState: VehicleState) {
        carSystemMutableFlow.update { old ->
            old.copy(vehicleState = newVehicleState)
        }
    }

    /** 车身连接断开，重置车辆状态为空 */
    fun onVehicleBridgeDisconnect() {
        carSystemMutableFlow.update { old ->
            old.copy(vehicleState = VehicleState.Empty)
        }
    }

    private companion object {
        const val MAX_BACKOFF_MS = 60_000L
        const val TAG = "VehicleBridgeSource"
        const val POLL_INTERVAL_MS = 3_000L
        const val READ_OK = "READ_OK"

        /** 读取当前车型确认的全部字段；未绑定字段由车桥直接跳过。 */
        val FIELD_NAMES: Set<String> = VehicleField.entries.map { it.name }.toSet()
    }
}
