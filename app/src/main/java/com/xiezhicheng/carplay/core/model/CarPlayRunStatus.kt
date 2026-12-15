package com.xiezhicheng.carplay.core.model

/** 连接阶段：连接页据此展示当前进度与状态。 */
enum class CarPlayConnectStage {
    /** 准备连接（读取配置、等待 MFi/设备）。 */
    PREPARING,

    /** 等待 iPhone 通过蓝牙连接本机。 */
    WAITING_BLUETOOTH,

    /** 正在创建车机热点。 */
    STARTING_HOTSPOT,

    /** 等待 iPhone 加入热点 / 接入。 */
    WAITING_IPHONE,

    /** 正在建立 CarPlay 会话（配对、控制通道、网络通道）。 */
    STARTING_SESSION,

    /** 会话已连接。 */
    CONNECTED,
}

/** 面向连接页的 CarPlay 协议运行状态。 */
data class CarPlayRunStatus(
    val connecting: Boolean = false,
    val connected: Boolean = false,
    val message: String? = null,
    val error: Boolean = false,
    val stage: CarPlayConnectStage? = null,
)

/** 连接进度步骤状态。 */
enum class ConnectStepState { DONE, ACTIVE, PENDING }

/** 连接页展示的一步进度。 */
data class ConnectStep(val label: String, val state: ConnectStepState)

private const val STEP_PHONE = 0
private const val STEP_SESSION = 1
private const val STEP_SCREEN = 2

/**
 * 将连接阶段映射为三步步进（连接手机 → 建立 CarPlay 会话 → 显示画面）。
 * 有线/无线共用同一套步骤，阶段缺失时按「准备中」处理。
 */
fun connectSteps(
    stage: CarPlayConnectStage?,
    connected: Boolean,
    screenActive: Boolean,
): List<ConnectStep> {
    val effective = stage ?: if (connected) CarPlayConnectStage.CONNECTED else CarPlayConnectStage.PREPARING
    val phoneDone = connected ||
        effective == CarPlayConnectStage.STARTING_SESSION ||
        effective == CarPlayConnectStage.CONNECTED
    val phoneActive = !phoneDone
    val sessionActive = !connected && phoneDone
    val screenActiveStep = connected && !screenActive
    val screenDone = connected && screenActive
    return listOf(
        ConnectStep(
            label = "连接手机",
            state = when {
                phoneDone -> ConnectStepState.DONE
                phoneActive -> ConnectStepState.ACTIVE
                else -> ConnectStepState.PENDING
            },
        ),
        ConnectStep(
            label = "建立 CarPlay 会话",
            state = when {
                connected -> ConnectStepState.DONE
                sessionActive -> ConnectStepState.ACTIVE
                else -> ConnectStepState.PENDING
            },
        ),
        ConnectStep(
            label = "显示 CarPlay 画面",
            state = when {
                screenDone -> ConnectStepState.DONE
                screenActiveStep -> ConnectStepState.ACTIVE
                else -> ConnectStepState.PENDING
            },
        ),
    )
}

/**
 * 连接进度（0..1），用于连接页进度条。按阶段推进，连接成功后为 1。
 */
fun connectProgress(stage: CarPlayConnectStage?, connected: Boolean, screenActive: Boolean): Float {
    if (connected) return if (screenActive) 1f else 0.9f
    return when (stage) {
        null, CarPlayConnectStage.PREPARING -> 0.08f
        CarPlayConnectStage.WAITING_BLUETOOTH -> 0.22f
        CarPlayConnectStage.STARTING_HOTSPOT -> 0.4f
        CarPlayConnectStage.WAITING_IPHONE -> 0.55f
        CarPlayConnectStage.STARTING_SESSION -> 0.8f
        CarPlayConnectStage.CONNECTED -> 0.9f
    }
}

/** 连接阶段的中文标题。 */
fun connectStageLabel(stage: CarPlayConnectStage?, connected: Boolean): String {
    if (connected) return "CarPlay 已连接"
    return when (stage) {
        null, CarPlayConnectStage.PREPARING -> "准备连接…"
        CarPlayConnectStage.WAITING_BLUETOOTH -> "等待 iPhone 蓝牙连接…"
        CarPlayConnectStage.STARTING_HOTSPOT -> "正在创建车机热点…"
        // 有线/无线共用该阶段：无线时下方 message 会显示「正在等待 iPhone 加入热点…」。
        CarPlayConnectStage.WAITING_IPHONE -> "等待 iPhone 接入…"
        CarPlayConnectStage.STARTING_SESSION -> "正在建立 CarPlay 会话…"
        CarPlayConnectStage.CONNECTED -> "CarPlay 已连接"
    }
}
