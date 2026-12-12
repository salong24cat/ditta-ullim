package com.wavepocket.radio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** Three synthesised ambience layers that mix under the music without any bundled audio files. */
enum class AmbientLayer(val label: String, val hint: String) {
    RAIN("빗소리", "창밖의 잔잔한 비"),
    WAVES("파도", "멀리서 밀려오는 파도"),
    FIRE("장작불", "벽난로의 타닥거림")
}

internal const val AMBIENT_PREFS = "ambient_noise"
private const val AMBIENT_MASTER_KEY = "master_volume"

private fun ambientLayerKey(layer: AmbientLayer): String = "volume_" + layer.name.lowercase()

/** Equal-loudness style curve so the slider feels natural instead of a raw linear fade. */
internal fun ambientGain(volume: Float): Float {
    val value = volume.coerceIn(0f, 1f)
    return value * value * (3f - 2f * value)
}

/**
 * Streams pink/brown noise based rain, waves and fireplace sound into the media stream with
 * [AudioTrack]. Volumes are independent of the music volume and are remembered between launches.
 */
class AmbientNoiseEngine(context: Context? = null) {
    private val appContext: Context? = context?.applicationContext
    private val layerLevels = FloatArray(AmbientLayer.values().size)
    private val stateLock = Any()
    private val synth = AmbientSynth()
    private var master: Float = 0.7f
    private var track: AudioTrack? = null
    private var renderer: Thread? = null

    @Volatile
    private var running: Boolean = false

    init {
        loadLevels()
    }

    fun layerVolume(layer: AmbientLayer): Float = synchronized(stateLock) { layerLevels[layer.ordinal] }

    fun masterVolume(): Float = synchronized(stateLock) { master }

    fun volumesSnapshot(): List<Float> = synchronized(stateLock) { layerLevels.toList() }

    fun isActive(): Boolean = running

    fun activeLayerCount(): Int = synchronized(stateLock) { layerLevels.count { it > 0.001f } }

    fun setLayerVolume(layer: AmbientLayer, value: Float) {
        val normalized = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
        synchronized(stateLock) { layerLevels[layer.ordinal] = normalized }
        persistLevels()
        if (normalized > 0.001f && master > 0.001f) ensureRunning() else if (activeLayerCount() == 0) stop()
    }

    fun setMasterVolume(value: Float) {
        val normalized = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
        synchronized(stateLock) { master = normalized }
        persistLevels()
        if (normalized > 0.001f && activeLayerCount() > 0) ensureRunning() else if (normalized <= 0.001f) stop()
    }

    fun stopAllLayers() {
        synchronized(stateLock) { layerLevels.fill(0f) }
        persistLevels()
        stop()
    }

    fun stop() {
        val audio = track
        track = null
        running = false
        if (audio != null) {
            runCatching { audio.pause() }
            runCatching { audio.flush() }
            runCatching { audio.stop() }
            runCatching { audio.release() }
        }
        renderer = null
    }

    fun release() = stop()

    private fun ensureRunning() {
        if (running) return
        val minimum = runCatching {
            AudioTrack.getMinBufferSize(RENDER_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        }.getOrDefault(0)
        val bufferBytes = if (minimum > 0) minimum * 2 else RENDER_SAMPLE_RATE / 4
        val created = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RENDER_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrElse { failure ->
            Log.w(TAG, "Ambient audio track could not be created", failure)
            return
        }
        track = created
        synth.reset()
        running = true
        runCatching { created.play() }
        renderer = thread(name = "ditta-ambient", isDaemon = true) { renderLoop(created) }
    }

    private fun renderLoop(audio: AudioTrack) {
        val buffer = ShortArray(RENDER_FRAMES)
        try {
            while (running) {
                val levels: FloatArray
                val masterLevel: Float
                synchronized(stateLock) {
                    levels = layerLevels.copyOf()
                    masterLevel = master
                }
                synth.render(buffer, levels, masterLevel)
                val written = audio.write(buffer, 0, buffer.size)
                if (written < 0) break
            }
        } catch (failure: Exception) {
            Log.w(TAG, "Ambient render loop stopped", failure)
        } finally {
            running = false
            runCatching { audio.pause() }
            runCatching { audio.flush() }
            runCatching { audio.stop() }
        }
    }

    private fun loadLevels() {
        val prefs = appContext?.getSharedPreferences(AMBIENT_PREFS, Context.MODE_PRIVATE) ?: return
        master = runCatching { prefs.getFloat(AMBIENT_MASTER_KEY, 0.7f) }.getOrDefault(0.7f).coerceIn(0f, 1f)
        AmbientLayer.values().forEach { layer ->
            layerLevels[layer.ordinal] = runCatching { prefs.getFloat(ambientLayerKey(layer), 0f) }
                .getOrDefault(0f)
                .coerceIn(0f, 1f)
        }
    }

    private fun persistLevels() {
        val prefs = appContext?.getSharedPreferences(AMBIENT_PREFS, Context.MODE_PRIVATE) ?: return
        val levels = synchronized(stateLock) { layerLevels.copyOf() }
        val currentMaster = synchronized(stateLock) { master }
        runCatching {
            val editor = prefs.edit().putFloat(AMBIENT_MASTER_KEY, currentMaster)
            AmbientLayer.values().forEach { layer -> editor.putFloat(ambientLayerKey(layer), levels[layer.ordinal]) }
            editor.apply()
        }
    }

    companion object {
        private const val TAG = "AmbientNoise"
        internal const val RENDER_SAMPLE_RATE = 44_100
        internal const val RENDER_FRAMES = 1024
    }
}

/**
 * Noise synthesiser: one white-noise source is shaped into pink and brown noise, then mixed per
 * layer. All state is kept between buffers so the sound stays continuous and seamless.
 */
internal class AmbientSynth {
    private var rngState: Int = 0x1F123BB5
    private var pink0 = 0f
    private var pink1 = 0f
    private var pink2 = 0f
    private var brown = 0f
    private var previousWhite = 0f
    private var wavePhase = 0f
    private var rainPhase = 0f
    private var fireEnvelope = 0f
    private var fireRumble = 0f

