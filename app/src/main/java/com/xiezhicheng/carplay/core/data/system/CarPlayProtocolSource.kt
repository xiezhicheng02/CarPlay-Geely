package com.xiezhicheng.carplay.core.data.system

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import com.xiezhicheng.carplay.core.model.CarPlayAudioInfo
import com.xiezhicheng.carplay.core.model.CarPlayInfo
import com.xiezhicheng.carplay.core.model.CarPlayPhoneInfo
import kotlinx.coroutines.flow.update

/**
 * CarPlay iAP2私有协议数据源
 * 全部数据来自CarPlay协议栈，Android系统无原生API
 * 负责接收连接、断开、手机设备信息、音频媒体回调
 */
class CarPlayProtocolSource(
    private val carSystemMutableFlow: MutableStateFlow<com.xiezhicheng.carplay.core.model.CarSystemInfo>,
    private val scope: CoroutineScope
) {

    /** CarPlay会话建立 */
    fun onCarPlayConnected(phoneInfo: CarPlayPhoneInfo) {
        carSystemMutableFlow.update { old ->
            old.copy(
                carPlayInfo = old.carPlayInfo.copy(
                    isConnection = true,
                    carPlayPhoneInfo = phoneInfo
                )
            )
        }
    }

    /** CarPlay媒体元数据/播放状态变更 */
    fun onCarPlayAudioChanged(audioInfo: CarPlayAudioInfo) {
        carSystemMutableFlow.update { old ->
            old.copy(
                carPlayInfo = old.carPlayInfo.copy(carPlayAudioInfo = audioInfo)
            )
        }
    }

    /** CarPlay会话断开，全部重置Empty */
    fun onCarPlayDisconnected() {
        carSystemMutableFlow.update { old ->
            old.copy(carPlayInfo = CarPlayInfo.Empty)
        }
    }
}
