package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RadioPlaylistResolverTest {
    @Test
    fun resolvesRelativeM3uReferencesAgainstDocumentIncludingQueryString() {
        assertEquals(
            "https://radio.example/audio/live.aac",
            parseRadioPlaylistCandidate("#EXTM3U\n../audio/live.aac\n", "https://radio.example/lists/station.m3u?token=x", RadioPlaylistType.M3U)
        )
    }

    @Test
    fun resolvesRelativeEntriesAgainstRedirectedPlaylistLocation() {
        assertEquals(
            "https://cdn.example/lists/live/audio.aac",
            parseRadioPlaylistCandidate("../live/audio.aac", "https://cdn.example/lists/current/index.m3u?token=x", RadioPlaylistType.M3U)
        )
    }

    @Test
    fun parsesPlsFileEntriesCaseInsensitivelyAndByNumericIndex() {
        val pls = """[playlist]
            |Title2=Second
            |File2=../streams/second.aac
            |File10=https://radio.example/ten
            |Length1=-1
            |file1=first.mp3
            |NumberOfEntries=3
            |Version=2
        """.trimMargin()
        assertEquals(
            "https://radio.example/lists/first.mp3",
            parseRadioPlaylistCandidate(pls, "https://radio.example/lists/station.pls", RadioPlaylistType.PLS)
        )
    }

    @Test
    fun rejectsNonHttpSchemesAndMalformedEntriesWithoutThrowing() {
        assertNull(parseRadioPlaylistCandidate("javascript:alert(1)\nhttp:// bad url", "https://radio.example/list.m3u", RadioPlaylistType.M3U))
        assertNull(parseRadioPlaylistCandidate("File1=javascript:alert(1)\nFile2=%", "https://radio.example/list.pls", RadioPlaylistType.PLS))
        assertNull(parseRadioPlaylistCandidate("http://[", "not a URI", RadioPlaylistType.M3U))
    }

    @Test
    fun playlistWithoutUsableHttpEntryHasNoCandidate() {
        assertNull(parseRadioPlaylistCandidate("#EXTM3U\n\n", "https://radio.example/list.m3u", RadioPlaylistType.M3U))
        assertNull(parseRadioPlaylistCandidate("File1=javascript:alert(1)", "https://radio.example/list.pls", RadioPlaylistType.PLS))
    }

    @Test
    fun recognizesPlaylistSuffixFromPathButNeverHlsOrNonPlaylistUrls() {
        assertEquals(RadioPlaylistType.M3U, radioPlaylistType("https://radio.example/live.m3u?token=1"))
        assertEquals(RadioPlaylistType.PLS, radioPlaylistType("https://radio.example/live.pls?x=.m3u"))
        assertEquals(RadioPlaylistType.M3U, radioPlaylistType("HTTP://radio.example/LIVE.M3U?format=pls"))
        assertEquals(RadioPlaylistType.PLS, radioPlaylistType("https://radio.example/list.pls#fragment"))
        assertNull(radioPlaylistType("https://radio.example/live.m3u8?token=1"))
        assertNull(radioPlaylistType("https://radio.example/live.aac?format=.m3u"))
        assertNull(radioPlaylistType("not a url.m3u"))
        assertNull(radioPlaylistType("ftp://radio.example/live.m3u"))
        assertNull(radioPlaylistType("https:///live.m3u"))
        assertNull(radioPlaylistType("https://user@radio.example/live.pls"))
        assertNull(radioPlaylistType("https://radio.example/live.aac"))
    }
}
