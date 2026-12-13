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
    @Volatile var normalize = false
    @Volatile var mono = false
    @Volatile var balance = 0f
    @Volatile var levels = FloatArray(32)
    @Volatile var pcmAvailable = false
    @Volatile var audioSessionId = 0
    @Volatile var captureWaveform = false

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("listening_audio", Context.MODE_PRIVATE)
        normalize = prefs.getBoolean("normalize", false)
        mono = prefs.getBoolean("mono", false)
        balance = prefs.getFloat("balance", 0f).coerceIn(-1f, 1f)
    }

    fun save(context: Context) {
        context.getSharedPreferences("listening_audio", Context.MODE_PRIVATE).edit()
            .putBoolean("normalize", normalize).putBoolean("mono", mono).putFloat("balance", balance).apply()
    }
}

/** Processes 16-bit PCM only; non-PCM/offloaded paths are left untouched. */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
internal class ListeningAudioProcessor : BaseAudioProcessor() {
    private var gain = 1f
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount in 1..8
        ListeningAudioSettings.pcmAvailable = supported
        return if (supported) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        inputBuffer.order(ByteOrder.nativeOrder())
        val output = replaceOutputBuffer(inputBuffer.remaining()).order(ByteOrder.nativeOrder())
        val channels = inputAudioFormat.channelCount
        val frameBytes = channels * 2
        val frames = inputBuffer.remaining() / frameBytes
        if (frames == 0) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        val normalize = ListeningAudioSettings.normalize
        var energy = 0.0
        if (normalize) {
            val initial = inputBuffer.position()
            for (i in 0 until frames * channels) {
                val sample = inputBuffer.getShort(initial + i * 2).toDouble() / 32768.0
                energy += sample * sample
            }
        }
        val rms = if (normalize) sqrt(energy / (frames * channels)).toFloat() else 0f
        val target = normalizedGainTarget(rms, normalize)
        // Approximately half a second of smoothing; avoids rapid jumps in level.
        val smoothing = (frames.toFloat() / (inputAudioFormat.sampleRate.coerceAtLeast(1) * 0.5f)).coerceIn(0f, 1f)
        gain += (target - gain) * smoothing
        val (leftGain, rightGain) = stereoBalanceGains(ListeningAudioSettings.balance)
        val bars = if (ListeningAudioSettings.captureWaveform) FloatArray(32) else null
        val samples = IntArray(channels)
        repeat(frames) { frame ->
            for (channel in 0 until channels) samples[channel] = inputBuffer.short.toInt()
            if (channels >= 2 && ListeningAudioSettings.mono) {
                val mixed = monoMix(samples[0], samples[1])
                samples[0] = mixed
                samples[1] = mixed
            }
            for (channel in 0 until channels) {
                val channelGain = when (channel) { 0 -> leftGain; 1 -> rightGain; else -> 1f }
                val adjusted = (samples[channel] * gain * channelGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                output.putShort(adjusted.toShort())
                if (bars != null) {
                    val index = (frame.toLong() * bars.size / frames).toInt().coerceAtMost(bars.lastIndex)
                    bars[index] = maxOf(bars[index], abs(adjusted.toFloat()) / 32768f)
                }
            }
        }
        if (inputBuffer.hasRemaining()) output.put(inputBuffer)
        if (bars != null) ListeningAudioSettings.levels = bars
        output.flip()
    }

    override fun onReset() {
        gain = 1f
        ListeningAudioSettings.pcmAvailable = false
        ListeningAudioSettings.levels = FloatArray(32)
    }
}

internal fun stereoBalanceGains(balance: Float): Pair<Float, Float> {
    val normalized = balance.coerceIn(-1f, 1f)
    return (1f - normalized.coerceAtLeast(0f)) to (1f + normalized.coerceAtMost(0f))
}

internal fun monoMix(left: Int, right: Int): Int = (left + right) / 2

internal fun normalizedGainTarget(rms: Float, enabled: Boolean): Float =
    if (enabled && rms.isFinite() && rms > 0.005f) (0.16f / rms).coerceIn(0.5f, 2f) else 1f
