package com.xiezhicheng.carplay.core.data.system

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 音乐卡片音源选择规则：
 * - 连上 iPhone 后只播放 CarPlay 通道（自身会话）的音乐，不混入车机本机媒体；
 * - 未连接 iPhone 时只播放车机本机媒体，CarPlay 会话不参与。
 */
class MediaSourceSelectionTest {

    @Test
    fun `connected carplay always chooses the carplay session and ignores local media`() {
        assertEquals(
            MediaSourceChoice.CARPLAY,
            chooseMediaSource(
                carPlayConnected = true,
                ownPresent = true,
                localPlaying = true,
                localCurrent = true,
                localPaused = true,
                localWithMetadata = true,
            ),
        )
    }

    @Test
    fun `connected carplay with no own session chooses nothing instead of local media`() {
        assertEquals(
            MediaSourceChoice.NONE,
            chooseMediaSource(
                carPlayConnected = true,
                ownPresent = false,
                localPlaying = true,
                localCurrent = true,
                localPaused = true,
                localWithMetadata = true,
            ),
        )
    }

    @Test
    fun `disconnected ignores carplay session and uses local media by priority`() {
        assertEquals(
            MediaSourceChoice.LOCAL_PLAYING,
            chooseMediaSource(
                carPlayConnected = false,
                ownPresent = true,
                localPlaying = true,
                localCurrent = true,
                localPaused = true,
                localWithMetadata = true,
            ),
        )
        assertEquals(
            MediaSourceChoice.LOCAL_CURRENT,
            chooseMediaSource(
                carPlayConnected = false,
                ownPresent = true,
                localPlaying = false,
                localCurrent = true,
                localPaused = true,
                localWithMetadata = true,
            ),
        )
        assertEquals(
            MediaSourceChoice.LOCAL_PAUSED,
            chooseMediaSource(
                carPlayConnected = false,
                ownPresent = true,
                localPlaying = false,
                localCurrent = false,
                localPaused = true,
                localWithMetadata = true,
            ),
        )
        assertEquals(
            MediaSourceChoice.LOCAL_WITH_METADATA,
            chooseMediaSource(
                carPlayConnected = false,
                ownPresent = true,
                localPlaying = false,
                localCurrent = false,
                localPaused = false,
                localWithMetadata = true,
            ),
        )
    }

    @Test
    fun `disconnected with no local media chooses nothing even if own session exists`() {
        assertEquals(
            MediaSourceChoice.NONE,
            chooseMediaSource(
                carPlayConnected = false,
                ownPresent = true,
                localPlaying = false,
                localCurrent = false,
                localPaused = false,
                localWithMetadata = false,
            ),
        )
    }
}
