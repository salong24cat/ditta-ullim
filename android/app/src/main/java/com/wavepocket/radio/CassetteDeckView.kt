@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.wavepocket.radio

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** PocketCass 스킨. 데크의 이젝트 버튼(또는 데크 탭)으로 순환합니다. */
internal enum class PocketCassTheme(val label: String) {
    XMAS_60("XMAS 60"),
    CHF_60("CHF60"),
    MIXTAPE("MIXTAPE")
}

/** 데크 패널의 가로:세로 비율 (레퍼런스 310:453). */
internal const val CASSETTE_DECK_ASPECT = 0.685f

private fun lerpFloat(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction

/**
 * PocketCass 스타일 카세트 데크. 음각 다크 매트 하우징 + 유리창 + 대각선 반사광 위에
 * 테마별 카세트(XMAS 60 스모키 / CHF60 레드 / 클래식 믹스테이프)를 90° 눕혀 그립니다.
 * 릴 허브는 재생 중 회전하고, 좌우 테이프 감김 두께는 [progress]에 따라 변합니다.
 */
@Composable
internal fun CassetteDeckView(
    isPlaying: Boolean,
    progress: Float = 0f,
    theme: PocketCassTheme = PocketCassTheme.XMAS_60,
    rhythm: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null
) {
    val measurer = rememberTextMeasurer()
    val textCache = remember { mutableMapOf<String, TextLayoutResult>() }
    val rotation = remember { Animatable(0f) }
    val currentRhythm = rememberUpdatedState(rhythm)
    val accent = Accent
    val secondary = SecondaryAccent

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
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
    val canvasModifier = if (onTap != null) {
        modifier.clickable(interactionSource = interaction, indication = null) { onTap() }
    } else {
        modifier
    }

    Canvas(canvasModifier) {
        val rotationDeg = rotation.value
        val beat = rhythm().coerceIn(0f, 1f)
        val pad = size.width * 0.014f
        val boardW = minOf(size.width - pad * 2f, (size.height - pad * 2f) * CASSETTE_DECK_ASPECT)
        val boardH = boardW / CASSETTE_DECK_ASPECT
        val bl = (size.width - boardW) / 2f
        val bt = (size.height - boardH) / 2f

        fun px(f: Float): Float = bl + boardW * f
        fun py(f: Float): Float = bt + boardH * f

        // --- 데크 하우징 (음각 다크 매트) ---
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.55f),
            topLeft = Offset(bl - pad * 0.35f, bt + boardH * 0.006f),
            size = Size(boardW + pad * 0.7f, boardH * 0.99f),
            cornerRadius = CornerRadius(boardW * 0.11f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF44474C), Color(0xFF2E3135), Color(0xFF1F2124)),
                startY = bt,
                endY = bt + boardH
            ),
            topLeft = Offset(bl, bt),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(boardW * 0.105f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.11f),
            topLeft = Offset(bl, bt),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(boardW * 0.105f),
            style = Stroke(width = 1.4.dp.toPx())
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(px(0.012f), py(0.008f)),
            size = Size(boardW * 0.976f, boardH * 0.984f),
            cornerRadius = CornerRadius(boardW * 0.094f),
            style = Stroke(width = boardW * 0.009f)
        )

        // --- 음각 리세스 ---
        val inset = boardW * 0.060f
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF121315), Color(0xFF1C1E21), Color(0xFF232529)),
                startY = bt + inset,
                endY = bt + boardH - inset
            ),
            topLeft = Offset(bl + inset, bt + inset),
            size = Size(boardW - inset * 2f, boardH - inset * 2f),
            cornerRadius = CornerRadius(boardW * 0.070f)
        )
        drawRoundRect(
            color = Color(0xFF07080A).copy(alpha = 0.92f),
            topLeft = Offset(bl + inset, bt + inset),
            size = Size(boardW - inset * 2f, boardH - inset * 2f),
            cornerRadius = CornerRadius(boardW * 0.070f),
            style = Stroke(width = boardW * 0.016f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.09f),
            topLeft = Offset(bl + inset + boardW * 0.013f, bt + inset + boardW * 0.013f),
            size = Size(boardW - (inset + boardW * 0.013f) * 2f, boardH - (inset + boardW * 0.013f) * 2f),
            cornerRadius = CornerRadius(boardW * 0.058f),
            style = Stroke(width = 1.dp.toPx())
        )

        // --- 유리창 ---
        val wl = px(0.090f)
        val wt = py(0.056f)
        val ww = boardW * 0.820f
        val wh = boardH * 0.888f
        val wr = boardW * 0.048f
        val windowPath = Path().apply {
            addRoundRect(RoundRect(Rect(wl, wt, wl + ww, wt + wh), CornerRadius(wr)))
        }
        val winCenter = Offset(wl + ww / 2f, wt + wh / 2f)
        val cassetteH = ww * 1.05f
        val cassetteW = cassetteH * 1.56f

        clipPath(windowPath) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF3D4146), Color(0xFF2E3136), Color(0xFF23262A)),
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
                    endY = wt + wh * 0.14f
                ),
                topLeft = Offset(wl, wt),
                size = Size(ww, wh * 0.14f)
            )
            rotate(-90f, pivot = winCenter) {
                drawCassette(
                    left = winCenter.x - cassetteW / 2f,
                    top = winCenter.y - cassetteH / 2f,
                    cw = cassetteW,
                    ch = cassetteH,
                    theme = theme,
                    rotationDeg = rotationDeg,
                    progress = progress.coerceIn(0f, 1f),
                    beat = beat,
                    measurer = measurer,
                    textCache = textCache,
                    accent = accent,
                    secondary = secondary
                )
            }
            // 유리 대각선 반사광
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
                    listOf(Color.White.copy(alpha = 0.075f), Color.White.copy(alpha = 0.015f)),
                    start = Offset(wl, wt),
                    end = Offset(wl + ww, wt + wh)
                )
            )
            drawLine(Color.White.copy(alpha = 0.30f), lineTop, lineBottom, strokeWidth = 1.2.dp.toPx())
            drawLine(
                Color.White.copy(alpha = 0.15f),
                Offset(wl, wt + wh * 0.64f),
                Offset(wl + ww * 0.34f, wt + wh),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                Color.White.copy(alpha = 0.22f),
                Offset(wl + wr, wt + 1.6.dp.toPx()),
                Offset(wl + ww - wr, wt + 1.6.dp.toPx()),
                strokeWidth = 1.2.dp.toPx()
            )
        }
        drawRoundRect(
            color = Color(0xFF090A0C),
            topLeft = Offset(wl - boardW * 0.007f, wt - boardW * 0.007f),
            size = Size(ww + boardW * 0.014f, wh + boardW * 0.014f),
            cornerRadius = CornerRadius(wr + boardW * 0.007f),
            style = Stroke(width = boardW * 0.014f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.17f),
            topLeft = Offset(wl, wt),
            size = Size(ww, wh),
            cornerRadius = CornerRadius(wr),
            style = Stroke(width = 1.dp.toPx())
        )

        // --- 케이스 힌지 탭 ---
        listOf(0.355f, 0.700f).forEach { fraction ->
            val tabH = boardH * 0.056f
            val tabTop = bt + boardH * fraction
            val tabLeft = bl + boardW - boardW * 0.006f
            val tabSize = Size(pad * 0.85f + boardW * 0.020f, tabH)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF4C4F54), Color(0xFF24262A))),
                topLeft = Offset(tabLeft, tabTop),
                size = tabSize,
                cornerRadius = CornerRadius(boardW * 0.011f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.14f),
                topLeft = Offset(tabLeft, tabTop),
                size = tabSize,
                cornerRadius = CornerRadius(boardW * 0.011f),
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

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
    secondary: Color
) {
    when (theme) {
        PocketCassTheme.XMAS_60 -> drawXmasCassette(left, top, cw, ch, rotationDeg, progress, beat, measurer, textCache)
        PocketCassTheme.CHF_60 -> drawChfCassette(left, top, cw, ch, rotationDeg, progress, measurer, textCache)
        PocketCassTheme.MIXTAPE -> drawMixtapeCassette(left, top, cw, ch, rotationDeg, progress, measurer, textCache, accent, secondary)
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
    center: Boolean = false
) {
    if (text.isEmpty() || sizePx <= 0f) return
    val key = text + "|" + sizePx.toInt() + "|" + weight.weight + "|" + family.toString() + "|" + italic + "|" + letterSpacingSp
    val layout = textCache.getOrPut(key) {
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
    val dx = when {
        alignRight -> x - layout.size.width
        center -> x - layout.size.width / 2f
        else -> x
    }
    drawText(layout, color = color, topLeft = Offset(dx, y))
}

private fun DrawScope.drawTapePack(center: Offset, radius: Float) {
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF34373C), Color(0xFF141518), Color(0xFF060607)),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.30f),
            radius = radius * 1.55f
        ),
        radius = radius,
        center = center
    )
    var ring = radius * 0.52f
    while (ring < radius * 0.96f) {
        drawCircle(Color.White.copy(alpha = 0.035f), ring, center, style = Stroke(width = 1f))
        ring += radius * 0.13f
    }
    drawCircle(
        color = Color.Black.copy(alpha = 0.55f),
        radius = radius,
        center = center,
        style = Stroke(width = (radius * 0.035f).coerceAtLeast(1f))
    )
    drawArc(
        color = Color.White.copy(alpha = 0.08f),
        startAngle = 205f,
        sweepAngle = 58f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.82f, center.y - radius * 0.82f),
        size = Size(radius * 1.64f, radius * 1.64f),
        style = Stroke(width = radius * 0.14f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawXmasHub(center: Offset, radius: Float, angle: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFF8F9FA), Color(0xFFD6D8DB), Color(0xFFA7ABB0)),
            center = Offset(center.x - radius * 0.30f, center.y - radius * 0.35f),
            radius = radius * 1.6f
        ),
        radius = radius,
        center = center
    )
    drawCircle(Color.Black.copy(alpha = 0.45f), radius, center, style = Stroke(width = (radius * 0.05f).coerceAtLeast(1f)))
    rotate(angle, pivot = center) {
        drawCircle(Color(0xFF1B1C1F), radius * 0.72f, center)
        repeat(6) { spoke ->
            rotate(spoke * 60f, pivot = center) {
                drawRoundRect(
                    color = Color(0xFFE9EAEC),
                    topLeft = Offset(center.x - radius * 0.115f, center.y - radius * 0.66f),
                    size = Size(radius * 0.23f, radius * 0.44f),
                    cornerRadius = CornerRadius(radius * 0.10f)
                )
            }
        }
        drawCircle(Color(0xFF1B1C1F), radius * 0.30f, center)
        drawCircle(Color(0xFFE9EAEC), radius * 0.10f, center)
        drawCircle(Color(0xFFD6332E), radius * 0.085f, Offset(center.x + radius * 0.54f, center.y - radius * 0.54f))
    }
}