    fun reset() {
        rngState = 0x1F123BB5
        pink0 = 0f
        pink1 = 0f
        pink2 = 0f
        brown = 0f
        previousWhite = 0f
        wavePhase = 0f
        rainPhase = 0f
        fireEnvelope = 0f
        fireRumble = 0f
    }

    fun render(out: ShortArray, levels: FloatArray, master: Float) {
        val rain = levels.getOrElse(AmbientLayer.RAIN.ordinal) { 0f }
        val waves = levels.getOrElse(AmbientLayer.WAVES.ordinal) { 0f }
        val fire = levels.getOrElse(AmbientLayer.FIRE.ordinal) { 0f }
        val rainGain = ambientGain(rain) * 0.55f
        val waveGain = ambientGain(waves) * 0.65f
        val fireGain = ambientGain(fire) * 0.60f
        val masterGain = master.coerceIn(0f, 1f)

        for (index in out.indices) {
            val white = nextWhite()
            pink0 = 0.99765f * pink0 + white * 0.0990460f
            pink1 = 0.96300f * pink1 + white * 0.2965164f
            pink2 = 0.57000f * pink2 + white * 1.0526913f
            val pink = (pink0 + pink1 + pink2 + white * 0.1848f) * 0.22f
            brown = (brown + 0.02f * white) * 0.995f
            val highPassed = white - previousWhite
            previousWhite = white

            var sample = 0f

            if (rainGain > 0f) {
                rainPhase += 0.00019f
                if (rainPhase > TWO_PI) rainPhase -= TWO_PI
                val flutter = 0.88f + 0.12f * sin(rainPhase)
                sample += rainGain * flutter * (pink * 0.85f + highPassed * 0.42f)
            }

            if (waveGain > 0f) {
                wavePhase += 0.0000158f
                if (wavePhase > TWO_PI) wavePhase -= TWO_PI
                val swell = 0.5f + 0.5f * sin(wavePhase)
                val envelope = 0.18f + 0.82f * swell * swell
                sample += waveGain * envelope * (brown * 0.95f + pink * 0.20f)
            }

            if (fireGain > 0f) {
                fireRumble = fireRumble * 0.9995f + brown * 0.0005f
                if (nextWhite() > 0.99985f) fireEnvelope = 0.45f + abs(nextWhite()) * 0.55f
                fireEnvelope *= 0.9855f
                sample += fireGain * (fireRumble * 3.2f + fireEnvelope * highPassed * 1.35f)
            }

            val shaped = sample * masterGain
            val clipped = softClip(shaped)
            out[index] = (clipped * 32_767f).roundToInt().coerceIn(-32_768, 32_767).toShort()
        }
    }

    private fun nextWhite(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return (x and 0x00FFFFFF) / 8_388_608f - 1f
    }

    private fun softClip(value: Float): Float {
        val limited = value.coerceIn(-2f, 2f)
        return limited / (1f + abs(limited) * 0.45f)
    }

    private companion object {
        const val TWO_PI = 6.2831855f
    }
}
