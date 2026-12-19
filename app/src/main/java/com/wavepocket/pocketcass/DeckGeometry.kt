package com.wavepocket.pocketcass

import kotlin.math.min

/**
 * 카세트 데크(Canvas) 안의 몸체·유리창·프론트 슬롯·카세트 안착 위치 비율.
 * CassetteDeckView의 드로잉과, 스택에서 데크 슬롯으로 날아가는 카세트 오버레이([FlyingCassetteOverlay]),
 * 그리고 단위 테스트가 같은 값을 함께 씁니다.
 *
 * v1.0.3: 세로로 서 있던 기기(데크 판)를 **가로로 눕힌 넓은 판(폭:높이 ≈ 1.6)** 으로 바꿨습니다.
 * - 유리창은 몸체 상단에 가로로 넓게(좌우 여백 5%, 높이는 몸체의 55%).
 * - 카세트는 유리창 거의 가득(여백 3%) 차고, 비율은 유리창 비율에 맞춘 [CASSETTE_ASPECT].
 * - 프론트 로딩 슬롯/플랩은 몸체 하단 중앙의 슬림 슬롯으로 옮겼습니다(삽입 타임라인·연출은 그대로).
 *
 * v1.0.4: 카세트를 **투명 셸**로 바꿨습니다.
 * - 앨범 아트([albumArtRect])가 유리창을 거의 가득 채우는 큰 그림이 됩니다(작은 라벨 박스에 갇히지 않음).
 * - 그 위에 반투명 유리 시트([GLASS_SHEET_ALPHA_TOP]/[GLASS_SHEET_ALPHA_BOTTOM])와
 *   거의 투명한 카세트 셀([SHELL_FILL_ALPHA] — 알파 매우 낮음)이 얹히고, 셸은 흰 선(림·나사·리브·구멍)으로만 보입니다.
 * - 릴은 큰 릴(왼쪽)·작은 릴(오른쪽)의 비대칭 두 개([REEL_BIG_PACK_MAX_FACTOR]/[REEL_PACK_MIN_FACTOR]).
 */
internal object DeckGeometry {
    /** 데크 패널(기기 몸체)의 가로:세로 비율. 목업 620x390 ≈ 1.6. */
    const val DECK_ASPECT = 1.60f
    /** 뷰 가장자리 여백 비율. */
    const val PAD_FRACTION = 0.014f

    /** 몸체 모서리 라운드 (보드 폭 대비). 목업 30/620. */
    const val BODY_CORNER_RADIUS_FACTOR = 0.0484f
    /** 몸체 안쪽 얇은 홈: inset 과 라운드 (보드 폭 대비). 목업 7/620 · 25/620. */
    const val BODY_GROOVE_INSET_FACTOR = 0.0113f
    const val BODY_GROOVE_RADIUS_FACTOR = 0.0403f
    /** 모서리 나사 4개: 위치(보드 폭/높이 대비)와 반지름(보드 폭 대비). 목업 (22,22) r6 / 620x372. */
    const val SCREW_X_FRACTION = 0.0355f
    const val SCREW_Y_FRACTION = 0.0591f
    const val SCREW_RADIUS_FACTOR = 0.0097f

    /** 가로 유리창 — 몸체 상단, 좌우 여백 5%, 높이는 몸체의 55%. */
    const val WINDOW_LEFT = 0.050f
    const val WINDOW_TOP = 0.070f
    const val WINDOW_WIDTH = 0.900f
    const val WINDOW_HEIGHT = 0.550f
    /** 유리창 모서리 라운드·베젤 두께 (보드 폭 대비). 목업 10/620 · 6/620. */
    const val WINDOW_RADIUS_FACTOR = 0.0161f
    const val WINDOW_BEZEL_FACTOR = 0.0097f

    /** 유리창 폭에 대한 카세트 가로(긴 변) 길이 — 유리창 거의 가득(좌우 여백 3%). */
    const val CASSETTE_WIDTH_FACTOR = 0.94f
    /** 카세트 가로:세로 비율 — 유리창 비율에 맞춘 가로 카세트(≈2.62). */
    const val CASSETTE_ASPECT = (WINDOW_WIDTH * DECK_ASPECT) / WINDOW_HEIGHT

    /** 카세트 몸통(앞면) 라운드 — 몸통을 클립하는 라운드와 앨범 아트가 같은 모양을 쓴다. */
    const val CASSETTE_CORNER_RADIUS_FACTOR = 0.050f