private fun DrawScope.drawChfHub(center: Offset, radius: Float, angle: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFF6F7F8), Color(0xFFD9DBDE), Color(0xFFB4B8BD)),
            center = Offset(center.x - radius * 0.30f, center.y - radius * 0.35f),
            radius = radius * 1.6f
        ),
        radius = radius,
        center = center
    )
    drawCircle(Color.Black.copy(alpha = 0.35f), radius, center, style = Stroke(width = (radius * 0.06f).coerceAtLeast(1f)))
    rotate(angle, pivot = center) {
        drawCircle(Color(0xFF16171A), radius * 0.62f, center)
        repeat(6) { petal ->
            rotate(petal * 60f, pivot = center) {
                drawCircle(Color(0xFF16171A), radius * 0.25f, Offset(center.x, center.y - radius * 0.40f))
            }
        }
        drawCircle(Color(0xFF16171A), radius * 0.30f, center)
        drawCircle(Color(0xFFF2F3F5), radius * 0.12f, center)
    }
}

private fun DrawScope.drawScrew(center: Offset, radius: Float) {
    drawCircle(Color(0xFF1A1C1F), radius * 1.12f, center)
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

private fun DrawScope.drawPinchRoller(center: Offset, radius: Float) {
    drawCircle(Color.Black.copy(alpha = 0.45f), radius * 1.16f, Offset(center.x, center.y + radius * 0.08f))
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFF5F6F7), Color(0xFFD3D6D9), Color(0xFFAAB0B5)),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.35f),
            radius = radius * 1.6f
        ),
        radius = radius,
        center = center
    )
    drawCircle(Color(0xFF15171A), radius * 0.40f, center)
    drawCircle(Color.White.copy(alpha = 0.35f), radius * 0.16f, Offset(center.x - radius * 0.08f, center.y - radius * 0.10f))
    drawCircle(Color.Black.copy(alpha = 0.35f), radius, center, style = Stroke(width = (radius * 0.07f).coerceAtLeast(1f)))
}

