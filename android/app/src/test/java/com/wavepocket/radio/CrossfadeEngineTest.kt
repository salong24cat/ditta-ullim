package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrossfadeEngineTest {
    @Test fun beginsAtConfiguredWindowWithLinearGains() {
        val engine = CrossfadeEngine()
        assertNull(engine.begin("a", "b", 100_000, 87_999, 12, true, true, true, false))
        val start = engine.begin("a", "b", 100_000, 88_000, 12, true, true, true, false)!!
        assertEquals(12_000L, start.durationMs)
        assertEquals(1f, start.outgoingGain, 0f)
        assertEquals(0f, start.incomingGain, 0f)
        val middle = engine.update("a", "b", 94_000, 100_000)!!
        assertEquals(0.5f, middle.outgoingGain, 0.0001f)
        assertEquals(0.5f, middle.incomingGain, 0.0001f)
        assertEquals(CrossfadeEngine.PromotionPoint.INCOMING_AUDIBLE, middle.promotionPoint)
        val done = engine.update("a", "b", 100_000, 100_000)!!
        assertEquals(CrossfadeEngine.PromotionPoint.COMPLETE, done.promotionPoint)
        assertEquals(0f, done.outgoingGain, 0f)
        assertEquals(1f, done.incomingGain, 0f)
    }

    @Test fun clampsToTrackLengthAndSettingsBounds() {
        val engine = CrossfadeEngine()
        val short = engine.begin("a", "b", 2_000, 0, 12, true, true, true, false)!!
        assertEquals(2_000L, short.durationMs)
        assertEquals(0, CrossfadeEngine.clampSeconds(-9))
        assertEquals(12, CrossfadeEngine.clampSeconds(99))
        assertNull(engine.begin("a", "b", 10_000, 9_000, 0, true, true, true, false))
    }

    @Test fun rejectsUnsupportedOrUnsafeConditions() {
        val engine = CrossfadeEngine()
        fun begin(local: Boolean = true, repeatOne: Boolean = false, ready: Boolean = true,
                  playing: Boolean = true, duration: Long = 60_000, ids: Pair<String, String> = "a" to "b") =
            engine.begin(ids.first, ids.second, duration, 50_000, 10, playing, ready, local, repeatOne)
        assertNull(begin(local = false))
        assertNull(begin(repeatOne = true))
        assertNull(begin(ready = false))
        assertNull(begin(playing = false))
        assertNull(begin(duration = CANNOT_KNOW_DURATION))
        assertNull(begin(ids = "a" to "a"))
    }

    @Test fun cancelsWhenIdentityChangesAndExplicitCancelIsIdempotent() {
        val engine = CrossfadeEngine()
        engine.begin("a", "b", 60_000, 50_000, 10, true, true, true, false)
        assertNull(engine.update("a", "c", 51_000, 60_000))
        assertNull(engine.active())
        engine.cancel()
        assertNull(engine.active())
    }

    companion object { private const val CANNOT_KNOW_DURATION = -1L }
}
