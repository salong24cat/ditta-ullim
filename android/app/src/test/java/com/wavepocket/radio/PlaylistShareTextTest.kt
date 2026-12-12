package com.wavepocket.radio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistShareTextTest {
    @Test
    fun preservesTrackOrderAndUsefulAudioMetadataWithoutSharingUris() {
        val tracks = listOf(
            LocalTrack(
                uri = "content://com.example.documents/tree/private/song-a.flac",
                title = "첫 번째 곡",
                artist = "가수 A",
                album = "앨범 A",
                sampleRateHz = 96_000,
                bitsPerSample = 24,
                mimeType = "audio/flac"
            ),
            LocalTrack(
                uri = "ftp://private-server/secret/song-b.mp3",
                title = "두 번째 곡",
                artist = "가수 B",
                mimeType = "audio/mpeg"
            )
        )

        val text = buildPlaylistShareText("출근길", tracks)

        assertTrue(text.startsWith("출근길\n2곡 · 디따울림"))
        assertTrue(text.indexOf("1. 첫 번째 곡") < text.indexOf("2. 두 번째 곡"))
        assertTrue(text.contains("가수 A · 앨범 A · FLAC · 96 kHz · 24-bit"))
        assertTrue(text.contains("가수 B · MP3"))
        assertFalse(text.contains("content://"))
        assertFalse(text.contains("ftp://"))
        assertFalse(text.contains("private-server"))
    }

    @Test
    fun usesReadableFallbacksAndOmitsUnknownMetadata() {
        val text = buildPlaylistShareText(
            "   ",
            listOf(LocalTrack(uri = "content://private/unknown", title = "", artist = "알 수 없는 아티스트"))
        )

        assertTrue(text.contains("내 플레이리스트"))
        assertTrue(text.contains("1. 제목 없음"))
        assertFalse(text.contains("알 수 없는 아티스트"))
        assertFalse(text.contains("content://"))
    }
}
