@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.wavepocket.pocketcass

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * PocketCass 스킨. 데크를 롱프레스하면 순환합니다(탭은 짧은 재삽입).
 * v1.0.4: 투명 셸 위에 얹는 스킨 이름표·에디션 표기·밑줄 색이 스킨마다 다릅니다.
 */
internal enum class PocketCassTheme(val label: String, val edition: String, val underline: Color) {
    XMAS_60("XMAS 60", "SMOKE EDITION · C-60", Color(0xFFC9453C)),
    CHF_60("CHF60", "CREAM EDITION · C-60", Color(0xFFD7A24A)),
    MIXTAPE("MIXTAPE", "MIXTAPE EDITION · C-90", Color(0xFFA98BFF))
}

/** 데크 패널의 가로:세로 비율 — v1.0.3부터 가로로 눕힌 넓은 판([DeckGeometry.DECK_ASPECT]). */
internal const val CASSETTE_DECK_ASPECT = DeckGeometry.DECK_ASPECT

private fun lerpFloat(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction

/**
 * 데크의 프론트 로딩 연출 상태. [CassetteLoadFrame]에서 매핑해 넘긴다.
 * - flapOpen: 앞면 가로 플랩이 아래 힌지로 바깥쪽 젖혀진 정도(0 닫힘..1)
 * - clipLift: 슬롯 상단 크래들 클립 높이(0 = 내려와 카세트를 물음, 1 = 올라가 해제)
 * - cassetteSlide: 카세트 높이 대비 수직 이동(양수 = 슬롯 밖으로 아래로 돌출, 0 = 안착). 가로 카세트는 회전 없이 이 이동만 한다.
 * - cassetteScale: 원근 배율(안착 1.0)
 */
internal data class DeckLoadVisual(
    val flapOpen: Float = 0f,
    val clipLift: Float = 0f,
    val cassetteAlpha: Float = 1f,
    val cassetteSlide: Float = 0f,
    val cassetteScale: Float = 1f,
    val dim: Float = 0f,
    val led: Float = 1f,
    val reelsActive: Boolean = true
)

/**
 * PocketCass 스타일 카세트 데크(프론트 로딩) — v1.0.4: **가로로 눕힌 넓은 기기 판 + 투명 셸 카세트**.
 * 넓은 금속 몸체(폭:높이 ≈ 1.6) 상단의 가로 유리창 안에, 현재 곡 앨범 아트를 유리창을 거의 가득 채우는
 * 큰 그림으로 깔고 그 위에 반투명 유리 시트·거의 투명한 카세트 셸(흰 선·나사·리브·구멍만)·비대칭 릴 두 개·
 * 텍스트(`PocketCass`·스킨 이름·`TYPE I · NORMAL POSITION`·에디션·필기체 곡명)·유리 반사광을 얹습니다.
 * 몸체 아래쪽에는 브랜드 글자(`POCKETCASS` · `FRONT LOADING · AUTO STOP`), 통풍 슬릿, 슬림 프론트 슬롯/플랩,
 * 원형 홈, 모서리 나사, 오른쪽 가장자리 초록 LED가 놓입니다.
 * - 탭([onTap]): 짧은 재삽입, 롱프레스([onLongPress]): 스킨 순환
 * - 릴 허브는 찰깍 이후 재생 중에만 회전하고, 좌우 테이프 감김 두께는 [progress]에 따라 변합니다.
 */
@Composable
internal fun CassetteDeckView(
    isPlaying: Boolean,
    progress: Float = 0f,
    theme: PocketCassTheme = PocketCassTheme.XMAS_60,
    rhythm: () -> Float = { 0f },
    title: String = "",
    artwork: ImageBitmap? = null,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    load: DeckLoadVisual = DeckLoadVisual(),
    onWindowRect: ((Rect) -> Unit)? = null
) {
    val measurer = rememberTextMeasurer()
    val textCache = remember { mutableMapOf<String, TextLayoutResult>() }
    val rotation = remember { Animatable(0f) }
    val currentRhythm = rememberUpdatedState(rhythm)
    val accent = Accent
    val secondary = SecondaryAccent
    val spinning = isPlaying && load.reelsActive

    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
            last = now
            val speed = 150f + currentRhythm.value().coerceIn(0f, 1f) * 130f
            rotation.snapTo((rotation.value + speed * dt) % 360f)
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val clickModifier = if (onTap != null || onLongPress != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = { onTap?.invoke() },
            onLongClick = if (onLongPress != null) {
                {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            } else {
                null
            }
        )
    } else {
        Modifier
    }
    val rectModifier = if (onWindowRect != null) {
        Modifier.onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            val w = DeckGeometry.window(b.width, b.height)
            onWindowRect(Rect(b.left + w.left, b.top + w.top, b.left + w.right, b.top + w.bottom))
        }
    } else {
        Modifier
    }

    Canvas(modifier.then(rectModifier).then(clickModifier)) {
        val rotationDeg = rotation.value
        val beat = rhythm().coerceIn(0f, 1f)
        val board = DeckGeometry.board(size.width, size.height)
        val boardW = board.width
        val boardH = board.height
        val bl = board.left
        val bt = board.top

        fun px(f: Float): Float = bl + boardW * f
        fun py(f: Float): Float = bt + boardH * f

        // --- 1) 기기 몸체: 가로로 눕힌 넓은 금속 판 ---
        val bodyRadius = CornerRadius(boardW * DeckGeometry.BODY_CORNER_RADIUS_FACTOR)
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.55f),
            topLeft = Offset(bl + boardW * 0.006f, bt + boardH * 0.022f),
            size = Size(boardW, boardH),
            cornerRadius = bodyRadius
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF4A4E54), Color(0xFF383B41), Color(0xFF2E3136)),
                startY = bt,
                endY = bt + boardH
            ),
            topLeft = Offset(bl, bt),
            size = Size(boardW, boardH),
            cornerRadius = bodyRadius
        )
        drawRoundRect(
            color = Color(0xFF34373E),
            topLeft = Offset(bl, bt),
            size = Size(boardW, boardH),
            cornerRadius = bodyRadius,
            style = Stroke(width = boardW * 0.0048f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.09f),
            topLeft = Offset(bl + 1.4.dp.toPx(), bt + 1.4.dp.toPx()),
            size = Size((boardW - 2.8.dp.toPx()).coerceAtLeast(1f), (boardH - 2.8.dp.toPx()).coerceAtLeast(1f)),
            cornerRadius = bodyRadius,
            style = Stroke(width = 1.dp.toPx())
        )
        // 몸체 안쪽 얇은 홈
        val grooveInset = boardW * DeckGeometry.BODY_GROOVE_INSET_FACTOR
        val grooveCorner = CornerRadius(boardW * DeckGeometry.BODY_GROOVE_RADIUS_FACTOR)
        drawRoundRect(
            color = Color(0xFF22252B),
            topLeft = Offset(bl + grooveInset, bt + grooveInset),
            size = Size(boardW - grooveInset * 2f, boardH - grooveInset * 2f),
            cornerRadius = grooveCorner,
            style = Stroke(width = boardW * 0.0032f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.05f),
            topLeft = Offset(bl + grooveInset + boardW * 0.0034f, bt + grooveInset + boardW * 0.0034f),
            size = Size(boardW - (grooveInset + boardW * 0.0034f) * 2f, boardH - (grooveInset + boardW * 0.0034f) * 2f),
            cornerRadius = grooveCorner,
            style = Stroke(width = 1.dp.toPx())
        )
        // 모서리 나사 4개
        val screwR = boardW * DeckGeometry.SCREW_RADIUS_FACTOR
        listOf(
            Offset(px(DeckGeometry.SCREW_X_FRACTION), py(DeckGeometry.SCREW_Y_FRACTION)),
            Offset(px(1f - DeckGeometry.SCREW_X_FRACTION), py(DeckGeometry.SCREW_Y_FRACTION)),
            Offset(px(DeckGeometry.SCREW_X_FRACTION), py(1f - DeckGeometry.SCREW_Y_FRACTION)),
            Offset(px(1f - DeckGeometry.SCREW_X_FRACTION), py(1f - DeckGeometry.SCREW_Y_FRACTION))
        ).forEach { drawScrew(it, screwR) }

        // --- 2) 유리창: 몸체 상단의 가로 유리창 + 회색 베젤 ---
        val wl = px(DeckGeometry.WINDOW_LEFT)
        val wt = py(DeckGeometry.WINDOW_TOP)
        val ww = boardW * DeckGeometry.WINDOW_WIDTH
        val wh = boardH * DeckGeometry.WINDOW_HEIGHT
        val wr = boardW * DeckGeometry.WINDOW_RADIUS_FACTOR
        val bezel = boardW * DeckGeometry.WINDOW_BEZEL_FACTOR
        drawRoundRect(
            color = Color(0xFF3E4046),
            topLeft = Offset(wl - bezel, wt - bezel),
            size = Size(ww + bezel * 2f, wh + bezel * 2f),
            cornerRadius = CornerRadius(wr + bezel)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.08f),
            topLeft = Offset(wl - bezel, wt - bezel),
            size = Size(ww + bezel * 2f, wh + bezel * 2f),
            cornerRadius = CornerRadius(wr + bezel),
            style = Stroke(width = 1.dp.toPx())
        )
        val windowPath = Path().apply {
            addRoundRect(RoundRect(Rect(wl, wt, wl + ww, wt + wh), CornerRadius(wr)))
        }
        val winCenter = Offset(wl + ww / 2f, wt + wh / 2f)
        // 가로 카세트: 유리창 거의 가득(폭 94%, 높이도 94%) — 비율은 유리창 비율에 맞춘 CASSETTE_ASPECT
        val cassetteW = ww * DeckGeometry.CASSETTE_WIDTH_FACTOR
        val cassetteH = cassetteW / DeckGeometry.CASSETTE_ASPECT

        clipPath(windowPath) {
            // 베이(항상)
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF33373C), Color(0xFF282C31), Color(0xFF1F2226)),
                    startY = wt,
                    endY = wt + wh
                ),
                topLeft = Offset(wl, wt),
                size = Size(ww, wh)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.40f), Color.Transparent),
                    startY = wt,
                    endY = wt + wh * 0.16f
                ),
                topLeft = Offset(wl, wt),
                size = Size(ww, wh * 0.16f)
            )
            if (load.cassetteAlpha <= 0.003f) {
                // 빈 베이: 안쪽 그림자와 카세트 자리 위·아래 가이드 레일
                drawRect(Color.Black.copy(alpha = 0.30f), topLeft = Offset(wl, wt), size = Size(ww, wh))
                val railH = wh * 0.045f
                val railLeft = wl + ww * 0.055f
                val railW = ww * 0.89f
                listOf(wt + wh * 0.090f, wt + wh * 0.865f).forEach { ry ->
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.055f),
                        topLeft = Offset(railLeft, ry),
                        size = Size(railW, railH),
                        cornerRadius = CornerRadius(railH * 0.5f)
                    )
                }
            }
            val cassetteAlpha = load.cassetteAlpha.coerceIn(0f, 1f)
            if (cassetteAlpha > 0.003f) {
                if (cassetteAlpha < 0.999f) {
                    val layerPaint = Paint().apply { alpha = cassetteAlpha }
                    drawContext.canvas.saveLayer(Rect(wl - 8f, wt - 8f, wl + ww + 8f, wt + wh + 8f), layerPaint)
                    drawDeckCassette(
                        winCenter = winCenter,
                        cassetteW = cassetteW,
                        cassetteH = cassetteH,
                        theme = theme,
                        rotationDeg = rotationDeg,
                        progress = progress.coerceIn(0f, 1f),
                        beat = beat,
                        slideFraction = load.cassetteSlide,
                        scaleFactor = load.cassetteScale,
                        artwork = artwork,
                        measurer = measurer,
                        textCache = textCache,
                        title = title,
                        accent = accent,
                        secondary = secondary
                    )
                    drawContext.canvas.restore()
                } else {
                    drawDeckCassette(
                        winCenter = winCenter,
                        cassetteW = cassetteW,
                        cassetteH = cassetteH,
                        theme = theme,
                        rotationDeg = rotationDeg,
                        progress = progress.coerceIn(0f, 1f),
                        beat = beat,
                        slideFraction = load.cassetteSlide,
                        scaleFactor = load.cassetteScale,
                        artwork = artwork,
                        measurer = measurer,
                        textCache = textCache,
                        title = title,
                        accent = accent,
                        secondary = secondary
                    )
                }
            }

            // v1.0.4: 불투명한 세로 레버 막대는 없앴다 — 투명 셸의 가장자리 가로 리브·둥근 구멍이 그 자리를 대신한다.

            // 유리 패널 반사광 — 제자리에 고정 (대각선 광택 1자루 + 얇은 선)
            val lineTop = Offset(wl + ww * 0.80f, wt + wh * 0.15f)
            val lineBottom = Offset(wl + ww * 0.20f, wt + wh * 0.81f)
            val sheen = Path().apply {
                moveTo(wl, wt)
                lineTo(lineTop.x, wt)
                lineTo(lineBottom.x, wt + wh)
                lineTo(wl, wt + wh)
                close()
            }
            drawPath(
                sheen,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.065f), Color.White.copy(alpha = 0.012f)),
                    start = Offset(wl, wt),
                    end = Offset(wl + ww, wt + wh)
                )
            )
            drawLine(Color.White.copy(alpha = 0.24f), lineTop, lineBottom, strokeWidth = 1.1.dp.toPx())
            drawLine(
                Color.White.copy(alpha = 0.12f),
                Offset(wl, wt + wh * 0.64f),
                Offset(wl + ww * 0.34f, wt + wh),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                Color.White.copy(alpha = 0.18f),
                Offset(wl + wr, wt + 1.6.dp.toPx()),
                Offset(wl + ww - wr, wt + 1.6.dp.toPx()),
                strokeWidth = 1.2.dp.toPx()
            )
        }
        drawRoundRect(
            color = Color(0xFF090A0C),
            topLeft = Offset(wl - bezel * 0.7f, wt - bezel * 0.7f),
            size = Size(ww + bezel * 1.4f, wh + bezel * 1.4f),
            cornerRadius = CornerRadius(wr + bezel * 0.7f),
            style = Stroke(width = boardW * 0.006f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(wl, wt),
            size = Size(ww, wh),
            cornerRadius = CornerRadius(wr),
            style = Stroke(width = 1.dp.toPx())
        )

        // --- 3) 몸체 하단: 브랜드 글자 · 부제 · 통풍 슬릿 · 프론트 슬롯/플랩 · 원형 홈 ---
        val wordmarkSize = boardW * DeckGeometry.WORDMARK_SIZE_FACTOR
        val wordmarkTrack = wordmarkSize.toSp().value * 0.42f
        val wordmarkY = py(DeckGeometry.WORDMARK_Y_FRACTION)
        silkText(measurer, textCache, "POCKETCASS", px(0.50f), wordmarkY + 1.2.dp.toPx(), wordmarkSize, Color.White.copy(alpha = 0.06f), FontWeight.Bold, FontFamily.SansSerif, letterSpacingSp = wordmarkTrack, center = true)
        silkText(measurer, textCache, "POCKETCASS", px(0.50f), wordmarkY, wordmarkSize, Color(0xFF7C8088), FontWeight.Bold, FontFamily.SansSerif, letterSpacingSp = wordmarkTrack, center = true)
        val subtitleSize = boardW * DeckGeometry.SUBTITLE_SIZE_FACTOR
        silkText(measurer, textCache, "FRONT LOADING · AUTO STOP", px(0.50f), py(DeckGeometry.SUBTITLE_Y_FRACTION), subtitleSize, Color(0xFF4E525A), FontWeight.SemiBold, FontFamily.SansSerif, letterSpacingSp = subtitleSize.toSp().value * 0.16f, center = true)

        // 통풍 슬릿 7개
        val ventW = boardW * DeckGeometry.VENT_WIDTH_FACTOR
        val ventH = boardH * DeckGeometry.VENT_HEIGHT_FRACTION
        val ventY = py(DeckGeometry.VENT_Y_FRACTION)
        for (i in 0 until DeckGeometry.VENT_COUNT) {
            val vx = px(DeckGeometry.VENT_FIRST_X_FRACTION + i * DeckGeometry.VENT_PITCH_FRACTION)
            drawRoundRect(
                color = Color(0xFF22252B),
                topLeft = Offset(vx, ventY),
                size = Size(ventW, ventH),
                cornerRadius = CornerRadius(ventH * 0.40f)
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.55f),
                topLeft = Offset(vx, ventY),
                size = Size(ventW, ventH),
                cornerRadius = CornerRadius(ventH * 0.40f),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // 우하단 작은 원형 홈
        val recessCenter = Offset(px(DeckGeometry.RECESS_X_FRACTION), py(DeckGeometry.RECESS_Y_FRACTION))
        val recessR = boardW * DeckGeometry.RECESS_RADIUS_FACTOR
        drawCircle(Color(0xFF1B1E23), recessR, recessCenter)
        drawCircle(Color(0xFF24272D), recessR * 0.84f, recessCenter)
        drawCircle(Color(0xFF4A4E56), recessR, recessCenter, style = Stroke(width = 1.4.dp.toPx()))

        // 프론트 슬롯 + 플랩(아래 힌지로 바깥쪽 젖힘) + 크래들 클립 — 몸체 하단 중앙의 슬림 슬롯
        drawFrontSlot(
            slotLeft = px(DeckGeometry.SLOT_LEFT),
            slotTop = py(DeckGeometry.SLOT_TOP),
            slotWidth = boardW * DeckGeometry.SLOT_WIDTH,
            slotHeight = boardH * DeckGeometry.SLOT_HEIGHT,
            flapOpen = load.flapOpen,
            clipLift = load.clipLift
        )

        // --- 4) 안착·찰깍 순간의 딤 반동 ---
        if (load.dim > 0.003f) {
            val boardPath = Path().apply {
                addRoundRect(RoundRect(Rect(bl, bt, bl + boardW, bt + boardH), bodyRadius))
            }
            clipPath(boardPath) {
                drawRect(
                    color = Color.Black.copy(alpha = load.dim.coerceIn(0f, 1f) * 0.5f),
                    topLeft = Offset(bl, bt),
                    size = Size(boardW, boardH)
                )
            }
        }

        // --- 5) 오른쪽 가장자리 중단의 초록 재생 표시 LED ---
        val ledAlpha = load.led.coerceIn(0f, 1f)
        val ledCenter = Offset(px(DeckGeometry.LED_X_FRACTION), py(DeckGeometry.LED_Y_FRACTION))
        val ledR = boardW * DeckGeometry.LED_RADIUS_FACTOR
        if (ledAlpha > 0.003f) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.60f * ledAlpha), accent.copy(alpha = 0.18f * ledAlpha), Color.Transparent),
                    center = ledCenter,
                    radius = boardW * 0.048f
                ),
                radius = boardW * 0.048f,
                center = ledCenter
            )
            drawCircle(accent.copy(alpha = ledAlpha), ledR, ledCenter)
            drawCircle(
                Color.White.copy(alpha = 0.60f * ledAlpha),
                ledR * 0.36f,
                Offset(ledCenter.x - ledR * 0.26f, ledCenter.y - ledR * 0.26f)
            )
        } else {
            drawCircle(Color(0xFF1B1D20), ledR, ledCenter)
        }
        drawCircle(
            color = Color.Black.copy(alpha = 0.55f),
            radius = ledR * 1.35f,
            center = ledCenter,
            style = Stroke(width = (ledR * 0.32f).coerceAtLeast(1f))
        )
    }
}

