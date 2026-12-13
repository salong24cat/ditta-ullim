package com.wavepocket.radio

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val ReceiptPaper = Color(0xFFFFFEFA)
private val ReceiptInk = Color(0xFF171717)
private val ReceiptGray = Color(0xFF66645F)
private val ReceiptEdge = Color(0xFFD8D5CC)

/** Monthly / all-time listening history shown as a printable cafe-style paper receipt. */
@Composable
internal fun ListeningReceiptDialog(
    entries: List<ListeningEntry>,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onShare: (ListeningReceiptImageData) -> Unit,
    onSave: (ListeningReceiptImageData) -> Unit,
    onClear: () -> Unit
) {
    val receiptNowMillis = remember { nowMillis }
    var selectedPeriod by remember { mutableStateOf(ReceiptPeriod.MONTH) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    val monthStart = remember(receiptNowMillis) { monthStartMillis(receiptNowMillis) }
    var customStartMs by remember(receiptNowMillis) { mutableStateOf(monthStart) }
    var customEndMs by remember(receiptNowMillis) { mutableStateOf(localDayStart(receiptNowMillis)) }
    val context = LocalContext.current
    val openDateRangePicker = {
        showListeningDateRangePicker(context, customStartMs, customEndMs, receiptNowMillis) { startMs, endMs ->
            customStartMs = startMs
            customEndMs = endMs
            selectedPeriod = ReceiptPeriod.CUSTOM
        }
    }
    val filteredEntries = when (selectedPeriod) {
        ReceiptPeriod.MONTH -> entries.filter { it.startedAtMs >= monthStart }
        ReceiptPeriod.ALL -> entries
        ReceiptPeriod.CUSTOM -> listeningEntriesInRange(entries, customStartMs, nextLocalDayStart(customEndMs))
    }
    val aggregates = aggregateListening(filteredEntries, sinceMs = null, limit = 20)
    val totalMs = filteredEntries.sumOf { it.listenedMs }
    val periodLabel = when (selectedPeriod) {
        ReceiptPeriod.MONTH -> listeningMonthLabel(receiptNowMillis)
        ReceiptPeriod.ALL -> "전체"
        ReceiptPeriod.CUSTOM -> "${receiptDateLabel(customStartMs)} ~ ${receiptDateLabel(customEndMs)}"
    }
    val issuedAt = remember(receiptNowMillis) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA).format(Date(receiptNowMillis))
    }
    val receiptNumber = remember(receiptNowMillis) {
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.KOREA).format(Date(receiptNowMillis))
    }
    val barcodeSeed = remember(aggregates, totalMs) {
        aggregates.fold(totalMs.hashCode()) { seed, item -> seed * 31 + item.title.hashCode() + item.artist.hashCode() }
    }
    val imageData = ListeningReceiptImageData(periodLabel, issuedAt, receiptNumber, aggregates, totalMs)

    GlassSheet(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("청취 영수증", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(
                    "많이 들은 순 · 최대 20개",
                    color = Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            TextButton(onClick = { showClearConfirmation = true }, enabled = entries.isNotEmpty()) {
                Text("기록 초기화", color = if (entries.isNotEmpty()) Muted else Muted.copy(alpha = 0.5f), maxLines = 1)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ReceiptScopePill(
                label = listeningMonthLabel(receiptNowMillis),
                selected = selectedPeriod == ReceiptPeriod.MONTH,
                onClick = { selectedPeriod = ReceiptPeriod.MONTH },
                modifier = Modifier.weight(1f)
            )
            ReceiptScopePill(
                label = "전체",
                selected = selectedPeriod == ReceiptPeriod.ALL,
                onClick = { selectedPeriod = ReceiptPeriod.ALL },
                modifier = Modifier.weight(1f)
            )
            ReceiptScopePill(
                label = "기간 설정",
                selected = selectedPeriod == ReceiptPeriod.CUSTOM,
                onClick = openDateRangePicker,
                modifier = Modifier.weight(1f)
            )
        }
        if (selectedPeriod == ReceiptPeriod.CUSTOM) {
            Text(
                "설정 기간: $periodLabel",
                color = Muted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 7.dp)
            )
        }
        Spacer(Modifier.height(12.dp))

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .background(ReceiptPaper, RoundedCornerShape(3.dp))
                    .border(1.dp, ReceiptEdge, RoundedCornerShape(3.dp))
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Text(
                    "DITTA ULLIM",
                    color = ReceiptInk,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.2.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "MUSIC RECEIPT",
                    color = ReceiptInk,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "LISTENING RECORD",
                    color = ReceiptGray,
                    fontSize = 9.sp,
                    letterSpacing = 1.6.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                )

                Spacer(Modifier.height(14.dp))
                ReceiptDashedRule()
                Spacer(Modifier.height(8.dp))
                ReceiptMetaRow("발행 일시", issuedAt)
                ReceiptMetaRow("청취 기간", periodLabel)
                ReceiptMetaRow("영수증 번호", receiptNumber)
                Spacer(Modifier.height(8.dp))
                ReceiptDashedRule()
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "NO.  ITEM",
                        color = ReceiptInk,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "TIME",
                        color = ReceiptInk,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(5.dp))

                if (aggregates.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "아직 기록된 청취가 없습니다.\n5초 이상 들은 곡과 방송이 여기에 쌓입니다.",
                        color = ReceiptGray,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(8.dp))
                } else {
                    aggregates.forEachIndexed { index, item ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${(index + 1).toString().padStart(2, '0')}. ${item.title}",
                                    color = ReceiptInk,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val details = buildList {
                                    item.artist.takeIf(String::isNotBlank)?.let(::add)
                                    if (item.isStation) add("라디오")
                                    add("재생 ${item.playCount}회")
                                }.joinToString(" · ")
                                Text(
                                    details,
                                    color = ReceiptGray,
                                    fontSize = 9.sp,
                                    lineHeight = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 18.dp, top = 1.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                formatListeningDuration(item.listenedMs),
                                color = ReceiptInk,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 1.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(7.dp))
                ReceiptDashedRule()
                Spacer(Modifier.height(8.dp))
                ReceiptMetaRow("표시 항목", "${aggregates.size}곡")
                ReceiptMetaRow("기간 총 청취", formatListeningDuration(totalMs))
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "TOTAL",
                        color = ReceiptInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        formatListeningDuration(totalMs),
                        color = ReceiptInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(9.dp))
                ReceiptDashedRule()
                if (aggregates.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "기간 내 최다 청취",
                        color = ReceiptGray,
                        fontSize = 9.sp,
                        letterSpacing = 0.5.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        aggregates.first().title,
                        color = ReceiptInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(top = 3.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    ReceiptBarcode(seed = barcodeSeed)
                    Text(
                        receiptNumber.replace("-", ""),
                        color = ReceiptGray,
                        fontSize = 8.sp,
                        letterSpacing = 1.4.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "THANK YOU FOR LISTENING!",
                    color = ReceiptInk,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "디따울림 청취 영수증",
                    color = ReceiptGray,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = { onSave(imageData) },
                enabled = aggregates.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("PNG 저장", color = if (aggregates.isNotEmpty()) Accent else Muted, maxLines = 1) }
            TextButton(
                onClick = { onShare(imageData) },
                enabled = aggregates.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("PNG 공유", color = if (aggregates.isNotEmpty()) Accent else Muted, maxLines = 1) }
            TextButton(onClick = onDismiss, modifier = Modifier.weight(0.7f)) {
                Text("닫기", color = Muted, maxLines = 1)
            }
        }
    }
    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            containerColor = Color(0xFF1D1D27),
            shape = RoundedCornerShape(24.dp),
            title = { Text("청취 기록 초기화", color = TextPrimary) },
            text = {
                Text(
                    "기기에 저장된 청취 기록 ${entries.size}개를 모두 지울까요? 지운 뒤에는 새 청취부터 다시 기록됩니다.",
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirmation = false
                    onClear()
                }) { Text("초기화", color = Color(0xFFFF8A80)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) { Text("취소", color = Muted) }
            }
        )
    }
}

