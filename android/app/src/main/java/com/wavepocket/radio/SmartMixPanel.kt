package com.wavepocket.radio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SmartMixDialog(
    tracks: List<LocalTrack>,
    history: List<ListeningEntry>,
    nowMs: Long,
    onPlayTracks: (List<LocalTrack>) -> Unit,
    onDismiss: () -> Unit
) {
    val candidates = remember(tracks, history, nowMs) { smartMixCandidates(tracks, history, nowMs, limit = 50) }
    val top = candidates.take(5)
    val rediscovery = candidates
        .filter { nowMs - it.lastPlayedAtMs >= 30L * 24 * 60 * 60 * 1000 }
        .sortedWith(compareBy<SmartMixCandidate> { it.lastPlayedAtMs }.thenByDescending { it.score })
        .take(5)
    val mix = (top + rediscovery).distinctBy { it.track.id }.map(SmartMixCandidate::track)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = { Text("스마트 믹스", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("청취 기록을 바탕으로 자주 듣는 곡과 30일 이상 쉬었던 곡을 골랐어요.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                if (candidates.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "아직 만들 수 있는 믹스가 없습니다. 보관함 곡을 5초 이상 들으면 이력에 맞춰 추천합니다.",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                } else {
                    if (top.isNotEmpty()) {
                        Text("자주 듣는 TOP", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        top.forEachIndexed { index, candidate -> SmartMixRow(index + 1, candidate, nowMs) }
                    }
                    if (rediscovery.isNotEmpty()) {
                        Text("다시 발견하기", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                        rediscovery.forEachIndexed { index, candidate -> SmartMixRow(index + 1, candidate, nowMs) }
                    } else {
                        Text("한 달 이상 쉬었던 기록 곡이 아직 없어 TOP 목록으로 구성합니다.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPlayTracks(mix); onDismiss() }, enabled = mix.isNotEmpty()) {
                Text("${mix.size}곡 스마트 믹스 재생", color = if (mix.isNotEmpty()) Accent else Muted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("닫기", color = Muted) } }
    )
}

@Composable
private fun SmartMixRow(index: Int, candidate: SmartMixCandidate, nowMs: Long) {
    val daysAgo = ((nowMs - candidate.lastPlayedAtMs).coerceAtLeast(0L) / 86_400_000L).toInt()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(index.toString().padStart(2, '0'), color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(candidate.track.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(candidate.track.artist, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text("${candidate.playCount}회 · ${daysAgo}일 전", color = Muted, fontSize = 9.sp, maxLines = 1)
    }
}
