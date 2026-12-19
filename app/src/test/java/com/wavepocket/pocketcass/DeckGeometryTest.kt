package com.wavepocket.pocketcass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 프론트 로딩 데크 좌표([DeckGeometry]) 단위 테스트 — 드로잉·플라잉 오버레이·테스트가 같은 값을 쓴다. */
class DeckGeometryTest {

    @Test
    fun frontLoadingGeometry_horizontalWindowAndSlotFitHorizontalCassette() {
        // 보드·가로 유리창·하단 슬림 슬롯이 뷰 안에 들어온다 (v1.0.3: 가로로 눕힌 넓은 기기 판)
        for ((w, h) in listOf(300f to 438f, 800f to 1168f, 600f to 876f, 620f to 390f)) {
            val board = DeckGeometry.board(w, h)
            assertEquals(DeckGeometry.DECK_ASPECT, board.width / board.height, 0.0001f)
            assertTrue(board.left >= 0f && board.top >= 0f)
            assertTrue(board.right <= w + 0.01f && board.bottom <= h + 0.01f)

            val win = DeckGeometry.window(w, h)
            assertTrue(win.left > board.left && win.right < board.right)
            assertTrue(win.top > board.top && win.bottom < board.bottom)
            assertTrue("유리창은 가로 직사각형이어야 한다", win.width > win.height)

            // 카세트는 긴 변이 수평인 가로 자세로 앉고, 유리창 안에 다 들어온다
            val seated = DeckGeometry.cassetteRect(w, h, slide = 0f, scale = 1f)
            assertTrue("가로 카세트는 가로가 세로보다 길다", seated.width > seated.height)
            assertEquals(DeckGeometry.CASSETTE_ASPECT, seated.width / seated.height, 0.0001f)
            assertEquals(win.width * DeckGeometry.CASSETTE_WIDTH_FACTOR, seated.width, 0.01f)
            assertEquals(win.centerX, seated.centerX, 0.01f)
            assertEquals(win.centerY, seated.centerY, 0.01f)
            assertTrue(seated.left >= win.left && seated.right <= win.right)
            assertTrue(seated.top >= win.top && seated.bottom <= win.bottom)

            // 앞면 슬롯은 유리창 아래(몸체 하단 중앙)의 슬림 슬롯이다
            val slot = DeckGeometry.slot(w, h)
            assertEquals(DeckGeometry.SLOT_WIDTH, slot.width / board.width, 0.0001f)
            assertTrue(slot.top > win.bottom)
            assertTrue(slot.bottom <= board.bottom)
            assertTrue(slot.left >= board.left && slot.right <= board.right)
            assertEquals(board.centerX, slot.centerX, 0.01f)
            assertTrue("슬림 프론트 슬롯은 카세트 가로 폭보다 좁다", slot.width < seated.width)
            assertTrue(DeckGeometry.FLAP_OPEN_ANGLE_DEG in 25f..35f)
        }
    }

