package com.wavepocket.radio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

internal data class ListeningReceiptImageData(
    val periodLabel: String,
    val issuedAt: String,
    val receiptNumber: String,
    val aggregates: List<ListeningAggregate>,
    val totalMs: Long
)

/** Renders a readable paper-style receipt into the app cache and returns a temporary share URI. */
internal fun createListeningReceiptPng(context: Context, data: ListeningReceiptImageData): Uri? = runCatching {
    val width = 1_080
    val left = 76f
    val right = width - 76f
    val titlePaint = paint(48f, bold = true)
    val headerPaint = paint(31f, bold = true)
    val bodyPaint = paint(26f)
    val smallPaint = paint(21f, color = 0xFF68655E.toInt())
    val strongPaint = paint(29f, bold = true)
    val itemTextWidth = right - left - 240f
    val preparedRows = data.aggregates.mapIndexed { index, item ->
        val titleLines = wrapText("${(index + 1).toString().padStart(2, '0')}. ${item.title}", bodyPaint, itemTextWidth)
        val details = buildList {
            item.artist.takeIf(String::isNotBlank)?.let(::add)
            if (item.isStation) add("라디오")
            add("재생 ${item.playCount}회")
        }.joinToString(" · ")
        val detailLines = wrapText(details, smallPaint, itemTextWidth)
        Triple(item, titleLines, detailLines)
    }
    val headerHeight = 520f
    val rowsHeight = preparedRows.sumOf { (_, titleLines, detailLines) ->
        (titleLines.size * 39 + detailLines.size * 30 + 28).toDouble()
    }.toFloat()
    val footerHeight = 360f
    val height = max(1_250, (headerHeight + rowsHeight + footerHeight).toInt())
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFFFFFEFA.toInt())
    val ink = 0xFF171717.toInt()
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9A978F.toInt(); strokeWidth = 2f }
    val centered = paint(22f, color = 0xFF68655E.toInt()).apply { textAlign = Paint.Align.CENTER }
    var y = 78f

    centered.textSize = 24f
    centered.color = ink
    centered.typeface = Typeface.create("sans-serif-monospace", Typeface.BOLD)
    canvas.drawText("DITTA ULLIM", width / 2f, y, centered)
    y += 72f
    centered.textSize = 52f
    canvas.drawText("청취 영수증", width / 2f, y, centered)
    y += 45f
    centered.textSize = 22f
    centered.color = 0xFF68655E.toInt()
    centered.typeface = Typeface.create("sans-serif-monospace", Typeface.NORMAL)
    canvas.drawText("MUSIC LISTENING RECEIPT", width / 2f, y, centered)
    y += 65f
    drawDashedRule(canvas, left, right, y, linePaint)
    y += 45f
    drawLabelValue(canvas, left, right, y, "청취 기간", data.periodLabel, smallPaint, bodyPaint); y += 39f
    drawLabelValue(canvas, left, right, y, "발행 일시", data.issuedAt, smallPaint, bodyPaint); y += 39f
    drawLabelValue(canvas, left, right, y, "영수증 번호", data.receiptNumber, smallPaint, bodyPaint); y += 46f
    drawDashedRule(canvas, left, right, y, linePaint)
    y += 45f
    canvas.drawText("NO.  ITEM", left, y, strongPaint)
    val timePaint = Paint(strongPaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText("TIME", right, y, timePaint)
    y += 40f

    preparedRows.forEachIndexed { index, (item, titleLines, detailLines) ->
        val rowStart = y
        titleLines.forEach { line ->
            canvas.drawText(line, left, y, bodyPaint)
            y += 35f
        }
        detailLines.forEach { line ->
            canvas.drawText(line, left + 34f, y, smallPaint)
            y += 29f
        }
        val timeValue = formatListeningDuration(item.listenedMs)
        val timeTextPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(timeValue, right, rowStart + 1f, timeTextPaint)
        y += 19f
        if (index < preparedRows.lastIndex) {
            drawDashedRule(canvas, left, right, y, linePaint)
            y += 20f
        }
    }
    y += 12f
    drawDashedRule(canvas, left, right, y, linePaint)
    y += 48f
    drawLabelValue(canvas, left, right, y, "표시 항목", "${data.aggregates.size}곡", smallPaint, bodyPaint); y += 46f
    canvas.drawText("TOTAL", left, y, headerPaint)
    val totalPaint = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText(formatListeningDuration(data.totalMs), right, y, totalPaint)
    y += 48f
    drawDashedRule(canvas, left, right, y, linePaint)
    y += 64f
    centered.textSize = 21f
    centered.color = 0xFF68655E.toInt()
    canvas.drawText("기간 내 최다 청취", width / 2f, y, centered)
    y += 35f
    centered.textSize = 24f
    centered.color = ink
    canvas.drawText(data.aggregates.firstOrNull()?.title ?: "오늘의 음악", width / 2f, y, centered)
    y += 45f
    drawBarcode(canvas, left + 115f, right - 115f, y, 56f, data.receiptNumber.hashCode() + data.totalMs.hashCode())
    y += 100f
    centered.textSize = 21f
    centered.color = ink
    centered.typeface = Typeface.create("sans-serif-monospace", Typeface.BOLD)
    canvas.drawText("THANK YOU FOR LISTENING!", width / 2f, y, centered)
    y += 35f
    centered.textSize = 18f
    centered.color = 0xFF68655E.toInt()
    centered.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    canvas.drawText("디따울림 청취 영수증", width / 2f, y, centered)

    val directory = File(context.cacheDir, "shared").apply { mkdirs() }
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
    val output = File(directory, "listening-receipt-$stamp.png")
    FileOutputStream(output).use { stream -> check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) }
    bitmap.recycle()
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", output)
}.getOrNull()

private fun paint(size: Float, color: Int = 0xFF171717.toInt(), bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = size
    this.color = color
    typeface = Typeface.create("sans-serif-monospace", if (bold) Typeface.BOLD else Typeface.NORMAL)
}

private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
    if (text.isBlank()) return listOf("")
    val result = mutableListOf<String>()
    val current = StringBuilder()
    text.forEach { character ->
        if (current.isNotEmpty() && paint.measureText(current.toString() + character) > maxWidth) {
            result += current.toString()
            current.clear()
        }
        current.append(character)
    }
    if (current.isNotEmpty()) result += current.toString()
    return result
}

private fun drawDashedRule(canvas: Canvas, left: Float, right: Float, y: Float, paint: Paint) {
    var x = left
    while (x < right) {
        val end = (x + 10f).coerceAtMost(right)
        canvas.drawLine(x, y, end, y, paint)
        x = end + 8f
    }
}

private fun drawLabelValue(canvas: Canvas, left: Float, right: Float, y: Float, label: String, value: String, labelPaint: Paint, valuePaint: Paint) {
    canvas.drawText(label, left, y, labelPaint)
    val alignRight = Paint(valuePaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText(value, right, y, alignRight)
}

private fun drawBarcode(canvas: Canvas, left: Float, right: Float, top: Float, height: Float, seed: Int) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF171717.toInt() }
    var value = if (seed == 0) 1 else seed
    var x = left
    while (x < right - 3f) {
        value = value * 1_103_515_245 + 12_345
        val barWidth = (1 + ((value ushr 24) and 4)) * 3f
        canvas.drawRect(RectF(x, top, (x + barWidth).coerceAtMost(right), top + height), paint)
        x += barWidth + (2 + ((value ushr 28) and 3)) * 2f
    }
}