/** 데크 안 카세트 한 겹 — 가로 자세 그대로, 수직 이동과 원근 배율만 적용한다(회전 없음). */
private fun DrawScope.drawDeckCassette(
    winCenter: Offset,
    cassetteW: Float,
    cassetteH: Float,
    theme: PocketCassTheme,
    rotationDeg: Float,
    progress: Float,
    beat: Float,
    slideFraction: Float,
    scaleFactor: Float,
    artwork: ImageBitmap?,
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    title: String,
    accent: Color,
    secondary: Color
) {
    scale(scaleFactor, scaleFactor, pivot = winCenter) {
        val cLeft = winCenter.x - cassetteW / 2f
        val cTop = winCenter.y - cassetteH / 2f + slideFraction * cassetteH
        drawCassette(
            left = cLeft,
            top = cTop,
            cw = cassetteW,
            ch = cassetteH,
            theme = theme,
            rotationDeg = rotationDeg,
            progress = progress,
            beat = beat,
            measurer = measurer,
            textCache = textCache,
            accent = accent,
            secondary = secondary,
            artwork = artwork,
            title = title
        )
    }
}

/** 카세트(투명 셸: 앨범 아트+유리 시트+흰 선 셸+비대칭 릴+텍스트+반사광)를 그려 주는 진입점. */
private fun DrawScope.drawCassette(
    left: Float,
    top: Float,
    cw: Float,
    ch: Float,
    theme: PocketCassTheme,
    rotationDeg: Float,
    progress: Float,
    beat: Float,
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    accent: Color,
    secondary: Color,
    artwork: ImageBitmap?,
    title: String
) {
    drawLabeledCassette(left, top, cw, ch, theme, rotationDeg, progress, beat, measurer, textCache, artwork, title)
}

