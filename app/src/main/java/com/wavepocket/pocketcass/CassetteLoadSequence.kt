package com.wavepocket.pocketcass

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * PocketCass 프론트 로딩 카세트 삽입 시퀀스(순수 Kotlin 로직).
 *
 * - [CassetteLoadMode.INSERT]: 카세트 화면 진입 시 1회 전체 연출(1850ms)
 * - [CassetteLoadMode.REINSERT]: 데크를 누르면 재생하는 짧은 재삽입(1100ms)
 * - [CassetteLoadMode.TRACK_SWAP]: 곡이 바뀔 때 새 표지를 단 테이프가 짧게 들어오는 브리프 삽입(920ms)
 *
 * 흐름(프론트 로딩): 앞면 가로 플랩이 아래 힌지로 바깥을 향해 젖혀져 슬롯이 열림 → 스택에서 뽑아 든
 * 카세트가 가로 자세(긴 변 수평) 그대로 슬롯 높이로 이동해 앞쪽에서 안쪽으로 빨려 들어감(두 단계) → 안착과 함께
 * 슬롯 위 크래들 클립이 내려와 물고 딤 반동 → 플랩이 반동했다가 탁-탁-찰깍 닫힘 → 릴 회전 + 초록 표시.
 */
internal enum class CassetteLoadMode { INSERT, REINSERT, TRACK_SWAP }

/** 로딩 시퀀스 단계. */
internal enum class CassetteLoadStage { FLAP_OPENING, INSERTING, SEATING, CLOSING, COMPLETE }

/** 프론트 로딩 타임라인 상수(ms). */
internal object CassetteLoadTimeline {
    // ---- 전체 삽입: 카세트 화면 진입 시 1회 (1850ms) ----
    const val INSERT_TOTAL_MS = 1850
    const val INSERT_OPEN_END_MS = 260
    const val INSERT_FLIGHT_END_MS = 860
    const val INSERT_HANDOFF_START_MS = 820
    const val INSERT_PUSH1_END_MS = 1160
    const val INSERT_HICCUP_END_MS = 1210
    const val INSERT_SEAT_END_MS = 1480
    const val INSERT_CLIP_START_MS = 1440
    const val INSERT_CLIP_END_MS = 1560
    const val INSERT_CLOSE_START_MS = 1560
    const val INSERT_LATCH1_MS = 1590
    const val INSERT_REBOUND_END_MS = 1620
    const val INSERT_LATCH2_MS = 1650
    const val INSERT_HOLD_END_MS = 1680
    const val INSERT_SEAL_MS = 1697
    const val INSERT_MOTOR_START_MS = 860

    // ---- 재삽입: 데크 탭 (1100ms) ----
    const val REINSERT_TOTAL_MS = 1100
    const val REINSERT_OPEN_END_MS = 150
    const val REINSERT_CLIP_LIFT_END_MS = 80
    const val REINSERT_PEEK_START_MS = 60
    const val REINSERT_PEEK_END_MS = 300
    const val REINSERT_HICCUP_END_MS = 0 // 재삽입은 한 번에 빨려 들어감
    const val REINSERT_SEAT_END_MS = 560
    const val REINSERT_CLIP_START_MS = 520
    const val REINSERT_CLIP_END_MS = 620
    const val REINSERT_CLOSE_START_MS = 560
    const val REINSERT_LATCH1_MS = 680
    const val REINSERT_REBOUND_END_MS = 710
    const val REINSERT_LATCH2_MS = 850
    const val REINSERT_HOLD_END_MS = 870
    const val REINSERT_SEAL_MS = 887
    const val REINSERT_MOTOR_START_MS = 300