    @Test
    fun horizontalCassette_slidesDownAndScalesWithoutEverStandingPortrait() {
        val w = 600f
        val h = 876f
        val win = DeckGeometry.window(w, h)
        val seated = DeckGeometry.cassetteRect(w, h, slide = 0f, scale = 1f)

        // 돌출(프론트 슬롯 밖으로): 아래로 이동, 원근 배율만큼 커짐, 가로세로 비율 유지(회전 없음)
        val out = DeckGeometry.cassetteRect(
            w, h,
            slide = CassetteLoadTimeline.INSERT_SLIDE_START,
            scale = CassetteLoadTimeline.INSERT_SCALE_START
        )
        assertEquals(seated.centerX, out.centerX, 0.01f)
        assertTrue("슬롯 밖으로 돌출하면 아래로 내려온다", out.centerY > win.centerY + seated.height * 0.3f)
        assertTrue(out.width > seated.width && out.height > seated.height)
        assertEquals(out.width, seated.width * CassetteLoadTimeline.INSERT_SCALE_START, 0.01f)
        assertEquals(DeckGeometry.CASSETTE_ASPECT, out.width / out.height, 0.0001f)

        // 어떤 삽입·재삽입·곡 전환 프레임에서도 카세트는 항상 가로 자세(가로 > 세로)다
        val slides = listOf(0f, 0.05f, 0.155f, 0.16f, 0.17f, 0.42f)
        val scales = listOf(1f, 1.018f, 1.02f, 1.06f)
        for (slide in slides) {
            for (scale in scales) {
                val box = DeckGeometry.cassetteRect(w, h, slide, scale)
                assertTrue("slide=$slide scale=$scale 에서도 가로 자세", box.width > box.height)
                assertEquals(DeckGeometry.CASSETTE_ASPECT, box.width / box.height, 0.0001f)
            }
        }

        // 비행 오버레이 기준 캔버스(FLY_BASE)도 가로 자세
        assertTrue(DeckGeometry.FLY_BASE_WIDTH > DeckGeometry.FLY_BASE_HEIGHT)
        assertEquals(DeckGeometry.CASSETTE_ASPECT, DeckGeometry.FLY_BASE_WIDTH / DeckGeometry.FLY_BASE_HEIGHT, 0.0001f)

        // 유리창 사각형으로 바로 계산한 값과 일치(플라잉 오버레이 도착지)
        val viaWindow = DeckGeometry.cassetteRectInWindow(
            win.left, win.top, win.width, win.height,
            CassetteLoadTimeline.INSERT_SLIDE_START, CassetteLoadTimeline.INSERT_SCALE_START
        )
        assertEquals(out.left, viaWindow.left, 0.001f)
        assertEquals(out.top, viaWindow.top, 0.001f)
        assertEquals(out.width, viaWindow.width, 0.001f)
        assertEquals(out.height, viaWindow.height, 0.001f)
    }

    @Test
    fun everyLoadSequenceFrame_keepsDeckCassetteHorizontal() {
        val w = 600f
        val h = 876f
        for (mode in CassetteLoadMode.values()) {
            val total = CassetteLoadTimeline.totalMs(mode)
            var ms = 0
            while (ms <= total) {
                val f = CassetteLoadSequence.frameAt(mode, ms)
                val box = DeckGeometry.cassetteRect(w, h, f.cassetteSlide, f.cassetteScale)
                assertTrue("$mode ${ms}ms: 데크 안 카세트는 항상 가로 자세", box.width > box.height)
                assertEquals(DeckGeometry.CASSETTE_ASPECT, box.width / box.height, 0.0001f)
                ms += 10
            }
        }
    }

    @Test
    fun wideDeckPanel_isLandscapeAndCassetteFillsWindowOver90Percent() {
        // v1.0.3: 기기 몸체는 폭:높이 ≈ 1.6 의 가로로 눕힌 넓은 판
        assertTrue("데크 몸체는 가로 판(1.55~1.7)", DeckGeometry.DECK_ASPECT in 1.55f..1.7f)
        for ((w, h) in listOf(300f to 438f, 800f to 1168f, 600f to 876f, 620f to 390f)) {
            val board = DeckGeometry.board(w, h)
            val win = DeckGeometry.window(w, h)
            val seated = DeckGeometry.cassetteRect(w, h, slide = 0f, scale = 1f)

            // 유리창: 몸체 상단의 가로 창, 좌우 여백 약 5%, 높이는 몸체의 약 55%
            val leftMargin = (win.left - board.left) / board.width
            val rightMargin = (board.right - win.right) / board.width
            assertEquals(0.05f, leftMargin, 0.015f)
            assertEquals(0.05f, rightMargin, 0.015f)
            assertEquals(0.55f, win.height / board.height, 0.03f)
            assertTrue("유리창은 몸체 상단에 있다", win.top < board.top + board.height * 0.12f)

            // 카세트는 유리창 폭의 90% 이상(92~96%)으로 거의 가득 차고, 높이도 같은 비율로 찬다
            val widthFill = seated.width / win.width
            val heightFill = seated.height / win.height
            assertTrue("카세트 폭이 유리창 폭의 90% 이상이어야 한다 (실제 $widthFill)", widthFill >= 0.90f)
            assertTrue("카세트 폭은 유리창을 넘지 않는다 (실제 $widthFill)", widthFill <= 0.96f)
            assertTrue("카세트 높이도 유리창 높이의 90% 이상을 채운다 (실제 $heightFill)", heightFill >= 0.90f)
            assertTrue(heightFill <= 0.96f)
            // 사방 여백이 고르다 (좌우/상하 3% 내외)
            assertEquals(seated.left - win.left, win.right - seated.right, 0.01f)
            assertEquals(seated.top - win.top, win.bottom - seated.bottom, 0.01f)
            // 카세트는 유리창 안에 완전히 포함
            assertTrue(seated.left >= win.left && seated.right <= win.right)
            assertTrue(seated.top >= win.top && seated.bottom <= win.bottom)
        }
    }