    // ------------------------------------------------------------ v1.0.4 투명 셸
    /** 앨범 아트(큰 그림) 영역 — 카세트 몸통 전체(경계 포함). 유리창 폭·면적의 85% 이상을 채운다. */
    const val ALBUM_ART_LEFT_FRACTION = 0.0f
    const val ALBUM_ART_TOP_FRACTION = 0.0f
    const val ALBUM_ART_RIGHT_FRACTION = 1.0f
    const val ALBUM_ART_BOTTOM_FRACTION = 1.0f

    /** 카세트 셀 자체 채움 알파 — 거의 투명(앨범 아트가 그대로 비쳐 보인다). */
    const val SHELL_FILL_ALPHA = 0.05f
    /** 앨범 아트 위에 살짝 깔리는 반투명 유리(안개) 시트 알파 — 위/아래. */
    const val GLASS_SHEET_ALPHA_TOP = 0.15f
    const val GLASS_SHEET_ALPHA_BOTTOM = 0.09f
    /** 셸 테두리·나사·리브·구멍을 그리는 반투명 흰 선의 기준 알파. */
    const val SHELL_LINE_ALPHA = 0.50f

    /** 셸 안쪽 림(두 번째 테두리) inset — 카세트 폭/높이 대비. */
    const val SHELL_RIM_INSET_X_FACTOR = 0.010f
    const val SHELL_RIM_INSET_Y_FACTOR = 0.022f

    /** 모서리 나사 4개 — 카세트 모서리 안쪽. 반지름은 카세트 높이 대비. */
    const val SHELL_SCREW_X_FRACTION = 0.034f
    const val SHELL_SCREW_Y_FRACTION = 0.082f
    const val SHELL_SCREW_RADIUS_FACTOR = 0.024f

    /** 윗변 슬롯(검은 반달 홈) 2개 — 가운데 기준 좌우 대칭. */
    const val SHELL_TOP_SLOT_CENTER_X_FRACTION = 0.118f
    const val SHELL_TOP_SLOT_WIDTH_FACTOR = 0.058f
    const val SHELL_TOP_SLOT_HEIGHT_FACTOR = 0.020f
    const val SHELL_TOP_SLOT_Y_FRACTION = 0.014f

    /** 좌우 가장자리 가로 리브(그립 홈) — 가장자리 띠에 가로줄 반복. */
    const val SHELL_RIB_BAND_WIDTH_FACTOR = 0.026f
    const val SHELL_RIB_TOP_FRACTION = 0.335f
    const val SHELL_RIB_BOTTOM_FRACTION = 0.625f
    const val SHELL_RIB_COUNT = 14

    /** 셸 가로 구분선 2줄(라벨 밴드 경계) — 카세트 위에서부터의 세로 위치. */
    const val SHELL_RAIL_TOP_Y_FRACTION = 0.282f
    const val SHELL_RAIL_BOTTOM_Y_FRACTION = 0.560f

    /** 가운데 유령 라벨 격자('PocketCass' 음각) — 카세트 폭/높이 대비. */
    const val GHOST_GRID_LEFT_FRACTION = 0.408f
    const val GHOST_GRID_TOP_FRACTION = 0.355f
    const val GHOST_GRID_WIDTH_FRACTION = 0.184f
    const val GHOST_GRID_HEIGHT_FRACTION = 0.188f
    const val GHOST_GRID_COLS = 4
    const val GHOST_GRID_ROWS = 2

    /** 릴 두 개 — 비대칭(큰 릴 왼쪽 · 작은 릴 오른쪽). 중심은 카세트 폭/높이 대비, 반지름은 높이 대비. */
    const val REEL_BIG_CENTER_X_FRACTION = 0.270f
    const val REEL_SMALL_CENTER_X_FRACTION = 0.715f
    const val REEL_CENTER_Y_FRACTION = 0.470f
    /** 테이프가 가득 찼을 때(진행률 0)의 큰 릴 반지름 — 작은 릴보다 훨씬 큰 비대칭. */
    const val REEL_BIG_PACK_MAX_FACTOR = 0.272f
    /** 테이프가 거의 다 풀렸을 때(진행률 1)의 작은 릴 반지름. */
    const val REEL_PACK_MIN_FACTOR = 0.100f
    /** 흰 꽃 허브(검은 톱니) 반지름 — 두 릴이 같은 크기. */
    const val REEL_HUB_RADIUS_FACTOR = 0.062f

    /** 하단 밴드 — 레일·리벳·캡스턴 롤러·둥근 구멍·노치·테이프 헤드 창. */
    const val BOTTOM_BAND_TOP_FRACTION = 0.845f
    /** 밝은 레일 위의 작은 리벳(흰 점) 가로 위치들. */
    val SHELL_RIVET_X_FRACTIONS = floatArrayOf(0.112f, 0.190f, 0.300f, 0.700f, 0.810f, 0.888f)