/** 카세트 아래쪽(헤드 창) 몰딩과 구멍들. XMAS·CHF 공통 형태. */
private fun DrawScope.drawHeadAssembly(
    left: Float,
    top: Float,
    cw: Float,
    ch: Float,
    shell: Color,
    hole: Color
) {
    fun cx(f: Float): Float = left + f * cw
    fun cy(f: Float): Float = top + f * ch

    // 하단 헤드 스트립
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF23262A).copy(alpha = 0.55f), Color(0xFF121416).copy(alpha = 0.92f)), startY = cy(0.845f), endY = top + ch),
        topLeft = Offset(left, cy(0.845f)),
        size = Size(cw, ch * 0.155f)
    )
    drawLine(Color.White.copy(alpha = 0.18f), Offset(left, cy(0.845f)), Offset(left + cw, cy(0.845f)), strokeWidth = 1.dp.toPx())

    // 사다리꼴 몰딩
    val mold = Path().apply {
        moveTo(cx(0.135f), cy(0.862f))
        lineTo(cx(0.865f), cy(0.862f))
        lineTo(cx(0.935f), cy(0.972f))
        lineTo(cx(0.065f), cy(0.972f))
        close()
    }
    drawPath(mold, Brush.verticalGradient(listOf(Color(0xFF33363B), Color(0xFF212428)), startY = cy(0.86f), endY = cy(0.975f)))
    drawPath(mold, Color.White.copy(alpha = 0.10f), style = Stroke(width = 1.dp.toPx()))

    // 중앙 헤드 개구부 (두 개의 가로 슬롯)
    drawRoundRect(
        color = hole,
        topLeft = Offset(cx(0.398f), cy(0.878f)),
        size = Size(cw * 0.104f, ch * 0.072f),
        cornerRadius = CornerRadius(cw * 0.008f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.14f),
        topLeft = Offset(cx(0.398f), cy(0.878f)),
        size = Size(cw * 0.104f, ch * 0.072f),
        cornerRadius = CornerRadius(cw * 0.008f),
        style = Stroke(width = 1.dp.toPx())
    )
    drawRoundRect(color = Color(0xFF4A4E54), topLeft = Offset(cx(0.410f), cy(0.892f)), size = Size(cw * 0.080f, ch * 0.014f), cornerRadius = CornerRadius(cw * 0.004f))
    drawRoundRect(color = Color(0xFF4A4E54), topLeft = Offset(cx(0.410f), cy(0.920f)), size = Size(cw * 0.080f, ch * 0.014f), cornerRadius = CornerRadius(cw * 0.004f))

    // 작은 사각 구멍 2개
    listOf(0.300f, 0.578f).forEach { f ->
        drawRoundRect(
            color = hole,
            topLeft = Offset(cx(f), cy(0.905f)),
            size = Size(cw * 0.030f, ch * 0.024f),
            cornerRadius = CornerRadius(cw * 0.004f)
        )
    }

    // 타원형 구멍 4개
    listOf(0.158f, 0.238f, 0.642f, 0.722f).forEach { f ->
        drawOval(
            color = hole,
            topLeft = Offset(cx(f) - cw * 0.011f, cy(0.888f)),
            size = Size(cw * 0.022f, ch * 0.048f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(cx(f) - cw * 0.011f, cy(0.888f)),
            size = Size(cw * 0.022f, ch * 0.048f),
            style = Stroke(width = 1f)
        )
    }

    // 핀치 롤러
    drawPinchRoller(Offset(cx(0.050f), cy(0.905f)), cw * 0.026f)
    drawPinchRoller(Offset(cx(0.950f), cy(0.905f)), cw * 0.026f)

    // 나사
    drawScrew(Offset(cx(0.036f), cy(0.048f)), ch * 0.024f)
    drawScrew(Offset(cx(0.964f), cy(0.048f)), ch * 0.024f)
    drawScrew(Offset(cx(0.036f), cy(0.955f)), ch * 0.024f)
    drawScrew(Offset(cx(0.964f), cy(0.955f)), ch * 0.024f)

    // 외곽 하이라이트
    drawRoundRect(
        color = shell.copy(alpha = 0.35f),
        topLeft = Offset(left, top),
        size = Size(cw, ch),
        cornerRadius = CornerRadius(ch * 0.05f),
        style = Stroke(width = 1.4.dp.toPx())
    )
}

