package com.wavepocket.pocketcass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 설정 로직([PocketCassSettingsState]) 단위 테스트 — JVM 메모리 저장소로 SharedPreferences 동작을 대신한다. */
class PocketCassSettingsTest {

    private class MemoryPrefs : PocketCassPrefsStore {
        val values = mutableMapOf<String, Boolean>()
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = values[key] ?: defaultValue
        override fun putBoolean(key: String, value: Boolean) {
            values[key] = value
        }
    }

    @Test
    fun insertSound_defaultsOn_persistsToggle_andKeepsSharedPreferencesKeys() {
        val prefs = MemoryPrefs()
        val settings = PocketCassSettingsState(prefs)
        assertTrue("넣는 소리 기본값은 켜짐", settings.isInsertSoundEnabled)
        settings.isInsertSoundEnabled = false
        assertFalse(settings.isInsertSoundEnabled)
        assertEquals(false, prefs.values["insert_sound_enabled"])
        // 새 인스턴스(앱 재시작과 같은 상황)에서도 유지
        assertFalse(PocketCassSettingsState(prefs).isInsertSoundEnabled)
        settings.isInsertSoundEnabled = true
        assertTrue(PocketCassSettingsState(prefs).isInsertSoundEnabled)
        // 저장소 이름·키는 기존 SharedPreferences 규격 그대로
        assertEquals("wavepocket_pocketcass", PocketCassSettingsState.PREFS_NAME)
        assertEquals("snowfall_enabled", PocketCassSettingsState.KEY_SNOWFALL_ENABLED)
        assertEquals("insert_sound_enabled", PocketCassSettingsState.KEY_INSERT_SOUND_ENABLED)
    }

    @Test
    fun snowfallAndInsertSound_toggleIndependently() {
        val prefs = MemoryPrefs()
        val settings = PocketCassSettingsState(prefs)
        assertTrue(settings.isSnowfallEnabled)
        settings.isInsertSoundEnabled = false
        assertTrue("넣는 소리를 꺼도 눈 내림은 그대로", settings.isSnowfallEnabled)
        assertEquals(true, prefs.values["snowfall_enabled"] ?: true)
        settings.isSnowfallEnabled = false
        assertFalse(settings.isSnowfallEnabled)
        settings.isInsertSoundEnabled = true
        assertFalse("넣는 소리를 켜도 눈 내림 설정은 유지", settings.isSnowfallEnabled)
        assertEquals(true, prefs.values["insert_sound_enabled"])
        assertEquals(false, prefs.values["snowfall_enabled"])
    }
}
