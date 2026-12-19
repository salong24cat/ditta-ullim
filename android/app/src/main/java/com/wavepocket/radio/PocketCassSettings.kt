package com.wavepocket.radio

import android.content.Context

/**
 * PocketCass 화면 설정. 앱의 다른 설정과 같은 SharedPreferences 방식으로 보관한다.
 * - snowfall_enabled: 눈 내림(스노우폴) 효과 켜기/끄기. 기본값은 켜짐.
 */
internal object PocketCassSettings {
    private const val PREFS = "wavepocket_pocketcass"
    private const val KEY_SNOWFALL_ENABLED = "snowfall_enabled"

    fun isSnowfallEnabled(context: Context): Boolean =
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_SNOWFALL_ENABLED, true)
        }.getOrDefault(true)

    fun setSnowfallEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SNOWFALL_ENABLED, enabled)
                .apply()
        }
    }
}