    @Test
    fun labelRectStaysInsideCassetteBody_forAllSlideAndScaleSteps() {
        // 라벨(앨범 아트) 사각형은 카세트 몸통 사각형 안(경계 포함)에 완전히 포함돼야 한다 — 어떤 slide/scale/프레임에서도.
        val w = 600f
        val h = 876f
        val slides = listOf(0f, 0.05f, 0.155f, 0.16f, 0.17f, 0.42f)
        val scales = listOf(1f, 1.018f, 1.02f, 1.06f)
        fun assertLabelInside(box: DeckGeometry.Box, tag: String) {
            val label = DeckGeometry.labelRect(box)
            assertTrue("$tag: 라벨 왼쪽이 몸통 밖", label.left >= box.left - 0.001f)
            assertTrue("$tag: 라벨 오른쪽이 몸통 밖", label.right <= box.right + 0.001f)
            assertTrue("$tag: 라벨 위가 몸통 밖", label.top >= box.top - 0.001f)
            assertTrue("$tag: 라벨 아래가 몸통 밖", label.bottom <= box.bottom + 0.001f)
            assertTrue("$tag: 라벨 폭이 몸통 폭을 넘음", label.width <= box.width + 0.001f)
            assertTrue("$tag: 라벨 높이가 몸통 높이를 넘음", label.height <= box.height + 0.001f)
        }
        for (slide in slides) {
            for (scale in scales) {
                assertLabelInside(DeckGeometry.cassetteRect(w, h, slide, scale), "slide=$slide scale=$scale")
            }
        }
        for (mode in CassetteLoadMode.values()) {
            val total = CassetteLoadTimeline.totalMs(mode)
            var ms = 0
            while (ms <= total) {
                val f = CassetteLoadSequence.frameAt(mode, ms)
                assertLabelInside(DeckGeometry.cassetteRect(w, h, f.cassetteSlide, f.cassetteScale), "$mode ${ms}ms")
                ms += 10
            }
        }
        // 비행 오버레이 기준 캔버스에서도 라벨은 몸통 안
        assertLabelInside(DeckGeometry.Box(0f, 0f, DeckGeometry.FLY_BASE_WIDTH, DeckGeometry.FLY_BASE_HEIGHT), "flyBase")
    }

