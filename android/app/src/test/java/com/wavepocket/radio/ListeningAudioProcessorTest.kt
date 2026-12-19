package com.wavepocket.radio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningAudioProcessorTest {
    @Test fun balanceMovesOnlyTowardSelectedSideAndNaNIsNeutral() {
        assertEquals(1f to 1f, stereoBalanceGains(0f))
        assertEquals(1f to 0f, stereoBalanceGains(-1f))
        assertEquals(0f to 1f, stereoBalanceGains(1f))
        assertEquals(1f to 0.5f, stereoBalanceGains(-0.5f))
        assertEquals(0.5f to 1f, stereoBalanceGains(0.5f))
        assertEquals(1f to 1f, stereoBalanceGains(Float.NaN))
    }

    @Test fun monoUsesTheAverageOfLeftAndRightWithIntegerRounding() {
        assertEquals(0, monoMix(12_000, -12_000))
        assertEquals(500, monoMix(1_000, 0))
        assertEquals(-2_000, monoMix(-3_000, -1_000))
        assertEquals(0, monoMix(1, 0))
        assertEquals(0, monoMix(-1, 0))
    }

    @Test fun normalizationTargetsAreBoundedAndBypassedWhenDisabled() {
        assertEquals(2f, normalizedGainTarget(0.02f, true))
        assertEquals(1f, normalizedGainTarget(0.16f, true))
        assertEquals(0.5f, normalizedGainTarget(0.50f, true))
        assertEquals(1f, normalizedGainTarget(0.02f, false))
        assertEquals(1f, normalizedGainTarget(Float.NaN, true))
    }

    @Test fun onlySupportedSixteenBitPcmChannelFormatsAreAccepted() {
        assertTrue(isSupportedPcmFormat(C.ENCODING_PCM_16BIT, 1))
        assertTrue(isSupportedPcmFormat(C.ENCODING_PCM_16BIT, 2))
        assertFalse(isSupportedPcmFormat(C.ENCODING_PCM_16BIT, 3))
        assertFalse(isSupportedPcmFormat(C.ENCODING_PCM_16BIT, 8))
        assertFalse(isSupportedPcmFormat(C.ENCODING_PCM_8BIT, 2))
        assertFalse(isSupportedPcmFormat(C.ENCODING_PCM_FLOAT, 2))
        assertFalse(isSupportedPcmFormat(C.ENCODING_PCM_16BIT, 0))
        assertFalse(isSupportedPcmFormat(C.ENCODING_PCM_16BIT, 9))
    }

    @Test fun freshnessRequiresPlayingRecentPcmTimestamp() {
        assertTrue(isPcmFresh(3_000_000_000L, 1_000_000_000L))
        assertFalse(isPcmFresh(3_000_000_001L, 1_000_000_000L))
        assertFalse(isPcmFresh(1_000L, 0L))
        assertFalse(isPcmFresh(1_000L, 2_000L))
    }

    @Test fun unalignedBufferAndAllFollowingBuffersPassThroughUntilFlush() {
        val oldOptIn = ListeningAudioSettings.pcmOptIn
        val oldBalance = ListeningAudioSettings.balance
        try {
            ListeningAudioSettings.pcmOptIn = true
            ListeningAudioSettings.balance = 1f
            val p = configuredProcessor(2)
            val malformed = byteArrayOf(1, 2, 3, 4, 5)
            p.queueInput(ByteBuffer.wrap(malformed.copyOf()))
            assertArrayEquals(malformed, outputBytes(p))
            val aligned = shortBuffer(1_000, 0)
            p.queueInput(aligned)
            assertArrayEquals(bytesOf(1_000, 0), outputBytes(p))
            p.flush()
            p.queueInput(shortBuffer(1_000, 0))
            assertArrayEquals(bytesOf(0, 0), outputBytes(p))
        } finally {
            ListeningAudioSettings.pcmOptIn = oldOptIn
            ListeningAudioSettings.balance = oldBalance
        }
    }

    @Test fun exceptionAfterPartialTransformationReturnsExactOriginalBuffer() {
        val oldOptIn = ListeningAudioSettings.pcmOptIn
        val oldMono = ListeningAudioSettings.mono
        val oldNormalize = ListeningAudioSettings.normalize
        val oldBalance = ListeningAudioSettings.balance
        try {
            ListeningAudioSettings.pcmOptIn = true
            ListeningAudioSettings.mono = false
            ListeningAudioSettings.normalize = false
            ListeningAudioSettings.balance = 1f
            val processor = configuredProcessor(2)
            processor.processingFailureForTest = { throw IllegalStateException("injected after first frame") }
            val bytes = bytesOf(12_345, -6_789, 1_111, 2_222)
            processor.queueInput(ByteBuffer.wrap(bytes.copyOf()))
            assertArrayEquals(bytes, outputBytes(processor))
        } finally {
            ListeningAudioSettings.pcmOptIn = oldOptIn
            ListeningAudioSettings.mono = oldMono
            ListeningAudioSettings.normalize = oldNormalize
            ListeningAudioSettings.balance = oldBalance
        }
    }

    @Test fun failedProcessingPreservesPositionedSliceAndLaterBuffersUntilFlush() {
        val oldOptIn = ListeningAudioSettings.pcmOptIn
        val oldMono = ListeningAudioSettings.mono
        val oldNormalize = ListeningAudioSettings.normalize
        val oldBalance = ListeningAudioSettings.balance
        try {
            ListeningAudioSettings.pcmOptIn = true
            ListeningAudioSettings.mono = false
            ListeningAudioSettings.normalize = false
            ListeningAudioSettings.balance = 1f
            val p = configuredProcessor(2)
            p.processingFailureForTest = { throw IllegalStateException("after first frame") }
            val audio = bytesOf(12_345, -6_789, 1_111, 2_222)
            val input = ByteBuffer.wrap(byteArrayOf(99, 98) + audio + byteArrayOf(97, 96))
            input.position(2)
            input.limit(2 + audio.size)
            p.queueInput(input)
            assertEquals(input.limit(), input.position())
            assertArrayEquals(audio, outputBytes(p))
            p.processingFailureForTest = null
            p.queueInput(shortBuffer(1_000, 500))
            assertArrayEquals(bytesOf(1_000, 500), outputBytes(p))
            p.flush()
            p.queueInput(shortBuffer(1_000, 500))
            assertArrayEquals(bytesOf(0, 500), outputBytes(p))
        } finally {
            ListeningAudioSettings.pcmOptIn = oldOptIn
            ListeningAudioSettings.mono = oldMono
            ListeningAudioSettings.normalize = oldNormalize
            ListeningAudioSettings.balance = oldBalance
        }
    }

    @Test fun actualPcmIsTransformedAndNormalizationChangesQuietSamples() {
        val oldOptIn = ListeningAudioSettings.pcmOptIn
        val oldMono = ListeningAudioSettings.mono
        val oldBalance = ListeningAudioSettings.balance
        val oldNormalize = ListeningAudioSettings.normalize
        try {
            ListeningAudioSettings.pcmOptIn = true
            ListeningAudioSettings.mono = false
            ListeningAudioSettings.balance = 1f
            ListeningAudioSettings.normalize = false
            val p = configuredProcessor(2)
            val raw = bytesOf(4_000, 4_000)
            p.queueInput(ByteBuffer.wrap(raw.copyOf()))
            val transformed = outputBytes(p)
            assertNotEquals(raw.toList(), transformed.toList())
            assertArrayEquals(bytesOf(0, 4_000), transformed)

            ListeningAudioSettings.balance = 0f
            ListeningAudioSettings.normalize = true
            val normalized = configuredProcessor(1)
            val quiet = bytesOf(*IntArray(24_000) { 1_000 })
            normalized.queueInput(ByteBuffer.wrap(quiet.copyOf()))
            val normalizedBytes = outputBytes(normalized)
            assertNotEquals(quiet.toList(), normalizedBytes.toList())
            assertEquals(2_000, ByteBuffer.wrap(normalizedBytes).order(ByteOrder.nativeOrder()).short.toInt())
        } finally {
            ListeningAudioSettings.pcmOptIn = oldOptIn
            ListeningAudioSettings.mono = oldMono
            ListeningAudioSettings.balance = oldBalance
            ListeningAudioSettings.normalize = oldNormalize
        }
    }

    @Test fun shadowProcessorNeverUpdatesUiState() {
        val oldOptIn = ListeningAudioSettings.pcmOptIn
        val oldAvailable = ListeningAudioSettings.pcmAvailable
        val oldLevels = ListeningAudioSettings.levels
        val oldTime = ListeningAudioSettings.lastPcmBufferNanos
        try {
            ListeningAudioSettings.pcmOptIn = true
            ListeningAudioSettings.pcmAvailable = false
            ListeningAudioSettings.levels = FloatArray(32) { .37f }
            ListeningAudioSettings.lastPcmBufferNanos = 123L
            val shadow = ListeningAudioProcessor(observeForUi = false)
            shadow.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
            shadow.flush()
            shadow.queueInput(shortBuffer(2_000))
            assertFalse(ListeningAudioSettings.pcmAvailable)
            assertTrue(ListeningAudioSettings.levels.all { it == .37f })
            assertEquals(123L, ListeningAudioSettings.lastPcmBufferNanos)
        } finally {
            ListeningAudioSettings.pcmOptIn = oldOptIn
            ListeningAudioSettings.pcmAvailable = oldAvailable
            ListeningAudioSettings.levels = oldLevels
            ListeningAudioSettings.lastPcmBufferNanos = oldTime
        }
    }

    @Test fun stereoMonoMixAndNeutralControlsProcessTheWholeBufferCorrectly() {
        val oldOptIn = ListeningAudioSettings.pcmOptIn
        val oldMono = ListeningAudioSettings.mono
        val oldBalance = ListeningAudioSettings.balance
        val oldNormalize = ListeningAudioSettings.normalize
        try {
            ListeningAudioSettings.pcmOptIn = true
            ListeningAudioSettings.normalize = false
            ListeningAudioSettings.balance = 0f
            ListeningAudioSettings.mono = false
            val p = configuredProcessor(2)
            val original = bytesOf(-32_768, 32_767, 12_000, -3_000)
            p.queueInput(ByteBuffer.wrap(original.copyOf()))
            assertArrayEquals(original, outputBytes(p))
            ListeningAudioSettings.mono = true
            p.queueInput(shortBuffer(1_000, -500, -12_000, 4_000))
            assertArrayEquals(bytesOf(250, 250, -4_000, -4_000), outputBytes(p))
            ListeningAudioSettings.mono = false
            ListeningAudioSettings.balance = 1f
            val mono = configuredProcessor(1)
            mono.queueInput(shortBuffer(1_000, -2_000))
            assertArrayEquals(bytesOf(1_000, -2_000), outputBytes(mono))
        } finally {
            ListeningAudioSettings.pcmOptIn = oldOptIn
            ListeningAudioSettings.mono = oldMono
            ListeningAudioSettings.balance = oldBalance
            ListeningAudioSettings.normalize = oldNormalize
        }
    }

    @Test fun unsupportedFormatAndResetClearMainUiAndFormatChangeRejectsStaleData() {
        val oldAvailable = ListeningAudioSettings.pcmAvailable
        val oldLevels = ListeningAudioSettings.levels
        val oldTime = ListeningAudioSettings.lastPcmBufferNanos
        try {
            val p = configuredProcessor(2)
            ListeningAudioSettings.pcmAvailable = true
            ListeningAudioSettings.levels = FloatArray(32) { 1f }
            ListeningAudioSettings.lastPcmBufferNanos = System.nanoTime()
            assertEquals(AudioProcessor.AudioFormat.NOT_SET,
                p.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)))
            assertFalse(ListeningAudioSettings.pcmAvailable)
            assertTrue(ListeningAudioSettings.levels.all { it == 0f })
            assertEquals(0L, ListeningAudioSettings.lastPcmBufferNanos)
            p.reset()
            assertFalse(ListeningAudioSettings.pcmAvailable)
        } finally {
            ListeningAudioSettings.pcmAvailable = oldAvailable
            ListeningAudioSettings.levels = oldLevels
            ListeningAudioSettings.lastPcmBufferNanos = oldTime
        }
    }

    @Test fun successfulMainPcmBufferUpdatesAvailabilityAndTimestamp() {
        val oldOptIn = ListeningAudioSettings.pcmOptIn
        val oldAvailable = ListeningAudioSettings.pcmAvailable
        val oldTime = ListeningAudioSettings.lastPcmBufferNanos
        try {
            ListeningAudioSettings.pcmOptIn = true
            ListeningAudioSettings.pcmAvailable = false
            ListeningAudioSettings.lastPcmBufferNanos = 0
            val p = configuredProcessor(1)
            p.queueInput(shortBuffer(1_000))
            assertTrue(ListeningAudioSettings.pcmAvailable)
            assertTrue(ListeningAudioSettings.lastPcmBufferNanos > 0L)
        } finally {
            ListeningAudioSettings.pcmOptIn = oldOptIn
            ListeningAudioSettings.pcmAvailable = oldAvailable
            ListeningAudioSettings.lastPcmBufferNanos = oldTime
        }
    }

    private fun configuredProcessor(channels: Int): ListeningAudioProcessor {
        val processor = ListeningAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, channels, C.ENCODING_PCM_16BIT))
        processor.flush()
        return processor
    }

    private fun shortBuffer(vararg samples: Int): ByteBuffer = ByteBuffer.allocate(samples.size * 2)
        .order(ByteOrder.nativeOrder()).apply { samples.forEach { putShort(it.toShort()) }; flip() }

    private fun bytesOf(vararg samples: Int): ByteArray = ByteArray(samples.size * 2).also { bytes ->
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
        samples.forEach { buffer.putShort(it.toShort()) }
    }

    private fun outputBytes(processor: ListeningAudioProcessor): ByteArray {
        val output = processor.output
        return ByteArray(output.remaining()).also { output.get(it) }
    }
}
