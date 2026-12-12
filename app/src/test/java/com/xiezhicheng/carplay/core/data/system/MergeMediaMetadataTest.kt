package com.xiezhicheng.carplay.core.data.system

import com.xiezhicheng.carplay.core.model.BluetoothMediaInfo
import com.xiezhicheng.carplay.core.model.BluetoothPlayState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * [mergeMediaMetadata] 的单元测试：导航语音等“空标题会话”不能把旧歌名冲掉。
 */
class MergeMediaMetadataTest {

    private val playing = BluetoothMediaInfo(
        title = "晴天",
        artist = "周杰伦",
        album = "叶惠美",
        playState = BluetoothPlayState.PLAYING
    )

    @Test
    fun `空标题空歌手时只更新播放状态，不覆盖旧元数据`() {
        val merged = mergeMediaMetadata(
            previous = playing,
            title = "",
            artist = "",
            album = "",
            playState = BluetoothPlayState.PAUSED
        )

        assertEquals("晴天", merged.title)
        assertEquals("周杰伦", merged.artist)
        assertEquals("叶惠美", merged.album)
        assertEquals(BluetoothPlayState.PAUSED, merged.playState)
    }

    @Test
    fun `标题与歌手都为空时保留整个旧对象内容`() {
        val merged = mergeMediaMetadata(playing, "", "", "", BluetoothPlayState.PLAYING)

        assertEquals(playing.title, merged.title)
        assertEquals(playing.artist, merged.artist)
        assertEquals(playing.album, merged.album)
        assertEquals(BluetoothPlayState.PLAYING, merged.playState)
    }

    @Test
    fun `空会话不会把空串刷进界面`() {
        val empty = BluetoothMediaInfo.Empty
        val merged = mergeMediaMetadata(empty, "", "", "", BluetoothPlayState.PAUSED)

        assertEquals("", merged.title)
        assertEquals("", merged.artist)
        assertEquals(BluetoothPlayState.PAUSED, merged.playState)
    }

    @Test
    fun `新标题正常覆盖`() {
        val merged = mergeMediaMetadata(
            previous = playing,
            title = "稻香",
            artist = "周杰伦",
            album = "魔杰座",
            playState = BluetoothPlayState.PLAYING
        )

        assertEquals("稻香", merged.title)
        assertEquals("魔杰座", merged.album)
        assertEquals(BluetoothPlayState.PLAYING, merged.playState)
    }

    @Test
    fun `只有歌手时保留旧标题`() {
        val merged = mergeMediaMetadata(
            previous = playing,
            title = "",
            artist = "New Artist",
            album = "",
            playState = BluetoothPlayState.PLAYING
        )

        assertEquals("晴天", merged.title)
        assertEquals("New Artist", merged.artist)
        assertEquals("叶惠美", merged.album)
    }

    @Test
    fun `只有标题时保留旧歌手与专辑`() {
        val merged = mergeMediaMetadata(
            previous = playing,
            title = "New Title",
            artist = "",
            album = "",
            playState = BluetoothPlayState.PLAYING
        )

        assertEquals("New Title", merged.title)
        assertEquals("周杰伦", merged.artist)
        assertEquals("叶惠美", merged.album)
    }
}
