package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class RadioReconnectTest {
    @Test fun exponentialBackoffHasCap() {
        assertEquals(listOf(1000L, 2000L, 4000L, 8000L, 16000L, 32000L, 60000L, 60000L),
            (0..7).map(::radioReconnectDelayMs))
        assertEquals(1000L, radioReconnectDelayMs(-1))
        assertEquals(60000L, radioReconnectDelayMs(Int.MAX_VALUE))
    }
}