/** [silkText] 와 같은 캐시 키로 레이아웃을 재어 준다 — 태그 배경·밑줄 폭을 글자에 맞추는 데 쓴다. */
private fun DrawScope.silkMeasure(
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    text: String,
    sizePx: Float,
    weight: FontWeight = FontWeight.SemiBold,
    family: FontFamily = FontFamily.SansSerif,
    italic: Boolean = false,
    letterSpacingSp: Float = 0f
): TextLayoutResult {
    val key = text + "|" + sizePx.toInt() + "|" + weight.weight + "|" + family.toString() + "|" + italic + "|" + letterSpacingSp
    return textCache.getOrPut(key) {
        measurer.measure(
            text,
            TextStyle(
                fontSize = sizePx.toSp(),
                fontWeight = weight,
                fontFamily = family,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                letterSpacing = letterSpacingSp.sp
            )
        )
    }
}

private fun DrawScope.silkText(
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    text: String,
    x: Float,
    y: Float,
    sizePx: Float,
    color: Color,
    weight: FontWeight = FontWeight.SemiBold,
    family: FontFamily = FontFamily.SansSerif,
    italic: Boolean = false,
    letterSpacingSp: Float = 0f,
    alignRight: Boolean = false,
    center: Boolean = false,
    shadowColor: Color = Color.Transparent,
    shadowDx: Float = 0f,
    shadowDy: Float = 0f
) {
    if (text.isEmpty() || sizePx <= 0f) return
    val layout = silkMeasure(measurer, textCache, text, sizePx, weight, family, italic, letterSpacingSp)
    val dx = when {
        alignRight -> x - layout.size.width
        center -> x - layout.size.width / 2f
        else -> x
    }
    if (shadowColor.alpha > 0.003f) {
        drawText(layout, color = shadowColor, topLeft = Offset(dx + shadowDx, y + shadowDy))
    }
    drawText(layout, color = color, topLeft = Offset(dx, y))
}

/** 현재 곡명을 정해진 폭 안에 한 줄로(넘치면 말줄임) 가운데 정렬해 그립니다. 그림자 지원. */
private fun DrawScope.silkTitle(
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    text: String,
    centerX: Float,
    y: Float,
    sizePx: Float,
    maxWidth: Float,
    color: Color,
    shadowColor: Color = Color.Transparent,
    shadowDy: Float = 0f,
    family: FontFamily = FontFamily.SansSerif,
    weight: FontWeight = FontWeight.Bold,
    letterSpacingSp: Float = 1.0f
) {
    if (text.isEmpty() || sizePx <= 0f) return
    val key = "title|" + text + "|" + sizePx.toInt() + "|" + maxWidth.toInt() + "|" + family.toString() + "|" + weight.weight + "|" + letterSpacingSp
    val layout = textCache.getOrPut(key) {
        measurer.measure(
            text,
            TextStyle(
                fontSize = sizePx.toSp(),
                fontWeight = weight,
                fontFamily = family,
                letterSpacing = letterSpacingSp.sp
            ),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            constraints = Constraints(maxWidth = maxWidth.toInt().coerceAtLeast(1))
        )
    }
    val left = centerX - layout.size.width / 2f
    if (shadowColor.alpha > 0.003f) {
        drawText(layout, color = shadowColor, topLeft = Offset(left, y + shadowDy))
        drawText(layout, color = shadowColor.copy(alpha = shadowColor.alpha * 0.6f), topLeft = Offset(left, y + shadowDy * 0.5f))
    }
    drawText(layout, color = color, topLeft = Offset(left, y))
}

