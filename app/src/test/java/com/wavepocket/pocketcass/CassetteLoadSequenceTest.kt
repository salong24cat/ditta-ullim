package com.wavepocket.pocketcass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 프론트 로딩 카세트 삽입 시퀀스([CassetteLoadSequence], [CassetteLoadController]) 단위 테스트. */
class CassetteLoadSequenceTest {

    private fun frame(mode: CassetteLoadMode, ms: Int) = CassetteLoadSequence.frameAt(mode, ms)

    @Test
    fun insert_goesThroughStages_openingInsertingSeatingClosingComplete() {
        val m = CassetteLoadMode.INSERT
        assertEquals(CassetteLoadStage.FLAP_OPENING, frame(m, 0).stage)
        assertEquals(CassetteLoadStage.FLAP_OPENING, frame(m, 259).stage)
        assertEquals(CassetteLoadStage.INSERTING, frame(m, 260).stage)
        assertEquals(CassetteLoadStage.INSERTING, frame(m, 1000).stage)
        assertEquals(CassetteLoadStage.SEATING, frame(m, 1480).stage)
        assertEquals(CassetteLoadStage.SEATING, frame(m, 1559).stage)
        assertEquals(CassetteLoadStage.CLOSING, frame(m, 1560).stage)
        assertEquals(CassetteLoadStage.CLOSING, frame(m, 1696).stage)
        assertEquals(CassetteLoadStage.COMPLETE, frame(m, 1697).stage)
        assertEquals(CassetteLoadStage.COMPLETE, frame(m, 1850).stage)
    }

    @Test
    fun insert_timelineDurations_flapFlightSlideAndReelStart() {
        val m = CassetteLoadMode.INSERT
        val total = CassetteLoadTimeline.totalMs(m)
        assertTrue("전체 길이는 1.6~2.0초여야 한다: $total", total in 1600..2000)

        // 플랩: 열림 → 열린 채 유지 → 찰깍에 0
        assertEquals(0f, frame(m, 0).flapOpen, 0.001f)
        assertEquals(1f, frame(m, 260).flapOpen, 0.001f)
        assertEquals(1f, frame(m, 800).flapOpen, 0.001f)
        assertEquals(1f, frame(m, 1559).flapOpen, 0.001f)
        assertEquals(0f, frame(m, 1697).flapOpen, 0.0001f)

        // 스택→슬롯 비행은 260~860, 오버레이는 비행 중에만
        assertEquals(0f, frame(m, 260).flightT, 0.001f)
        assertEquals(1f, frame(m, 860).flightT, 0.001f)
        assertEquals(0f, frame(m, 200).flyAlpha, 0.001f)
        assertEquals(1f, frame(m, 500).flyAlpha, 0.001f)
        assertEquals(0f, frame(m, 900).flyAlpha, 0.001f)
        // 비행 끝 무렵 데크 카세트로 넘어간다
        assertEquals(0f, frame(m, 400).cassetteAlpha, 0.001f)
        assertEquals(1f, frame(m, 900).cassetteAlpha, 0.001f)

        // 삽입: 0.42 돌출 → 두 단계(중간 정체 후) → 안착 0
        assertEquals(CassetteLoadTimeline.INSERT_SLIDE_START, frame(m, 860).cassetteSlide, 0.002f)
        val mid = frame(m, 1160).cassetteSlide
        assertEquals(0.16f, mid, 0.002f)
        assertEquals(0f, frame(m, 1480).cassetteSlide, 0.0001f)
        assertEquals(1f, frame(m, 1480).cassetteScale, 0.002f)

        // 찰깍 전까지 릴·LED·버튼은 꺼져 있다
        assertFalse(frame(m, 1600).reelsActive)
        assertEquals(0f, frame(m, 1600).led, 0.001f)
        assertFalse(frame(m, 1800).controlsEnabled)
        assertTrue(frame(m, 1697).reelsActive)
        assertEquals(1f, frame(m, total).led, 0.001f)
        assertTrue(frame(m, total).controlsEnabled)
        assertTrue(frame(m, total).finished)
    }