    // ---- 곡 전환 브리프 삽입 (920ms) ----
    const val TRACK_SWAP_TOTAL_MS = 920
    const val TRACK_SWAP_OPEN_END_MS = 110
    const val TRACK_SWAP_CLIP_LIFT_END_MS = 70
    const val TRACK_SWAP_OUT_START_MS = 30
    const val TRACK_SWAP_OUT_END_MS = 220
    const val TRACK_SWAP_SWAP_MS = 260
    const val TRACK_SWAP_IN_START_MS = 300
    const val TRACK_SWAP_SEAT_END_MS = 560
    const val TRACK_SWAP_CLIP_START_MS = 520
    const val TRACK_SWAP_CLIP_END_MS = 620
    const val TRACK_SWAP_CLOSE_START_MS = 560
    const val TRACK_SWAP_LATCH1_MS = 660
    const val TRACK_SWAP_REBOUND_END_MS = 690
    const val TRACK_SWAP_LATCH2_MS = 820
    const val TRACK_SWAP_HOLD_END_MS = 840
    const val TRACK_SWAP_SEAL_MS = 857
    const val TRACK_SWAP_MOTOR_START_MS = 300

    /** 등장·안착 시 최대 돌출(안착 카세트 폭 대비)과 원근 배율. */
    const val INSERT_SLIDE_START = 0.42f
    const val INSERT_SCALE_START = 1.06f
    const val REINSERT_PEEK_SLIDE = 0.17f
    const val REINSERT_PEEK_SCALE = 1.018f

    /** "찰깍" 닫힘 순간의 화면 흔들림 지속(ms). */
    const val SHAKE_MS = 60
    /** 모터 윙 지속(ms). */
    const val MOTOR_MS = 250

    fun totalMs(mode: CassetteLoadMode): Int = when (mode) {
        CassetteLoadMode.INSERT -> INSERT_TOTAL_MS
        CassetteLoadMode.REINSERT -> REINSERT_TOTAL_MS
        CassetteLoadMode.TRACK_SWAP -> TRACK_SWAP_TOTAL_MS
    }

    fun motorStartMs(mode: CassetteLoadMode): Int = when (mode) {
        CassetteLoadMode.INSERT -> INSERT_MOTOR_START_MS
        CassetteLoadMode.REINSERT -> REINSERT_MOTOR_START_MS
        CassetteLoadMode.TRACK_SWAP -> TRACK_SWAP_MOTOR_START_MS
    }

    fun latch1Ms(mode: CassetteLoadMode): Int = when (mode) {
        CassetteLoadMode.INSERT -> INSERT_LATCH1_MS
        CassetteLoadMode.REINSERT -> REINSERT_LATCH1_MS
        CassetteLoadMode.TRACK_SWAP -> TRACK_SWAP_LATCH1_MS
    }

    fun latch2Ms(mode: CassetteLoadMode): Int = when (mode) {
        CassetteLoadMode.INSERT -> INSERT_LATCH2_MS
        CassetteLoadMode.REINSERT -> REINSERT_LATCH2_MS
        CassetteLoadMode.TRACK_SWAP -> TRACK_SWAP_LATCH2_MS
    }

    fun sealMs(mode: CassetteLoadMode): Int = when (mode) {
        CassetteLoadMode.INSERT -> INSERT_SEAL_MS
        CassetteLoadMode.REINSERT -> REINSERT_SEAL_MS
        CassetteLoadMode.TRACK_SWAP -> TRACK_SWAP_SEAL_MS
    }

    /** 모터 윙이 시작되는 시각(시퀀스 시작 기준 ms) = 소리 클립 트리거. */
    fun soundStartMs(mode: CassetteLoadMode): Int = motorStartMs(mode)

    /** 합성 클립 안의 세 클릭 오프셋(모터 시작 기준 ms): 첫 "탁", 둘째 "탁", 마지막 "찰깍". */
    fun clickOffsetsMs(mode: CassetteLoadMode): IntArray {
        val a = motorStartMs(mode)
        return intArrayOf(latch1Ms(mode) - a, latch2Ms(mode) - a, sealMs(mode) - a)
    }
}