private fun DrawScope.drawScrew(center: Offset, radius: Float) {
    drawCircle(Color(0xFF1A1C1F).copy(alpha = 0.85f), radius * 1.12f, center)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF4E5258), Color(0xFF2A2D31), Color(0xFF17191C)),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.3f),
            radius = radius * 1.5f
        ),
        radius = radius,
        center = center
    )
    drawLine(Color(0xFF0B0C0E), Offset(center.x - radius * 0.62f, center.y), Offset(center.x + radius * 0.62f, center.y), strokeWidth = (radius * 0.26f).coerceAtLeast(1f), cap = StrokeCap.Round)
    drawLine(Color(0xFF0B0C0E), Offset(center.x, center.y - radius * 0.62f), Offset(center.x, center.y + radius * 0.62f), strokeWidth = (radius * 0.26f).coerceAtLeast(1f), cap = StrokeCap.Round)
}

/** v1.0.4: 흰 꽃 허브의 스킨별 색(밝은 흰 → 회백). */
private fun hubGradientColors(theme: PocketCassTheme): List<Color> = when (theme) {
    PocketCassTheme.XMAS_60 -> listOf(Color(0xFFFBFCFD), Color(0xFFE2E4E7), Color(0xFFB4B8BE))
    PocketCassTheme.CHF_60 -> listOf(Color(0xFFFDF8EC), Color(0xFFEFE4CC), Color(0xFFC9BBA0))
    PocketCassTheme.MIXTAPE -> listOf(Color(0xFFF2EFF8), Color(0xFFD8D2E2), Color(0xFFA9A2B8))
}

/** 모서리 나사 — 투명 셸에 박힌 작은 나사: 어두운 속 + 흰 반투명 테두리·십자 홈. */
private fun DrawScope.drawShellScrew(center: Offset, radius: Float) {
    drawCircle(Color(0xFF0C0E11).copy(alpha = 0.50f), radius * 1.18f, center)
    drawCircle(Color(0xFF1E2126).copy(alpha = 0.76f), radius, center)
    drawCircle(Color.White.copy(alpha = DeckGeometry.SHELL_LINE_ALPHA * 0.92f), radius, center, style = Stroke(width = (radius * 0.16f).coerceAtLeast(1f)))
    drawCircle(Color.White.copy(alpha = 0.20f), radius * 0.50f, center, style = Stroke(width = (radius * 0.12f).coerceAtLeast(1f)))
    val slot = radius * 0.42f
    val slotW = (radius * 0.15f).coerceAtLeast(1f)
    drawLine(Color.White.copy(alpha = 0.46f), Offset(center.x - slot, center.y), Offset(center.x + slot, center.y), strokeWidth = slotW, cap = StrokeCap.Round)
    drawLine(Color.White.copy(alpha = 0.46f), Offset(center.x, center.y - slot), Offset(center.x, center.y + slot), strokeWidth = slotW, cap = StrokeCap.Round)
}

/**
 * v1.0.4 투명 카세트 셸 — 자체 색 없이 **반투명 흰 선**만으로 그리는 셸 구조:
 * 바깥/안쪽 림(둥근 테두리), 모서리 나사 4개, 윗변 슬롯 2개, 좌우 가장자리 가로 리브, 가로 구분선 2줄,
 * 하단 밴드(레일·리벳·캡스턴 롤러·둥근 구멍·노치·테이프 헤드 창·중앙 캡·사선 가이드).
 */
