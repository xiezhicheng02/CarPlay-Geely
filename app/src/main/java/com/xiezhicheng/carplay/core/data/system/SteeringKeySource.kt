package com.xiezhicheng.carplay.core.data.system

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.shilapi.xcertplay.vehicle.api.VehicleSteeringClient
import com.xiezhicheng.carplay.core.model.SteeringKeyAction
import com.xiezhicheng.carplay.core.model.SteeringKeyPolicy

/**
 * 【方向盘按键数据源】
 *
 * 通过 `:vehicle-api` 的 [VehicleSteeringClient] 向独立安装的车桥（`vehicle-bridge`）订阅 OneOS 方向盘按键；
 * 车桥把 vendor key 码规范化为 `{keyCode, action, rawKeyCode, intercepted, ...}` 事件后回调：
 *
 * - 注册键：`200085`（播放/暂停）、`200087`（下一曲）、`200088`（上一曲）、`200231`（语音/麦克风）；
 * - 以 `intercept = false` 订阅（旧 DiPlay 的 Geely 方案）：不拦截原始按键，只接收短按/长按手势，
 *   避免改变车机自身的按键语义；
 * - 分发由纯逻辑 [SteeringKeyPolicy] 决定：短按媒体键 → [onMediaIndex]（CarPlay `sendMedia` 索引），
 *   麦克风键长按 → [onSiri]，其余忽略；
 * - 仅 CarPlay 会话建立期间由 [CarSystemRepository] 调用 [start]/[stop]；未安装车桥/非 OneOS 平台时
 *   客户端自行重试并记录失败原因，不抛异常。
 */
class SteeringKeySource(
    context: Context,
    private val onMediaIndex: (Int) -> Unit,
    private val onSiri: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val lock = Any()
    private var client: VehicleSteeringClient? = null

    private val onEvent: (Bundle) -> Unit = { event ->
        val keyCode = event.getInt("keyCode", 0)
        val action = event.getInt("action", -1)
        when (val decision = SteeringKeyPolicy.actionFor(keyCode, action)) {
            is SteeringKeyAction.Media -> {
                val sent = onMediaIndex(decision.index)
                Log.i(TAG, "steering key=$keyCode action=$action -> media=${decision.index} sent=$sent")
            }
            SteeringKeyAction.Siri -> {
                val sent = onSiri()
                Log.i(TAG, "steering key=$keyCode action=$action -> siri sent=$sent")
            }
            SteeringKeyAction.Ignored -> Unit
        }
    }

    /** 注册方向盘按键（幂等）；CarPlay 会话建立时调用。 */
    fun start() {
        synchronized(lock) {
            if (client != null) return
            val created = VehicleSteeringClient(appContext, onEvent)
            client = created
            runCatching { created.update(SteeringKeyPolicy.registeredKeyCodes(), intercept = false) }
                .onFailure { error ->
                    Log.w(TAG, "register steering keys failed", error)
                    client = null
                    runCatching { created.close() }
                    return
                }
            Log.i(TAG, "steering keys registered: ${SteeringKeyPolicy.registeredKeyCodes().joinToString()} intercept=false")
        }
    }

    /** 释放方向盘按键订阅（幂等）；CarPlay 会话结束时调用。 */
    fun stop() {
        val old = synchronized(lock) {
            val current = client
            client = null
            current
        } ?: return
        runCatching { old.close() }.onFailure { Log.w(TAG, "close steering client failed", it) }
        Log.i(TAG, "steering keys released")
    }

    private companion object {
        const val TAG = "SteeringKeySource"
    }
}