    /** 캡스턴 롤러 2개 — 하단 좌우의 흰 원통. 위치는 카세트 폭/높이 대비, 반지름은 높이 대비. */
    const val CAPSTAN_CENTER_X_FRACTION = 0.075f
    const val CAPSTAN_CENTER_Y_FRACTION = 0.918f
    const val CAPSTAN_RADIUS_FACTOR = 0.058f

    /** 둥근 구멍 4개 — 좌우 대칭(캡스턴 안쪽). 반지름은 폭/높이 대비. */
    val BOTTOM_HOLE_X_FRACTIONS = floatArrayOf(0.215f, 0.315f, 0.685f, 0.785f)
    const val BOTTOM_HOLE_Y_FRACTION = 0.922f
    const val BOTTOM_HOLE_RADIUS_X_FACTOR = 0.011f
    const val BOTTOM_HOLE_RADIUS_Y_FACTOR = 0.030f

    /** 작은 네모 노치 2개 — 헤드 창 양옆. */
    const val BOTTOM_NOTCH_LEFT_X_FRACTION = 0.374f
    const val BOTTOM_NOTCH_Y_FRACTION = 0.892f
    const val BOTTOM_NOTCH_WIDTH_FACTOR = 0.022f
    const val BOTTOM_NOTCH_HEIGHT_FACTOR = 0.056f

    /** 테이프 헤드 창 — 하단 중앙의 검은 둥근 사각 창(안에 은색 바 2줄). */
    const val HEAD_WINDOW_LEFT_FRACTION = 0.436f
    const val HEAD_WINDOW_TOP_FRACTION = 0.902f
    const val HEAD_WINDOW_WIDTH_FRACTION = 0.128f
    const val HEAD_WINDOW_BOTTOM_FRACTION = 0.986f
    /** 헤드 창 바로 위 작은 원형 캡. */
    const val HEAD_CAP_X_FRACTION = 0.500f
    const val HEAD_CAP_Y_FRACTION = 0.878f
    const val HEAD_CAP_RADIUS_FACTOR = 0.017f

    /** 곡명 — 셸 아래쪽 가운데, 수제 필기체(커시브). 크기·최대 폭은 카세트 높이/폭 대비. */
    const val TITLE_Y_FRACTION = 0.682f
    const val TITLE_SIZE_FACTOR = 0.092f
    const val TITLE_MAX_WIDTH_FACTOR = 0.640f

    /** 앞면 가로 슬롯/플랩 — 몸체 하단 중앙의 슬림 슬롯(목업 하단 바 위치). */
    const val SLOT_LEFT = 0.300f
    const val SLOT_WIDTH = 0.400f
    const val SLOT_TOP = 0.898f
    const val SLOT_HEIGHT = 0.048f

    /** 플랩이 완전히 열렸을 때 아래쪽 힌지 기준으로 바깥으로 젖혀지는 각도(rotateX, 도). */
    const val FLAP_OPEN_ANGLE_DEG = 32f

    /** 날아가는 카세트 오버레이의 기준 캔버스 크기(px 단위) — 가로 카세트. */
    const val FLY_BASE_WIDTH = 720f
    const val FLY_BASE_HEIGHT = FLY_BASE_WIDTH / CASSETTE_ASPECT

    /** 몸체 하단 브랜드 글자·부제·통풍 슬릿·원형 홈 (보드 비율). 목업 하단 몸체부. */
    const val WORDMARK_Y_FRACTION = 0.694f
    const val WORDMARK_SIZE_FACTOR = 0.0258f
    const val SUBTITLE_Y_FRACTION = 0.758f
    const val SUBTITLE_SIZE_FACTOR = 0.0165f
    const val VENT_Y_FRACTION = 0.839f
    const val VENT_FIRST_X_FRACTION = 0.340f
    const val VENT_PITCH_FRACTION = 0.0484f
    const val VENT_COUNT = 7
    const val VENT_WIDTH_FACTOR = 0.0258f
    const val VENT_HEIGHT_FRACTION = 0.0215f
    const val RECESS_X_FRACTION = 0.935f
    const val RECESS_Y_FRACTION = 0.919f
    const val RECESS_RADIUS_FACTOR = 0.0194f