private fun DrawScope.drawChristmasTree(centerX: Float, baseY: Float, height: Float, halfWidth: Float) {
    // 기둥
    drawRect(
        color = Color(0xFF7C4A22),
        topLeft = Offset(centerX - halfWidth * 0.15f, baseY - height * 0.14f),
        size = Size(halfWidth * 0.30f, height * 0.16f)
    )
    // 3단 잎
    repeat(3) { tier ->
        val bottom = baseY - height * 0.10f - tier * height * 0.24f
        val top = bottom - height * 0.42f
        val w = halfWidth * (1f - tier * 0.24f)
        val path = Path().apply {
            moveTo(centerX, top)
            lineTo(centerX + w, bottom)
            lineTo(centerX - w, bottom)
            close()
        }
        drawPath(
            path,
            Brush.verticalGradient(
                listOf(Color(0xFF33A55D), Color(0xFF1C7B43), Color(0xFF125C32)),
                startY = top,
                endY = bottom
            )
        )
        drawPath(path, Color(0xFF0C3F22).copy(alpha = 0.45f), style = Stroke(width = 1f))
    }
    // 별
    drawCircle(Color(0xFFF1DC72), halfWidth * 0.14f, Offset(centerX, baseY - height * 1.02f))
    drawCircle(Color.White.copy(alpha = 0.75f), halfWidth * 0.05f, Offset(centerX, baseY - height * 1.02f))
    // 장식구
    drawCircle(Color(0xFFE8C54E), halfWidth * 0.07f, Offset(centerX - halfWidth * 0.35f, baseY - height * 0.36f))
    drawCircle(Color(0xFFD6332E), halfWidth * 0.06f, Offset(centerX + halfWidth * 0.30f, baseY - height * 0.56f))
    drawCircle(Color(0xFFF1DC72), halfWidth * 0.055f, Offset(centerX + halfWidth * 0.18f, baseY - height * 0.78f))
    // 선물 상자 (빨간 리본 상자 + 작은 초록 상자)
    val giftSize = halfWidth * 0.62f
    val giftLeft = centerX + halfWidth * 0.34f
    val giftTop = baseY - giftSize * 1.02f
    drawRoundRect(
        color = Color(0xFFC92B28),
        topLeft = Offset(giftLeft, giftTop),
        size = Size(giftSize, giftSize),
        cornerRadius = CornerRadius(giftSize * 0.12f)
    )
    drawRect(Color(0xFFE8C54E), topLeft = Offset(giftLeft + giftSize * 0.42f, giftTop), size = Size(giftSize * 0.16f, giftSize))
    drawRect(Color(0xFFE8C54E), topLeft = Offset(giftLeft, giftTop + giftSize * 0.42f), size = Size(giftSize, giftSize * 0.16f))
    val smallGift = halfWidth * 0.36f
    drawRoundRect(
        color = Color(0xFF2C8C55),
        topLeft = Offset(centerX - halfWidth * 1.05f, baseY - smallGift),
        size = Size(smallGift, smallGift),
        cornerRadius = CornerRadius(smallGift * 0.14f)
    )
}

