package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingWidgetContractTest {
    @Test fun exposesThreeExplicitTransportActions() {
        assertEquals("com.wavepocket.radio.widget.PLAY_PAUSE", NowPlayingWidgetActionReceiver.ACTION_PLAY_PAUSE)
        assertEquals("com.wavepocket.radio.widget.PREVIOUS", NowPlayingWidgetActionReceiver.ACTION_PREVIOUS)
        assertEquals("com.wavepocket.radio.widget.NEXT", NowPlayingWidgetActionReceiver.ACTION_NEXT)
    }

    @Test fun bothWidgetLayoutsDeclareAccessibleTransportControls() {
        val root = java.io.File("src/main/res/layout")
        listOf("widget_now_playing_mini_4x1.xml", "widget_now_playing_cover_4x2.xml").forEach { name ->
            val xml = java.io.File(root, name).readText()
            assertTrue(xml.contains("@+id/widget_previous"))
            assertTrue(xml.contains("@+id/widget_play_pause"))
            assertTrue(xml.contains("@+id/widget_next"))
            assertTrue(xml.contains("@+id/widget_track_title"))
            assertTrue(xml.contains("@+id/widget_track_artist"))
        }
        assertTrue(java.io.File(root, "widget_now_playing_cover_4x2.xml").readText().contains("@+id/widget_album_art"))
    }
}