private enum class ReceiptPeriod { MONTH, ALL, CUSTOM }

private fun showListeningDateRangePicker(
    context: Context,
    currentStartMs: Long,
    currentEndMs: Long,
    nowMillis: Long,
    onSelected: (startMs: Long, endMs: Long) -> Unit
) {
    val todayStart = localDayStart(nowMillis)
    val initialStart = localDayStart(currentStartMs).coerceAtMost(todayStart)
    val startCalendar = Calendar.getInstance().apply { timeInMillis = initialStart }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            val selectedStart = calendarDayStart(year, month, day)
            val endCalendar = Calendar.getInstance().apply {
                timeInMillis = localDayStart(currentEndMs).coerceIn(selectedStart, todayStart)
            }
            DatePickerDialog(
                context,
                { _, endYear, endMonth, endDay -> onSelected(selectedStart, calendarDayStart(endYear, endMonth, endDay)) },
                endCalendar.get(Calendar.YEAR),
                endCalendar.get(Calendar.MONTH),
                endCalendar.get(Calendar.DAY_OF_MONTH)
            ).apply {
                setTitle("종료일 선택")
                datePicker.minDate = selectedStart
                datePicker.maxDate = nowMillis
            }.show()
        },
        startCalendar.get(Calendar.YEAR),
        startCalendar.get(Calendar.MONTH),
        startCalendar.get(Calendar.DAY_OF_MONTH)
    ).apply {
        setTitle("시작일 선택")
        datePicker.maxDate = nowMillis
    }.show()
}