private fun DrawScope.drawShellLines(body: DeckGeometry.Box) {
    val l = body.left
    val t = body.top
    val cw = body.width
    val ch = body.height
    val lineA = DeckGeometry.SHELL_LINE_ALPHA
    val cornerR = DeckGeometry.cassetteCornerRadius(ch)
    val hair = 1.dp.toPx()

    fun cyf(v: Float): Float = t + ch * v

    // 바깥 림 — 흰 하이라이트(둥근 테두리)
    drawRoundRect(
        color = Color.White.copy(alpha = lineA * 0.92f),
        topLeft = Offset(l + cw * 0.0030f, t + ch * 0.0070f),
        size = Size(cw * 0.9940f, ch * 0.9860f),
        cornerRadius = CornerRadius(cornerR * 0.94f),
        style = Stroke(width = (ch * 0.0085f).coerceAtLeast(1.3f))
    )
    // 안쪽 림
    val rx = cw * DeckGeometry.SHELL_RIM_INSET_X_FACTOR
    val ry = ch * DeckGeometry.SHELL_RIM_INSET_Y_FACTOR
    drawRoundRect(
        color = Color.White.copy(alpha = lineA * 0.58f),
        topLeft = Offset(l + rx, t + ry),
        size = Size(cw - rx * 2f, ch - ry * 2f),
        cornerRadius = CornerRadius(cornerR * 0.76f),
        style = Stroke(width = (ch * 0.0050f).coerceAtLeast(1f))
    )
    // 안쪽 유리창 프레임(가는 세 번째 선)
    val fx = rx * 2.3f
    val fy = ry * 2.0f
    drawRoundRect(
        color = Color.White.copy(alpha = 0.15f),
        topLeft = Offset(l + fx, t + fy),
        size = Size(cw - fx * 2f, ch - fy * 2f),
        cornerRadius = CornerRadius(cornerR * 0.60f),
        style = Stroke(width = (ch * 0.0038f).coerceAtLeast(1f))
    )

    // 모서리 나사 4개
    val screwR = ch * DeckGeometry.SHELL_SCREW_RADIUS_FACTOR
    DeckGeometry.shellScrewCenters(body).forEach { (sx, sy) -> drawShellScrew(Offset(sx, sy), screwR) }

    // 윗변 슬롯 2개 (검은 반달 홈 + 흰 테)
    val slotW = cw * DeckGeometry.SHELL_TOP_SLOT_WIDTH_FACTOR
    val slotH = ch * DeckGeometry.SHELL_TOP_SLOT_HEIGHT_FACTOR
    listOf(
        DeckGeometry.SHELL_TOP_SLOT_CENTER_X_FRACTION,
        1f - DeckGeometry.SHELL_TOP_SLOT_CENTER_X_FRACTION
    ).forEach { f ->
        val x0 = l + cw * f - slotW / 2f
        val y0 = t + ch * DeckGeometry.SHELL_TOP_SLOT_Y_FRACTION
        drawRoundRect(
            color = Color(0xFF050607).copy(alpha = 0.84f),
            topLeft = Offset(x0, y0),
            size = Size(slotW, slotH),
            cornerRadius = CornerRadius(slotH * 0.5f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.26f),
            topLeft = Offset(x0, y0),
            size = Size(slotW, slotH),
            cornerRadius = CornerRadius(slotH * 0.5f),
            style = Stroke(width = hair)
        )
    }

    // 좌우 가장자리 가로 리브(그립 홈) — 가장자리 띠에 가로줄 반복
    val ribBandW = cw * DeckGeometry.SHELL_RIB_BAND_WIDTH_FACTOR
    val ribTop = cyf(DeckGeometry.SHELL_RIB_TOP_FRACTION)
    val ribBottom = cyf(DeckGeometry.SHELL_RIB_BOTTOM_FRACTION)
    val ribCount = DeckGeometry.SHELL_RIB_COUNT
    val ribStep = (ribBottom - ribTop) / (ribCount - 1).coerceAtLeast(1)
    val bandTop = ribTop - ribStep * 0.65f
    val bandH = ribBottom - ribTop + ribStep * 1.30f
    for (side in 0..1) {
        val bandLeft = if (side == 0) l + cw * 0.011f else l + cw * 0.989f - ribBandW
        drawRoundRect(
            color = Color.White.copy(alpha = 0.050f),
            topLeft = Offset(bandLeft, bandTop),
            size = Size(ribBandW, bandH),
            cornerRadius = CornerRadius(ribBandW * 0.30f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(bandLeft, bandTop),
            size = Size(ribBandW, bandH),
            cornerRadius = CornerRadius(ribBandW * 0.30f),
            style = Stroke(width = hair)
        )
        for (i in 0 until ribCount) {
            val y = ribTop + i * ribStep
            drawLine(
                color = Color.White.copy(alpha = 0.36f),
                start = Offset(bandLeft + ribBandW * 0.16f, y),
                end = Offset(bandLeft + ribBandW * 0.84f, y),
                strokeWidth = (ch * 0.0052f).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
        }
    }

    // 셸 가로 구분선 2줄(라벨 밴드 경계)
    listOf(DeckGeometry.SHELL_RAIL_TOP_Y_FRACTION, DeckGeometry.SHELL_RAIL_BOTTOM_Y_FRACTION).forEach { v ->
        val y = cyf(v)
        drawLine(Color.White.copy(alpha = 0.34f), Offset(l + cw * 0.022f, y), Offset(l + cw * 0.978f, y), strokeWidth = (ch * 0.0046f).coerceAtLeast(1f))
        drawLine(Color.White.copy(alpha = 0.10f), Offset(l + cw * 0.022f, y + ch * 0.0095f), Offset(l + cw * 0.978f, y + ch * 0.0095f), strokeWidth = hair)
    }

    // ---- 하단 밴드: 레일·리벳·사선 가이드·캡스턴 롤러·둥근 구멍·노치·테이프 헤드 창 ----
    val bandY = cyf(DeckGeometry.BOTTOM_BAND_TOP_FRACTION)
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.03f)),
            startY = bandY,
            endY = bandY + ch * 0.024f
        ),
        topLeft = Offset(l + cw * 0.030f, bandY),
        size = Size(cw * 0.940f, ch * 0.024f)
    )
    drawLine(Color.White.copy(alpha = 0.44f), Offset(l + cw * 0.030f, bandY), Offset(l + cw * 0.970f, bandY), strokeWidth = (ch * 0.0052f).coerceAtLeast(1f))
    for (fx2 in DeckGeometry.SHELL_RIVET_X_FRACTIONS) {
        drawCircle(Color.White.copy(alpha = 0.58f), ch * 0.0105f, Offset(l + cw * fx2, bandY))
    }

    // 사선 가이드(캡스턴 옆 유리 받침) 2개
    for (side in 0..1) {
        val gx: (Float) -> Float = { u -> if (side == 0) l + cw * u else l + cw * (1f - u) }
        val g = Path().apply {
            moveTo(gx(0.126f), cyf(0.858f))
            lineTo(gx(0.164f), cyf(0.858f))
            lineTo(gx(0.150f), cyf(0.988f))
            lineTo(gx(0.112f), cyf(0.988f))
            close()
        }
        drawPath(g, Color.White.copy(alpha = 0.065f))
        drawPath(g, Color.White.copy(alpha = 0.26f), style = Stroke(width = hair))
    }

    // 캡스턴 롤러 2개 (하단 좌우의 흰 원통)
    val capR = ch * DeckGeometry.CAPSTAN_RADIUS_FACTOR
    val capY = cyf(DeckGeometry.CAPSTAN_CENTER_Y_FRACTION)
    listOf(DeckGeometry.CAPSTAN_CENTER_X_FRACTION, 1f - DeckGeometry.CAPSTAN_CENTER_X_FRACTION).forEach { f ->
        val c = Offset(l + cw * f, capY)
        drawCircle(Color.Black.copy(alpha = 0.38f), capR * 1.12f, c)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFF7F8FA), Color(0xFFD6D9DE), Color(0xFF9CA1A9)),
                center = Offset(c.x - capR * 0.30f, c.y - capR * 0.34f),
                radius = capR * 1.55f
            ),
            radius = capR,
            center = c
        )
        drawCircle(Color.White.copy(alpha = 0.60f), capR, c, style = Stroke(width = (capR * 0.09f).coerceAtLeast(1f)))
        drawCircle(Color(0xFF131518).copy(alpha = 0.92f), capR * 0.34f, c)
        drawCircle(Color.White.copy(alpha = 0.34f), capR * 0.34f, c, style = Stroke(width = hair))
    }

    // 둥근 구멍 4개
    val holeRx = cw * DeckGeometry.BOTTOM_HOLE_RADIUS_X_FACTOR
    val holeRy = ch * DeckGeometry.BOTTOM_HOLE_RADIUS_Y_FACTOR
    DeckGeometry.bottomHoleCenters(body).forEach { (hx, hy) ->
        drawOval(Color(0xFF050607).copy(alpha = 0.88f), topLeft = Offset(hx - holeRx, hy - holeRy), size = Size(holeRx * 2f, holeRy * 2f))
        drawOval(Color.White.copy(alpha = 0.52f), topLeft = Offset(hx - holeRx, hy - holeRy), size = Size(holeRx * 2f, holeRy * 2f), style = Stroke(width = (ch * 0.0058f).coerceAtLeast(1f)))
    }

    // 작은 네모 노치 2개
    val notchW = cw * DeckGeometry.BOTTOM_NOTCH_WIDTH_FACTOR
    val notchH = ch * DeckGeometry.BOTTOM_NOTCH_HEIGHT_FACTOR
    listOf(DeckGeometry.BOTTOM_NOTCH_LEFT_X_FRACTION, 1f - DeckGeometry.BOTTOM_NOTCH_LEFT_X_FRACTION).forEach { f ->
        val x0 = l + cw * f - notchW / 2f
        val y0 = cyf(DeckGeometry.BOTTOM_NOTCH_Y_FRACTION)
        drawRoundRect(Color(0xFF050607).copy(alpha = 0.80f), topLeft = Offset(x0, y0), size = Size(notchW, notchH), cornerRadius = CornerRadius(ch * 0.008f))
        drawRoundRect(Color.White.copy(alpha = 0.30f), topLeft = Offset(x0, y0), size = Size(notchW, notchH), cornerRadius = CornerRadius(ch * 0.008f), style = Stroke(width = hair))
    }

    // 테이프 헤드 창 (하단 중앙)
    val head = DeckGeometry.headWindowRect(body)
    drawRoundRect(Color(0xFF040506).copy(alpha = 0.90f), topLeft = Offset(head.left, head.top), size = Size(head.width, head.height), cornerRadius = CornerRadius(ch * 0.016f))
    drawRoundRect(Color.White.copy(alpha = 0.38f), topLeft = Offset(head.left, head.top), size = Size(head.width, head.height), cornerRadius = CornerRadius(ch * 0.016f), style = Stroke(width = (ch * 0.0052f).coerceAtLeast(1f)))
    for (i in 0 until 2) {
        val by = head.top + head.height * (0.24f + i * 0.36f)
        drawRoundRect(
            color = Color(0xFFB9BEC6).copy(alpha = 0.60f),
            topLeft = Offset(head.left + head.width * 0.12f, by),
            size = Size(head.width * 0.76f, head.height * 0.13f),
            cornerRadius = CornerRadius(head.height * 0.065f)
        )
    }
    // 헤드 창 위 작은 원형 캡
    val capC = Offset(l + cw * DeckGeometry.HEAD_CAP_X_FRACTION, cyf(DeckGeometry.HEAD_CAP_Y_FRACTION))
    val capCr = ch * DeckGeometry.HEAD_CAP_RADIUS_FACTOR
    drawCircle(Color(0xFF07080A).copy(alpha = 0.85f), capCr, capC)
    drawCircle(Color.White.copy(alpha = 0.46f), capCr, capC, style = Stroke(width = (ch * 0.0050f).coerceAtLeast(1f)))
}

