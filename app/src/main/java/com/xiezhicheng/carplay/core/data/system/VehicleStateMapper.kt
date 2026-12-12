package com.xiezhicheng.carplay.core.data.system

import com.shilapi.xcertplay.vehicle.api.profile.VehicleField
import com.xiezhicheng.carplay.core.model.Doors
import com.xiezhicheng.carplay.core.model.GearPosition
import com.xiezhicheng.carplay.core.model.Lights
import com.xiezhicheng.carplay.core.model.RadarDistances
import com.xiezhicheng.carplay.core.model.TirePressures
import com.xiezhicheng.carplay.core.model.VehicleState
import com.xiezhicheng.carplay.core.model.Windows
import kotlin.math.roundToInt

/**
 * 车桥返回值 → [VehicleState] 的唯一映射点。
 *
 * 约定：
 * - 车桥已把厂商编码归一化（门/窗/灯/雷达等 BINARY 为 0.0/1.0，胎压 kPa，车速 km/h）；
 * - null 或非有限值一律视为“未知”，**不做 0 兜底**，避免把“读不到”误显示成 0。
 */
internal object VehicleStateMapper {

    fun map(values: Map<VehicleField, Double?>): VehicleState {
        fun raw(field: VehicleField): Double? = values[field]?.takeIf { it.isFinite() }
        fun int(field: VehicleField): Int? = raw(field)?.roundToInt()
        fun float(field: VehicleField): Float? = raw(field)?.toFloat()
        fun bool(field: VehicleField): Boolean? = raw(field)?.let { it >= 0.5 }

        return VehicleState(
            speedKmh = int(VehicleField.SPEED),
            totalMileageKm = int(VehicleField.ODOMETER),
            remainRangeKm = int(VehicleField.RANGE),
            batteryPercent = int(VehicleField.BATTERY),
            rpm = int(VehicleField.RPM),
            gear = int(VehicleField.GEAR)?.let(GearPosition::fromCode) ?: GearPosition.UNKNOWN,
            gearStage = int(VehicleField.GEAR_STAGE),
            ambientTemperatureC = float(VehicleField.AMBIENT_TEMPERATURE),
            cabinTemperatureC = float(VehicleField.CABIN_TEMPERATURE),
            doorLocked = bool(VehicleField.DOOR_LOCK),
            doors = Doors(
                frontLeftOpen = bool(VehicleField.DOOR_FRONT_LEFT),
                frontRightOpen = bool(VehicleField.DOOR_FRONT_RIGHT),
                rearLeftOpen = bool(VehicleField.DOOR_REAR_LEFT),
                rearRightOpen = bool(VehicleField.DOOR_REAR_RIGHT),
            ),
            windows = Windows(
                frontLeftOpen = bool(VehicleField.WINDOW_FRONT_LEFT),
                frontRightOpen = bool(VehicleField.WINDOW_FRONT_RIGHT),
                rearLeftOpen = bool(VehicleField.WINDOW_REAR_LEFT),
                rearRightOpen = bool(VehicleField.WINDOW_REAR_RIGHT),
            ),
            lights = Lights(
                highBeamOn = bool(VehicleField.HIGH_BEAM),
                lowBeamOn = bool(VehicleField.LOW_BEAM),
                positionLightOn = bool(VehicleField.POSITION_LIGHT),
                rearFogLightOn = bool(VehicleField.REAR_FOG_LIGHT),
                leftIndicatorOn = bool(VehicleField.LEFT_INDICATOR),
                rightIndicatorOn = bool(VehicleField.RIGHT_INDICATOR),
            ),
            tires = TirePressures(
                frontLeftKpa = float(VehicleField.TIRE_FRONT_LEFT),
                frontRightKpa = float(VehicleField.TIRE_FRONT_RIGHT),
                rearLeftKpa = float(VehicleField.TIRE_REAR_LEFT),
                rearRightKpa = float(VehicleField.TIRE_REAR_RIGHT),
            ),
            radars = RadarDistances(
                frontLeftCm = int(VehicleField.RADAR_FRONT_LEFT),
                frontRightCm = int(VehicleField.RADAR_FRONT_RIGHT),
                rearLeftOuterCm = int(VehicleField.RADAR_REAR_LEFT_OUTER),
                rearLeftInnerCm = int(VehicleField.RADAR_REAR_LEFT_INNER),
                rearRightInnerCm = int(VehicleField.RADAR_REAR_RIGHT_INNER),
                rearRightOuterCm = int(VehicleField.RADAR_REAR_RIGHT_OUTER),
            ),
            mirrorFolded = bool(VehicleField.MIRROR_FOLDED),
            steeringButton = int(VehicleField.STEERING_BUTTON),
        )
    }
}
