package com.wavepocket.pocketcass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as GColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.cos
import kotlin.math.sin

/**
 * 외부 네트워크·파일 없이 앱 안에서 그려 내는 코믹 스타일 앨범 아트 8장.
 * 그라데이션 배경 + 방사형 별/레코드/줄무늬/눈송이 + 굵은 제목 글씨로 구성합니다.
 * 결과는 [ImageBitmap] 이라 카세트 케이스 스택과 앨범 아트 뷰가 그대로 그립니다.
 */
internal object DemoArtwork {
    private class CoverPalette(
        val top: Int,
        val bottom: Int,
        val blob: Int,
        val accent: Int,
        val ink: Int,
        val tagInk: Int
    )

    private val palettes = listOf(
        CoverPalette(0xFF1B2350.toInt(), 0xFF6D3BB0.toInt(), 0xFFF05A9E.toInt(), 0xFF2FE3B4.toInt(), 0xFFFFFFFF.toInt(), 0xFF0B1020.toInt()),
        CoverPalette(0xFF0C3B36.toInt(), 0xFF1C7B43.toInt(), 0xFFF1DC72.toInt(), 0xFFF1DC72.toInt(), 0xFFFFF6D8.toInt(), 0xFF10211F.toInt()),
        CoverPalette(0xFF7A1220.toInt(), 0xFFC92B28.toInt(), 0xFFF5E6C8.toInt(), 0xFFF5E6C8.toInt(), 0xFFFFF3E0.toInt(), 0xFF3A0B0E.toInt()),
        CoverPalette(0xFF0F2C4C.toInt(), 0xFF3B7BB5.toInt(), 0xFFDDEBFF.toInt(), 0xFFDDEBFF.toInt(), 0xFFF2F8FF.toInt(), 0xFF0B2136.toInt()),
        CoverPalette(0xFF3A1D4D.toInt(), 0xFF9B3F8C.toInt(), 0xFFFFD45C.toInt(), 0xFFFFD45C.toInt(), 0xFFFFF3F8.toInt(), 0xFF2A0F2E.toInt()),
        CoverPalette(0xFF2E2450.toInt(), 0xFFA98BFF.toInt(), 0xFFF1DC72.toInt(), 0xFFF1DC72.toInt(), 0xFFFFFFFF.toInt(), 0xFF1A1238.toInt()),
        CoverPalette(0xFF4A2A12.toInt(), 0xFFB5651D.toInt(), 0xFFF3D9A4.toInt(), 0xFFF1DC72.toInt(), 0xFFFFF4E0.toInt(), 0xFF2C1608.toInt()),
        CoverPalette(0xFF0B1E2E.toInt(), 0xFF26607A.toInt(), 0xFFF05A9E.toInt(), 0xFFF05A9E.toInt(), 0xFFEAF6FF.toInt(), 0xFF07131E.toInt())
    )

    fun coverCount(): Int = palettes.size

    fun create(index: Int, title: String, artist: String, size: Int = 512): ImageBitmap {
        val p = palettes[index % palettes.size]
        val s = size.toFloat()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1) 대각선 그라데이션 배경
        paint.shader = LinearGradient(0f, 0f, s, s, p.top, p.bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, s, s, paint)
        paint.shader = null

