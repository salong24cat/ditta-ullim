package com.wavepocket.pocketcass

import android.content.Context
import android.content.SharedPreferences

/** 설정 값 저장소. Android에서는 SharedPreferences, JVM 단위 테스트에서는 메모리 구현을 쓴다. */
internal interface PocketCassPrefsStore {
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
}

/**
 * PocketCass 화면 설정 로직(순수).
 * - snowfall_enabled: 눈 내림(스노우폴) 효과 켜기/끄기. 기본값은 켜짐.
 * - insert_sound_enabled: 카세트를 넣고 닫는 "탁-탁-찰깍" 소리(모터 윙 포함) 켜기/끄기. 기본값은 켜짐.
 */
internal class PocketCassSettingsState(private val store: PocketCassPrefsStore) {
    var isSnowfallEnabled: Boolean
        get() = store.getBoolean(KEY_SNOWFALL_ENABLED, true)
        set(value) = store.putBoolean(KEY_SNOWFALL_ENABLED, value)

    var isInsertSoundEnabled: Boolean
        get() = store.getBoolean(KEY_INSERT_SOUND_ENABLED, true)
        set(value) = store.putBoolean(KEY_INSERT_SOUND_ENABLED, value)

    companion object {
        const val PREFS_NAME = "wavepocket_pocketcass"
        const val KEY_SNOWFALL_ENABLED = "snowfall_enabled"
        const val KEY_INSERT_SOUND_ENABLED = "insert_sound_enabled"
    }
}

private class SharedPreferencesPrefsStore(private val prefs: SharedPreferences) : PocketCassPrefsStore {
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)
    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }
}

/** SharedPreferences(`wavepocket_pocketcass`)에 설정을 읽고 쓴다. */
internal object PocketCassSettings {
    private fun store(context: Context): PocketCassPrefsStore = SharedPreferencesPrefsStore(
        context.applicationContext.getSharedPreferences(
            PocketCassSettingsState.PREFS_NAME,
            Context.MODE_PRIVATE
        )
    )

    fun isSnowfallEnabled(context: Context): Boolean =
        runCatching { PocketCassSettingsState(store(context)).isSnowfallEnabled }.getOrDefault(true)

    fun setSnowfallEnabled(context: Context, enabled: Boolean) {
        runCatching { PocketCassSettingsState(store(context)).isSnowfallEnabled = enabled }
    }

    fun isInsertSoundEnabled(context: Context): Boolean =
        runCatching { PocketCassSettingsState(store(context)).isInsertSoundEnabled }.getOrDefault(true)

    fun setInsertSoundEnabled(context: Context, enabled: Boolean) {
        runCatching { PocketCassSettingsState(store(context)).isInsertSoundEnabled = enabled }
    }
}
