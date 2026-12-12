package com.wavepocket.radio

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlacStreamInfoTest {
    @Test
    fun parsesSampleRateAndBitDepthFromStreamInfo() {
        val result = parseFlacStreamInfo(ByteArrayInputStream(flacFile(96_000, 24)))

        assertEquals(FlacStreamInfo(sampleRateHz = 96_000, bitsPerSample = 24), result)
    }

    @Test
    fun parsesFlacWithAnId3v2Prefix() {
        val id3Header = byteArrayOf(0x49, 0x44, 0x33, 0x04, 0x00, 0x00, 0x00, 0x00, 0x00, 0x05)
        val result = parseFlacStreamInfo(ByteArrayInputStream(id3Header + ByteArray(5) + flacFile(44_100, 16)))

        assertEquals(FlacStreamInfo(sampleRateHz = 44_100, bitsPerSample = 16), result)
    }

    @Test
    fun rejectsNonFlacAndInvalidSampleRate() {
        assertNull(parseFlacStreamInfo(ByteArrayInputStream("not a flac".toByteArray())))
        assertNull(parseFlacStreamInfo(ByteArrayInputStream(flacFile(0, 16))))
    }

    private fun flacFile(sampleRateHz: Int, bitsPerSample: Int): ByteArray {
        val bytes = ByteArray(42)
        byteArrayOf(0x66, 0x4C, 0x61, 0x43).copyInto(bytes, 0)
        bytes[4] = 0x80.toByte() // Last metadata block, STREAMINFO type.
        bytes[7] = 34
        val packed = ((sampleRateHz.toLong() and 0xFFFFF) shl 44) or
            (((bitsPerSample - 1).toLong() and 0x1F) shl 36)
        for (index in 0 until 8) {
            bytes[18 + index] = (packed ushr ((7 - index) * 8)).toByte()
        }
        return bytes
    }
}
