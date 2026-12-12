package com.wavepocket.radio

import android.content.Context
import android.media.audiofx.Equalizer
import android.util.Log
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Preset curves for the 10-band equalizer. CUSTOM keeps whatever the listener set. */
enum class EqualizerPreset(val label: String) {
    FLAT("기본"),
    JAZZ("재즈"),
    CLASSICAL("클래식"),
    VOCAL("보컬"),
    BASS("저음 강조"),
    CUSTOM("커스텀")
}

internal const val EQUALIZER_PREFS = "audio_equalizer"
internal const val EQUALIZER_BAND_COUNT = 10
internal const val EQUALIZER_MIN_GAIN_DB = -12f
internal const val EQUALIZER_MAX_GAIN_DB = 12f
internal val EQUALIZER_BAND_FREQUENCIES_HZ: List<Int> = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

private const val EQUALIZER_ENABLED_KEY = "enabled"
private const val EQUALIZER_PRESET_KEY = "preset"
private const val EQUALIZER_GAINS_KEY = "band_gains"

internal fun equalizerPresetGains(preset: EqualizerPreset): List<Float> = when (preset) {
    EqualizerPreset.FLAT -> listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    EqualizerPreset.JAZZ -> listOf(3.5f, 3f, 1.5f, 0.5f, -1f, -1.5f, 0f, 1.5f, 2.5f, 3f)
    EqualizerPreset.CLASSICAL -> listOf(3f, 2f, 0.5f, -1f, -1.5f, -1f, 0f, 2f, 3.5f, 4f)
    EqualizerPreset.VOCAL -> listOf(-4f, -3f, -1.5f, 1f, 3.5f, 5f, 4.5f, 2.5f, 0.5f, -1.5f)
    EqualizerPreset.BASS -> listOf(8f, 7f, 5f, 3f, 1f, -1f, -2f, -2.5f, -3f, -3.5f)
    EqualizerPreset.CUSTOM -> listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
}

internal fun normalizeEqualizerGains(gains: List<Float>): List<Float> = List(EQUALIZER_BAND_COUNT) { index ->
    val value = gains.getOrNull(index) ?: 0f
    if (value.isFinite()) value.coerceIn(EQUALIZER_MIN_GAIN_DB, EQUALIZER_MAX_GAIN_DB) else 0f
}

/** Linear interpolation in log-frequency space between the ten nominal band centres. */
internal fun equalizerGainAtFrequency(gains: List<Float>, frequencyHz: Float): Float {
    val curve = if (gains.size == EQUALIZER_BAND_COUNT) gains else normalizeEqualizerGains(gains)
    val lowest = EQUALIZER_BAND_FREQUENCIES_HZ.first().toFloat()
    val highest = EQUALIZER_BAND_FREQUENCIES_HZ.last().toFloat()
    val frequency = frequencyHz.coerceAtLeast(1f)
    if (frequency <= lowest) return curve.first()
    if (frequency >= highest) return curve.last()
    val stepLog = log2(EQUALIZER_BAND_FREQUENCIES_HZ[1].toFloat() / lowest)
    if (stepLog <= 0f) return curve.first()
    val position = log2(frequency / lowest) / stepLog
    val lower = position.toInt().coerceIn(0, EQUALIZER_BAND_COUNT - 1)
    val upper = (lower + 1).coerceAtMost(EQUALIZER_BAND_COUNT - 1)
    val fraction = (position - lower).coerceIn(0f, 1f)
    return curve[lower] + (curve[upper] - curve[lower]) * fraction
}

/** Maps the ten listener band gains onto whatever number of bands the device exposes. */
internal fun mapEqualizerGainsToBands(gains: List<Float>, bandCentresHz: FloatArray): FloatArray =
    FloatArray(bandCentresHz.size) { index -> equalizerGainAtFrequency(gains, bandCentresHz[index]) }

internal fun equalizerBandLabel(index: Int): String {
    val hz = EQUALIZER_BAND_FREQUENCIES_HZ.getOrNull(index) ?: return ""
    return if (hz >= 1000) "${hz / 1000}k" else hz.toString()
}

