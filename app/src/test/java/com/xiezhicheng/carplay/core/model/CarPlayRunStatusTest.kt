package com.xiezhicheng.carplay.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 连接页 loading/进度/步骤映射的纯逻辑测试。 */
class CarPlayRunStatusTest {

    @Test
    fun defaultRunStatusIsIdle() {
        val s = CarPlayRunStatus()
        assertFalse(s.connecting)
        assertFalse(s.connected)
        assertFalse(s.error)
        assertNull(s.stage)
        assertNull(s.message)
    }

    @Test
    fun stepsBeforeSessionShowPhoneActive() {
        val expected = listOf(
            ConnectStepState.ACTIVE,
            ConnectStepState.PENDING,
            ConnectStepState.PENDING,
        )
        listOf(
            CarPlayConnectStage.PREPARING,
            CarPlayConnectStage.WAITING_BLUETOOTH,
            CarPlayConnectStage.STARTING_HOTSPOT,
            CarPlayConnectStage.WAITING_IPHONE,
        ).forEach { stage ->
            val states = connectSteps(stage, connected = false, screenActive = false).map { it.state }
            assertEquals("stage=$stage", expected, states)
        }
    }

    @Test
    fun stepsWhenStartingSessionMarkPhoneDoneAndSessionActive() {
        val states = connectSteps(CarPlayConnectStage.STARTING_SESSION, connected = false, screenActive = false)
            .map { it.state }
        assertEquals(
            listOf(ConnectStepState.DONE, ConnectStepState.ACTIVE, ConnectStepState.PENDING),
            states,
        )
    }

    @Test
    fun stepsWhenConnectedWaitScreen() {
        val states = connectSteps(CarPlayConnectStage.CONNECTED, connected = true, screenActive = false)
            .map { it.state }
        assertEquals(
            listOf(ConnectStepState.DONE, ConnectStepState.DONE, ConnectStepState.ACTIVE),
            states,
        )
    }

    @Test
    fun stepsWhenConnectedAndScreenActiveAreAllDone() {
        val states = connectSteps(CarPlayConnectStage.CONNECTED, connected = true, screenActive = true)
            .map { it.state }
        assertEquals(List(3) { ConnectStepState.DONE }, states)
    }

    @Test
    fun stepsLabelsAreStable() {
        val labels = connectSteps(CarPlayConnectStage.PREPARING, false, false).map { it.label }
        assertEquals(listOf("连接手机", "建立 CarPlay 会话", "显示 CarPlay 画面"), labels)
    }

    @Test
    fun progressIncreasesMonotonicallyAcrossStages() {
        val order = listOf(
            CarPlayConnectStage.PREPARING,
            CarPlayConnectStage.WAITING_BLUETOOTH,
            CarPlayConnectStage.STARTING_HOTSPOT,
            CarPlayConnectStage.WAITING_IPHONE,
            CarPlayConnectStage.STARTING_SESSION,
        )
        val values = order.map { connectProgress(it, connected = false, screenActive = false) }
        assertEquals(values.sorted(), values)
        assertEquals(values.distinct().size, values.size)
        assertTrue(values.first() > 0f)
        assertTrue(connectProgress(null, false, false) > 0f)
    }

    @Test
    fun progressIsAlmostDoneBeforeScreenShows() {
        assertEquals(0.9f, connectProgress(CarPlayConnectStage.CONNECTED, connected = true, screenActive = false), 0.0001f)
        assertEquals(1f, connectProgress(CarPlayConnectStage.CONNECTED, connected = true, screenActive = true), 0.0001f)
    }

    @Test
    fun stageLabelsDescribeCurrentStep() {
        assertEquals("准备连接…", connectStageLabel(null, connected = false))
        assertEquals("准备连接…", connectStageLabel(CarPlayConnectStage.PREPARING, connected = false))
        assertEquals("等待 iPhone 蓝牙连接…", connectStageLabel(CarPlayConnectStage.WAITING_BLUETOOTH, false))
        assertEquals("正在创建车机热点…", connectStageLabel(CarPlayConnectStage.STARTING_HOTSPOT, false))
        assertEquals("等待 iPhone 接入…", connectStageLabel(CarPlayConnectStage.WAITING_IPHONE, false))
        assertEquals("正在建立 CarPlay 会话…", connectStageLabel(CarPlayConnectStage.STARTING_SESSION, false))
        assertEquals("CarPlay 已连接", connectStageLabel(CarPlayConnectStage.CONNECTED, true))
        assertEquals("CarPlay 已连接", connectStageLabel(CarPlayConnectStage.CONNECTED, false))
    }
}
