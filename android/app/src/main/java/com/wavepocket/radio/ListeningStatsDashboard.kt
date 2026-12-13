package com.wavepocket.radio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal data class ListeningPeriodStat(val startMs: Long, val listenedMs: Long)
internal data class ListeningStats(
    val daily: List<ListeningPeriodStat>,
    val weekly: List<ListeningPeriodStat>,
    val topTracks: List<ListeningAggregate>,
    val topStations: List<ListeningAggregate>
)

/** Calendar-local days and Monday-based weeks; entries are attributed by segment start time. */
internal fun buildListeningStats(entries: List<ListeningEntry>, nowMs: Long): ListeningStats {
    fun startOfDay(timeMs: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = timeMs
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val today = startOfDay(nowMs)
    val dailyStarts = (6 downTo 0).map { offset -> (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -offset) } }
    val week = (today.clone() as Calendar).apply {
        val day = get(Calendar.DAY_OF_WEEK)
        add(Calendar.DAY_OF_MONTH, -((day + 5) % 7))
    }
    val weeklyStarts = (6 downTo 0).map { offset -> (week.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, -offset) } }
    fun totals(starts: List<Calendar>, interval: Int): List<ListeningPeriodStat> = starts.map { start ->
        val end = (start.clone() as Calendar).apply { add(interval, 1) }.timeInMillis
        ListeningPeriodStat(start.timeInMillis, entries.asSequence()
            .filter { it.listenedMs >= MIN_RECORDED_LISTENING_MS && it.startedAtMs >= start.timeInMillis && it.startedAtMs < end }
            .sumOf { it.listenedMs })
    }
    val qualified = entries.filter { it.listenedMs >= MIN_RECORDED_LISTENING_MS }
    return ListeningStats(
        daily = totals(dailyStarts, Calendar.DAY_OF_MONTH),
        weekly = totals(weeklyStarts, Calendar.WEEK_OF_YEAR),
        topTracks = aggregateListening(qualified.filterNot { it.isStation }, null, 5),
        topStations = aggregateListening(qualified.filter { it.isStation }, null, 5)
    )
}

/** Standalone dashboard sheet. Pass the current store snapshot and a fixed timestamp for deterministic rendering. */
@Composable
internal fun ListeningStatsDashboard(
    entries: List<ListeningEntry>,
    nowMillis: Long,
    onDismiss: () -> Unit
) {
    val stats = buildListeningStats(entries, nowMillis)
    GlassSheet(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("청취 통계", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "최근 기록의 듣는 시간과 자주 들은 곡·방송을 모아 봅니다",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        SheetSectionLabel("일간 청취 시간 · 최근 7일")
        ListeningStatsBars(stats.daily, weekly = false)
        SheetSectionLabel("주간 청취 시간 · 최근 7주")
        ListeningStatsBars(stats.weekly, weekly = true)
        SheetSectionLabel("자주 들은 곡·방송")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ListeningTopList("최애 곡 TOP 5", stats.topTracks, Modifier.weight(1f))
            ListeningTopList("최애 방송 TOP 5", stats.topStations, Modifier.weight(1f))
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("닫기", color = Muted)
        }
    }
}

@Composable
private fun ListeningStatsBars(items: List<ListeningPeriodStat>, weekly: Boolean) {
    val maxValue = (items.maxOfOrNull { it.listenedMs } ?: 0L).coerceAtLeast(1L).toFloat()
    val barColor = Accent
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(68.dp)) {
            val slot = size.width / items.size
            val barWidth = slot * 0.52f
            items.forEachIndexed { index, item ->
                val height = size.height * (item.listenedMs / maxValue).toFloat()
                drawRect(barColor, Offset(index * slot + (slot - barWidth) / 2f, size.height - height), Size(barWidth, height.coerceAtLeast(if (item.listenedMs > 0) 2f else 0f)))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val format = SimpleDateFormat(if (weekly) "M/d" else "E", Locale.KOREA)
            items.forEach { item -> Text(format.format(Date(item.startMs)), color = Muted, fontSize = 8.sp, maxLines = 1) }
        }
        Text("합계 ${formatListeningDuration(items.sumOf { it.listenedMs })}", color = TextPrimary, fontSize = 11.sp, modifier = Modifier.align(Alignment.End).padding(top = 2.dp))
    }
}

@Composable
private fun ListeningTopList(title: String, items: List<ListeningAggregate>, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (items.isEmpty()) {
            Text("기록 없음", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
        } else items.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 5.dp)) {
                Text("${index + 1}.", color = Accent, fontSize = 10.sp)
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, color = TextPrimary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatListeningDuration(item.listenedMs), color = Muted, fontSize = 9.sp, maxLines = 1)
                }
            }
        }
    }
}
