package com.wavepocket.radio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun LyricsDialog(
    title: String,
    artist: String,
    lyrics: LyricsResult?,
    loading: Boolean,
    positionMs: Long,
    onFetch: () -> Unit,
    onDismiss: () -> Unit
) {
    val timedLines = lyrics?.syncedLyrics?.let(::parseSyncedLyrics).orEmpty()
    val activeIndex = activeLyricLineIndex(timedLines, positionMs)
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, timedLines.size) {
        if (activeIndex >= 0) runCatching { listState.animateScrollToItem(activeIndex) }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                .glass(shape = RoundedCornerShape(26.dp), tintAlpha = 0.10f, strokeAlpha = 0.30f)
                .heightIn(max = 560.dp)
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("가사", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("$title · $artist", color = Muted, fontSize = 11.sp, maxLines = 1)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Close, "가사 닫기", tint = Muted, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            when {
                loading -> Box(Modifier.fillMaxWidth().heightIn(min = 200.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = Accent, modifier = Modifier.size(30.dp))
                        Text("가사를 찾고 있어요…", color = Muted, fontSize = 12.sp)
                    }
                }
                lyrics == null -> Box(Modifier.fillMaxWidth().heightIn(min = 180.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("표시할 가사를 찾지 못했습니다.", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                        Text("인터넷 연결을 확인하거나 다시 시도해 주세요.", color = Muted.copy(alpha = 0.78f), fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                        TextButton(onClick = onFetch) { Text("다시 찾기", color = Accent, fontSize = 12.sp) }
                    }
                }
                timedLines.isNotEmpty() -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    itemsIndexed(timedLines) { index, line ->
                        val active = index == activeIndex
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .then(
                                    if (active) Modifier.glass(
                                        shape = RoundedCornerShape(12.dp),
                                        tint = Accent,
                                        tintAlpha = 0.10f,
                                        strokeAlpha = 0.22f
                                    ) else Modifier
                                )
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                line.text.ifBlank { "♪" },
                                color = if (active) Accent else TextPrimary.copy(alpha = 0.70f),
                                fontSize = if (active) 17.sp else 14.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                else -> LazyColumn(Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 400.dp)) {
                    itemsIndexed(lyrics.plainLyrics.lines()) { _, line ->
                        Text(line.ifBlank { " " }, color = TextPrimary.copy(alpha = 0.88f), fontSize = 14.sp, lineHeight = 22.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "가사 제공: ${lyrics?.source ?: "온라인 검색"}",
                    color = Muted.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) { Text("닫기", color = Muted) }
            }
        }
    }
}
