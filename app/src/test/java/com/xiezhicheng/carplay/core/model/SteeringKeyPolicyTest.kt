package com.xiezhicheng.carplay.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SteeringKeyPolicyTest {

    @Test
    fun `short click on media keys maps to CarPlay media indexes`() {
        assertEquals(
            SteeringKeyAction.Media(SteeringKeyPolicy.MEDIA_PLAY_PAUSE),
            SteeringKeyPolicy.actionFor(SteeringKeyPolicy.KEY_PLAY_PAUSE, SteeringKeyPolicy.ACTION_SINGLE),
        )
        assertEquals(
            SteeringKeyAction.Media(SteeringKeyPolicy.MEDIA_NEXT),
            SteeringKeyPolicy.actionFor(SteeringKeyPolicy.KEY_NEXT, SteeringKeyPolicy.ACTION_SINGLE),
        )
        assertEquals(
            SteeringKeyAction.Media(SteeringKeyPolicy.MEDIA_PREVIOUS),
            SteeringKeyPolicy.actionFor(SteeringKeyPolicy.KEY_PREVIOUS, SteeringKeyPolicy.ACTION_SINGLE),
        )
        // 与 AirPlaySession.sendMedia(AirPlayHid.mediaReport(index)) 的索引约定一致：PLAY_PAUSE=3、NEXT=4、PREVIOUS=5
        assertEquals(3, SteeringKeyPolicy.MEDIA_PLAY_PAUSE)
        assertEquals(4, SteeringKeyPolicy.MEDIA_NEXT)
        assertEquals(5, SteeringKeyPolicy.MEDIA_PREVIOUS)
    }

    @Test
    fun `long press on microphone key invokes Siri`() {
        assertEquals(
            SteeringKeyAction.Siri,
            SteeringKeyPolicy.actionFor(SteeringKeyPolicy.KEY_VOICE_ASSIST, SteeringKeyPolicy.ACTION_LONG),
        )
        // 其它键长按不处理
        assertEquals(
            SteeringKeyAction.Ignored,
            SteeringKeyPolicy.actionFor(SteeringKeyPolicy.KEY_PLAY_PAUSE, SteeringKeyPolicy.ACTION_LONG),
        )
        assertEquals(
            SteeringKeyAction.Ignored,
            SteeringKeyPolicy.actionFor(SteeringKeyPolicy.KEY_NEXT, SteeringKeyPolicy.ACTION_LONG),
        )
    }

    @Test
    fun `short press on microphone key stays with the car voice assistant`() {
        assertEquals(
            SteeringKeyAction.Ignored,
            SteeringKeyPolicy.actionFor(SteeringKeyPolicy.KEY_VOICE_ASSIST, SteeringKeyPolicy.ACTION_SINGLE),
        )
    }

    @Test
    fun `raw down and up events are ignored`() {
        val keys = SteeringKeyPolicy.registeredKeyCodes()
        for (key in keys) {
            for (action in intArrayOf(SteeringKeyPolicy.ACTION_DOWN, SteeringKeyPolicy.ACTION_UP)) {
                assertEquals(
                    "key=$key action=$action",
                    SteeringKeyAction.Ignored,
                    SteeringKeyPolicy.actionFor(key, action),
                )
            }
        }
    }

    @Test
    fun `double click is ignored`() {
        for (key in SteeringKeyPolicy.registeredKeyCodes()) {
            assertEquals(
                SteeringKeyAction.Ignored,
                SteeringKeyPolicy.actionFor(key, SteeringKeyPolicy.ACTION_DOUBLE),
            )
        }
    }

    @Test
    fun `unknown keys and actions are ignored`() {
        assertEquals(
            SteeringKeyAction.Ignored,
            SteeringKeyPolicy.actionFor(123456, SteeringKeyPolicy.ACTION_SINGLE),
        )
        assertEquals(
            SteeringKeyAction.Ignored,
            SteeringKeyPolicy.actionFor(SteeringKeyPolicy.KEY_NEXT, 99),
        )
    }

    @Test
    fun `registered keys cover the four Geely vendor codes`() {
        val keys = SteeringKeyPolicy.registeredKeyCodes()
        assertEquals(4, keys.size)
        assertEquals(setOf(200085, 200087, 200088, 200231), keys.toSet())
    }
}
