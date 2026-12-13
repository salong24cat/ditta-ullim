package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class EmbeddedLyricsSourceTest {
    @Test fun extractsId3Utf8PlainLyrics() {
        val text = "line one\nline two"
        assertEquals(text, EmbeddedLyricsSource.extract(ByteArrayInputStream(id3(uslt(3, text.toByteArray(Charsets.UTF_8)))), "mp3"))
    }

    @Test fun extractsId3Utf16LyricsAndPreservesTimestamps() {
        val text = "[00:01.20]안녕"
        val encoded = byteArrayOf(0xff.toByte(), 0xfe.toByte()) + text.toByteArray(Charsets.UTF_16LE)
        assertEquals(text, EmbeddedLyricsSource.extract(ByteArrayInputStream(id3(uslt(1, encoded)))))
    }

    @Test fun extractsFlacSyncedLyrics() {
        val text = "[00:01.20]first\n[00:02.30]second"
        val comments = vorbis("SYNCEDLYRICS=$text")
        val bytes = byteArrayOf('f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte()) +
            flacBlock(0, byteArrayOf(1, 2, 3)) + flacBlock(4, comments, last = true)
        assertEquals(text, EmbeddedLyricsSource.extract(ByteArrayInputStream(bytes), "flac"))
    }

    @Test fun rejectsMalformedAndOversizedTagsAndDoesNotTreatMp4AsSupported() {
        val brokenSize = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 4, 0, 0, 0x7f, 0x7f, 0x7f, 0x7f)
        assertNull(EmbeddedLyricsSource.extract(ByteArrayInputStream(brokenSize)))
        val oversizedFrame = ByteArray(EmbeddedLyricsSource.MAX_TEXT_FRAME_BYTES + 1)
        assertNull(EmbeddedLyricsSource.extract(ByteArrayInputStream(id3(uslt(3, oversizedFrame)))))
        assertNull(EmbeddedLyricsSource.extract(ByteArrayInputStream(byteArrayOf(0, 0, 0, 0)), "m4a"))
    }

    private fun uslt(encoding: Int, text: ByteArray): ByteArray = byteArrayOf(encoding.toByte()) +
        "eng".toByteArray(Charsets.US_ASCII) +
        (if (encoding == 1 || encoding == 2) byteArrayOf(0, 0) else byteArrayOf(0)) + text

    private fun id3(body: ByteArray): ByteArray {
        val frame = "USLT".toByteArray(Charsets.US_ASCII) + syncSafe(body.size) + byteArrayOf(0, 0) + body
        return byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 4, 0, 0) + syncSafe(frame.size) + frame
    }

    private fun vorbis(comment: String): ByteArray {
        val out = ByteArrayOutputStream()
        fun field(bytes: ByteArray) { out.write(le32(bytes.size)); out.write(bytes) }
        field("test vendor".toByteArray(Charsets.UTF_8))
        out.write(le32(1))
        field(comment.toByteArray(Charsets.UTF_8))
        return out.toByteArray()
    }

    private fun flacBlock(type: Int, content: ByteArray, last: Boolean = false): ByteArray = byteArrayOf(
        (type or if (last) 0x80 else 0).toByte(), (content.size shr 16).toByte(),
        (content.size shr 8).toByte(), content.size.toByte()
    ) + content

    private fun syncSafe(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7f).toByte(), ((value shr 14) and 0x7f).toByte(),
        ((value shr 7) and 0x7f).toByte(), (value and 0x7f).toByte()
    )

    private fun le32(n: Int): ByteArray = byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte())
}
