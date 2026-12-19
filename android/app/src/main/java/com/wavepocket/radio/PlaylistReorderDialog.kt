package com.wavepocket.radio

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

@Composable
internal fun PlaylistReorderDialog(
    playlist: Playlist,
    tracks: List<LocalTrack>,
    onMove: (String, List<String>, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val originalIds = remember(playlist.id, playlist.trackIds) { playlist.trackIds.toList() }
    val entries = remember(playlist.id, originalIds) {
        mutableStateListOf<String>().also { it.addAll(originalIds) }
    }
    val latestOnMove = rememberUpdatedState(onMove)
    val tracksById = remember(tracks) { tracks.associateBy { it.id } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = {
            Column {
                Text(playlist.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                Text("순서 변경 · ${originalIds.size}곡", color = Muted, fontSize = 12.sp)
            }
        },
        text = {
            Column {
                Text("검색·필터와 관계없이 전체 목록을 편집합니다. 손잡이를 길게 끌거나 위/아래 버튼으로 순서를 바꾸세요.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                if (entries.isEmpty()) {
                    Text("재생목록이 비어 있습니다.", color = Muted, fontSize = 13.sp)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(entries, key = { index, _ -> index }) { index, trackId ->
                            val track = tracksById[trackId]
                            Row(
                                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    (index + 1).toString().padStart(2, '0'),
                                    color = Muted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.width(30.dp)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        track?.title ?: "누락된 곡 · $trackId",
                                        color = if (track == null) Muted else TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        track?.artist ?: "라이브러리에서 찾을 수 없음",
                                        color = Muted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val itemPosition = index
                                key(itemPosition) {
                                    Text(
                                        "⠿",
                                        color = Muted,
                                        fontSize = 21.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .width(40.dp)
                                            .height(48.dp)
                                            .semantics { contentDescription = "${index + 1}번 항목 드래그 핸들" }
                                            .pointerInput(playlist.id, originalIds, itemPosition) {
                                                var fromIndex = -1
                                                var workingIndex = -1
                                                var totalDrag = 0f
                                                val rowStep = with(this) { 58.dp.toPx() }
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        fromIndex = itemPosition
                                                        workingIndex = itemPosition
                                                        totalDrag = 0f
                                                    },
                                                    onDrag = { change, amount ->
                                                        change.consume()
                                                        totalDrag += amount.y
                                                        while (abs(totalDrag) >= rowStep && workingIndex in entries.indices) {
                                                            val direction = if (totalDrag > 0f) 1 else -1
                                                            val next = workingIndex + direction
                                                            if (next !in entries.indices) break
                                                            val moving = entries.removeAt(workingIndex)
                                                            entries.add(next, moving)
                                                            workingIndex = next
                                                            totalDrag -= direction * rowStep
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        if (fromIndex >= 0 && workingIndex >= 0 && workingIndex != fromIndex) {
                                                            // Restore the preview first; the persisted snapshot is the source of truth.
                                                            val moving = entries.removeAt(workingIndex)
                                                            entries.add(fromIndex.coerceAtMost(entries.size), moving)
                                                            latestOnMove.value(playlist.id, originalIds, fromIndex, workingIndex)
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        if (fromIndex >= 0 && workingIndex >= 0 && workingIndex != fromIndex) {
                                                            val moving = entries.removeAt(workingIndex)
                                                            entries.add(fromIndex.coerceAtMost(entries.size), moving)
                                                        }
                                                    }
                                                )
                                            }
                                            .wrapContentHeight(Alignment.CenterVertically)
                                    )
                                }
                                IconButton(
                                    onClick = { if (index > 0) latestOnMove.value(playlist.id, originalIds, index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier.semantics { contentDescription = "${index + 1}번 항목 위로 이동" }
                                ) { Text("↑", color = if (index > 0) Accent else Muted) }
                                IconButton(
                                    onClick = { if (index < entries.lastIndex) latestOnMove.value(playlist.id, originalIds, index, index + 1) },
                                    enabled = index < entries.lastIndex,
                                    modifier = Modifier.semantics { contentDescription = "${index + 1}번 항목 아래로 이동" }
                                ) { Text("↓", color = if (index < entries.lastIndex) Accent else Muted) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", color = Accent) } }
    )
}