/**
 * Owns a single [Equalizer] attached to the audio session of the player that lives in
 * [ScheduledPlaybackService]. The UI and the service share one process, so this object is the
 * one place that talks to the platform effect. Any device that refuses the effect degrades to
 * "not supported" instead of crashing playback.
 */
object AudioEqualizerManager {
    private const val TAG = "AudioEqualizer"

    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = -1
    private var supported: Boolean = false
    private var deviceBands: Int = 0
    private var enabled: Boolean = false
    private var preset: EqualizerPreset = EqualizerPreset.FLAT
    private var gains: List<Float> = equalizerPresetGains(EqualizerPreset.FLAT)
    private var lastSessionId: Int = 0

    val isSupported: Boolean
        @Synchronized get() = supported

    val isEnabled: Boolean
        @Synchronized get() = enabled

    val currentPreset: EqualizerPreset
        @Synchronized get() = preset

    val currentGains: List<Float>
        @Synchronized get() = gains

    val currentDeviceBands: Int
        @Synchronized get() = deviceBands

    /** True while there is no live effect although a session has been seen: the service retries. */
    val needsAttach: Boolean
        @Synchronized get() = enabled && equalizer == null && lastSessionId > 0

    val attachedSession: Int
        @Synchronized get() = attachedSessionId

    /** Attaches to the ExoPlayer audio session, re-using an existing effect for the same session. */
    @Synchronized
    fun attach(context: Context, audioSessionId: Int): Boolean {
        if (audioSessionId <= 0) {
            return false
        }
        lastSessionId = audioSessionId
        loadSettings(context)
        if (equalizer != null && attachedSessionId == audioSessionId) {
            applyGains()
            supported = true
            return true
        }
        releaseEffect()
        val created = runCatching { Equalizer(0, audioSessionId) }.getOrElse { failure ->
            supported = false
            deviceBands = 0
            Log.w(TAG, "Audio session $audioSessionId cannot host an equalizer", failure)
            return false
        }
        equalizer = created
        attachedSessionId = audioSessionId
        supported = true
        deviceBands = runCatching { created.numberOfBands.toInt() }.getOrDefault(0)
        // The effect starts disabled on some devices; push the saved curve and switch together.
        applyGains()
        return true
    }

    @Synchronized
    fun detach() {
        releaseEffect()
        supported = false
        deviceBands = 0
    }

    @Synchronized
    fun release() = detach()

    @Synchronized
    fun setEnabled(context: Context, value: Boolean) {
        enabled = value
        // Re-push the whole curve: an effect that gets created later (or re-created after a route
        // change) must start with the listener's band levels instead of the device defaults.
        // A no-op while nothing is attached; attach() applies the same state once it can.
        applyGains()
        saveSettings(context)
    }

    @Synchronized
    fun selectPreset(context: Context, value: EqualizerPreset) {
        preset = value
        if (value != EqualizerPreset.CUSTOM) gains = equalizerPresetGains(value)
        // Choosing a curve is a request to hear it, even when no effect is attached yet: switching
        // on here is what makes the sliders audible instead of decorative.
        enabled = true
        applyGains()
        saveSettings(context)
    }

    @Synchronized
    fun setBandGain(context: Context, index: Int, gainDb: Float) {
        if (index !in 0 until EQUALIZER_BAND_COUNT) return
        val updated = gains.toMutableList()
        updated[index] = if (gainDb.isFinite()) gainDb.coerceIn(EQUALIZER_MIN_GAIN_DB, EQUALIZER_MAX_GAIN_DB) else 0f
        gains = updated
        preset = EqualizerPreset.CUSTOM
        // Touching a band switches the equalizer on; the switch in the sheet can still turn it off.
        enabled = true
        applyGains()
        saveSettings(context)
    }

    @Synchronized
    fun resetCurve(context: Context) {
        preset = EqualizerPreset.FLAT
        gains = equalizerPresetGains(EqualizerPreset.FLAT)
        applyGains()
        saveSettings(context)
    }

