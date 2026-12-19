package com.wavepocket.pocketcass

/** 시뮬레이션 데모용 샘플 트랙. 실제 오디오 파일은 없다. */
data class DemoTrack(
    val number: Int,
    val title: String,
    val artist: String,
    val durationMs: Long
)

/** [DemoPlayer.tick] 한 번의 결과. */
enum class TickOutcome {
    /** 정지 상태라 아무 일도 일어나지 않았다. */
    IDLE,
    /** 같은 곡에서 재생 위치만 진행했다. */
    ADVANCED,
    /** 곡이 끝나 다음 곡으로 넘어갔다(한 틱에 여러 곡을 넘길 수도 있다). */
    TRACK_FINISHED
}

/**
 * 실제 오디오 없이 카세트 데크를 흉내 내는 시뮬레이션 플레이어.
 * 순수 Kotlin 로직이라 단위 테스트로 검증합니다.
 *
 * - [tickMs]마다 [tick]을 부르면 재생 위치가 [tickMs]만큼 진행한다(기본 2.5초).
 * - 곡이 끝나면 다음 곡으로 넘어가고, 마지막 곡 다음에는 첫 곡으로 돌아간다(반복).
 * - ⏮/⏭ 은 곡을 앞뒤로 옮기며 양 끝에서는 반대편으로 감쌉니다.
 * - ⏹ [stop]은 재생을 멈추고 위치를 0으로 되돌립니다.
 */
class DemoPlayer(
    val tracks: List<DemoTrack>,
    val tickMs: Long = DEFAULT_TICK_MS
) {
    init {
        require(tracks.isNotEmpty()) { "트랙이 최소 1곡 필요합니다." }
        require(tracks.all { it.durationMs > 0L }) { "트랙 길이는 0보다 커야 합니다." }
        require(tickMs > 0L) { "tickMs는 0보다 커야 합니다." }
    }

    var index: Int = 0
        private set

    var isPlaying: Boolean = true
        private set

    var positionMs: Long = 0L
        private set

    val count: Int get() = tracks.size
    val current: DemoTrack get() = tracks[index]
    val durationMs: Long get() = current.durationMs

    /** 현재 곡 진행률 0..1. */
    val progress: Float
        get() = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    val hasPrevious: Boolean get() = count > 1
    val hasNext: Boolean get() = count > 1

    /** 현재 곡 기준 offset번째 트랙(감싸기). -1 이전 곡, +1 다음 곡. */
    fun trackAt(offset: Int): DemoTrack = tracks[wrap(index + offset)]

    fun wrap(value: Int): Int = ((value % count) + count) % count

    fun togglePlayback() {
        isPlaying = !isPlaying
    }

    fun play() {
        isPlaying = true
    }

    fun pause() {
        isPlaying = false
    }

    fun next() {
        index = wrap(index + 1)
        positionMs = 0L
    }

    fun previous() {
        index = wrap(index - 1)
        positionMs = 0L
    }

    /** ⏹ 정지: 재생을 멈추고 위치를 처음으로 되돌린다. */
    fun stop() {
        isPlaying = false
        positionMs = 0L
    }

    /** 재생 중이면 위치를 [tickMs]만큼 진행시키고, 곡 끝을 넘기면 다음 곡으로 넘어간다. */
    fun tick(): TickOutcome {
        if (!isPlaying) return TickOutcome.IDLE
        var remaining = tickMs
        var ended = false
        while (remaining > 0L) {
            val left = durationMs - positionMs
            if (remaining < left) {
                positionMs += remaining
                remaining = 0L
            } else {
                remaining -= left
                index = wrap(index + 1)
                positionMs = 0L
                ended = true
            }
        }
        return if (ended) TickOutcome.TRACK_FINISHED else TickOutcome.ADVANCED
    }

    companion object {
        /** 시뮬레이션 진행 간격(2.5초). */
        const val DEFAULT_TICK_MS: Long = 2_500L
    }
}

/** 크리스마스 분위기 샘플 8곡(제목·아티스트·길이는 데모용 임의 값). */
fun sampleTracks(): List<DemoTrack> = listOf(
    DemoTrack(1, "Snowfall Avenue", "The Carol Cassettes", 20_000L),
    DemoTrack(2, "Mistletoe Radio", "Holly & The Bells", 22_500L),
    DemoTrack(3, "Candy Cane Waltz", "Cozy Chimney", 25_000L),
    DemoTrack(4, "Frosty Window", "Silver Bell Quartet", 20_000L),
    DemoTrack(5, "Silent Night Drive", "December Cassette", 27_500L),
    DemoTrack(6, "Jingle on 60Hz", "Pine Tree Trio", 22_500L),
    DemoTrack(7, "White Christmas Tape", "Midnight Sleigh", 25_000L),
    DemoTrack(8, "Last Snow of December", "Nana & The Carols", 22_500L)
)

/** 밀리초를 카세트 데크 표시용 문자열(mm:ss / h:mm:ss)로 바꾼다. */
fun formatDemoTime(milliseconds: Long): String = formatPocketTime(milliseconds)