/** 시퀀스의 특정 시각(elapsedMs)에서 화면이 그려야 할 값 전부. */
internal data class CassetteLoadFrame(
    val mode: CassetteLoadMode,
    val stage: CassetteLoadStage,
    val elapsedMs: Int,
    val progress: Float,
    /** 플랩 열림 0(닫힘)..1(최대 -32°). */
    val flapOpen: Float,
    /** 크래들 클립 0(내려와 카세트를 물음)..1(올라가 해제). 살짝 음수(더 눌림)까지 허용. */
    val clipLift: Float,
    /** INSERT: 스택→슬롯 비행 진행 0..1. 그 외 1. */
    val flightT: Float,
    /** 날아가는 오버레이 카세트 표시 알파. */
    val flyAlpha: Float,
    /** 데크(유리창) 안 카세트 표시 알파. */
    val cassetteAlpha: Float,
    /** 카세트 폭 대비 수직 이동. 양수 = 슬롯 밖으로 아래로 돌출, 0 = 안착. 가로 카세트는 회전 없이 이 이동만 한다. */
    val cassetteSlide: Float,
    /** 원근 배율(안착 1.0, 돌출·삽입 시 1.06 근처). */
    val cassetteScale: Float,
    /** 안착·찰깍 순간의 딤 반동 0..1. */
    val deckDim: Float,
    /** 초록 재생 표시 0..1. */
    val led: Float,
    /** 릴 회전 허용(찰깍 이후 true). */
    val reelsActive: Boolean,
    val shakeX: Float,
    val shakeY: Float,
    /** 스택 현재 케이스 표시 알파. */
    val stackCurrentAlpha: Float,
    /** 스택이 집어지는 동안 살짝 눌리는 정도 0..1. */
    val stackSettle: Float,
    val controlsEnabled: Boolean,
    val finished: Boolean,
    /** TRACK_SWAP: false면 아직 이전 곡 표지(빼내는 중), true면 새 곡 표지. */
    val labelSwapped: Boolean
)

/** 시퀀스 프레임 계산(순수 함수). */
internal object CassetteLoadSequence {
    private const val DEG = PI.toFloat() / 180f

    internal fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

    internal fun easeOutCubic(t: Float): Float {
        val u = 1f - clamp01(t)
        return 1f - u * u * u
    }

    internal fun easeInQuad(t: Float): Float {
        val u = clamp01(t)
        return u * u
    }

    internal fun easeInOutCubic(t: Float): Float {
        val u = clamp01(t)
        return if (u < 0.5f) 4f * u * u * u else 1f - (-2f * u + 2f) * (-2f * u + 2f) * (-2f * u + 2f) / 2f
    }

    internal fun easeOutBack(t: Float, overshoot: Float = 1.70158f): Float {
        val u = clamp01(t) - 1f
        return 1f + (overshoot + 1f) * u * u * u + overshoot * u * u
    }

    fun endFrame(mode: CassetteLoadMode): CassetteLoadFrame =
        frameAt(mode, CassetteLoadTimeline.totalMs(mode))

    fun frameAt(mode: CassetteLoadMode, elapsedMs: Int): CassetteLoadFrame {
        val total = CassetteLoadTimeline.totalMs(mode)
        val t = elapsedMs.coerceIn(0, total).toFloat()
        return when (mode) {
            CassetteLoadMode.INSERT -> insertFrame(t)
            CassetteLoadMode.REINSERT -> reinsertFrame(t)
            CassetteLoadMode.TRACK_SWAP -> trackSwapFrame(t)
        }
    }

