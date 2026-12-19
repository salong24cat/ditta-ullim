package com.wavepocket.pocketcass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 3단 케이스 스택 좌표·드래그 판정 단위 테스트. */
class CaseStackGeometryTest {

    @Test
    fun slots_areStackedTopToBottomWithoutOverlap() {
        val g = CaseStackGeometry
        assertTrue("이전 곡 칸은 스택 위쪽에 있어야 한다", g.PREV_TOP >= 0f)
        assertTrue("이전 곡 칸이 현재 곡 칸과 겹치면 안 된다", g.prevBottom() < g.CUR_TOP)
        assertTrue("현재 곡 칸이 다음 곡 칸과 겹치면 안 된다", g.curBottom() < g.NEXT_TOP)
        assertTrue("다음 곡 칸은 스택 안에 들어와야 한다", g.nextBottom() <= 1f)
        assertTrue("현재 곡 칸이 가장 커야 정면 펼침으로 보인다", g.CUR_HEIGHT > g.PREV_HEIGHT && g.CUR_HEIGHT > g.NEXT_HEIGHT)
    }

    @Test
    fun stackSize_keepsCaseAspectAndFitsWithinBounds() {
        val wide = CaseStackGeometry.stackSize(maxWidth = 300f, maxHeight = 1000f)
        assertEquals(300f, wide.width, 0.01f)
        assertEquals(300f / CaseStackGeometry.CASE_ASPECT, wide.height, 0.01f)
        assertEquals(CaseStackGeometry.CASE_ASPECT, wide.width / wide.height, 0.0001f)

        val tall = CaseStackGeometry.stackSize(maxWidth = 1000f, maxHeight = 400f)
        assertEquals(400f, tall.height, 0.01f)
        assertEquals(400f * CaseStackGeometry.CASE_ASPECT, tall.width, 0.01f)
        assertTrue(tall.width <= 1000f && tall.height <= 400f)
    }

    @Test
    fun dragIntent_usesThresholdAndDirection() {
        val threshold = 36f
        assertEquals(CaseStackGeometry.DragIntent.NONE, CaseStackGeometry.dragIntent(0f, threshold))
        assertEquals(CaseStackGeometry.DragIntent.NONE, CaseStackGeometry.dragIntent(36f, threshold))
        assertEquals(CaseStackGeometry.DragIntent.NONE, CaseStackGeometry.dragIntent(-36f, threshold))
        assertEquals(CaseStackGeometry.DragIntent.PREVIOUS, CaseStackGeometry.dragIntent(40f, threshold))
        assertEquals(CaseStackGeometry.DragIntent.NEXT, CaseStackGeometry.dragIntent(-40f, threshold))
    }
}