    @Test
    fun insert_pushHasTwoStagesWithCatchingHiccupAndClampedClip() {
        val m = CassetteLoadMode.INSERT
        // 첫 단계(부드럽게) → 잠깐 걸리듯 정체 → 둘째 단계(더 들어감)
        val s1 = frame(m, 1000).cassetteSlide
        val s2 = frame(m, 1160).cassetteSlide
        val hiccup = frame(m, 1185).cassetteSlide
        val s3 = frame(m, 1380).cassetteSlide
        assertTrue("첫 단계에서 줄어들어야 한다", s1 < CassetteLoadTimeline.INSERT_SLIDE_START && s1 > s2)
        assertTrue("정체 구간은 거의 제자리", abs(hiccup - s2) < 0.01f)
        assertTrue("둘째 단계에서 더 들어간다", s3 < hiccup)

        // 크래들 클립: 삽입 동안 올라가 있다가 안착 직전 내려와 카세트를 문다
        assertEquals(1f, frame(m, 1400).clipLift, 0.001f)
        assertEquals(0f, frame(m, 1560).clipLift, 0.001f)
        assertTrue("안착 순간 딤 반동이 있어야 한다", frame(m, 1520).deckDim > 0.05f)
        assertEquals(0f, frame(m, 1850).deckDim, 0.0001f)
    }

    @Test
    fun frontLoadingSoundTimeline_motorThenTwoLatchesThenSeal() {
        val m = CassetteLoadMode.INSERT
        val t = CassetteLoadTimeline
        assertEquals("모터 윙은 밀어 넣기 시작과 함께", t.INSERT_FLIGHT_END_MS, t.soundStartMs(m))
        val offsets = t.clickOffsetsMs(m)
        assertEquals(3, offsets.size)
        assertEquals("모터 윙이 끝난 뒤 첫 탁", t.INSERT_LATCH1_MS - t.INSERT_MOTOR_START_MS, offsets[0])
        assertTrue("첫 탁은 모터 윙(250ms) 뒤", offsets[0] > t.MOTOR_MS)
        assertTrue("탁-탁 간격", offsets[1] > offsets[0] && offsets[1] < offsets[2])
        assertEquals(t.INSERT_LATCH2_MS - t.INSERT_MOTOR_START_MS, offsets[1])
        assertEquals(t.INSERT_SEAL_MS - t.INSERT_MOTOR_START_MS, offsets[2])
        assertTrue("모터 윙은 0.25초 안팎", t.MOTOR_MS in 200..300)
        // 긴 시퀀스/재삽입/곡 전환 모두 같은 3단 구성
        for (mode in CassetteLoadMode.values()) {
            val o = t.clickOffsetsMs(mode)
            assertTrue(o[0] < o[1] && o[1] < o[2])
            assertTrue(t.soundStartMs(mode) < t.sealMs(mode))
            assertTrue(t.sealMs(mode) < t.totalMs(mode))
        }
    }

    @Test
    fun flapClosure_hasReboundOneFrameHoldAndSealShake() {
        val m = CassetteLoadMode.INSERT
        val t = CassetteLoadTimeline
        // 첫 "탁" 에서 0.30, 살짝 반동(0.38), 둘째 "탁" 0.05, 정지, 찰깍 0
        assertEquals(0.30f, frame(m, t.INSERT_LATCH1_MS).flapOpen, 0.01f)
        assertEquals(0.38f, frame(m, t.INSERT_REBOUND_END_MS).flapOpen, 0.01f)
        assertEquals(0.05f, frame(m, t.INSERT_LATCH2_MS).flapOpen, 0.01f)
        assertEquals(0.05f, frame(m, t.INSERT_LATCH2_MS + 15).flapOpen, 0.0001f)
        assertEquals(0.05f, frame(m, t.INSERT_HOLD_END_MS).flapOpen, 0.0001f)
        assertEquals(0f, frame(m, t.INSERT_SEAL_MS).flapOpen, 0.0001f)
        assertTrue("정지 구간은 약 1프레임 이상", t.INSERT_HOLD_END_MS - t.INSERT_LATCH2_MS in 16..40)

        // 화면 흔들림: 찰깍 직후 60ms 동안만 ±2dp 이내
        assertEquals(0f, frame(m, t.INSERT_SEAL_MS - 5).shakeX, 0.0001f)
        assertEquals(0f, frame(m, t.INSERT_SEAL_MS + t.SHAKE_MS).shakeX, 0.0001f)
        for (ms in t.INSERT_SEAL_MS until t.INSERT_SEAL_MS + t.SHAKE_MS) {
            val f = frame(m, ms)
            assertTrue(abs(f.shakeX) <= 2f && abs(f.shakeY) <= 2f)
        }
        var peak = 0f
        for (ms in t.INSERT_SEAL_MS until t.INSERT_SEAL_MS + t.SHAKE_MS) {
            peak = maxOf(peak, abs(frame(m, ms).shakeX))
        }
        assertTrue("흔들림이 너무 작거나 없으면 안 된다: $peak", peak > 0.5f)
    }