    /** 오른쪽 가장자리 중단의 초록 재생 LED. 목업 (602,186) r6 / 620x372. */
    const val LED_X_FRACTION = 0.971f
    const val LED_Y_FRACTION = 0.500f
    const val LED_RADIUS_FACTOR = 0.0097f

    /** 좌상단 기준 사각형. */
    data class Box(val left: Float, val top: Float, val width: Float, val height: Float) {
        val right: Float get() = left + width
        val bottom: Float get() = top + height
        val centerX: Float get() = left + width / 2f
        val centerY: Float get() = top + height / 2f
    }

    /** 뷰 크기 안에서 플레이어 보드가 차지하는 사각형. */
    fun board(viewWidth: Float, viewHeight: Float): Box {
        val pad = viewWidth * PAD_FRACTION
        val boardW = min(viewWidth - pad * 2f, (viewHeight - pad * 2f) * DECK_ASPECT)
        val boardH = boardW / DECK_ASPECT
        return Box((viewWidth - boardW) / 2f, (viewHeight - boardH) / 2f, boardW, boardH)
    }

    /** 보드 안 가로 유리창의 사각형. */
    fun window(viewWidth: Float, viewHeight: Float): Box {
        val b = board(viewWidth, viewHeight)
        return Box(
            left = b.left + b.width * WINDOW_LEFT,
            top = b.top + b.height * WINDOW_TOP,
            width = b.width * WINDOW_WIDTH,
            height = b.height * WINDOW_HEIGHT
        )
    }

    /** 보드 안 앞면 가로 슬롯의 사각형. */
    fun slot(viewWidth: Float, viewHeight: Float): Box {
        val b = board(viewWidth, viewHeight)
        return Box(
            left = b.left + b.width * SLOT_LEFT,
            top = b.top + b.height * SLOT_TOP,
            width = b.width * SLOT_WIDTH,
            height = b.height * SLOT_HEIGHT
        )
    }

    /** 안착한 가로 카세트의 폭(긴 변, 유리창 폭 * 0.94). 세로보다 항상 길다. */
    fun seatedCassetteWidth(viewWidth: Float, viewHeight: Float): Float =
        window(viewWidth, viewHeight).width * CASSETTE_WIDTH_FACTOR

    /** 안착한 가로 카세트의 높이(짧은 변 = 폭 / CASSETTE_ASPECT). */
    fun seatedCassetteHeight(viewWidth: Float, viewHeight: Float): Float =
        seatedCassetteWidth(viewWidth, viewHeight) / CASSETTE_ASPECT

    /**
     * 슬라이드 [slide](카세트 높이 대비, 양수 = 슬롯 밖으로 아래로 돌출)와 배율 [scale]을 적용한
     * 가로 카세트의 화면 사각형. 카세트는 긴 변이 수평인 자세 그대로 수직 이동만 한다(회전 없음).
     */
    fun cassetteRect(viewWidth: Float, viewHeight: Float, slide: Float, scale: Float): Box {
        val w = window(viewWidth, viewHeight)
        return cassetteRectInWindow(w.left, w.top, w.width, w.height, slide, scale)
    }

    /** 유리창의 화면 사각형(px)으로부터 바로 계산하는 [cassetteRect]. */
    fun cassetteRectInWindow(
        windowLeft: Float,
        windowTop: Float,
        windowWidth: Float,
        windowHeight: Float,
        slide: Float,
        scale: Float
    ): Box {
        val cassetteW = windowWidth * CASSETTE_WIDTH_FACTOR * scale
        val cassetteH = cassetteW / CASSETTE_ASPECT
        val cx = windowLeft + windowWidth / 2f
        val cy = windowTop + windowHeight / 2f + slide * cassetteH
        return Box(cx - cassetteW / 2f, cy - cassetteH / 2f, cassetteW, cassetteH)
    }

    /** 카세트 몸통(그리고 앨범 아트)의 둥근 모서리 반지름(px). 클립과 라벨이 같은 값을 쓴다. */
    fun cassetteCornerRadius(ch: Float): Float = ch * CASSETTE_CORNER_RADIUS_FACTOR

    /** 앨범 아트(큰 그림) 사각형 — 카세트 몸통 전체(경계 포함). 유리창 폭·면적의 85% 이상을 채운다. */
    fun albumArtRect(cassette: Box): Box = Box(
        left = cassette.left + cassette.width * ALBUM_ART_LEFT_FRACTION,
        top = cassette.top + cassette.height * ALBUM_ART_TOP_FRACTION,
        width = cassette.width * (ALBUM_ART_RIGHT_FRACTION - ALBUM_ART_LEFT_FRACTION),
        height = cassette.height * (ALBUM_ART_BOTTOM_FRACTION - ALBUM_ART_TOP_FRACTION)
    )

