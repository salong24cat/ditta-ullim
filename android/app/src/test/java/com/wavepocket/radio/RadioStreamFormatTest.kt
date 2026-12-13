package com.wavepocket.radio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException

class RadioStreamFormatTest {
    @Test fun recognizesSupportedMimeAliasesAndExtensions() {
        assertTrue(recordingStreamFormat("audio/mpeg; charset=binary", "http://radio/live") == RecordingStreamFormat("audio/mpeg", "mp3"))
        listOf("audio/aac", "audio/aacp", "audio/x-aac", "audio/adts", "audio/vnd.dlna.adts").forEach {
            assertTrue(recordingStreamFormat(it, "http://radio/live") == RecordingStreamFormat("audio/aac", "aac"))
        }
    }

    @Test fun rejectsHlsAndUnknownOrNonAudioFormatsRatherThanGuessing() {
        listOf("application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/x-mpegurl").forEach { mime ->
            val error = runCatching { recordingStreamFormat(mime, "http://radio/live") }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException && error.message!!.contains("HLS"))
        }
        assertTrue(runCatching { recordingStreamFormat("", "http://radio/live") }.isFailure)
        assertTrue(runCatching { recordingStreamFormat("audio/mp4", "http://radio/live") }.isFailure)
        assertTrue(runCatching { recordingStreamFormat(null, "http://radio/listen.m3u8?x=1") }.exceptionOrNull()!!.message!!.contains("HLS"))
    }

    @Test fun validatesAdtsSyncAndPlausibleFrameLength() {
        val header = byteArrayOf(0xff.toByte(), 0xf1.toByte(), 0x50, 0x80.toByte(), 0x01, 0x7f, 0xfc.toByte())
        assertTrue(isAdtsHeader(header))
        assertFalse(isAdtsHeader("not-aac".toByteArray()))
        assertFalse(isAdtsHeader(header.copyOf(6)))
        // frame_length = 8 + 3 = 11 bytes: setting only the top frame-length bits
        // to zero still leaves an 8-byte frame, which is valid for a 7-byte header.
        val frameShorterThanHeader = header.copyOf().also { it[4] = 0; it[5] = 0 }
        assertFalse(isAdtsHeader(frameShorterThanHeader))

        // protection_absent=0 means the ADTS header includes a 2-byte CRC (9 bytes total).
        val crcProtectedHeader = byteArrayOf(0xff.toByte(), 0xf0.toByte(), 0x50, 0x80.toByte(), 0x01, 0x3f, 0xfc.toByte())
        assertTrue(isAdtsHeader(crcProtectedHeader)) // 9-byte frame, exactly the header length
        assertFalse(isAdtsHeader(crcProtectedHeader.copyOf().also { it[4] = 0; it[5] = 0 }))
    }

    @Test fun removesIcyMetadataAndPreservesAudioBytes() {
        val encoded = byteArrayOf(1, 2, 3, 1) + "0123456789abcdef".toByteArray() + byteArrayOf(4, 5, 6, 0)
        val output = ByteArrayOutputStream()
        copyIcyAudio(ByteArrayInputStream(encoded), { bytes, n -> output.write(bytes, 0, n) }, metaint = 3)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6), output.toByteArray())
    }

    @Test fun handlesZeroIntervalAndFailsOnTruncatedMetadata() {
        val raw = byteArrayOf(9, 8, 7)
        val output = ByteArrayOutputStream()
        copyIcyAudio(ByteArrayInputStream(raw), { bytes, n -> output.write(bytes, 0, n) }, 0)
        assertArrayEquals(raw, output.toByteArray())
        val error = runCatching {
            copyIcyAudio(ByteArrayInputStream(byteArrayOf(1, 2, 1, 9)), { _, _ -> }, 2)
        }.exceptionOrNull()
        assertTrue(error is EOFException)
    }
}