/** 작은 루돌프 썰매 실루엣 (오른쪽으로 날아가는 모습). */
private fun DrawScope.drawSleighAndReindeer(centerX: Float, centerY: Float, length: Float) {
    val body = Color(0xFF8A5A30)
    val darkBody = Color(0xFF5C3A1C)
    val red = Color(0xFFC22A2C)
    val gold = Color(0xFFE8C54E)

    // 썰매 (뒤쪽)
    val sleighLeft = centerX - length * 0.50f
    val sleighPath = Path().apply {
        moveTo(sleighLeft, centerY - length * 0.05f)
        lineTo(sleighLeft + length * 0.20f, centerY - length * 0.05f)
        lineTo(sleighLeft + length * 0.17f, centerY + length * 0.08f)
        lineTo(sleighLeft + length * 0.02f, centerY + length * 0.08f)
        lineTo(sleighLeft - length * 0.05f, centerY + length * 0.04f)
        lineTo(sleighLeft - length * 0.03f, centerY - length * 0.02f)
        close()
    }
    drawPath(sleighPath, red)
    drawLine(gold, Offset(sleighLeft - length * 0.04f, centerY + length * 0.10f), Offset(sleighLeft + length * 0.21f, centerY + length * 0.10f), strokeWidth = (length * 0.022f).coerceAtLeast(1f), cap = StrokeCap.Round)
    drawCircle(gold, length * 0.045f, Offset(sleighLeft + length * 0.10f, centerY - length * 0.09f))

    // 루돌프 (앞쪽)
    val deerX = centerX + length * 0.14f
    drawOval(color = body, topLeft = Offset(deerX, centerY - length * 0.035f), size = Size(length * 0.20f, length * 0.085f))
    drawCircle(body, length * 0.030f, Offset(deerX + length * 0.21f, centerY - length * 0.070f))
    drawLine(darkBody, Offset(deerX + length * 0.03f, centerY + length * 0.04f), Offset(deerX + length * 0.00f, centerY + length * 0.115f), strokeWidth = (length * 0.016f).coerceAtLeast(1f), cap = StrokeCap.Round)
    drawLine(darkBody, Offset(deerX + length * 0.09f, centerY + length * 0.04f), Offset(deerX + length * 0.075f, centerY + length * 0.12f), strokeWidth = (length * 0.016f).coerceAtLeast(1f), cap = StrokeCap.Round)
    drawLine(darkBody, Offset(deerX + length * 0.15f, centerY + length * 0.04f), Offset(deerX + length * 0.16f, centerY + length * 0.115f), strokeWidth = (length * 0.016f).coerceAtLeast(1f), cap = StrokeCap.Round)
    drawLine(darkBody, Offset(deerX + length * 0.19f, centerY + length * 0.03f), Offset(deerX + length * 0.225f, centerY + length * 0.10f), strokeWidth = (length * 0.016f).coerceAtLeast(1f), cap = StrokeCap.Round)
    // 뿔 (반짝이는 노란색)
    val antlerX = deerX + length * 0.215f
    val antlerY = centerY - length * 0.095f
    drawLine(gold, Offset(antlerX, antlerY), Offset(antlerX - length * 0.015f, antlerY - length * 0.065f), strokeWidth = (length * 0.012f).coerceAtLeast(1f), cap = StrokeCap.Round)
    drawLine(gold, Offset(antlerX - length * 0.010f, antlerY - length * 0.040f), Offset(antlerX + length * 0.020f, antlerY - length * 0.055f), strokeWidth = (length * 0.010f).coerceAtLeast(1f), cap = StrokeCap.Round)
    drawLine(gold, Offset(antlerX - length * 0.015f, antlerY - length * 0.065f), Offset(antlerX + length * 0.015f, antlerY - length * 0.090f), strokeWidth = (length * 0.010f).coerceAtLeast(1f), cap = StrokeCap.Round)
    // 빨간 코
    drawCircle(Color(0xFFE03A34), length * 0.013f, Offset(deerX + length * 0.240f, centerY - length * 0.066f))
    // 뒤로 흐르는 금빛 꼬리
    drawCircle(gold.copy(alpha = 0.85f), length * 0.016f, Offset(sleighLeft - length * 0.09f, centerY))
    drawCircle(gold.copy(alpha = 0.65f), length * 0.012f, Offset(sleighLeft - length * 0.15f, centerY + length * 0.02f))
    drawCircle(gold.copy(alpha = 0.45f), length * 0.009f, Offset(sleighLeft - length * 0.20f, centerY - length * 0.01f))
}

