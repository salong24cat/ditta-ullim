package com.wavepocket.radio

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

data class PlaybackQueueEntry(
    val mediaId: String,
    val title: String,
    val artist: String,
    val isCurrent: Boolean
)

@Composable
internal fun PlaybackQueueDialog(
    entries: List<PlaybackQueueEntry>,
    currentIndex: Int,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val displayedEntries = remember(entries) { mutableStateListOf<PlaybackQueueEntry>().also { it.addAll(entries) } }
    val latestOnMove = rememberUpdatedState(onMove)
    val latestCurrentIndex = rememberUpdatedState(currentIndex)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = { Text("재생 대기열 · ${entries.size}곡", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            if (displayedEntries.isEmpty()) {
                Text("대기열이 비어 있습니다.", color = Muted, fontSize = 13.sp)
            } else {
                LazyColumn(
                    Modifier.heightIn(max = 480.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(displayedEntries, key = { _, entry -> entry.mediaId }) { index, entry ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .then(if (index > latestCurrentIndex.value && index > 0) Modifier.pointerInput(entry.mediaId) {
                                    var startIndex = -1
                                    var workingIndex = -1
                                    var totalDrag = 0f
                                    val rowStep = with(this) { 56.dp.toPx() }
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            startIndex = displayedEntries.indexOfFirst { it.mediaId == entry.mediaId }
                                            workingIndex = startIndex
                                            totalDrag = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            totalDrag += amount.y
                                            while (abs(totalDrag) >= rowStep && workingIndex >= 0) {
                                                val direction = if (totalDrag > 0) 1 else -1
                                                val next = workingIndex + direction
                                                if (next <= latestCurrentIndex.value || next >= displayedEntries.size) break
                                                val moving = displayedEntries.removeAt(workingIndex)
                                                displayedEntries.add(next, moving)
                                                workingIndex = next
                                                totalDrag -= direction * rowStep
                                            }
                                        },
                                        onDragEnd = {
                                            if (startIndex >= 0 && workingIndex != startIndex) latestOnMove.value(startIndex, workingIndex)
                                        },
                                        onDragCancel = {
                                            if (startIndex >= 0 && workingIndex >= 0 && workingIndex != startIndex) {
                                                val moving = displayedEntries.removeAt(workingIndex)
                                                displayedEntries.add(startIndex.coerceAtMost(displayedEntries.size), moving)
                                            }
                                        }
                                    )
                                } else Modifier),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (entry.isCurrent) "▶" else (index + 1).toString().padStart(2, '0'),
                                color = if (entry.isCurrent) Accent else Muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(28.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, color = if (entry.isCurrent) Accent else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.artist, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.width(5.dp))
                            val reorderable = index > latestCurrentIndex.value
                            val canMoveUp = index > latestCurrentIndex.value + 1
                            TextButton(onClick = { latestOnMove.value(index, index - 1) }, enabled = canMoveUp) { Text("↑", color = if (canMoveUp) Accent else Muted) }
                            TextButton(onClick = { latestOnMove.value(index, index + 1) }, enabled = reorderable && index < displayedEntries.lastIndex) { Text("↓", color = if (reorderable && index < displayedEntries.lastIndex) Accent else Muted) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", color = Accent) } }
    )
}
