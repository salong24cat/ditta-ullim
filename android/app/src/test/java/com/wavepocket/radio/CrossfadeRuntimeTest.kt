package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.media3.common.Player

class CrossfadeRuntimeTest {
    @Test fun promotionWaitsForExpectedIncomingMediaToBeReady() {
        assertTrue(!crossfadePromotionReady(1, 1, "next", "next", Player.STATE_BUFFERING))
        assertTrue(!crossfadePromotionReady(1, 1, "other", "next", Player.STATE_READY))
        assertTrue(crossfadePromotionReady(1, 1, "next", "next", Player.STATE_READY))
    }

    @Test fun crossfadeWindowAnchorsToReadyPositionAndNeverExceedsTrackEnd() {
        assertEquals(CrossfadeFadeWindow(9_200L, 800L), crossfadeFadeWindow(9_200L, 10_000L, 3_000L))
        assertEquals(CrossfadeFadeWindow(5_000L, 3_000L), crossfadeFadeWindow(5_000L, 10_000L, 3_000L))
        assertEquals(null, crossfadeFadeWindow(10_000L, 10_000L, 3_000L))
    }

    @Test fun gatesUnsupportedTransitionsAndPreparesShadowMuted() {
        val runtime = CrossfadeRuntime()
        assertTrue(runtime.prepare("a", "b", false, true, false, false).isEmpty())
        assertTrue(runtime.prepare("a", "b", true, true, true, false).isEmpty())
        assertTrue(runtime.prepare("a", "b", true, true, false, true).isEmpty())
        assertEquals(CrossfadeRuntime.CommandType.PREPARE_SHADOW_MUTED,
            runtime.prepare("a", "b", true, true, false, false).single().type)
        assertEquals(CrossfadeRuntime.Phase.PREPARING, runtime.state().phase)
    }

    @Test fun requiresReadyThenRunsBothPlayersAndPromotesOnlyAfterAlignment() {
        val r = CrossfadeRuntime()
        r.prepare("main", "next", true, true, false, false)
        assertTrue(r.shadowReady(false, false).isNotEmpty())
        r.prepare("main", "next", true, true, false, false)
        assertEquals(CrossfadeRuntime.CommandType.PLAY_SHADOW_MUTED, r.shadowReady(true, false).single().type)
        val gains = r.gains(0.5f, 0.5f, true, false).single()
        assertEquals(CrossfadeRuntime.CommandType.SET_GAINS, gains.type)
        assertEquals(0.5f, gains.mainGain, 0f)
        assertEquals(0.5f, gains.shadowGain, 0f)
        val seek = r.fadeComplete(12_345, true, true).single()
        assertEquals(CrossfadeRuntime.CommandType.SEEK_MAIN_TO_SHADOW, seek.type)
        assertEquals(12_345L, seek.positionMs)
        val promotion = r.mainAlignedAndReady("main", "next")
        assertEquals(CrossfadeRuntime.CommandType.RESTORE_MAIN_GAIN, promotion[0].type)
        assertEquals(CrossfadeRuntime.CommandType.RELEASE_SHADOW, promotion[1].type)
        assertEquals(CrossfadeRuntime.Phase.IDLE, r.state().phase)
    }

    @Test fun failureAndConflictingVolumeOperationCancelAndRestoreMain() {
        val r = CrossfadeRuntime()
        r.prepare("a", "b", true, true, false, false)
        r.shadowReady(true, false)
        val commands = r.gains(0.4f, 0.6f, true, true)
        assertEquals(CrossfadeRuntime.CommandType.RELEASE_SHADOW, commands[0].type)
        assertEquals(CrossfadeRuntime.CommandType.RESTORE_MAIN_GAIN, commands[1].type)
        assertEquals(CrossfadeRuntime.Phase.IDLE, r.state().phase)
        assertTrue(r.gains(0f, 1f, true, false).isEmpty())
    }
}
