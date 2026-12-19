package com.wavepocket.pocketcass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 시뮬레이션 플레이어([DemoPlayer]) 상태 로직 단위 테스트. */
class DemoPlayerTest {

    private fun tracks(durationMs: Long = 20_000L, count: Int = 4): List<DemoTrack> =
        List(count) { i -> DemoTrack(i + 1, "곡 ${i + 1}", "아티스트 ${i + 1}", durationMs) }

    @Test
    fun initialState_startsPlayingAtFirstTrack() {
        val player = DemoPlayer(tracks())
        assertEquals(0, player.index)
        assertTrue(player.isPlaying)
        assertEquals(0L, player.positionMs)
        assertEquals("곡 1", player.current.title)
        assertEquals(0f, player.progress, 0.0001f)
        assertEquals(4, player.count)
    }

    @Test
    fun tick_advancesPositionByTickInterval() {
        val player = DemoPlayer(tracks(durationMs = 20_000L), tickMs = 2_500L)
        assertEquals(TickOutcome.ADVANCED, player.tick())
        assertEquals(2_500L, player.positionMs)
        assertEquals(TickOutcome.ADVANCED, player.tick())
        assertEquals(5_000L, player.positionMs)
        assertEquals(0, player.index)
        assertEquals(0.25f, player.progress, 0.0001f)
    }

    @Test
    fun tick_atTrackEnd_advancesToNextTrackAndResetsPosition() {
        val player = DemoPlayer(tracks(durationMs = 20_000L), tickMs = 2_500L)
        repeat(7) { assertEquals(TickOutcome.ADVANCED, player.tick()) }
        assertEquals(17_500L, player.positionMs)
        assertEquals(TickOutcome.TRACK_FINISHED, player.tick())
        assertEquals(1, player.index)
        assertEquals(0L, player.positionMs)
        assertEquals("곡 2", player.current.title)
    }

    @Test
    fun tick_carriesOverRemainderIntoNextTrack() {
        val player = DemoPlayer(tracks(durationMs = 6_000L), tickMs = 2_500L)
        player.tick() // 2500
        player.tick() // 5000
        assertEquals(TickOutcome.TRACK_FINISHED, player.tick()) // 5000 + 2500 = 7500 -> 6000 + 1500
        assertEquals(1, player.index)
        assertEquals(1_500L, player.positionMs)
    }

    @Test
    fun nextAndPrevious_wrapAroundAndResetPosition() {
        val player = DemoPlayer(tracks(count = 4), tickMs = 2_500L)
        player.tick()
        player.previous()
        assertEquals(3, player.index) // 첫 곡 이전 → 마지막 곡
        assertEquals(0L, player.positionMs)
        player.next()
        assertEquals(0, player.index) // 마지막 곡 다음 → 첫 곡
        assertEquals(0L, player.positionMs)
        player.next()
        assertEquals(1, player.index)
        assertEquals("곡 1", player.trackAt(-1).title)
        assertEquals("곡 3", player.trackAt(1).title)
    }

    @Test
    fun stop_pausesAndRewinds_tickIsIdleWhileStopped() {
        val player = DemoPlayer(tracks(durationMs = 20_000L), tickMs = 2_500L)
        player.tick()
        player.tick()
        player.stop()
        assertFalse(player.isPlaying)
        assertEquals(0L, player.positionMs)
        assertEquals(0f, player.progress, 0.0001f)
        assertEquals(TickOutcome.IDLE, player.tick())
        assertEquals(0L, player.positionMs)

        player.togglePlayback()
        assertTrue(player.isPlaying)
        assertEquals(TickOutcome.ADVANCED, player.tick())
        assertEquals(2_500L, player.positionMs)
        player.togglePlayback()
        assertFalse(player.isPlaying)
        assertEquals(TickOutcome.IDLE, player.tick())
    }

    @Test
    fun sampleTracks_areEightChristmasTracksWithPositiveDuration() {
        val list = sampleTracks()
        assertEquals(8, list.size)
        assertEquals((1..8).toList(), list.map { it.number })
        assertEquals(8, list.map { it.title }.toSet().size)
        assertTrue(list.all { it.durationMs > 0L && it.artist.isNotBlank() })
        val player = DemoPlayer(list)
        assertEquals(list[0], player.current)
        assertEquals(list[7], player.trackAt(-1))
        assertEquals(list[1], player.trackAt(1))
    }
}