    @Test
    fun roundedBodyClip_andInnerElementsStayInsideBody() {
        val w = 600f
        val h = 876f
        val body = DeckGeometry.cassetteRect(w, h, slide = 0f, scale = 1f)
        val ch = body.height
        val cw = body.width

        // 라벨은 몸통과 같은 둥근 모서리 클립을 쓰고, 라운드는 유효한 범위(>0, <= 짧은 변/2)
        assertEquals(DeckGeometry.cassetteCornerRadius(ch), DeckGeometry.labelCornerRadius(ch), 0.0001f)
        val radius = DeckGeometry.cassetteCornerRadius(ch)
        assertTrue(radius > 0f && radius <= ch / 2f)
        assertTrue("라운드는 카세트 높이의 5% 수준", radius / ch in 0.03f..0.08f)

        // 앨범 아트 라벨은 카세트 앞면 전체(몸통 사각형과 경계 포함 일치) — 몸통 밖으로 나가지 않는다.
        val label = DeckGeometry.labelRect(body)
        assertEquals(body.left, label.left, 0.0001f)
        assertEquals(body.top, label.top, 0.0001f)
        assertEquals(body.right, label.right, 0.0001f)
        assertEquals(body.bottom, label.bottom, 0.0001f)
        // 라운드 잘림이 있는 모서리 구간(모서리 반지름 안쪽)이 실제로 존재한다 = 몸통·라벨이 둥근 형상으로 잘린다
        assertTrue(radius < minOf(cw, ch) / 2f)

        // v1.0.4 투명 셸: 유령 격자·테이프 헤드 창은 몸통 가로 가운데, 나사·둥근 구멍·캡스턴 롤러는 몸통 안에 들어온다
        val grid = DeckGeometry.ghostGridRect(body)
        assertTrue(grid.left >= body.left && grid.right <= body.right)
        assertTrue(grid.top >= body.top && grid.bottom <= body.bottom)
        assertTrue("유령 라벨 격자는 몸통 가로 가운데", kotlin.math.abs(grid.centerX - body.centerX) < 0.01f)

        val head = DeckGeometry.headWindowRect(body)
        assertTrue(head.left >= body.left && head.right <= body.right)
        assertTrue(head.top >= body.top && head.bottom <= body.bottom)
        assertEquals(body.centerX, head.centerX, 0.01f)
        assertEquals(0.128f, head.width / cw, 0.0001f)

        val screwR = ch * DeckGeometry.SHELL_SCREW_RADIUS_FACTOR
        val screws = DeckGeometry.shellScrewCenters(body)
        assertEquals(4, screws.size)
        for ((sx, sy) in screws) {
            assertTrue(sx - screwR >= body.left && sx + screwR <= body.right)
            assertTrue(sy - screwR >= body.top && sy + screwR <= body.bottom)
        }

        val holeRx = cw * DeckGeometry.BOTTOM_HOLE_RADIUS_X_FACTOR
        val holeRy = ch * DeckGeometry.BOTTOM_HOLE_RADIUS_Y_FACTOR
        val holes = DeckGeometry.bottomHoleCenters(body)
        assertEquals(4, holes.size)
        for ((hx, hy) in holes) {
            assertTrue(hx - holeRx >= body.left && hx + holeRx <= body.right)
            assertTrue(hy - holeRy >= body.top && hy + holeRy <= body.bottom)
        }

        val capR = ch * DeckGeometry.CAPSTAN_RADIUS_FACTOR
        for (fx in listOf(DeckGeometry.CAPSTAN_CENTER_X_FRACTION, 1f - DeckGeometry.CAPSTAN_CENTER_X_FRACTION)) {
            val ccx = body.left + cw * fx
            val ccy = body.top + ch * DeckGeometry.CAPSTAN_CENTER_Y_FRACTION
            assertTrue(ccx - capR >= body.left && ccx + capR <= body.right)
            assertTrue(ccy - capR >= body.top && ccy + capR <= body.bottom)
        }
    }

    @Test
    fun albumArtRectFillsWindow_over85Percent_notTrappedInSmallLabel() {
        // v1.0.4: 앨범 아트는 유리창을 거의 가득 채우는 큰 그림 — 유리창 폭·높이·면적의 85% 이상.
        for ((w, h) in listOf(300f to 438f, 800f to 1168f, 600f to 876f, 620f to 390f)) {
            val win = DeckGeometry.window(w, h)
            val seated = DeckGeometry.cassetteRect(w, h, slide = 0f, scale = 1f)
            val art = DeckGeometry.albumArtRect(seated)
            val widthFill = art.width / win.width
            val heightFill = art.height / win.height
            val areaFill = (art.width * art.height) / (win.width * win.height)
            assertTrue("앨범 아트 폭이 유리창 폭의 85% 이상이어야 한다 (실제 $widthFill)", widthFill >= 0.85f)
            assertTrue("앨범 아트 높이가 유리창 높이의 85% 이상이어야 한다 (실제 $heightFill)", heightFill >= 0.85f)
            assertTrue("앨범 아트 면적이 유리창 면적의 85% 이상이어야 한다 (실제 $areaFill)", areaFill >= 0.85f)
            // 작은 라벨 박스에 갇히지 않았다 — 아트 렉트가 카세트 몸통 전체(경계 포함)이고 유리창 안에 들어온다
            assertEquals(seated.left, art.left, 0.0001f)
            assertEquals(seated.top, art.top, 0.0001f)
            assertEquals(seated.right, art.right, 0.0001f)
            assertEquals(seated.bottom, art.bottom, 0.0001f)
            assertTrue(art.left >= win.left && art.right <= win.right)
            assertTrue(art.top >= win.top && art.bottom <= win.bottom)
        }
    }