    /** v1.0.3 이름 유지 — 앨범 아트 영역([albumArtRect])과 같은 사각형. 몸통 안(경계 포함)에 완전히 포함된다. */
    fun labelRect(cassette: Box): Box = albumArtRect(cassette)

    /** 앨범 아트의 둥근 모서리 반지름(px) — 몸통 클립과 같은 라운드. */
    fun labelCornerRadius(ch: Float): Float = cassetteCornerRadius(ch)

    /** 가운데 유령 라벨 격자(‘PocketCass’ 음각) 사각형. */
    fun ghostGridRect(cassette: Box): Box = Box(
        left = cassette.left + cassette.width * GHOST_GRID_LEFT_FRACTION,
        top = cassette.top + cassette.height * GHOST_GRID_TOP_FRACTION,
        width = cassette.width * GHOST_GRID_WIDTH_FRACTION,
        height = cassette.height * GHOST_GRID_HEIGHT_FRACTION
    )

    /** 하단 중앙 테이프 헤드 창 사각형. */
    fun headWindowRect(cassette: Box): Box = Box(
        left = cassette.left + cassette.width * HEAD_WINDOW_LEFT_FRACTION,
        top = cassette.top + cassette.height * HEAD_WINDOW_TOP_FRACTION,
        width = cassette.width * HEAD_WINDOW_WIDTH_FRACTION,
        height = cassette.height * (HEAD_WINDOW_BOTTOM_FRACTION - HEAD_WINDOW_TOP_FRACTION)
    )

    /** 모서리 나사 4개의 중심 (좌상 · 우상 · 좌하 · 우하). */
    fun shellScrewCenters(cassette: Box): List<Pair<Float, Float>> = listOf(
        cassette.left + cassette.width * SHELL_SCREW_X_FRACTION to cassette.top + cassette.height * SHELL_SCREW_Y_FRACTION,
        cassette.left + cassette.width * (1f - SHELL_SCREW_X_FRACTION) to cassette.top + cassette.height * SHELL_SCREW_Y_FRACTION,
        cassette.left + cassette.width * SHELL_SCREW_X_FRACTION to cassette.top + cassette.height * (1f - SHELL_SCREW_Y_FRACTION),
        cassette.left + cassette.width * (1f - SHELL_SCREW_X_FRACTION) to cassette.top + cassette.height * (1f - SHELL_SCREW_Y_FRACTION)
    )

    /** 둥근 구멍 4개의 중심 (좌 2 · 우 2). */
    fun bottomHoleCenters(cassette: Box): List<Pair<Float, Float>> =
        BOTTOM_HOLE_X_FRACTIONS.map { fx ->
            (cassette.left + cassette.width * fx) to (cassette.top + cassette.height * BOTTOM_HOLE_Y_FRACTION)
        }

    /** 큰 릴(왼쪽)의 중심. */
    fun reelBigCenter(cassette: Box): Pair<Float, Float> =
        (cassette.left + cassette.width * REEL_BIG_CENTER_X_FRACTION) to (cassette.top + cassette.height * REEL_CENTER_Y_FRACTION)

    /** 작은 릴(오른쪽)의 중심. */
    fun reelSmallCenter(cassette: Box): Pair<Float, Float> =
        (cassette.left + cassette.width * REEL_SMALL_CENTER_X_FRACTION) to (cassette.top + cassette.height * REEL_CENTER_Y_FRACTION)

    /** 진행률 [progress](0..1)에서 큰 릴(왼쪽)의 테이프 팩 반지름(px) — 시작에 가득 차고 끝에 가늘어진다. */
    fun bigReelRadius(ch: Float, progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ch * (REEL_BIG_PACK_MAX_FACTOR + (REEL_PACK_MIN_FACTOR - REEL_BIG_PACK_MAX_FACTOR) * p)
    }

    /** 진행률 [progress](0..1)에서 작은 릴(오른쪽)의 테이프 팩 반지름(px) — 시작에 가늘고 끝에 가득 찬다. */
    fun smallReelRadius(ch: Float, progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ch * (REEL_PACK_MIN_FACTOR + (REEL_BIG_PACK_MAX_FACTOR - REEL_PACK_MIN_FACTOR) * p)
    }

    /** 릴 위에 얹는 투명 커버의 반지름(px). */
    fun reelCoverRadius(packRadius: Float, hubRadius: Float): Float =
        maxOf(packRadius * 1.08f, hubRadius * 1.55f)
}
