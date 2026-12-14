package com.wavepocket.radio

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/** Settings are shared with the playback service, not the system STREAM_MUSIC volume. */
internal object ListeningAudioSettings {
    @Volatile var pcmOptIn = false
    @Volatile var normalize = false
    @Volatile var mono = false
    @Volatile var balance = 0f
    @Volatile var levels = FloatArray(32)
    @Volatile var pcmAvailable = false
    @Volatile var lastPcmBufferNanos = 0L
    @Volatile var audioSessionId = 0
    @Volatile var captureWaveform = false

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("listening_audio", Context.MODE_PRIVATE)
        pcmOptIn = prefs.getBoolean("pcm_opt_in", false)
        normalize = prefs.getBoolean("normalize", false)
        mono = prefs.getBoolean("mono", false)
        balance = prefs.getFloat("balance", 0f).let { if (it.isFinite()) it.coerceIn(-1f, 1f) else 0f }
    }

    fun save(context: Context) {
        context.getSharedPreferences("listening_audio", Context.MODE_PRIVATE).edit()
            .putBoolean("pcm_opt_in", pcmOptIn)
            .putBoolean("normalize", normalize)
            .putBoolean("mono", mono)
            .putFloat("balance", balance)
            .apply()
    }
}

internal fun isPcmFresh(nowNanos: Long, lastBufferNanos: Long): Boolean =
    lastBufferNanos > 0L && nowNanos >= lastBufferNanos && nowNanos - lastBufferNanos <= 2_000_000_000L

/** Processes 16-bit PCM only; disabled, unsupported, or failed paths pass original bytes through. */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
internal class ListeningAudioProcessor(internal val observeForUi: Boolean = true) : BaseAudioProcessor() {
    private var gain = 1f
    private var passThroughRemainderOfFormat = false

    /** Test seam: invoked during processing, while the caller's original input remains untouched. */
    internal var processingFailureForTest: (() -> Unit)? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        gain = 1f
        passThroughRemainderOfFormat = false
        return try {
            val supported = isSupportedPcmFormat(inputAudioFormat.encoding, inputAudioFormat.channelCount)
            if (!supported) clearUiState()
            if (supported) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
        } catch (_: Exception) {
            clearUiState()
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun onFlush() {
        gain = 1f
        passThroughRemainderOfFormat = false
        clearUiState()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val original = inputBuffer.duplicate()
        val byteCount = inputBuffer.remaining()
        val output = replaceOutputBuffer(byteCount).order(ByteOrder.nativeOrder())
        val startGain = gain
        try {
            val channels = inputAudioFormat.channelCount
            val frameBytes = channels * 2
            if (frameBytes <= 0 || byteCount % frameBytes != 0) {
                // Never reinterpret a fragmentary frame. Guard all later buffers until format reset.
                passThroughRemainderOfFormat = true
                output.put(original); output.flip(); inputBuffer.position(inputBuffer.limit())
                return
            }
            if (passThroughRemainderOfFormat || !ListeningAudioSettings.pcmOptIn) {
                output.put(original); output.flip(); inputBuffer.position(inputBuffer.limit())
                return
            }

            val frames = byteCount / frameBytes
            if (frames == 0) {
                output.put(original); output.flip(); inputBuffer.position(inputBuffer.limit())
                return
            }
            val source = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
            val sourceStart = source.position()
            val normalize = ListeningAudioSettings.normalize
            var energy = 0.0
            if (normalize) repeat(frames * channels) {
                val sample = source.short.toDouble() / 32768.0
                energy += sample * sample
            }
            source.position(sourceStart)
            val rms = if (normalize) sqrt(energy / (frames * channels)).toFloat() else 0f
            val target = normalizedGainTarget(rms, normalize)
            val smoothing = (frames.toFloat() / (inputAudioFormat.sampleRate.coerceAtLeast(1) * 0.5f)).coerceIn(0f, 1f)
            val nextGain = startGain + (target - startGain) * smoothing
            val (leftGain, rightGain) = if (channels == 2) stereoBalanceGains(ListeningAudioSettings.balance) else 1f to 1f
            val bars = if (observeForUi && ListeningAudioSettings.captureWaveform) FloatArray(32) else null
            val samples = IntArray(channels)
            repeat(frames) { frame ->
                for (channel in 0 until channels) samples[channel] = source.short.toInt()
                if (channels >= 2 && ListeningAudioSettings.mono) {
                    val mixed = monoMix(samples[0], samples[1]); samples[0] = mixed; samples[1] = mixed
                }
                for (channel in 0 until channels) {
                    val channelGain = when (channel) { 0 -> leftGain; 1 -> rightGain; else -> 1f }
                    val adjusted = (samples[channel] * nextGain * channelGain).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    output.putShort(adjusted.toShort())
                    if (bars != null) {
                        val index = (frame.toLong() * bars.size / frames).toInt().coerceAtMost(bars.lastIndex)
                        bars[index] = maxOf(bars[index], abs(adjusted.toFloat()) / 32768f)
                    }
                }
                if (frame == 0) processingFailureForTest?.invoke()
            }
            output.flip()
            inputBuffer.position(inputBuffer.limit())
            gain = nextGain
            if (observeForUi) {
                ListeningAudioSettings.pcmAvailable = true
                ListeningAudioSettings.lastPcmBufferNanos = System.nanoTime()
                if (bars != null) ListeningAudioSettings.levels = bars
            }
        } catch (_: Exception) {
            output.clear(); output.put(original); output.flip()
            inputBuffer.position(inputBuffer.limit())
            gain = startGain
            passThroughRemainderOfFormat = true
            if (observeForUi) clearUiState()
        }
    }

    override fun onReset() {
        gain = 1f
        passThroughRemainderOfFormat = false
        clearUiState()
    }

    private fun clearUiState() {
        if (observeForUi) {
            ListeningAudioSettings.pcmAvailable = false
            ListeningAudioSettings.levels = FloatArray(32)
            ListeningAudioSettings.lastPcmBufferNanos = 0L
        }
    }
}

internal fun isSupportedPcmFormat(encoding: Int, channels: Int): Boolean =
    encoding == C.ENCODING_PCM_16BIT && channels in 1..2

internal fun stereoBalanceGains(balance: Float): Pair<Float, Float> {
    val normalized = if (balance.isFinite()) balance.coerceIn(-1f, 1f) else 0f
    return (1f - normalized.coerceAtLeast(0f)) to (1f + normalized.coerceAtMost(0f))
}

internal fun monoMix(left: Int, right: Int): Int = (left + right) / 2

internal fun normalizedGainTarget(rms: Float, enabled: Boolean): Float =
    if (enabled && rms.isFinite() && rms > 0.005f) (0.16f / rms).coerceIn(0.5f, 2f) else 1f
