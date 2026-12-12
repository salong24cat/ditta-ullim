package com.wavepocket.radio

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrokenKoreanTagTest {
    @Test
    fun repairsCp949BytesReadAsLatinOne() {
        assertEquals("한글", repairBrokenKoreanTag("ÇÑ±Û"))
        assertEquals("사랑", repairBrokenKoreanTag("»ç¶û"))
        assertEquals("김연정", repairBrokenKoreanTag("±è¿¬Á¤"))
        assertEquals("밤편지", repairBrokenKoreanTag("¹ãÆíÁö"))
    }

    @Test
    fun repairsUtf8BytesReadAsWindowsCodePageWhenSupported() {
        if (!Charset.isSupported("windows-1252")) return
        assertEquals("한글", repairBrokenKoreanTag("í•œê¸€"))
        assertEquals("사랑", repairBrokenKoreanTag("ì‚¬ëž‘"))
    }

    @Test
    fun leavesReadableTagsUntouched() {
        assertEquals("한글", repairBrokenKoreanTag("한글"))
        assertEquals("한글 사랑", repairBrokenKoreanTag("한글 사랑"))
        assertEquals("BTS - Dynamite", repairBrokenKoreanTag("BTS - Dynamite"))
        assertEquals("Café del Mar", repairBrokenKoreanTag("Café del Mar"))
        assertEquals("坂本龍一", repairBrokenKoreanTag("坂本龍一"))
        assertEquals("Title (Live) [Remastered]", repairBrokenKoreanTag("Title (Live) [Remastered]"))
    }

    @Test
    fun handlesNullAndBlank() {
        assertEquals(null, repairBrokenKoreanTag(null))
        assertEquals("", repairBrokenKoreanTag(""))
        assertEquals("   ", repairBrokenKoreanTag("   "))
        assertFalse(looksLikeBrokenKorean(null))
        assertFalse(looksLikeBrokenKorean("한글"))
        assertTrue(looksLikeBrokenKorean("ÇÑ±Û"))
    }

    @Test
    fun koreanScorePrefersHangulOverMojibake() {
        assertTrue(koreanTextScore("한글") > koreanTextScore("ÇÑ±Û"))
        assertTrue(koreanTextScore("아이유") > koreanTextScore("ì•„ì´ìœ "))
        assertTrue(koreanTextScore("BTS") > 0)
    }

    @Test
    fun trackRepairRespectsTheSetting() {
        val broken = LocalTrack(uri = "file:///a.mp3", title = "ÇÑ±Û", artist = "»ç¶û", album = "")
        assertEquals(broken, repairTrackTags(broken, enabled = false))
        val repaired = repairTrackTags(broken, enabled = true)
        assertEquals("한글", repaired.title)
        assertEquals("사랑", repaired.artist)

        val clean = LocalTrack(uri = "file:///b.mp3", title = "밤편지", artist = "아이유")
        assertEquals(clean, repairTrackTags(clean, enabled = true))
    }
}