/** v1.0.4 릴 하나: 진한 검정 원판(테이프 팩) + 흰 꽃 허브(가운데 검은 톱니) + 위에 얇은 투명 커버. */
private fun DrawScope.drawReel(center: Offset, packRadius: Float, hubRadius: Float, angleDeg: Float, theme: PocketCassTheme) {
    if (packRadius <= 0f) return
    // 진한 검정 원판 — 가는 동심원 결
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF34373D), Color(0xFF17191E), Color(0xFF060709)),
            center = Offset(center.x - packRadius * 0.28f, center.y - packRadius * 0.32f),
            radius = packRadius * 1.55f
        ),
        radius = packRadius,
        center = center
    )
    var ring = packRadius * 0.40f
    while (ring < packRadius * 0.95f) {
        drawCircle(Color.White.copy(alpha = 0.030f), ring, center, style = Stroke(width = 1f))
        ring += packRadius * 0.08f
    }
    drawCircle(Color(0xFF4B4F57).copy(alpha = 0.80f), packRadius, center, style = Stroke(width = (packRadius * 0.034f).coerceAtLeast(1f)))
    drawArc(
        color = Color.White.copy(alpha = 0.10f),
        startAngle = 205f,
        sweepAngle = 58f,
        useCenter = false,
        topLeft = Offset(center.x - packRadius * 0.90f, center.y - packRadius * 0.90f),
        size = Size(packRadius * 1.80f, packRadius * 1.80f),
        style = Stroke(width = packRadius * 0.10f, cap = StrokeCap.Round)
    )
    // 흰 꽃 허브(가운데 검은 톱니)
    drawFlowerHub(center, hubRadius, angleDeg, theme)
    // 위에 얹는 얇은 투명 커버 — 맑은 플라스틱 원판이 릴을 덮는다
    val coverR = max(packRadius * 1.08f, hubRadius * 1.55f)
    drawCircle(Color.White.copy(alpha = 0.035f), coverR, center)
    drawCircle(Color.White.copy(alpha = 0.11f), coverR, center, style = Stroke(width = 1.dp.toPx()))
    drawArc(
        color = Color.White.copy(alpha = 0.20f),
        startAngle = 200f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(center.x - coverR * 0.94f, center.y - coverR * 0.94f),
        size = Size(coverR * 1.88f, coverR * 1.88f),
        style = Stroke(width = (coverR * 0.05f).coerceAtLeast(1f), cap = StrokeCap.Round)
    )
}

/** v1.0.4 흰 꽃모양 허브 — 흰 원판 위에 검은 톱니 6개(가운데 축), 붉은 인덱스 눈금. [angleDeg] 로 회전. */
private fun DrawScope.drawFlowerHub(center: Offset, radius: Float, angleDeg: Float, theme: PocketCassTheme) {
    val cols = hubGradientColors(theme)
    drawCircle(
        brush = Brush.radialGradient(
            cols,
            center = Offset(center.x - radius * 0.30f, center.y - radius * 0.34f),
            radius = radius * 1.6f
        ),
        radius = radius,
        center = center
    )
    drawCircle(Color.Black.copy(alpha = 0.42f), radius, center, style = Stroke(width = (radius * 0.06f).coerceAtLeast(1f)))
    rotate(angleDeg, pivot = center) {
        // 가운데 검은 톱니 원판 + 이빨 6개
        drawCircle(Color(0xFF111215), radius * 0.58f, center)
        repeat(6) { tooth ->
            rotate(tooth * 60f, pivot = center) {
                drawRoundRect(
                    color = Color(0xFF111215),
                    topLeft = Offset(center.x - radius * 0.125f, center.y - radius * 0.80f),
                    size = Size(radius * 0.25f, radius * 0.34f),
                    cornerRadius = CornerRadius(radius * 0.07f)
                )
            }
        }
        // 가운데 축 + 작은 점
        drawCircle(Color(0xFF2A2D32), radius * 0.30f, center)
        drawCircle(Color(0xFF4C515A), radius * 0.13f, center)
        // 붉은 인덱스 눈금(허브 가장자리)
        drawRoundRect(
            color = Color(0xFFD6332E),
            topLeft = Offset(center.x + radius * 0.68f, center.y - radius * 0.17f),
            size = Size(radius * 0.20f, radius * 0.34f),
            cornerRadius = CornerRadius(radius * 0.04f)
        )
    }
}

/**
 * 투명 셸 카세트 — v1.0.4. 뒤 → 앞 순서:
 * ① 앨범 아트(유리창을 거의 가득 채우는 큰 그림, 몸통 라운드 클립) → ② 반투명 유리 시트(안개 유리) →
 * ③ 투명 카세트 셸(자체 색 없이 흰 선·나사·리브·구멍만) → ④ 비대칭 릴 두 개(큰 릴·작은 릴: 검정 원판 + 흰 꽃 허브 + 투명 커버) →
 * ⑤ 텍스트(PocketCass·스킨 이름·TYPE I · NORMAL POSITION·에디션·곡명(필기체) + 가운데 유령 격자) → ⑥ 유리 반사광(대각선 1자루 + 얇은 선).
 * 앨범 아트는 몸통 라운드 클립 안에서만 그려져 몸통 밖으로 1px도 나가지 않는다.
 * 데크 안 착석 프레임과 날아가는 오버레이([FlyingCassetteOverlay])가 같은 이 함수를 쓴다.
 */