    // ---------------------------------------------------------------- INSERT
    private fun insertFrame(t: Float): CassetteLoadFrame {
        val openEnd = CassetteLoadTimeline.INSERT_OPEN_END_MS.toFloat()
        val flightEnd = CassetteLoadTimeline.INSERT_FLIGHT_END_MS.toFloat()
        val handoffStart = CassetteLoadTimeline.INSERT_HANDOFF_START_MS.toFloat()
        val push1End = CassetteLoadTimeline.INSERT_PUSH1_END_MS.toFloat()
        val hiccupEnd = CassetteLoadTimeline.INSERT_HICCUP_END_MS.toFloat()
        val seatEnd = CassetteLoadTimeline.INSERT_SEAT_END_MS.toFloat()
        val clipStart = CassetteLoadTimeline.INSERT_CLIP_START_MS.toFloat()
        val clipEnd = CassetteLoadTimeline.INSERT_CLIP_END_MS.toFloat()
        val closeStart = CassetteLoadTimeline.INSERT_CLOSE_START_MS.toFloat()
        val latch1 = CassetteLoadTimeline.INSERT_LATCH1_MS.toFloat()
        val reboundEnd = CassetteLoadTimeline.INSERT_REBOUND_END_MS.toFloat()
        val latch2 = CassetteLoadTimeline.INSERT_LATCH2_MS.toFloat()
        val holdEnd = CassetteLoadTimeline.INSERT_HOLD_END_MS.toFloat()
        val seal = CassetteLoadTimeline.INSERT_SEAL_MS.toFloat()
        val total = CassetteLoadTimeline.INSERT_TOTAL_MS.toFloat()

        val stage = when {
            t < openEnd -> CassetteLoadStage.FLAP_OPENING
            t < seatEnd -> CassetteLoadStage.INSERTING
            t < closeStart -> CassetteLoadStage.SEATING
            t < seal -> CassetteLoadStage.CLOSING
            else -> CassetteLoadStage.COMPLETE
        }

        // ① 플랩: 열림(0→1) → 닫힘(탁 → 반동 → 탁 → 1프레임 정지 → 찰깍)
        val flapOpen = when {
            t < openEnd -> easeOutCubic(t / openEnd)
            t < closeStart -> 1f
            t < latch1 -> lerp(1f, 0.30f, easeInQuad((t - closeStart) / (latch1 - closeStart)))
            t < reboundEnd -> lerp(0.30f, 0.38f, easeOutCubic((t - latch1) / (reboundEnd - latch1)))
            t < latch2 -> lerp(0.38f, 0.05f, easeInQuad((t - reboundEnd) / (latch2 - reboundEnd)))
            t < holdEnd -> 0.05f
            t < seal -> 0.05f * (1f - (t - holdEnd) / (seal - holdEnd))
            else -> 0f
        }

        // ② 스택→슬롯 비행
        val flightT = clamp01((t - openEnd) / (flightEnd - openEnd))
        val handoff = clamp01((t - handoffStart) / (flightEnd - handoffStart))
        val flyAlpha = if (t >= openEnd && t < flightEnd) 1f - handoff else 0f
        val cassetteAlpha = if (t >= handoffStart) handoff else 0f

        // ③ 앞쪽에서 안쪽으로 두 단계로 빨려 들어감
        val cassetteSlide: Float
        val cassetteScale: Float
        when {
            t < push1End -> {
                val u = easeOutCubic((t - flightEnd) / (push1End - flightEnd))
                cassetteSlide = lerp(CassetteLoadTimeline.INSERT_SLIDE_START, 0.16f, u)
                cassetteScale = lerp(CassetteLoadTimeline.INSERT_SCALE_START, 1.02f, u)
            }
            t < hiccupEnd -> {
                val u = clamp01((t - push1End) / (hiccupEnd - push1End))
                cassetteSlide = lerp(0.16f, 0.155f, u)
                cassetteScale = lerp(1.02f, 1.018f, u)
            }
            t < seatEnd -> {
                val v = easeOutBack((t - hiccupEnd) / (seatEnd - hiccupEnd), 1.1f)
                cassetteSlide = 0.155f * (1f - v)
                cassetteScale = lerp(1.018f, 1.0f, v)
            }
            else -> {
                cassetteSlide = 0f
                cassetteScale = 1f
            }
        }

        // 크래들 클립: 열려 있던 동안은 올라가 있고(1), 안착 직전 내려와 물고(0) 살짝 더 눌린다
        val clipLift = when {
            t < clipStart -> 1f
            t < clipEnd -> 1f - easeOutBack((t - clipStart) / (clipEnd - clipStart), 0.9f)
            else -> 0f
        }

        // 딤 반동: 안착 + 찰깍
        val seatDim = if (t >= (seatEnd - 80f) && t < (clipEnd + 20f)) {
            val u = (t - (seatEnd - 80f)) / (clipEnd + 20f - (seatEnd - 80f))
            0.26f * sin(PI.toFloat() * u)
        } else 0f
        val sealDim = decayDim(t, seal, 80f, 0.20f)
        val deckDim = max(seatDim, sealDim)

        val led = clamp01((t - seal) / (total - seal))
        val shake = shakeAt(t, seal)
        val stackCurrentAlpha = when {
            t < openEnd -> 1f
            t < flightEnd -> 1f - clamp01(flightT / 0.18f)
            else -> clamp01((t - 1420f) / 140f)
        }
        val stackSettle = if (t >= openEnd && t < flightEnd) sin(PI.toFloat() * clamp01(flightT / 0.5f)) else 0f

        return CassetteLoadFrame(
            mode = CassetteLoadMode.INSERT,
            stage = stage,
            elapsedMs = t.toInt(),
            progress = clamp01(t / total),
            flapOpen = flapOpen,
            clipLift = clipLift,
            flightT = if (t < openEnd) 0f else flightT,
            flyAlpha = flyAlpha,
            cassetteAlpha = cassetteAlpha,
            cassetteSlide = cassetteSlide,
            cassetteScale = cassetteScale,
            deckDim = deckDim,
            led = led,
            reelsActive = t >= seal,
            shakeX = shake.first,
            shakeY = shake.second,
            stackCurrentAlpha = stackCurrentAlpha,
            stackSettle = stackSettle,
            controlsEnabled = t >= total,
            finished = t >= total,
            labelSwapped = true
        )
    }

