package com.wavepocket.radio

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Monthly / all-time listening receipt styled as a glass till receipt. The text version is
 * handed to the Android share sheet so the receipt can leave the app as plain text.
 */
@Composable
internal fun ListeningReceiptDialog(
    entries: List<ListeningEntry>,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onShare: (String) -> Unit
) {
    var allTime by remember { mutableStateOf(false) }
    val monthStart = remember(nowMillis) { monthStartMillis(nowMillis) }
    val since = if (allTime) null else monthStart
    val aggregates = aggregateListening(entries, since, 20)
    val totalMs = entries.sumOf { entry -> if (since == null || entry.startedAtMs >= monthStart) entry.listenedMs else 0L }
    val heading = if (allTime) {
        "디따울림 청취 영수증 · 전체"
    } else {
        "디따울림 청취 영수증 · " + listeningMonthLabel(nowMillis)
    }
    val shareText = buildReceiptShareText(heading, aggregates, totalMs)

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
            Text(
                formatListeningDuration(totalMs),
                color = Accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ReceiptScopePill(
                label = listeningMonthLabel(nowMillis),
                selected = !allTime,
                onClick = { allTime = false },
                modifier = Modifier.weight(1f)
            )
            ReceiptScopePill(
                label = "전체",
                selected = allTime,
                onClick = { allTime = true },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.02f))),
                    RoundedCornerShape(20.dp)
                )
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                "DITTA ULLIM · RECEIPT",
                color = Muted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.height(10.dp))
            if (aggregates.isEmpty()) {
                Text(
                    "아직 기록이 없습니다. 5초 이상 들은 곡과 방송부터 쌓입니다.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            } else {
                aggregates.forEachIndexed { index, item ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            (index + 1).toString().padStart(2, '0'),
                            color = if (index < 3) Accent else Muted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(26.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.title,
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                listOfNotNull(
                                    item.artist.takeIf(String::isNotBlank),
                                    if (item.isStation) "라디오" else null
                                ).joinToString(" · ").ifBlank { " " },
                                color = Muted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            formatListeningDuration(item.listenedMs),
                            color = SecondaryAccent,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Divider(color = Color.White.copy(alpha = 0.10f))
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("합계", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        formatListeningDuration(totalMs) + " · " + aggregates.size + "곡",
                        color = Accent,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = { onShare(shareText) },
                enabled = aggregates.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("텍스트로 공유", color = if (aggregates.isNotEmpty()) Accent else Muted, maxLines = 1) }
            TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                Text("닫기", color = Muted, maxLines = 1)
            }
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