private fun DrawScope.drawLabeledCassette(
    left: Float,
    top: Float,
    cw: Float,
    ch: Float,
    theme: PocketCassTheme,
    rotationDeg: Float,
    progress: Float,
    beat: Float,
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    artwork: ImageBitmap?,
    title: String
) {
    fun cx(f: Float): Float = left + f * cw
    fun cy(f: Float): Float = top + f * ch

    val body = DeckGeometry.Box(left, top, cw, ch)
    val corner = CornerRadius(DeckGeometry.cassetteCornerRadius(ch))
    val bodyPath = Path().apply {
        addRoundRect(RoundRect(Rect(left, top, left + cw, top + ch), corner))
    }

    // ① 앨범 아트(크게) — 유리창을 거의 가득 채우는 큰 그림. 몸통 라운드 클립 안에서만 그린다.
    clipPath(bodyPath) {
        val art = DeckGeometry.albumArtRect(body)
        drawArtworkCropped(artwork, art.left, art.top, art.width, art.height)
    }

    clipPath(bodyPath) {
        // ② 반투명 유리 시트 1장 — 그림 위에 살짝 깔리는 안개 유리 질감 (+ ③ 셸 자체 색은 알파 매우 낮음)
        drawRect(
            color = Color(0xFF8C99A8).copy(alpha = DeckGeometry.SHELL_FILL_ALPHA),
            topLeft = Offset(left, top),
            size = Size(cw, ch)
        )
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    Color(0xFFD9E2EC).copy(alpha = DeckGeometry.GLASS_SHEET_ALPHA_TOP),
                    Color(0xFFC6D1DD).copy(alpha = DeckGeometry.GLASS_SHEET_ALPHA_TOP * 0.52f),
                    Color(0xFF9EAFC0).copy(alpha = DeckGeometry.GLASS_SHEET_ALPHA_BOTTOM)
                ),
                startY = top,
                endY = top + ch
            ),
            topLeft = Offset(left, top),
            size = Size(cw, ch)
        )
        // 안개 유리 미세 결 — 가로로 옅게 번지는 유리 띠
        val fogBands = 6
        for (i in 0 until fogBands) {
            val fy = top + ch * (0.045f + i * 0.165f)
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.040f), Color.White.copy(alpha = 0f)),
                    startX = left,
                    endX = left + cw
                ),
                topLeft = Offset(left, fy),
                size = Size(cw, ch * 0.030f)
            )
        }

        // ③ 투명 카세트 셸 — 자체 색 없이 반투명 흰 선·나사·리브·구멍만
        drawShellLines(body)

        // ④ 릴 두 개 — 비대칭: 큰 릴(왼쪽) · 작은 릴(오른쪽). 진한 검정 원판 + 흰 꽃 허브 + 위에 얇은 투명 커버
        val reelY = cy(DeckGeometry.REEL_CENTER_Y_FRACTION)
        val bigCenter = Offset(cx(DeckGeometry.REEL_BIG_CENTER_X_FRACTION), reelY)
        val smallCenter = Offset(cx(DeckGeometry.REEL_SMALL_CENTER_X_FRACTION), reelY)
        val hubR = ch * DeckGeometry.REEL_HUB_RADIUS_FACTOR
        val beatPad = beat * ch * 0.0025f
        drawReel(bigCenter, DeckGeometry.bigReelRadius(ch, progress) + beatPad, hubR, rotationDeg, theme)
        drawReel(smallCenter, DeckGeometry.smallReelRadius(ch, progress) + beatPad, hubR, rotationDeg * 0.94f, theme)

        // ⑤ 텍스트 — 투명 셸 위에 얹는 실크스크린 글씨 (레퍼런스 사진 배치)
        val textShadow = Color.Black.copy(alpha = 0.55f)

        // 가운데 유령 라벨 격자 + 음각 PocketCass
        val grid = DeckGeometry.ghostGridRect(body)
        val gridPath = Path().apply {
            addRoundRect(RoundRect(Rect(grid.left, grid.top, grid.right, grid.bottom), CornerRadius(ch * 0.016f)))
        }
        drawPath(gridPath, Color.White.copy(alpha = 0.045f))
        drawPath(gridPath, Color.White.copy(alpha = 0.22f), style = Stroke(width = 1.dp.toPx()))
        for (c in 1 until DeckGeometry.GHOST_GRID_COLS) {
            val gx = grid.left + grid.width * c / DeckGeometry.GHOST_GRID_COLS
            drawLine(Color.White.copy(alpha = 0.14f), Offset(gx, grid.top), Offset(gx, grid.bottom), strokeWidth = 1.dp.toPx())
        }
        for (r in 1 until DeckGeometry.GHOST_GRID_ROWS) {
            val gy = grid.top + grid.height * r / DeckGeometry.GHOST_GRID_ROWS
            drawLine(Color.White.copy(alpha = 0.14f), Offset(grid.left, gy), Offset(grid.right, gy), strokeWidth = 1.dp.toPx())
        }
        silkText(
            measurer, textCache, "PocketCass", grid.centerX, grid.top + grid.height * 0.32f, ch * 0.064f,
            Color.White.copy(alpha = 0.17f), FontWeight.Bold, FontFamily.Serif, center = true
        )

        // 좌상단 PocketCass (세리프) — 그림 위 흰 글씨 + 그림자
        silkText(
            measurer, textCache, "PocketCass", cx(0.060f), cy(0.072f), ch * 0.072f,
            Color(0xFFF7F8FA), FontWeight.Bold, FontFamily.Serif,
            shadowColor = textShadow, shadowDy = ch * 0.010f
        )

        // 우상단 스킨 이름 (모노 굵게) — 어두운 태그 + 스킨 색 밑줄
        val tagSize = ch * 0.064f
        val tagRight = cx(0.942f)
        val tagTop = cy(0.078f)
        val tagLayout = silkMeasure(measurer, textCache, theme.label, tagSize, FontWeight.Bold, FontFamily.Monospace, letterSpacingSp = 1.2f)
        val tagPadX = ch * 0.024f
        val tagPadY = ch * 0.010f
        drawRoundRect(
            color = Color(0xFF0A0C10).copy(alpha = 0.36f),
            topLeft = Offset(tagRight - tagLayout.size.width - tagPadX, tagTop - tagPadY * 0.5f),
            size = Size(tagLayout.size.width + tagPadX * 2f, tagLayout.size.height + tagPadY),
            cornerRadius = CornerRadius(ch * 0.014f)
        )
        silkText(
            measurer, textCache, theme.label, tagRight, tagTop, tagSize,
            Color(0xFFF7F8FA), FontWeight.Bold, FontFamily.Monospace,
            letterSpacingSp = 1.2f, alignRight = true, shadowColor = textShadow, shadowDy = ch * 0.008f
        )
        drawRoundRect(
            color = theme.underline.copy(alpha = 0.85f),
            topLeft = Offset(tagRight - tagLayout.size.width, tagTop + tagLayout.size.height + ch * 0.004f),
            size = Size(tagLayout.size.width.toFloat(), ch * 0.016f),
            cornerRadius = CornerRadius(ch * 0.008f)
        )

        // 하단 왼쪽: TYPE I · NORMAL POSITION / 하단 오른쪽: 스킨 에디션 표기
        val smallSize = ch * 0.036f
        val smallShadow = Color.Black.copy(alpha = 0.58f)
        silkText(
            measurer, textCache, "TYPE I · NORMAL POSITION", cx(0.060f), cy(0.792f), smallSize,
            Color(0xFFF1F4F8).copy(alpha = 0.88f), FontWeight.SemiBold, FontFamily.Monospace,
            letterSpacingSp = 0.9f, shadowColor = smallShadow, shadowDy = ch * 0.008f
        )
        silkText(
            measurer, textCache, theme.edition, cx(0.942f), cy(0.792f), smallSize,
            Color(0xFFF1F4F8).copy(alpha = 0.82f), FontWeight.Bold, FontFamily.Monospace,
            letterSpacingSp = 0.9f, alignRight = true, shadowColor = smallShadow, shadowDy = ch * 0.008f
        )

        // 곡명 — 수제 필기체 느낌(커시브), 셸 아래쪽 가운데
        silkTitle(
            measurer = measurer,
            textCache = textCache,
            text = title,
            centerX = cx(0.50f),
            y = cy(DeckGeometry.TITLE_Y_FRACTION),
            sizePx = ch * DeckGeometry.TITLE_SIZE_FACTOR,
            maxWidth = cw * DeckGeometry.TITLE_MAX_WIDTH_FACTOR,
            color = Color(0xFFF4F6F8),
            shadowColor = Color.Black.copy(alpha = 0.62f),
            shadowDy = ch * 0.012f,
            family = FontFamily.Cursive,
            weight = FontWeight.Normal,
            letterSpacingSp = 0f
        )

        // ⑥ 유리 반사광 — 대각선 1자루(옅은 띠 + 밝은 선) + 얇은 선 하나
        val sTop = Offset(cx(0.762f), cy(0.030f))
        val sBot = Offset(cx(0.892f), cy(0.995f))
        val streak = Path().apply {
            moveTo(sTop.x, sTop.y)
            lineTo(sBot.x, sBot.y)
            lineTo(sBot.x + cw * 0.085f, sBot.y)
            lineTo(sTop.x + cw * 0.085f, sTop.y)
            close()
        }
        drawPath(
            streak,
            Brush.horizontalGradient(
                listOf(Color.White.copy(alpha = 0.085f), Color.White.copy(alpha = 0.0f)),
                startX = sTop.x,
                endX = sTop.x + cw * 0.085f
            )
        )
        drawLine(Color.White.copy(alpha = 0.26f), sTop, sBot, strokeWidth = 1.1.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.11f), Offset(cx(0.735f), cy(0.030f)), Offset(cx(0.865f), cy(0.995f)), strokeWidth = 1.dp.toPx())
    }

    // 셸 바깥 테두리 — 어두운 섀도 + 흰 하이라이트 (클립과 같은 라운드)
    drawPath(bodyPath, Color.Black.copy(alpha = 0.42f), style = Stroke(width = ch * 0.016f))
    drawPath(bodyPath, Color.White.copy(alpha = 0.50f), style = Stroke(width = (ch * 0.0070f).coerceAtLeast(1.2.dp.toPx())))
    drawPath(bodyPath, Color.White.copy(alpha = 0.16f), style = Stroke(width = 1.dp.toPx()))
}

/** 앨범 아트웍을 주어진 사각형에 꽉 차게(가운데 기준 크롭) 그린다. */
private fun DrawScope.drawArtworkCropped(bitmap: ImageBitmap?, left: Float, top: Float, width: Float, height: Float) {
    if (width <= 0f || height <= 0f) return
    if (bitmap == null) {
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF25303A), Color(0xFF12211E)), startY = top, endY = top + height),
            topLeft = Offset(left, top),
            size = Size(width, height)
        )
        return
    }
    val scale = max(width / bitmap.width.toFloat(), height / bitmap.height.toFloat())
    val dstW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
    val dstH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
    drawImage(
        image = bitmap,
        dstOffset = IntOffset((left + width / 2f - dstW / 2f).roundToInt(), (top + height / 2f - dstH / 2f).roundToInt()),
        dstSize = IntSize(dstW, dstH)
    )
}

/**
 * 몸체 하단 중앙의 슬림 프론트 슬롯과 플랩, 슬롯 상단의 테이프 크래들 램프(클립).
 * 플랩은 아래쪽 힌지를 축으로 rotateX -32° * [flapOpen] 만큼 바깥으로 젖혀진다(2D 원근 투영).
 */
