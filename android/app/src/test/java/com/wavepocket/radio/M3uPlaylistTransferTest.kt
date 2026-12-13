package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uPlaylistTransferTest {
    @Test
    fun parsesExtendedEntriesAndKeepsTitlesAndAbsoluteUrls() {
        val result = M3uPlaylistCodec.parse(
            """#EXTM3U
                |#EXTINF:123,Evening News
                |https://radio.example/live.mp3
                |# comment
                |https://cdn.example/jazz.m3u8
            """.trimMargin()
        )

        assertEquals(2, result.tracks.size)
        assertEquals("Evening News", result.tracks[0].title)
        assertEquals("https://radio.example/live.mp3", result.tracks[0].uri)
        assertEquals("application/vnd.apple.mpegurl", result.tracks[1].mimeType)
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun resolvesRelativeEntryAgainstPlaylistLocationAndReportsUnresolvableItems() {
        val result = M3uPlaylistCodec.parse(
            """#EXTM3U
                |../audio/song.mp3
                |bad entry with spaces.mp3
                |javascript:alert(1)
            """.trimMargin(),
            "https://example.test/lists/mix.m3u"
        )

        assertEquals(listOf("https://example.test/audio/song.mp3"), result.tracks.map { it.uri })
        assertEquals(2, result.warnings.size)
    }

    @Test
    fun relativePathsWithoutPlaylistLocationAreSkippedRatherThanInventingAPath() {
        val result = M3uPlaylistCodec.parse("#EXTM3U\nmedia/song.mp3\n")

        assertTrue(result.tracks.isEmpty())
        assertEquals(1, result.warnings.size)
    }

    @Test
    fun writerProducesExtendedUtf8FriendlyPlaylistAndSkipsUnsafeLines() {
        val tracks = listOf(
            LocalTrack(uri = "https://example.test/a.mp3", title = "가을 음악"),
            LocalTrack(uri = "https://example.test/b.mp3", title = "bad\ntitle"),
            LocalTrack(uri = "https://example.test/c.mp3", title = "last")
        )

        val output = M3uPlaylistCodec.write(tracks)
        assertTrue(output.startsWith("#EXTM3U\n"))
        assertTrue(output.contains("#EXTINF:-1,가을 음악\nhttps://example.test/a.mp3\n"))
        assertTrue(output.contains("#EXTINF:-1,last\nhttps://example.test/c.mp3\n"))
        assertTrue(!output.contains("https://example.test/b.mp3"))
    }

    @Test
    fun acceptsSupportedAbsoluteSchemesButRejectsUnsupportedSchemes() {
        val result = M3uPlaylistCodec.parse(
            "https://example.test/stream\ncontent://media/external/audio/1\nfile:///music/a.mp3\nftp://example.test/a.mp3"
        )

        assertEquals(3, result.tracks.size)
        assertEquals(1, result.warnings.size)
    }
}