    @Test
    fun controller_enterOnce_skipAndDuplicatePrevention() {
        val c = CassetteLoadController(animationsEnabled = true)
        assertTrue("첫 진입은 시퀀스를 시작한다", c.onEnter())
        assertTrue(c.active)
        assertEquals(CassetteLoadStage.FLAP_OPENING, c.advanceTo(100).stage)
        assertTrue(c.active)
        assertFalse("진행 중 재삽입 요청은 무시", c.requestReinsert())

        // 스킵(터치): 즉시 끝 상태
        val skipped = c.skip()
        assertFalse(c.active)
        assertTrue(skipped.finished)
        assertTrue(skipped.controlsEnabled)
        assertEquals(CassetteLoadStage.COMPLETE, skipped.stage)
        assertEquals(0f, skipped.flapOpen, 0.0001f)
        assertEquals(0f, skipped.cassetteSlide, 0.0001f)
        assertEquals(1f, skipped.led, 0.001f)

        // 중복 재생 방지: 같은 진입에서 다시 호출해도 시작하지 않는다
        assertFalse("이미 재생한 진입은 다시 시작하지 않는다", c.onEnter())
        assertEquals(CassetteLoadStage.COMPLETE, c.frame.stage)

        // 애니메이션 꺼짐(개발자 옵션): 시퀀스 생략, 끝 상태
        val off = CassetteLoadController(animationsEnabled = false)
        assertFalse(off.onEnter())
        assertFalse(off.active)
        assertTrue("생략 시 바로 끝 상태", off.frame.finished)
        assertFalse(off.requestReinsert())
        assertFalse(off.requestTrackSwap())
        assertTrue(off.playedOnce)
    }

    @Test
    fun reinsertAndTrackSwap_briefDurationsAndLabelSwap() {
        val c = CassetteLoadController(animationsEnabled = true)
        c.onEnter()
        c.advanceTo(CassetteLoadTimeline.INSERT_TOTAL_MS)
        assertFalse(c.active)

        // 데크 탭 = 짧은 재삽입(0.9~1.2초)
        assertTrue(c.requestReinsert())
        assertEquals(CassetteLoadMode.REINSERT, c.mode)
        val rTotal = CassetteLoadTimeline.totalMs(CassetteLoadMode.REINSERT)
        assertTrue("재삽입 길이: $rTotal", rTotal in 900..1200)
        assertTrue("빼내는 동안 카세트가 슬롯 밖으로 나온다", c.advanceTo(280).cassetteSlide > 0.1f)
        assertFalse(c.frame.reelsActive)
        assertTrue("빨려 들어가 안착한다", c.advanceTo(CassetteLoadTimeline.REINSERT_SEAT_END_MS).cassetteSlide < 0.01f)
        assertFalse("찰깍 전에는 릴이 돌지 않는다", c.frame.reelsActive)
        assertTrue("찰깍 뒤 릴이 돈다", c.advanceTo(CassetteLoadTimeline.REINSERT_SEAL_MS).reelsActive)
        assertTrue("찰깍 뒤 버튼 활성화", c.advanceTo(rTotal).controlsEnabled)

        // 곡 전환 = 브리프 삽입(0.9초 내외), 빠져나온 동안 표지 교체
        assertTrue(c.requestTrackSwap())
        assertEquals(CassetteLoadMode.TRACK_SWAP, c.mode)
        val sTotal = CassetteLoadTimeline.totalMs(CassetteLoadMode.TRACK_SWAP)
        assertTrue("브리프 삽입 길이: $sTotal", sTotal in 850..1000)
        val early = c.advanceTo(120)
        assertFalse("빼내는 중에는 이전 곡 표지", early.labelSwapped)
        assertTrue("최대로 빠져나왔다", early.cassetteSlide > 0.3f)
        val late = c.advanceTo(400)
        assertTrue("새 곡 표지로 교체됨", late.labelSwapped)
        assertTrue("새 테이프가 들어간다", late.cassetteSlide < 0.42f)
        assertTrue(c.advanceTo(sTotal).finished)
    }
}