    // -------------------------------------------------------------- REINSERT
    private fun reinsertFrame(t: Float): CassetteLoadFrame {
        val openEnd = CassetteLoadTimeline.REINSERT_OPEN_END_MS.toFloat()
        val peekStart = CassetteLoadTimeline.REINSERT_PEEK_START_MS.toFloat()
        val peekEnd = CassetteLoadTimeline.REINSERT_PEEK_END_MS.toFloat()
        val seatEnd = CassetteLoadTimeline.REINSERT_SEAT_END_MS.toFloat()
        val clipStart = CassetteLoadTimeline.REINSERT_CLIP_START_MS.toFloat()
        val clipEnd = CassetteLoadTimeline.REINSERT_CLIP_END_MS.toFloat()
        val closeStart = CassetteLoadTimeline.REINSERT_CLOSE_START_MS.toFloat()
        val latch1 = CassetteLoadTimeline.REINSERT_LATCH1_MS.toFloat()
        val reboundEnd = CassetteLoadTimeline.REINSERT_REBOUND_END_MS.toFloat()
        val latch2 = CassetteLoadTimeline.REINSERT_LATCH2_MS.toFloat()
        val holdEnd = CassetteLoadTimeline.REINSERT_HOLD_END_MS.toFloat()
        val seal = CassetteLoadTimeline.REINSERT_SEAL_MS.toFloat()
        val total = CassetteLoadTimeline.REINSERT_TOTAL_MS.toFloat()
        val openPeak = 0.55f

        val stage = when {
            t < openEnd -> CassetteLoadStage.FLAP_OPENING
            t < seatEnd -> CassetteLoadStage.INSERTING
            t < seal -> CassetteLoadStage.CLOSING
            else -> CassetteLoadStage.COMPLETE
        }

        val flapOpen = when {
            t < openEnd -> openPeak * easeOutCubic(t / openEnd)
            t < closeStart -> openPeak
            t < latch1 -> lerp(openPeak, 0.16f, easeInQuad((t - closeStart) / (latch1 - closeStart)))
            t < reboundEnd -> lerp(0.16f, 0.22f, easeOutCubic((t - latch1) / (reboundEnd - latch1)))
            t < latch2 -> lerp(0.22f, 0.04f, easeInQuad((t - reboundEnd) / (latch2 - reboundEnd)))
            t < holdEnd -> 0.04f
            t < seal -> 0.04f * (1f - (t - holdEnd) / (seal - holdEnd))
            else -> 0f
        }

        val slide: Float
        val scale: Float
        when {
            t < peekStart -> {
                slide = 0f
                scale = 1f
            }
            t < peekEnd -> {
                val u = easeOutCubic((t - peekStart) / (peekEnd - peekStart))
                slide = CassetteLoadTimeline.REINSERT_PEEK_SLIDE * u
                scale = lerp(1f, CassetteLoadTimeline.REINSERT_PEEK_SCALE, u)
            }
            t < seatEnd -> {
                // 모터가 빨아들이는 구간: 빠르게 들어가 안착에서 살짝 넘었다가 자리 잡음
                val v = easeOutBack((t - peekEnd) / (seatEnd - peekEnd), 1.0f)
                slide = CassetteLoadTimeline.REINSERT_PEEK_SLIDE * (1f - v)
                scale = lerp(CassetteLoadTimeline.REINSERT_PEEK_SCALE, 1f, v)
            }
            else -> {
                slide = 0f
                scale = 1f
            }
        }

        val clipLift = when {
            t < CassetteLoadTimeline.REINSERT_CLIP_LIFT_END_MS -> {
                val u = easeOutCubic(t / CassetteLoadTimeline.REINSERT_CLIP_LIFT_END_MS.toFloat())
                1f - (1f - u) // 0 → 1
            }
            t < clipStart -> 1f
            t < clipEnd -> 1f - easeOutBack((t - clipStart) / (clipEnd - clipStart), 0.9f)
            else -> 0f
        }

        val seatDim = if (t >= (seatEnd - 80f) && t < (clipEnd + 20f)) {
            val u = (t - (seatEnd - 80f)) / (clipEnd + 20f - (seatEnd - 80f))
            0.22f * sin(PI.toFloat() * u)
        } else 0f
        val sealDim = decayDim(t, seal, 80f, 0.18f)
        val led = clamp01((t - seal) / (total - seal))
        val shake = shakeAt(t, seal)

        return CassetteLoadFrame(
            mode = CassetteLoadMode.REINSERT,
            stage = stage,
            elapsedMs = t.toInt(),
            progress = clamp01(t / total),
            flapOpen = flapOpen,
            clipLift = clipLift,
            flightT = 1f,
            flyAlpha = 0f,
            cassetteAlpha = 1f,
            cassetteSlide = slide,
            cassetteScale = scale,
            deckDim = max(seatDim, sealDim),
            led = led,
            reelsActive = t >= seal,
            shakeX = shake.first,
            shakeY = shake.second,
            stackCurrentAlpha = 1f,
            stackSettle = 0f,
            controlsEnabled = t >= total,
            finished = t >= total,
            labelSwapped = true
        )
    }

