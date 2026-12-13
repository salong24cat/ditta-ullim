package com.wavepocket.radio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer
import android.util.Log

internal fun normalizeAudioEnhancementStrength(value: Int): Int = value.coerceIn(0, 100)
internal fun platformAudioEnhancementStrength(value: Int): Short = (normalizeAudioEnhancementStrength(value) * 10).toShort()

/** Optional platform effects attached to the same local audio session as ExoPlayer. */
internal object AudioEnhancementManager {
    private const val TAG = "AudioEnhancement"
    private const val PREFS = "audio_enhancements"
    private const val BASS_KEY = "bass_strength"
    private const val SPACE_KEY = "space_strength"

    private var attachedSessionId = -1
    private var bassEffect: BassBoost? = null
    private var virtualizerEffect: Virtualizer? = null
    private var bassStrength = 0
    private var spaceStrength = 0

    val currentBassStrength: Int
        @Synchronized get() = bassStrength
    val currentSpaceStrength: Int
        @Synchronized get() = spaceStrength
    val bassSupported: Boolean
        @Synchronized get() = bassEffect?.strengthSupported == true
    val spaceSupported: Boolean
        @Synchronized get() = virtualizerEffect?.strengthSupported == true

    @Synchronized
    fun loadSettings(context: Context) {
        val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        bassStrength = normalizeAudioEnhancementStrength(preferences.getInt(BASS_KEY, 0))
        spaceStrength = normalizeAudioEnhancementStrength(preferences.getInt(SPACE_KEY, 0))
    }

    /** Returns true when at least one optional effect was created for this session. */
    @Synchronized
    fun attach(context: Context, audioSessionId: Int): Boolean {
        loadSettings(context)
        if (audioSessionId <= 0) {
            detach()
            return false
        }
        if (attachedSessionId == audioSessionId && (bassEffect != null || virtualizerEffect != null)) {
            applyEffects()
            return true
        }
        releaseEffects()
        attachedSessionId = audioSessionId
        bassEffect = runCatching { BassBoost(0, audioSessionId) }.onFailure {
            Log.w(TAG, "Bass boost is unavailable for audio session $audioSessionId", it)
        }.getOrNull()
        virtualizerEffect = runCatching { Virtualizer(0, audioSessionId) }.onFailure {
            Log.w(TAG, "Virtualizer is unavailable for audio session $audioSessionId", it)
        }.getOrNull()
        applyEffects()
        return bassEffect != null || virtualizerEffect != null
    }

    @Synchronized
    fun setBassStrength(context: Context, value: Int) {
        bassStrength = normalizeAudioEnhancementStrength(value)
        applyEffects()
        save(context)
    }

    @Synchronized
    fun setSpaceStrength(context: Context, value: Int) {
        spaceStrength = normalizeAudioEnhancementStrength(value)
        applyEffects()
        save(context)
    }

    @Synchronized
    fun detach() {
        releaseEffects()
    }

    private fun applyEffects() {
        bassEffect?.let { effect ->
            runCatching {
                if (effect.strengthSupported) effect.setStrength(platformAudioEnhancementStrength(bassStrength))
                effect.enabled = bassStrength > 0 && effect.strengthSupported
            }.onFailure { Log.w(TAG, "Could not apply bass boost", it) }
        }
        virtualizerEffect?.let { effect ->
            runCatching {
                if (effect.strengthSupported) effect.setStrength(platformAudioEnhancementStrength(spaceStrength))
                effect.enabled = spaceStrength > 0 && effect.strengthSupported
            }.onFailure { Log.w(TAG, "Could not apply virtualizer", it) }
        }
    }

    private fun releaseEffects() {
        bassEffect?.let { effect ->
            runCatching { effect.enabled = false }
            runCatching { effect.release() }
        }
        virtualizerEffect?.let { effect ->
            runCatching { effect.enabled = false }
            runCatching { effect.release() }
        }
        bassEffect = null
        virtualizerEffect = null
        attachedSessionId = -1
    }

    private fun save(context: Context) {
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(BASS_KEY, bassStrength)
                .putInt(SPACE_KEY, spaceStrength)
                .apply()
        }.onFailure { Log.w(TAG, "Could not save optional audio effects", it) }
    }
}
