package com.wavepocket.radio

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A named, per-track seek point. Positions are milliseconds from the start of the track. */
data class TrackSegmentBookmark(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String,
    val trackTitle: String,
    val positionMs: Long,
    val label: String = ""
)

/** Pure transformations kept separate so bookmark behavior can be unit-tested without Android. */
fun normalizeBookmarkPosition(positionMs: Long): Long = positionMs.coerceAtLeast(0L)

fun formatBookmarkTime(positionMs: Long): String {
    val totalSeconds = normalizeBookmarkPosition(positionMs) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}

fun bookmarksForTrack(bookmarks: List<TrackSegmentBookmark>, trackId: String): List<TrackSegmentBookmark> =
    bookmarks.filter { it.trackId == trackId }.sortedWith(compareBy(TrackSegmentBookmark::positionMs, TrackSegmentBookmark::id))

/** Stores bookmarks independently from AppStorage's schema; safe to instantiate from any Context. */
class TrackSegmentBookmarkStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<TrackSegmentBookmark> = runCatching {
        val array = JSONArray(preferences.getString(KEY, "[]"))
        (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                TrackSegmentBookmark(
                    id = item.getString("id"),
                    trackId = item.getString("trackId"),
                    trackTitle = item.optString("trackTitle"),
                    positionMs = normalizeBookmarkPosition(item.getLong("positionMs")),
                    label = item.optString("label")
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun forTrack(trackId: String): List<TrackSegmentBookmark> = bookmarksForTrack(all(), trackId)

    /** Adds a point, or updates an existing item with the same id; persists immediately. */
    @Synchronized
    fun save(bookmark: TrackSegmentBookmark): TrackSegmentBookmark {
        val normalized = bookmark.copy(positionMs = normalizeBookmarkPosition(bookmark.positionMs))
        val updated = all().filterNot { it.id == normalized.id } + normalized
        write(updated)
        return normalized
    }

    @Synchronized
    fun delete(bookmarkId: String) = write(all().filterNot { it.id == bookmarkId })

    @Synchronized
    fun clearTrack(trackId: String) = write(all().filterNot { it.trackId == trackId })

    private fun write(bookmarks: List<TrackSegmentBookmark>) {
        val array = JSONArray()
        bookmarks.forEach { bookmark ->
            array.put(JSONObject().apply {
                put("id", bookmark.id)
                put("trackId", bookmark.trackId)
                put("trackTitle", bookmark.trackTitle)
                put("positionMs", normalizeBookmarkPosition(bookmark.positionMs))
                put("label", bookmark.label)
            })
        }
        preferences.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "track_segment_bookmarks"
        const val KEY = "bookmarks_v1"
    }
}

/**
 * Optional UI integration point. Parent supplies the currently playing LocalTrack and position;
 * onSeekToMs should seek the active player. Selecting a row performs that seek in one tap.
 */
@Composable
fun TrackSegmentBookmarksDialog(
    track: LocalTrack,
    currentPositionMs: Long,
    onDismiss: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    store: TrackSegmentBookmarkStore = rememberTrackSegmentBookmarkStore()
) {
    var points by remember(track.id) { mutableStateOf(store.forTrack(track.id)) }
    var label by remember(track.id) { mutableStateOf("") }
    GlassSheet(onDismiss = onDismiss) {
        Text("구간 북마크", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(
            track.title,
            color = Muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .glass(shape = RoundedCornerShape(16.dp), tint = Accent, tintAlpha = 0.07f, strokeAlpha = 0.18f)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("현재 위치", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    formatBookmarkTime(currentPositionMs),
                    color = Accent,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            TextButton(onClick = {
                val point = store.save(TrackSegmentBookmark(
                    trackId = track.id,
                    trackTitle = track.title,
                    positionMs = normalizeBookmarkPosition(currentPositionMs),
                    label = label.trim()
                ))
                points = bookmarksForTrack(points + point, track.id)
                label = ""
            }) { Text("지금 위치 저장", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
            placeholder = { Text("구간 이름 (선택)", fontSize = 12.sp) },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Accent.copy(alpha = 0.55f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                focusedContainerColor = Color.White.copy(alpha = 0.05f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                cursorColor = Accent,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedPlaceholderColor = Muted,
                unfocusedPlaceholderColor = Muted
            )
        )
        if (points.isEmpty()) {
            Text("저장된 구간이 없습니다. 재생 중 원하는 지점에서 바로 저장해 보세요.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
        } else {
            Column(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                points.forEach { point ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .glass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.04f, strokeAlpha = 0.12f)
                            .clickable { onSeekToMs(point.positionMs) }
                            .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = SecondaryAccent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            point.label.ifBlank { "구간" },
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatBookmarkTime(point.positionMs),
                            color = Muted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        TextButton(onClick = {
                            store.delete(point.id)
                            points = points.filterNot { it.id == point.id }
                        }) { Text("삭제", color = Muted, fontSize = 11.sp) }
                    }
                }
            }
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("닫기", color = Muted)
        }
    }
}

@Composable
private fun rememberTrackSegmentBookmarkStore(): TrackSegmentBookmarkStore {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(context.applicationContext) { TrackSegmentBookmarkStore(context.applicationContext) }
}