    @Synchronized
    fun snapshot(context: Context): EqualizerBackup {
        loadSettings(context)
        return EqualizerBackup(enabled = enabled, preset = preset, gains = gains)
    }

    @Synchronized
    fun restore(context: Context, backup: EqualizerBackup) {
        enabled = backup.enabled
        preset = backup.preset
        gains = normalizeEqualizerGains(backup.gains)
        applyGains()
        saveSettings(context)
    }

    private fun applyGains() {
        val effect = equalizer ?: return
        runCatching {
            val bands = effect.numberOfBands.toInt()
            if (bands <= 0) return@runCatching
            deviceBands = bands
            val centres = FloatArray(bands) { index ->
                val range = effect.getBandFreqRange(index.toShort())
                val low = if (range.size > 0) range[0].toFloat() / 1000f else 0f
                val high = if (range.size > 1) range[1].toFloat() / 1000f else 0f
                if (low > 0f && high > 0f) sqrt(low * high) else 1000f
            }
            val levels = effect.bandLevelRange
            val minLevel = if (levels.size > 0) levels[0].toInt() else -1500
            val maxLevel = if (levels.size > 1) levels[1].toInt() else 1500
            val mapped = mapEqualizerGainsToBands(gains, centres)
            for (index in 0 until bands) {
                val millibels = (mapped[index] * 100f).roundToInt().coerceIn(minLevel, maxLevel)
                effect.setBandLevel(index.toShort(), millibels.toShort())
            }
            // Bands first, then the switch, so enabling never sounds like an unexpected jump.
            effect.setEnabled(enabled)
            if (effect.enabled != enabled) {
                runCatching { effect.enabled = enabled }
            }
            supported = true
        }.onFailure {
            supported = false
            Log.w(TAG, "Applying equalizer curve failed", it)
        }
    }

    private fun releaseEffect() {
        val effect = equalizer
        equalizer = null
        attachedSessionId = -1
        if (effect != null) {
            runCatching { effect.enabled = false }
            runCatching { effect.release() }
        }
    }

    @Synchronized
    fun loadSettings(context: Context) {
        val prefs = runCatching {
            context.applicationContext.getSharedPreferences(EQUALIZER_PREFS, Context.MODE_PRIVATE)
        }.getOrNull() ?: return
        enabled = runCatching { prefs.getBoolean(EQUALIZER_ENABLED_KEY, false) }.getOrDefault(false)
        preset = runCatching {
            EqualizerPreset.valueOf(prefs.getString(EQUALIZER_PRESET_KEY, EqualizerPreset.FLAT.name) ?: EqualizerPreset.FLAT.name)
        }.getOrDefault(EqualizerPreset.FLAT)
        gains = parseStoredGains(prefs.getString(EQUALIZER_GAINS_KEY, null)) ?: equalizerPresetGains(preset)
    }

    private fun saveSettings(context: Context) {
        val prefs = runCatching {
            context.applicationContext.getSharedPreferences(EQUALIZER_PREFS, Context.MODE_PRIVATE)
        }.getOrNull() ?: return
        runCatching {
            prefs.edit()
                .putBoolean(EQUALIZER_ENABLED_KEY, enabled)
                .putString(EQUALIZER_PRESET_KEY, preset.name)
                .putString(EQUALIZER_GAINS_KEY, gains.joinToString(","))
                .apply()
        }
    }

    private fun parseStoredGains(raw: String?): List<Float>? {
        if (raw.isNullOrBlank()) return null
        val values = raw.split(',').mapNotNull { it.trim().toFloatOrNull() }
        if (values.size != EQUALIZER_BAND_COUNT) return null
        return normalizeEqualizerGains(values)
    }
}

/** Simple UI helper: how far a band sits from neutral, used for accent colouring. */
internal fun equalizerGainIntensity(gainDb: Float): Float =
    (abs(gainDb).coerceIn(0f, EQUALIZER_MAX_GAIN_DB) / EQUALIZER_MAX_GAIN_DB)
