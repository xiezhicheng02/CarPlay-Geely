package com.xiezhicheng.carplay.core.data.system

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import com.xiezhicheng.carplay.core.model.VehicleState
import kotlinx.coroutines.flow.update

/**
 * 【厂商私有桥接数据源】
 * ⚠️普通Android没有标准API，依赖车机AIDL/自定义广播/JNI回调获取CAN车身信号
 * 无桥接支持则输出 VehicleState.Empty
 */
class VehicleBridgeSource(
    private val carSystemMutableFlow: MutableStateFlow<com.xiezhicheng.carplay.core.model.CarSystemInfo>,
    private val scope: CoroutineScope
) {

    fun startObserve() {
        // 绑定厂商AIDL服务、注册广播监听车身事件
    }

    fun stopObserve() {
        // 解绑服务、注销监听
    }

    /** 车机桥上报车辆状态，由AIDL回调调用此方法 */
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
}