private fun calendarDayStart(year: Int, month: Int, day: Int): Long = Calendar.getInstance().apply {
    clear()
    set(Calendar.YEAR, year)
    set(Calendar.MONTH, month)
    set(Calendar.DAY_OF_MONTH, day)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun localDayStart(timeMs: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timeMs
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun nextLocalDayStart(dayStartMs: Long): Long = Calendar.getInstance().apply {
    timeInMillis = dayStartMs
    add(Calendar.DAY_OF_MONTH, 1)
}.timeInMillis

private fun receiptDateLabel(timeMs: Long): String = SimpleDateFormat("yyyy.MM.dd", Locale.KOREA).format(Date(timeMs))

@Composable
private fun ReceiptMetaRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            label,
            color = ReceiptGray,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            color = ReceiptInk,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ReceiptDashedRule() {
    Canvas(Modifier.fillMaxWidth().height(7.dp)) {
        val y = size.height / 2f
        val dashLength = 5.dp.toPx()
        val gapLength = 4.dp.toPx()
        val stroke = 1.dp.toPx()
        var x = 0f
        while (x < size.width) {
            val end = (x + dashLength).coerceAtMost(size.width)
            drawLine(ReceiptInk, Offset(x, y), Offset(end, y), strokeWidth = stroke)
            x = end + gapLength
        }
    }
}

@Composable
private fun ReceiptBarcode(seed: Int) {
    Canvas(Modifier.fillMaxWidth().height(42.dp).padding(horizontal = 20.dp)) {
        var value = if (seed == 0) 1 else seed
        var x = 0f
        val unit = 1.25.dp.toPx()
        val gapUnit = 0.75.dp.toPx()
        while (x < size.width - unit) {
            value = value * 1_103_515_245 + 12_345
            val barWidth = (1 + ((value ushr 24) and 3)) * unit
            drawRect(
                color = ReceiptInk,
                topLeft = Offset(x, 0f),
                size = Size(barWidth.coerceAtMost(size.width - x), size.height)
            )
            val gap = (1 + ((value ushr 28) and 2)) * gapUnit
            x += barWidth + gap
        }
    }
}

@Composable
private fun ReceiptScopePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .background(
                if (selected) Accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                RoundedCornerShape(14.dp)
            )
            .border(
                1.dp,
                if (selected) Accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) TextPrimary else Muted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
