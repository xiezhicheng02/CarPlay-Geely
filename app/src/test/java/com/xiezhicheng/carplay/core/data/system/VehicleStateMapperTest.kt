package com.xiezhicheng.carplay.core.data.system

import com.shilapi.xcertplay.vehicle.api.profile.VehicleField
import com.xiezhicheng.carplay.core.model.GearPosition
import com.xiezhicheng.carplay.core.model.LightState
import com.xiezhicheng.carplay.core.model.WindowSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleStateMapperTest {

    @Test
    fun `maps boyue L fx11 readings`() {
        val state = VehicleStateMapper.map(
            mapOf(
                VehicleField.SPEED to 68.0,
                VehicleField.ODOMETER to 12345.0,
                VehicleField.RPM to 1850.0,
                VehicleField.GEAR to 3.0,
                VehicleField.GEAR_STAGE to 5.0,
                VehicleField.AMBIENT_TEMPERATURE to 23.5,
                VehicleField.CABIN_TEMPERATURE to 26.0,
                VehicleField.DOOR_LOCK to 1.0,
                VehicleField.DOOR_FRONT_LEFT to 0.0,
                VehicleField.DOOR_FRONT_RIGHT to 1.0,
                VehicleField.WINDOW_FRONT_LEFT to 0.0,
                VehicleField.WINDOW_FRONT_RIGHT to 0.0,
                VehicleField.WINDOW_REAR_LEFT to 0.0,
                VehicleField.WINDOW_REAR_RIGHT to 0.0,
                VehicleField.LOW_BEAM to 1.0,
                VehicleField.HIGH_BEAM to 0.0,
                VehicleField.POSITION_LIGHT to 0.0,
                VehicleField.LEFT_INDICATOR to 1.0,
                VehicleField.TIRE_FRONT_LEFT to 235.0,
                VehicleField.RADAR_FRONT_LEFT to 120.0,
                VehicleField.MIRROR_FOLDED to 0.0,
                VehicleField.STEERING_BUTTON to 17.0,
            )
        )

        assertEquals(68, state.speedKmh)
        assertEquals(12345, state.totalMileageKm)
        assertEquals(1850, state.rpm)
        assertEquals(GearPosition.D, state.gear)
        assertEquals(5, state.gearStage)
        assertEquals(23.5f, state.ambientTemperatureC!!, 0.001f)
        assertEquals(26.0f, state.cabinTemperatureC!!, 0.001f)
        assertEquals(true, state.doorLocked)
        assertEquals(true, state.doors.anyOpen)
        assertFalse(state.doors.frontLeftOpen!!)
        assertTrue(state.doors.frontRightOpen!!)
        assertEquals(WindowSummary.ALL_CLOSED, state.windowSummary)
        assertEquals(LightState.LOW_BEAM, state.lightState)
        assertEquals(235.0f, state.tires.frontLeftKpa!!, 0.001f)
        assertEquals(120, state.radars.frontLeftCm)
        assertEquals(false, state.mirrorFolded)
        assertEquals(17, state.steeringButton)
    }

    @Test
    fun `missing readings stay unknown instead of zero`() {
        val state = VehicleStateMapper.map(emptyMap())

        assertNull(state.speedKmh)
        assertNull(state.rpm)
        assertNull(state.doors.anyOpen)
        assertNull(state.tires.frontLeftKpa)
        assertNull(state.doorLocked)
        assertEquals(GearPosition.UNKNOWN, state.gear)
        assertEquals(WindowSummary.UNKNOWN, state.windowSummary)
        assertEquals(LightState.UNKNOWN, state.lightState)
    }

    @Test
    fun `gear codes map PRND`() {
        assertEquals(GearPosition.P, GearPosition.fromCode(0))
        assertEquals(GearPosition.R, GearPosition.fromCode(1))
        assertEquals(GearPosition.N, GearPosition.fromCode(2))
        assertEquals(GearPosition.D, GearPosition.fromCode(3))
        assertEquals(GearPosition.UNKNOWN, GearPosition.fromCode(9))
    }

    @Test
    fun `partially known windows do not claim all closed`() {
        val state = VehicleStateMapper.map(
            mapOf(
                VehicleField.WINDOW_FRONT_LEFT to 0.0,
                VehicleField.WINDOW_FRONT_RIGHT to 0.0,
            )
        )

        assertEquals(WindowSummary.UNKNOWN, state.windowSummary)
    }
}