        // 2) 부드러운 글로우 원
        paint.shader = RadialGradient(
            s * 0.72f, s * 0.30f, s * 0.55f,
            intArrayOf(withAlpha(p.blob, 0.78f), withAlpha(p.blob, 0f)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(s * 0.72f, s * 0.30f, s * 0.55f, paint)
        paint.shader = null

        // 3) 모양은 곡마다 돌아가며: 방사형 별 / 레코드 / 대각선 줄무늬 / 눈송이
        when (index % 4) {
            0 -> drawBurst(canvas, paint, s, p)
            1 -> drawVinyl(canvas, paint, s, p)
            2 -> drawStripes(canvas, paint, s, p)
            else -> drawSnow(canvas, paint, s, p)
        }

        // 4) 하프톤 도트
        halftone(canvas, paint, s, p)

        // 5) 제목·아티스트·표기
        drawLabels(canvas, paint, s, p, title, artist, index)

        // 6) 외곽 테두리
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.012f
        paint.color = withAlpha(GColor.WHITE, 0.55f)
        canvas.drawRoundRect(RectF(s * 0.022f, s * 0.022f, s * 0.978f, s * 0.978f), s * 0.045f, s * 0.045f, paint)
        paint.style = Paint.Style.FILL

        return bitmap.asImageBitmap()
    }

    private fun withAlpha(color: Int, alpha: Float): Int = GColor.argb(
        (alpha.coerceIn(0f, 1f) * 255f).toInt(),
        GColor.red(color), GColor.green(color), GColor.blue(color)
    )

    private fun drawBurst(canvas: Canvas, paint: Paint, s: Float, p: CoverPalette) {
        val cx = s * 0.5f
        val cy = s * 0.44f
        val points = 14
        val path = Path()
        for (i in 0 until points * 2) {
            val angle = i * (Math.PI / points) + 0.18
            val radius = if (i % 2 == 0) s * 0.40f else s * 0.22f
            val x = cx + (cos(angle) * radius).toFloat()
            val y = cy + (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        paint.color = withAlpha(p.accent, 0.86f)
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.012f
        paint.color = withAlpha(GColor.WHITE, 0.7f)
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(p.tagInk, 0.85f)
        canvas.drawCircle(cx, cy, s * 0.105f, paint)
        paint.color = withAlpha(p.accent, 0.95f)
        canvas.drawCircle(cx - s * 0.035f, cy - s * 0.035f, s * 0.035f, paint)
    }

    private fun drawVinyl(canvas: Canvas, paint: Paint, s: Float, p: CoverPalette) {
        val cx = s * 0.50f
        val cy = s * 0.44f
        paint.color = withAlpha(p.tagInk, 0.80f)
        canvas.drawCircle(cx, cy, s * 0.34f, paint)
        paint.style = Paint.Style.STROKE
        for (i in 0..4) {
            paint.strokeWidth = s * 0.006f
            paint.color = withAlpha(GColor.WHITE, 0.16f + i * 0.03f)
            canvas.drawCircle(cx, cy, s * (0.30f - i * 0.05f), paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = p.accent
        canvas.drawCircle(cx, cy, s * 0.115f, paint)
        paint.color = withAlpha(p.tagInk, 0.9f)
        canvas.drawCircle(cx, cy, s * 0.028f, paint)
        // 회전하는 듯한 하이라이트
        paint.color = withAlpha(GColor.WHITE, 0.20f)
        canvas.drawArc(RectF(cx - s * 0.34f, cy - s * 0.34f, cx + s * 0.34f, cy + s * 0.34f), -150f, 60f, true, paint)
    }

    private fun drawStripes(canvas: Canvas, paint: Paint, s: Float, p: CoverPalette) {
        paint.color = withAlpha(p.accent, 0.32f)
        var x = -s
        while (x < s * 2f) {
            val stripe = Path().apply {
                moveTo(x, 0f)
                lineTo(x + s * 0.12f, 0f)
                lineTo(x + s * 0.12f - s, s)
                lineTo(x - s, s)
                close()
            }
            canvas.drawPath(stripe, paint)
            x += s * 0.30f
        }
        // 종 모양 원
        paint.color = withAlpha(p.tagInk, 0.85f)
        canvas.drawCircle(s * 0.50f, s * 0.44f, s * 0.16f, paint)
        paint.color = p.accent
        canvas.drawCircle(s * 0.50f, s * 0.44f, s * 0.11f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.018f
        paint.color = withAlpha(GColor.WHITE, 0.85f)
        canvas.drawCircle(s * 0.50f, s * 0.44f, s * 0.20f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawSnow(canvas: Canvas, paint: Paint, s: Float, p: CoverPalette) {
        val flake = Path()
        fun addFlake(cx: Float, cy: Float, r: Float, arms: Int, stroke: Float, color: Int) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = color
            for (a in 0 until arms) {
                val angle = a * (Math.PI * 2 / arms) + 0.26
                val ex = cx + (cos(angle) * r).toFloat()
                val ey = cy + (sin(angle) * r).toFloat()
                canvas.drawLine(cx, cy, ex, ey, paint)
                // 가지
                val bx = cx + (cos(angle) * r * 0.62f).toFloat()
                val by = cy + (sin(angle) * r * 0.62f).toFloat()
                for (side in listOf(-0.7, 0.7)) {
                    canvas.drawLine(
                        bx, by,
                        bx + (cos(angle + side) * r * 0.30f).toFloat(),
                        by + (sin(angle + side) * r * 0.30f).toFloat(),
                        paint
                    )
                }
            }
            paint.style = Paint.Style.FILL
            paint.strokeCap = Paint.Cap.BUTT
        }
        flake.reset()
        addFlake(s * 0.50f, s * 0.44f, s * 0.26f, 6, s * 0.028f, withAlpha(p.accent, 0.95f))
        addFlake(s * 0.17f, s * 0.17f, s * 0.09f, 6, s * 0.012f, withAlpha(GColor.WHITE, 0.75f))
        addFlake(s * 0.84f, s * 0.22f, s * 0.07f, 6, s * 0.010f, withAlpha(GColor.WHITE, 0.65f))
        addFlake(s * 0.82f, s * 0.70f, s * 0.060f, 6, s * 0.009f, withAlpha(p.accent, 0.70f))
        addFlake(s * 0.20f, s * 0.68f, s * 0.050f, 6, s * 0.008f, withAlpha(GColor.WHITE, 0.60f))
    }

    private fun halftone(canvas: Canvas, paint: Paint, s: Float, p: CoverPalette) {
        paint.color = withAlpha(p.ink, 0.16f)
        val step = s * 0.045f
        var row = 0
        var y = s * 0.70f
        while (y < s * 0.97f) {
            var x = s * 0.03f + (if (row % 2 == 0) 0f else step / 2f)
            while (x < s * 0.60f) {
                val r = step * 0.16f * (1f - (x / s) * 0.6f)
                if (r > 0.5f) canvas.drawCircle(x, y, r, paint)
                x += step
            }
            y += step * 0.86f
            row++
        }
    }

    private fun drawLabels(canvas: Canvas, paint: Paint, s: Float, p: CoverPalette, title: String, artist: String, index: Int) {
        val black = Typeface.create("sans-serif-black", Typeface.BOLD)
        val bold = Typeface.create("sans-serif", Typeface.BOLD)
        val mono = Typeface.create("monospace", Typeface.BOLD)

        // 상단 표기
        paint.typeface = mono
        paint.textSize = s * 0.038f
        paint.color = withAlpha(p.ink, 0.78f)
        paint.letterSpacing = 0.12f
        canvas.drawText("POCKETCASS · XMAS 60", s * 0.065f, s * 0.105f, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("SIDE A  ${"%02d".format(index + 1)}", s * 0.935f, s * 0.105f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.letterSpacing = 0f

        // 제목: 단어 단위로 최대 2~3줄, 폭에 맞게 크기 조정
        val upper = title.uppercase()
        var textSize = s * 0.125f
        var lines: List<String> = listOf(upper)
        while (textSize > s * 0.05f) {
            paint.textSize = textSize
            paint.typeface = black
            lines = wrapText(paint, upper, s * 0.82f)
            val widest = lines.maxOfOrNull { paint.measureText(it) } ?: 0f
            if (lines.size <= 3 && widest <= s * 0.82f) break
            textSize *= 0.92f
        }
        paint.textSize = textSize
        paint.typeface = black
        val lineH = textSize * 1.04f
        val blockTop = s * 0.44f - (lines.size - 1) * lineH * 0.5f
        paint.color = withAlpha(p.tagInk, 0.55f)
        lines.forEachIndexed { i, line ->
            canvas.drawText(line, s * 0.095f + s * 0.010f, blockTop + i * lineH + s * 0.014f, paint)
        }
        paint.color = p.ink
        lines.forEachIndexed { i, line ->
            canvas.drawText(line, s * 0.095f, blockTop + i * lineH, paint)
        }

        // 아티스트 태그 (강조색 알약)
        paint.typeface = bold
        var artistSize = s * 0.052f
        paint.textSize = artistSize
        val maxTag = s * 0.80f
        var artistWidth = paint.measureText(artist)
        if (artistWidth > maxTag - s * 0.10f) {
            artistSize *= (maxTag - s * 0.10f) / artistWidth
            paint.textSize = artistSize
            artistWidth = paint.measureText(artist)
        }
        val tagLeft = s * 0.07f
        val tagTop = s * 0.835f
        val tagW = artistWidth + s * 0.09f
        val tagH = artistSize * 1.75f
        paint.color = p.accent
        canvas.drawRoundRect(RectF(tagLeft, tagTop, tagLeft + tagW, tagTop + tagH), tagH / 2f, tagH / 2f, paint)
        paint.color = p.tagInk
        val fm = paint.fontMetrics
        val baseline = tagTop + tagH / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(artist, tagLeft + s * 0.045f, baseline, paint)
    }

    private fun wrapText(paint: Paint, text: String, maxWidth: Float): List<String> {
        val words = text.split(' ')
        val lines = ArrayList<String>()
        var line = ""
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth || line.isEmpty()) {
                line = candidate
            } else {
                lines.add(line)
                line = word
            }
        }
        if (line.isNotEmpty()) lines.add(line)
        return lines
    }
}
