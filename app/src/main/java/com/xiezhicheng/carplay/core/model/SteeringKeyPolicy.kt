package com.xiezhicheng.carplay.core.model

/**
 * 方向盘按键的处理结果（纯数据，无 Android 依赖）。
 *
 * - [Media]：转发给当前 CarPlay 会话的媒体按键，[index] 与 `AirPlaySession.sendMedia` 的 HID 报告索引一致
 *   （PLAY_PAUSE=3、NEXT=4、PREVIOUS=5，与旧 DiPlay `CarPlayMediaButton` 相同）；
 * - [Siri]：唤起 Siri（麦克风键长按）；
 * - [Ignored]：原始按下/抬起、双击、语音短按等不处理，交回车机自身逻辑。
 */
sealed interface SteeringKeyAction {
    data class Media(val index: Int) : SteeringKeyAction
    data object Siri : SteeringKeyAction
    data object Ignored : SteeringKeyAction
}

/**
 * 吉利/领克车机方向盘按键策略（纯逻辑，可 JVM 单测）。
 *
 * 参考旧 DiPlay 的 `GeelyWheelKeyCodes` / `GeelyWheelKeys`：
 * - 该车机方向盘不产生标准 `KEYCODE_MEDIA_*`，车桥（`vehicle-bridge`）从 OneOS 输入服务订阅
 *   vendor key 码并以统一事件回调（`action` 见下方常量）；
 * - 短按（[ACTION_SINGLE]）：播放/暂停 [KEY_PLAY_PAUSE]、下一曲 [KEY_NEXT]、上一曲 [KEY_PREVIOUS]；
 * - 长按（[ACTION_LONG]）：麦克风键 [KEY_VOICE_ASSIST] → Siri；
 * - 麦克风键短按保持车机自身语音助手（应用无法拦截），原始 DOWN/UP 与双击一律忽略。
 */
object SteeringKeyPolicy {
    const val KEY_PLAY_PAUSE = 200085
    const val KEY_NEXT = 200087
    const val KEY_PREVIOUS = 200088
    const val KEY_VOICE_ASSIST = 200231

    /** 车桥事件动作：按下 / 抬起 / 短按 / 长按 / 双击。 */
    const val ACTION_DOWN = 0
    const val ACTION_UP = 1
    const val ACTION_SINGLE = 2
    const val ACTION_LONG = 3
    const val ACTION_DOUBLE = 4

    /** 发给 CarPlay 的媒体按键索引（HID media report）。 */
    const val MEDIA_PLAY_PAUSE = 3
    const val MEDIA_NEXT = 4
    const val MEDIA_PREVIOUS = 5

    /** 需要向车桥注册的按键（与旧 DiPlay `GeelyWheelKeyCodes.ALL` 一致）。 */
    fun registeredKeyCodes(): IntArray = intArrayOf(KEY_PLAY_PAUSE, KEY_NEXT, KEY_PREVIOUS, KEY_VOICE_ASSIST)

    fun actionFor(keyCode: Int, action: Int): SteeringKeyAction = when (action) {
        ACTION_SINGLE -> when (keyCode) {
            KEY_PLAY_PAUSE -> SteeringKeyAction.Media(MEDIA_PLAY_PAUSE)
            KEY_NEXT -> SteeringKeyAction.Media(MEDIA_NEXT)
            KEY_PREVIOUS -> SteeringKeyAction.Media(MEDIA_PREVIOUS)
            else -> SteeringKeyAction.Ignored
        }
        ACTION_LONG -> if (keyCode == KEY_VOICE_ASSIST) SteeringKeyAction.Siri else SteeringKeyAction.Ignored
        else -> SteeringKeyAction.Ignored
    }
}