    // ------------------------------------------------------------ TRACK_SWAP
    private fun trackSwapFrame(t: Float): CassetteLoadFrame {
        val openEnd = CassetteLoadTimeline.TRACK_SWAP_OPEN_END_MS.toFloat()
        val outStart = CassetteLoadTimeline.TRACK_SWAP_OUT_START_MS.toFloat()
        val outEnd = CassetteLoadTimeline.TRACK_SWAP_OUT_END_MS.toFloat()
        val swapMs = CassetteLoadTimeline.TRACK_SWAP_SWAP_MS.toFloat()
        val inStart = CassetteLoadTimeline.TRACK_SWAP_IN_START_MS.toFloat()
        val seatEnd = CassetteLoadTimeline.TRACK_SWAP_SEAT_END_MS.toFloat()
        val clipStart = CassetteLoadTimeline.TRACK_SWAP_CLIP_START_MS.toFloat()
        val clipEnd = CassetteLoadTimeline.TRACK_SWAP_CLIP_END_MS.toFloat()
        val closeStart = CassetteLoadTimeline.TRACK_SWAP_CLOSE_START_MS.toFloat()
        val latch1 = CassetteLoadTimeline.TRACK_SWAP_LATCH1_MS.toFloat()
        val reboundEnd = CassetteLoadTimeline.TRACK_SWAP_REBOUND_END_MS.toFloat()
        val latch2 = CassetteLoadTimeline.TRACK_SWAP_LATCH2_MS.toFloat()
        val holdEnd = CassetteLoadTimeline.TRACK_SWAP_HOLD_END_MS.toFloat()
        val seal = CassetteLoadTimeline.TRACK_SWAP_SEAL_MS.toFloat()
        val total = CassetteLoadTimeline.TRACK_SWAP_TOTAL_MS.toFloat()
        val openPeak = 0.72f
        val outSlide = CassetteLoadTimeline.INSERT_SLIDE_START
        val outScale = CassetteLoadTimeline.INSERT_SCALE_START

        val stage = when {
            t < openEnd -> CassetteLoadStage.FLAP_OPENING
            t < seatEnd -> CassetteLoadStage.INSERTING
            t < seal -> CassetteLoadStage.CLOSING
            else -> CassetteLoadStage.COMPLETE
        }

        val flapOpen = when {
            t < openEnd -> openPeak * easeOutCubic(t / openEnd)
            t < closeStart -> openPeak
            t < latch1 -> lerp(openPeak, 0.16f, easeInQuad((t - closeStart) / (latch1 - closeStart)))
            t < reboundEnd -> lerp(0.16f, 0.22f, easeOutCubic((t - latch1) / (reboundEnd - latch1)))
            t < latch2 -> lerp(0.22f, 0.04f, easeInQuad((t - reboundEnd) / (latch2 - reboundEnd)))
            t < holdEnd -> 0.04f
            t < seal -> 0.04f * (1f - (t - holdEnd) / (seal - holdEnd))
            else -> 0f
        }

        // 이전 곡 테이프가 빠져나갔다가 표지가 바뀐 새 테이프가 빨려 들어간다
        val slide: Float
        val scale: Float
        when {
            t < outStart -> {
                slide = 0f
                scale = 1f
            }
            t < outEnd -> {
                val u = easeOutCubic((t - outStart) / (outEnd - outStart))
                slide = outSlide * u
                scale = lerp(1f, outScale, u)
            }
            t < inStart -> {
                slide = outSlide
                scale = outScale
            }
            t < seatEnd -> {
                val v = easeOutBack((t - inStart) / (seatEnd - inStart), 1.1f)
                slide = outSlide * (1f - v)
                scale = lerp(outScale, 1f, v)
            }
            else -> {
                slide = 0f
                scale = 1f
            }
        }

        // 표지 교체는 최대로 빠져나온 동안 짧게 페이드 아웃/인 하며 숨긴다
        val cassetteAlpha = when {
            t < 220f -> 1f
            t < swapMs -> 1f - (t - 220f) / (swapMs - 220f)
            t < 270f -> 0f
            t < 320f -> (t - 270f) / 50f
            else -> 1f
        }

        val clipLift = when {
            t < CassetteLoadTimeline.TRACK_SWAP_CLIP_LIFT_END_MS -> easeOutCubic(t / CassetteLoadTimeline.TRACK_SWAP_CLIP_LIFT_END_MS.toFloat())
            t < clipStart -> 1f
            t < clipEnd -> 1f - easeOutBack((t - clipStart) / (clipEnd - clipStart), 0.9f)
            else -> 0f
        }

        val seatDim = if (t >= (seatEnd - 80f) && t < (clipEnd + 20f)) {
            val u = (t - (seatEnd - 80f)) / (clipEnd + 20f - (seatEnd - 80f))
            0.22f * sin(PI.toFloat() * u)
        } else 0f
        val sealDim = decayDim(t, seal, 80f, 0.18f)
        val led = clamp01((t - seal) / (total - seal))
        val shake = shakeAt(t, seal)

        return CassetteLoadFrame(
            mode = CassetteLoadMode.TRACK_SWAP,
            stage = stage,
            elapsedMs = t.toInt(),
            progress = clamp01(t / total),
            flapOpen = flapOpen,
            clipLift = clipLift,
            flightT = 1f,
            flyAlpha = 0f,
            cassetteAlpha = cassetteAlpha,
            cassetteSlide = slide,
            cassetteScale = scale,
            deckDim = max(seatDim, sealDim),
            led = led,
            reelsActive = t >= seal,
            shakeX = shake.first,
            shakeY = shake.second,
            stackCurrentAlpha = 1f,
            stackSettle = 0f,
            controlsEnabled = t >= total,
            finished = t >= total,
            labelSwapped = t >= swapMs
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * clamp01(t)

    /** [seal] 이후 [durationMs] 동안 빠르게 잦아드는 딤 반동. */
    private fun decayDim(t: Float, seal: Float, durationMs: Float, strength: Float): Float {
        if (t < seal) return 0f
        val u = (t - seal) / durationMs
        if (u >= 1f) return 0f
        val d = 1f - u
        return strength * d * d
    }

    /** "찰깍" 순간 [seal]부터 60ms 동안 ±1~2dp의 미세한 화면 흔들림. */
    private fun shakeAt(t: Float, seal: Float): Pair<Float, Float> {
        val dur = CassetteLoadTimeline.SHAKE_MS.toFloat()
        if (t < seal || t >= seal + dur) return 0f to 0f
        val u = (t - seal) / dur
        val decay = 1f - u
        val x = 1.6f * decay * sin(u * PI.toFloat() * 6f)
        val y = 1.1f * decay * sin(u * PI.toFloat() * 4f)
        return x to y
    }
}

/**
 * 로딩 시퀀스 상태 관리(순수 로직, 단위 테스트 대상).
 * - 첫 진입(onEnter)은 1회만 재생: 이미 재생했으면 false → 끝 상태 유지(중복 재생 방지).
 * - 스킵/백그라운드: [skip]으로 즉시 끝 상태.
 * - 시스템 애니메이션 꺼짐: 시퀀스를 생략하고 소리도 내지 않는다(false 반환).
 */
internal class CassetteLoadController(private val animationsEnabled: Boolean = true) {
    var mode: CassetteLoadMode = CassetteLoadMode.INSERT
        private set
    var elapsedMs: Int = 0
        private set
    var active: Boolean = false
        private set
    var playedOnce: Boolean = false
        private set

    val frame: CassetteLoadFrame
        get() = if (active) CassetteLoadSequence.frameAt(mode, elapsedMs) else CassetteLoadSequence.endFrame(mode)

    fun markPlayed() {
        playedOnce = true
    }

    /** 화면 진입 시 최초 1회 전체 삽입. 이미 재생했거나 애니메이션이 꺼져 있으면 false. */
    fun onEnter(): Boolean {
        if (playedOnce) return false
        playedOnce = true
        if (!animationsEnabled) return false
        begin(CassetteLoadMode.INSERT)
        return true
    }

    /** 데크 탭: 짧은 재삽입. 진행 중에는 무시한다. */
    fun requestReinsert(): Boolean {
        if (active || !animationsEnabled) return false
        begin(CassetteLoadMode.REINSERT)
        return true
    }

    /** 곡 전환: 브리프 삽입. 진행 중이면 현재 시퀀스를 끝내고 새로 시작한다. */
    fun requestTrackSwap(): Boolean {
        if (!animationsEnabled) return false
        if (active) {
            elapsedMs = CassetteLoadTimeline.totalMs(mode)
            active = false
        }
        begin(CassetteLoadMode.TRACK_SWAP)
        return true
    }

    private fun begin(m: CassetteLoadMode) {
        mode = m
        elapsedMs = 0
        active = true
    }

    /** 경과 시간(ms)을 반영한다. 총 길이에 도달하면 active=false(자연 종료). */
    fun advanceTo(ms: Int): CassetteLoadFrame {
        if (active) {
            val total = CassetteLoadTimeline.totalMs(mode)
            elapsedMs = ms.coerceIn(0, total)
            if (elapsedMs >= total) active = false
        }
        return frame
    }

    /** 스킵(터치) · 백그라운드 전환: 즉시 끝 상태로 점프. */
    fun skip(): CassetteLoadFrame {
        if (active) {
            elapsedMs = CassetteLoadTimeline.totalMs(mode)
            active = false
        }
        return frame
    }
}
