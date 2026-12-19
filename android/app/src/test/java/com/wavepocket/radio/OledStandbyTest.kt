package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class OledStandbyTest {
    @Test
    fun standbyOffsetCyclesThroughFourSubtlePositions() {
        assertEquals(StandbyOffset(-7, -5), standbyOffset(0))
        assertEquals(StandbyOffset(7, -5), standbyOffset(1))
        assertEquals(StandbyOffset(7, 5), standbyOffset(2))
        assertEquals(StandbyOffset(-7, 5), standbyOffset(3))
        assertEquals(standbyOffset(0), standbyOffset(4))
    }

    @Test
    fun negativeStepWrapsPredictably() {
        assertEquals(standbyOffset(3), standbyOffset(-1))
    }
}
