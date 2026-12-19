package com.wavepocket.pocketcass

/**
 * 3단 입체 카세트 케이스 스택(위: 이전 곡, 가운데: 현재 곡, 아래: 다음 곡)의 좌표 계산.
 * 값은 모두 스택 높이에 대한 비율이며, Canvas 드로잉과 단위 테스트가 같은 값을 함께 씁니다.
 */
internal object CaseStackGeometry {
    /** 케이스 컬렉션 한 칸의 세로:가로 비율(가로 = 세로 * 0.70). */
    const val CASE_ASPECT = 0.70f

    const val PREV_TOP = 0.010f
    const val PREV_HEIGHT = 0.200f
    const val CUR_TOP = 0.280f
    const val CUR_HEIGHT = 0.450f
    const val NEXT_TOP = 0.765f
    const val NEXT_HEIGHT = 0.230f

    /** 세로 스와이프로 곡을 넘기는 최소 이동 거리(36dp)를 px로 받는다. */
    enum class DragIntent { NONE, PREVIOUS, NEXT }

    data class StackSize(val width: Float, val height: Float)

    /** 주어진 최대 폭·높이 안에 들어가는 스택 크기(px). */
    fun stackSize(maxWidth: Float, maxHeight: Float): StackSize {
        val h = minOf(maxHeight, maxWidth / CASE_ASPECT)
        return StackSize(h * CASE_ASPECT, h)
    }

    fun prevTop() = PREV_TOP
    fun curTop() = CUR_TOP
    fun nextTop() = NEXT_TOP

    fun prevBottom() = PREV_TOP + PREV_HEIGHT
    fun curBottom() = CUR_TOP + CUR_HEIGHT
    fun nextBottom() = NEXT_TOP + NEXT_HEIGHT

    /**
     * 세로 드래그 누적 거리(px)의 결과.
     * 아래로 끌면(양수) 이전 곡, 위로 끌면(음수) 다음 곡.
     */
    fun dragIntent(totalDragPx: Float, thresholdPx: Float): DragIntent = when {
        totalDragPx > thresholdPx -> DragIntent.PREVIOUS
        totalDragPx < -thresholdPx -> DragIntent.NEXT
        else -> DragIntent.NONE
    }
}
