package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioEnhancementManagerTest {
    @Test fun strengthIsClampedToSupportedUiRange() {
        assertEquals(0, normalizeAudioEnhancementStrength(-10))
        assertEquals(0, normalizeAudioEnhancementStrength(0))
        assertEquals(63, normalizeAudioEnhancementStrength(63))
        assertEquals(100, normalizeAudioEnhancementStrength(130))
    }

    @Test fun strengthMapsFromPercentToPlatformPermille() {
        assertEquals(0.toShort(), platformAudioEnhancementStrength(0))
        assertEquals(500.toShort(), platformAudioEnhancementStrength(50))
        assertEquals(1000.toShort(), platformAudioEnhancementStrength(100))
        assertEquals(1000.toShort(), platformAudioEnhancementStrength(500))
    }
}