/** XMAS 60 — 스모키 반투명 다크 셸 + 크리스마스 실크스크린. */
private fun DrawScope.drawXmasCassette(
    left: Float,
    top: Float,
    cw: Float,
    ch: Float,
    rotationDeg: Float,
    progress: Float,
    beat: Float,
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>
) {
    fun cx(f: Float): Float = left + f * cw
    fun cy(f: Float): Float = top + f * ch

    // 셸 (스모키 반투명)
    val shellPath = Path().apply {
        addRoundRect(RoundRect(Rect(left, top, left + cw, top + ch), CornerRadius(ch * 0.05f)))
    }
    drawPath(
        shellPath,
        Brush.verticalGradient(
            listOf(Color(0xFF4E535B), Color(0xFF3A3E45), Color(0xFF2B2E33), Color(0xFF23262A)),
            startY = top,
            endY = top + ch
        )
    )
    drawPath(shellPath, Color.White.copy(alpha = 0.16f), style = Stroke(width = 1.5.dp.toPx()))

    // 가운데 격자 창 (카운터 창)
    drawRoundRect(
        color = Color.White.copy(alpha = 0.045f),
        topLeft = Offset(cx(0.365f), cy(0.300f)),
        size = Size(cw * 0.270f, ch * 0.360f),
        cornerRadius = CornerRadius(cw * 0.008f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.16f),
        topLeft = Offset(cx(0.365f), cy(0.300f)),
        size = Size(cw * 0.270f, ch * 0.360f),
        cornerRadius = CornerRadius(cw * 0.008f),
        style = Stroke(width = 1.dp.toPx())
    )
    repeat(3) { i ->
        val gx = cx(0.365f + 0.270f * (i + 1) / 4f)
        drawLine(Color.White.copy(alpha = 0.08f), Offset(gx, cy(0.300f)), Offset(gx, cy(0.660f)), strokeWidth = 1f)
    }
    repeat(3) { i ->
        val gy = cy(0.300f + 0.360f * (i + 1) / 4f)
        drawLine(Color.White.copy(alpha = 0.08f), Offset(cx(0.365f), gy), Offset(cx(0.635f), gy), strokeWidth = 1f)
    }
    silkText(measurer, textCache, "PocketCass", cx(0.50f), cy(0.455f), ch * 0.050f, Color.White.copy(alpha = 0.13f), FontWeight.SemiBold, FontFamily.Serif, center = true)
    drawLine(Color.White.copy(alpha = 0.10f), Offset(cx(0.04f), cy(0.50f)), Offset(cx(0.96f), cy(0.50f)), strokeWidth = 1f)

    // 테이프 릴
    val reelY = cy(0.505f)
    val leftCenter = Offset(cx(0.265f), reelY)
    val rightCenter = Offset(cx(0.735f), reelY)
    val hubRadius = cw * 0.058f
    val minPack = cw * 0.075f
    val maxPack = cw * 0.192f
    val leftPack = lerpFloat(maxPack, minPack, progress) + beat * cw * 0.0015f
    val rightPack = lerpFloat(minPack, maxPack, progress) + beat * cw * 0.0015f
    drawTapePack(leftCenter, leftPack)
    drawTapePack(rightCenter, rightPack)
    drawXmasHub(leftCenter, hubRadius, rotationDeg)
    drawXmasHub(rightCenter, hubRadius, rotationDeg * 0.94f)

    // --- 실크스크린 아트 ---
    // 상단 표기
    silkText(measurer, textCache, "PocketCass", cx(0.050f), cy(0.022f), ch * 0.085f, Color(0xFFF1F2F4), FontWeight.SemiBold, FontFamily.Serif, letterSpacingSp = 0f)
    silkText(measurer, textCache, "XMAS 60", cx(0.950f), cy(0.024f), ch * 0.085f, Color(0xFFF1F2F4), FontWeight.Bold, FontFamily.Serif, alignRight = true)
    drawLine(Color.White.copy(alpha = 0.20f), Offset(cx(0.04f), cy(0.135f)), Offset(cx(0.96f), cy(0.135f)), strokeWidth = 1.dp.toPx())
    drawLine(Color.White.copy(alpha = 0.24f), Offset(cx(0.04f), cy(0.780f)), Offset(cx(0.96f), cy(0.780f)), strokeWidth = 1.dp.toPx())

    // 크리스마스 트리 (양쪽)
    drawChristmasTree(cx(0.072f), cy(0.735f), ch * 0.40f, ch * 0.082f)
    drawChristmasTree(cx(0.928f), cy(0.735f), ch * 0.40f, ch * 0.082f)

    // 루돌프 썰매 실루엣
    drawSleighAndReindeer(cx(0.355f), cy(0.215f), cw * 0.115f)

    // 하단 표기
    silkText(measurer, textCache, "TYPE I   NORMAL POSITION", cx(0.045f), cy(0.800f), ch * 0.043f, Color.White.copy(alpha = 0.66f), FontWeight.Medium, FontFamily.Monospace, letterSpacingSp = 0.6f)
    silkText(measurer, textCache, "SMOKE EDITION    C-60", cx(0.955f), cy(0.800f), ch * 0.043f, Color.White.copy(alpha = 0.66f), FontWeight.Medium, FontFamily.Monospace, alignRight = true)

    // 하단 헤드 몰딩·롤러·나사
    drawHeadAssembly(left, top, cw, ch, Color(0xFFE6E8EA), Color(0xFF0C0D0F))
}