    @Test
    fun transparentShell_fillAlphaIsLow_andOnlyWhiteLinesDefineShell() {
        // v1.0.4: 카세트 셀 자체 채움 알파는 매우 낮다(투명) — 앨범 아트가 그대로 비쳐 보인다.
        assertTrue(
            "셸 채움 알파는 0보다 크고 0.12 이하로 낮아야 한다 (실제 ${DeckGeometry.SHELL_FILL_ALPHA})",
            DeckGeometry.SHELL_FILL_ALPHA > 0f && DeckGeometry.SHELL_FILL_ALPHA <= 0.12f
        )
        // 안개 유리 시트도 옅어야 한다(앨범 아트를 가리지 않을 만큼)
        assertTrue(DeckGeometry.GLASS_SHEET_ALPHA_TOP in (DeckGeometry.SHELL_FILL_ALPHA + 0.01f)..0.25f)
        assertTrue(DeckGeometry.GLASS_SHEET_ALPHA_BOTTOM in DeckGeometry.SHELL_FILL_ALPHA..0.25f)
        // 셸은 반투명 흰 선으로만 두드러진다 — 선 알파가 채움 알파보다 훨씬 높다
        assertTrue(
            "셸 선 알파(0.25~0.75)가 채움 알파보다 커야 한다",
            DeckGeometry.SHELL_LINE_ALPHA in 0.25f..0.75f && DeckGeometry.SHELL_LINE_ALPHA > DeckGeometry.SHELL_FILL_ALPHA * 4f
        )
        // 비대칭 릴: 큰 릴(왼쪽)과 작은 릴(오른쪽) — 시작(0)에는 왼쪽이 크고, 끝(1)에는 오른쪽이 크다
        val body = DeckGeometry.cassetteRect(600f, 876f, slide = 0f, scale = 1f)
        val ch = body.height
        assertTrue(DeckGeometry.REEL_BIG_PACK_MAX_FACTOR >= DeckGeometry.REEL_PACK_MIN_FACTOR * 2f)
        val (bigX, bigY) = DeckGeometry.reelBigCenter(body)
        val (smallX, smallY) = DeckGeometry.reelSmallCenter(body)
        assertTrue("큰 릴은 왼쪽, 작은 릴은 오른쪽", bigX < smallX)
        assertEquals(bigY, smallY, 0.0001f)
        assertTrue("진행률 0에서 큰 릴이 작은 릴보다 훨씬 크다", DeckGeometry.bigReelRadius(ch, 0f) > DeckGeometry.smallReelRadius(ch, 0f) * 2f)
        assertTrue("진행률 1에서 작은 릴이 큰 릴보다 훨씬 크다", DeckGeometry.smallReelRadius(ch, 1f) > DeckGeometry.bigReelRadius(ch, 1f) * 2f)
        // 어떤 진행률에서도 두 릴(투명 커버 포함)은 몸통 안에 들어온다
        val hubR = ch * DeckGeometry.REEL_HUB_RADIUS_FACTOR
        for (p in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val packR = maxOf(DeckGeometry.bigReelRadius(ch, p), DeckGeometry.smallReelRadius(ch, p))
            val r = DeckGeometry.reelCoverRadius(packR, hubR)
            for ((cx, cy) in listOf(DeckGeometry.reelBigCenter(body), DeckGeometry.reelSmallCenter(body))) {
                assertTrue("진행률 $p: 릴 커버가 몸통 밖으로 나감", cx - r >= body.left && cx + r <= body.right && cy - r >= body.top && cy + r <= body.bottom)
            }
        }
    }
}