private fun DrawScope.drawFrontSlot(
    slotLeft: Float,
    slotTop: Float,
    slotWidth: Float,
    slotHeight: Float,
    flapOpen: Float,
    clipLift: Float
) {
    val slotBottom = slotTop + slotHeight
    val slotRadius = CornerRadius(slotHeight * 0.30f)
    val halfW = slotWidth * 0.5f
    val cx = slotLeft + halfW

    // 슬롯 입구: 어두운 틈
    drawRoundRect(
        color = Color(0xFF050607),
        topLeft = Offset(slotLeft, slotTop),
        size = Size(slotWidth, slotHeight),
        cornerRadius = slotRadius
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.86f), Color(0xFF191B1E).copy(alpha = 0.55f)),
            startY = slotTop,
            endY = slotBottom
        ),
        topLeft = Offset(slotLeft, slotTop),
        size = Size(slotWidth, slotHeight),
        cornerRadius = slotRadius
    )
    // 슬롯 테두리 하이라이트
    drawRoundRect(
        color = Color.White.copy(alpha = 0.10f),
        topLeft = Offset(slotLeft, slotTop),
        size = Size(slotWidth, slotHeight),
        cornerRadius = slotRadius,
        style = Stroke(width = 1.dp.toPx())
    )

    // 플랩: 아래 힌지 기준 rotateX
    val o = flapOpen.coerceIn(0f, 1f)
    val theta = o * DeckGeometry.FLAP_OPEN_ANGLE_DEG * (PI.toFloat() / 180f)
    val cosT = cos(theta)
    val sinT = sin(theta)
    val hingeY = slotBottom - slotHeight * 0.05f
    val flapH = slotHeight * 0.90f
    val topY = hingeY - flapH * cosT * (1f - 0.10f * sinT)
    val topHalf = halfW * (1f + 0.16f * sinT)
    val flapPath = Path().apply {
        moveTo(cx - topHalf, topY)
        lineTo(cx + topHalf, topY)
        lineTo(cx + halfW, hingeY)
        lineTo(cx - halfW, hingeY)
        close()
    }
    // 플랩 바깥면(열리면 빛을 받아 밝아짐)
    drawPath(
        flapPath,
        Brush.verticalGradient(
            listOf(
                lerpColor(Color(0xFF3B3E43), Color(0xFF8A8F97), sinT),
                lerpColor(Color(0xFF1C1E21), Color(0xFF3A3D42), sinT)
            ),
            startY = topY,
            endY = hingeY
        )
    )
    drawLine(
        color = Color.White.copy(alpha = 0.22f + 0.28f * sinT),
        start = Offset(cx - topHalf, topY + 1.5.dp.toPx()),
        end = Offset(cx + topHalf, topY + 1.5.dp.toPx()),
        strokeWidth = 1.4.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawPath(flapPath, Color.White.copy(alpha = 0.15f), style = Stroke(width = 1.dp.toPx()))
    // 닫혔을 때의 손잡이 홈
    if (o < 0.02f) {
        val grooveW = slotWidth * 0.30f
        val gy = topY + (hingeY - topY) * 0.50f
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(cx - grooveW / 2f, gy - flapH * 0.10f),
            size = Size(grooveW, flapH * 0.20f),
            cornerRadius = CornerRadius(flapH * 0.10f)
        )
        drawLine(
            Color.White.copy(alpha = 0.10f),
            Offset(cx - grooveW / 2f, gy + flapH * 0.20f),
            Offset(cx + grooveW / 2f, gy + flapH * 0.20f),
            strokeWidth = 1f
        )
    }

    // 크래들 클립(테이프 크래들 램프): clipLift 1 = 올라가 있음, 0 = 내려와 슬롯 상단에서 카세트를 물음
    val lift = clipLift.coerceIn(-0.10f, 1f)
    val clipW = slotWidth * 0.86f
    val clipX = cx - clipW / 2f
    val clipH = slotHeight * 0.30f
    val clipRestY = slotTop - clipH * 0.55f
    val clipRaisedY = slotTop - slotHeight * 0.66f
    val clipY = lerpFloat(clipRestY, clipRaisedY, lift.coerceAtLeast(0f)) - lift.coerceAtMost(0f) * slotHeight * 0.45f
    val clipAlpha = 1f - 0.35f * lift.coerceAtLeast(0f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF5A5D63).copy(alpha = clipAlpha), Color(0xFF25272B).copy(alpha = clipAlpha)),
            startY = clipY,
            endY = clipY + clipH
        ),
        topLeft = Offset(clipX, clipY),
        size = Size(clipW, clipH),
        cornerRadius = CornerRadius(clipH * 0.42f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.16f * clipAlpha),
        topLeft = Offset(clipX, clipY),
        size = Size(clipW, clipH),
        cornerRadius = CornerRadius(clipH * 0.42f),
        style = Stroke(width = 1.dp.toPx())
    )
    val padW = clipW * 0.060f
    listOf(clipX + clipW * 0.030f, clipX + clipW * 0.970f - padW).forEach { padX ->
        drawRoundRect(
            color = Color(0xFF0F1114).copy(alpha = clipAlpha * 0.9f),
            topLeft = Offset(padX, clipY + clipH * 0.16f),
            size = Size(padW, clipH * 0.68f),
            cornerRadius = CornerRadius(clipH * 0.20f)
        )
    }
    drawRoundRect(
        color = Color(0xFF0B0C0E).copy(alpha = 0.70f * clipAlpha),
        topLeft = Offset(clipX + clipW * 0.14f, clipY + clipH - 1.5.dp.toPx()),
        size = Size(clipW * 0.72f, 2.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx())
    )
}

/**
 * 좌측 스택에서 뽑아 든 카세트가 데크 앞 슬롯 높이로 날아가는 오버레이(프론트 로딩).
 * 스택의 현재 곡 케이스 칸(sourceRect)은 가로 카세트 비율의 가로 사각형이라,
 * 출발부터 도착까지 **가로 자세 그대로** 수평 이동해 슬롯 높이의 [targetRect]에서 손을 뗀다.
 * 라벨은 같은 곡 아트웍이며 데크 안 카세트와 같은 드로잉 함수([drawLabeledCassette])를 쓴다 —
 * 앨범 아트는 카세트 몸통 라운드 클립 안에서만 그려져 몸통 밖으로 넘치지 않는다.
 */
@Composable
internal fun FlyingCassetteOverlay(
    sourceRect: Rect,
    targetRect: Rect,
    flightT: Float,
    alpha: Float,
    theme: PocketCassTheme,
    title: String,
    artwork: ImageBitmap?,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val textCache = remember { mutableMapOf<String, TextLayoutResult>() }
    Canvas(modifier) {
        val a = alpha.coerceIn(0f, 1f)
        if (a <= 0.003f || sourceRect.width <= 0f || targetRect.width <= 0f) return@Canvas
        val t = flightT.coerceIn(0f, 1f)
        val baseW = DeckGeometry.FLY_BASE_WIDTH
        val baseH = DeckGeometry.FLY_BASE_HEIGHT
        val centerLocal = Offset(baseW / 2f, baseH / 2f)
        val e = CassetteLoadSequence.easeInOutCubic(t)
        // 출발(스택의 현재 케이스 칸)과 도착(데크 슬롯 앞) 모두 가로 자세 — 배율만 바뀐다.
        val s0 = sourceRect.width / baseW
        val s1 = targetRect.width / baseW
        val scaleFactor = lerpFloat(s0, s1, e)
        val cx = lerpFloat(sourceRect.center.x, targetRect.center.x, e)
        val cy = lerpFloat(sourceRect.center.y, targetRect.center.y, e) - sin(PI.toFloat() * e) * sourceRect.height * 0.15f
        val yawT = ((t - 0.04f) / 0.80f).coerceIn(0f, 1f)
        val yaw = 26f * sin(PI.toFloat() * yawT)
        val yawScaleX = cos(yaw * (PI.toFloat() / 180f))

        val layered = a < 0.999f
        if (layered) {
            val layerPaint = Paint().apply { this.alpha = a }
            drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, size.height), layerPaint)
        }
        withTransform({
            translate(left = cx - baseW / 2f, top = cy - baseH / 2f)
            scale(scaleX = yawScaleX, scaleY = 1f, pivot = centerLocal)
            scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = centerLocal)
        }) {
            // 그림자: 슬롯에 가까워질수록 옅어짐
            val shadow = 0.34f * (1f - e)
            if (shadow > 0.004f) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = shadow),
                    topLeft = Offset(baseW * 0.02f, baseH * 0.05f),
                    size = Size(baseW, baseH),
                    cornerRadius = CornerRadius(baseH * 0.06f)
                )
            }
            drawCassette(
                left = 0f,
                top = 0f,
                cw = baseW,
                ch = baseH,
                theme = theme,
                rotationDeg = 0f,
                progress = progress.coerceIn(0f, 1f),
                beat = 0f,
                measurer = measurer,
                textCache = textCache,
                accent = Accent,
                secondary = SecondaryAccent,
                artwork = artwork,
                title = title
            )
        }
        if (layered) drawContext.canvas.restore()
    }
}