/** CHF60 — 클래식 레드/크림 라벨 카세트. */
private fun DrawScope.drawChfCassette(
    left: Float,
    top: Float,
    cw: Float,
    ch: Float,
    rotationDeg: Float,
    progress: Float,
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>
) {
    fun cx(f: Float): Float = left + f * cw
    fun cy(f: Float): Float = top + f * ch

    val shellPath = Path().apply {
        addRoundRect(RoundRect(Rect(left, top, left + cw, top + ch), CornerRadius(ch * 0.05f)))
    }
    drawPath(
        shellPath,
        Brush.verticalGradient(
            listOf(Color(0xFFFBF6EA), Color(0xFFF2ECDE), Color(0xFFE4DDCD)),
            startY = top,
            endY = top + ch
        )
    )

    // 상단 라벨 줄
    drawLine(Color(0xFFB9B1A0).copy(alpha = 0.7f), Offset(cx(0.035f), cy(0.135f)), Offset(cx(0.965f), cy(0.135f)), strokeWidth = 1.2.dp.toPx())
    drawLine(Color(0xFFB9B1A0).copy(alpha = 0.7f), Offset(cx(0.035f), cy(0.205f)), Offset(cx(0.965f), cy(0.205f)), strokeWidth = 1.2.dp.toPx())
    drawLine(Color(0xFFB9B1A0).copy(alpha = 0.7f), Offset(cx(0.035f), cy(0.275f)), Offset(cx(0.965f), cy(0.275f)), strokeWidth = 1.2.dp.toPx())
    // 작은 바코드 표시
    repeat(6) { i ->
        drawRect(Color(0xFF2A2B2E), topLeft = Offset(cx(0.042f) + i * cw * 0.008f, cy(0.048f)), size = Size(cw * 0.0035f, ch * 0.045f))
    }

    // 빨간 밴드
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFDD332D), Color(0xFFCC231F)), startY = cy(0.345f), endY = cy(0.660f)),
        topLeft = Offset(left, cy(0.345f)),
        size = Size(cw, cy(0.660f) - cy(0.345f))
    )
    // 큰 "A"
    silkText(measurer, textCache, "A", cx(0.095f), cy(0.445f), ch * 0.20f, Color(0xFF131416), FontWeight.Black, FontFamily.SansSerif)
    drawCircle(Color(0xFF131416).copy(alpha = 0.85f), ch * 0.014f, Offset(cx(0.115f), cy(0.625f)))

    // 중앙 윈도우
    val winPath = Path().apply {
        addRoundRect(RoundRect(Rect(cx(0.255f), cy(0.375f), cx(0.770f), cy(0.635f)), CornerRadius(cw * 0.014f)))
    }
    drawPath(winPath, Color(0xFF0F1012))
    clipPath(winPath) {
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF44474D), Color(0xFF303338), Color(0xFF23262A)), startY = cy(0.375f), endY = cy(0.635f)),
            topLeft = Offset(cx(0.255f), cy(0.375f)),
            size = Size(cw * 0.515f, ch * 0.260f)
        )
        // 오른쪽 창의 가로 줄무늬(테이프 가이드 리브)
        var rib = cy(0.382f)
        while (rib < cy(0.630f)) {
            drawLine(Color.White.copy(alpha = 0.06f), Offset(cx(0.500f), rib), Offset(cx(0.765f), rib), strokeWidth = 1f)
            rib += ch * 0.020f
        }
        val reelY = cy(0.505f)
        val leftCenter = Offset(cx(0.372f), reelY)
        val rightCenter = Offset(cx(0.655f), reelY)
        val hubRadius = cw * 0.032f
        val minPack = cw * 0.030f
        val maxPack = cw * 0.080f
        drawTapePack(leftCenter, lerpFloat(maxPack, minPack, progress))
        drawTapePack(rightCenter, lerpFloat(minPack, maxPack, progress))
        drawChfHub(leftCenter, hubRadius, rotationDeg)
        drawChfHub(rightCenter, hubRadius, rotationDeg * 0.94f)
        // 눈금 자
        val ruleY = cy(0.505f)
        drawLine(Color.White.copy(alpha = 0.55f), Offset(cx(0.430f), ruleY), Offset(cx(0.600f), ruleY), strokeWidth = 1.2.dp.toPx())
        repeat(11) { i ->
            val tx = cx(0.430f + 0.170f * i / 10f)
            val tick = if (i % 5 == 0) ch * 0.035f else ch * 0.018f
            drawLine(Color.White.copy(alpha = 0.5f), Offset(tx, ruleY - tick), Offset(tx, ruleY + tick), strokeWidth = 1f)
        }
        drawLine(Color.White.copy(alpha = 0.45f), Offset(cx(0.515f), cy(0.405f)), Offset(cx(0.515f), cy(0.605f)), strokeWidth = 1f)
        silkText(measurer, textCache, "PocketCass", cx(0.515f), cy(0.462f), ch * 0.058f, Color.White.copy(alpha = 0.55f), FontWeight.Medium, FontFamily.Serif, italic = true, center = true)
    }
    drawPath(winPath, Color(0xFF0A0A0C), style = Stroke(width = cw * 0.014f))
    drawPath(winPath, Color.White.copy(alpha = 0.16f), style = Stroke(width = 1.dp.toPx()))

    // 하단 라벨
    silkText(measurer, textCache, "PocketCass", cx(0.050f), cy(0.686f), ch * 0.098f, Color(0xFF121315), FontWeight.Bold, FontFamily.SansSerif, italic = true)
    silkText(measurer, textCache, "TYPE I  NORMAL POSITION", cx(0.052f), cy(0.800f), ch * 0.036f, Color(0xFF6E6A62), FontWeight.SemiBold, FontFamily.SansSerif)
    // 빨간 화살표
    val arrowCenterX = cx(0.515f)
    val arrowY = cy(0.745f)
    val arrowW = cw * 0.075f
    val arrowH = ch * 0.050f
    val arrowPath = Path().apply {
        moveTo(arrowCenterX - arrowW * 0.50f, arrowY - arrowH * 0.24f)
        lineTo(arrowCenterX + arrowW * 0.10f, arrowY - arrowH * 0.24f)
        lineTo(arrowCenterX + arrowW * 0.10f, arrowY - arrowH * 0.55f)
        lineTo(arrowCenterX + arrowW * 0.50f, arrowY)
        lineTo(arrowCenterX + arrowW * 0.10f, arrowY + arrowH * 0.55f)
        lineTo(arrowCenterX + arrowW * 0.10f, arrowY + arrowH * 0.24f)
        lineTo(arrowCenterX - arrowW * 0.50f, arrowY + arrowH * 0.24f)
        close()
    }
    drawPath(arrowPath, Color(0xFFD42B26))
    // 오른쪽 표기
    silkText(measurer, textCache, "COMPACT", cx(0.782f), cy(0.700f), ch * 0.036f, Color(0xFF7A766D), FontWeight.SemiBold, FontFamily.SansSerif, alignRight = true)
    silkText(measurer, textCache, "CASSETTE", cx(0.782f), cy(0.735f), ch * 0.036f, Color(0xFF7A766D), FontWeight.SemiBold, FontFamily.SansSerif, alignRight = true)
    silkText(measurer, textCache, "CHF60", cx(0.962f), cy(0.700f), ch * 0.086f, Color(0xFFD42B26), FontWeight.Black, FontFamily.SansSerif, alignRight = true)

    // 하단 헤드 몰딩·롤러·나사
    drawHeadAssembly(left, top, cw, ch, Color(0xFFE6E8EA), Color(0xFF0C0D0F))
    drawLine(Color(0xFF9F998D).copy(alpha = 0.8f), Offset(left + cw * 0.03f, cy(0.848f)), Offset(left + cw * 0.97f, cy(0.848f)), strokeWidth = 1.dp.toPx())
}

/** MIXTAPE — 기존 디따울림 믹스테이프 스킨 (베이지 셸 + 민트 스트라이프). */
private fun DrawScope.drawMixtapeCassette(
    left: Float,
    top: Float,
    cw: Float,
    ch: Float,
    rotationDeg: Float,
    progress: Float,
    measurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    accent: Color,
    secondary: Color
) {
    fun cx(f: Float): Float = left + f * cw
    fun cy(f: Float): Float = top + f * ch

    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFDAD5C9), Color(0xFFA9A69F), Color(0xFF7A7872), Color(0xFF565553)),
            startY = top,
            endY = top + ch
        ),
        topLeft = Offset(left, top),
        size = Size(cw, ch),
        cornerRadius = CornerRadius(ch * 0.05f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.30f),
        topLeft = Offset(left, top),
        size = Size(cw, ch),
        cornerRadius = CornerRadius(ch * 0.05f),
        style = Stroke(width = 1.5.dp.toPx())
    )

    // 창
    drawRoundRect(
        color = Color(0xFF252A33),
        topLeft = Offset(cx(0.100f), cy(0.165f)),
        size = Size(cw * 0.800f, ch * 0.610f),
        cornerRadius = CornerRadius(cw * 0.040f)
    )
    drawRoundRect(
        color = Color(0xFF11151B),
        topLeft = Offset(cx(0.160f), cy(0.250f)),
        size = Size(cw * 0.680f, ch * 0.420f),
        cornerRadius = CornerRadius(cw * 0.032f)
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.78f),
        topLeft = Offset(cx(0.230f), cy(0.285f)),
        size = Size(cw * 0.540f, ch * 0.055f),
        cornerRadius = CornerRadius(cw * 0.020f)
    )

    val reelY = cy(0.505f)
    val leftCenter = Offset(cx(0.355f), reelY)
    val rightCenter = Offset(cx(0.645f), reelY)
    val hubRadius = cw * 0.072f
    val minPack = cw * 0.078f
    val maxPack = cw * 0.150f
    drawTapePack(leftCenter, lerpFloat(maxPack, minPack, progress))
    drawTapePack(rightCenter, lerpFloat(minPack, maxPack, progress))
    drawXmasHub(leftCenter, hubRadius, rotationDeg)
    drawXmasHub(rightCenter, hubRadius, -rotationDeg * 0.82f)

    // 하단 헤드 창
    drawRoundRect(
        color = Color(0xFF15191F),
        topLeft = Offset(cx(0.260f), cy(0.800f)),
        size = Size(cw * 0.480f, ch * 0.085f),
        cornerRadius = CornerRadius(cw * 0.022f)
    )
    drawCircle(Color(0xFFCAC6BC), cw * 0.017f, Offset(cx(0.355f), cy(0.842f)))
    drawCircle(Color(0xFFCAC6BC), cw * 0.017f, Offset(cx(0.645f), cy(0.842f)))

    // 나사
    drawScrew(Offset(cx(0.086f), cy(0.085f)), ch * 0.024f)
    drawScrew(Offset(cx(0.914f), cy(0.085f)), ch * 0.024f)
    drawScrew(Offset(cx(0.086f), cy(0.915f)), ch * 0.024f)
    drawScrew(Offset(cx(0.914f), cy(0.915f)), ch * 0.024f)

    // 표기
    silkText(measurer, textCache, "SIDE A  ·  DITTA MIX", cx(0.50f), cy(0.070f), ch * 0.062f, Color(0xFF151923), FontWeight.Black, FontFamily.SansSerif, letterSpacingSp = 1.2f, center = true)
    silkText(measurer, textCache, "TYPE I  ·  C-60", cx(0.50f), cy(0.925f), ch * 0.040f, secondary.copy(alpha = 0.9f), FontWeight.Bold, FontFamily.Monospace, center = true)
}
