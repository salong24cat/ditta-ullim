package com.wavepocket.radio

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** User-defined mood label assigned to a local track, keyed by the stable LocalTrack.id. */
data class TrackMoodTag(val trackId: String, val trackTitle: String, val tag: String)

/** Canonicalizes whitespace and case for duplicate detection while retaining user-facing spelling. */
fun normalizeMoodTag(tag: String): String = tag.trim().replace(Regex("\\s+"), " ")
private fun moodTagKey(tag: String): String = normalizeMoodTag(tag).lowercase(Locale.ROOT)

fun moodTracks(tags: List<TrackMoodTag>, tag: String): List<TrackMoodTag> {
    val key = moodTagKey(tag)
    if (key.isBlank()) return emptyList()
    val uniqueTracks = LinkedHashMap<String, TrackMoodTag>()
    tags.filter { moodTagKey(it.tag) == key }.forEach { uniqueTracks.putIfAbsent(it.trackId, it) }
    return uniqueTracks.values.toList()
}

/** Independent store: it does not read or write AppStorage's state or its backup snapshots. */
class TrackMoodTagStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<TrackMoodTag> = runCatching {
        val raw = prefs.getString(KEY, "[]") ?: "[]"
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                val trackId = row.optString("trackId").trim()
                val tag = normalizeMoodTag(row.optString("tag"))
                if (trackId.isNotEmpty() && tag.isNotEmpty()) {
                    add(TrackMoodTag(trackId, row.optString("trackTitle"), tag))
                }
            }
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun tagsForTrack(trackId: String): List<String> = all()
        .filter { it.trackId == trackId }
        .map { it.tag }
        .distinctBy(::moodTagKey)

    @Synchronized
    fun tagNames(): List<String> = all().map { it.tag }.distinctBy(::moodTagKey).sortedBy { it.lowercase(Locale.ROOT) }

    /** Add or update a tag for one track. Blank tags are rejected; equivalent tags are not duplicated. */
    @Synchronized
    fun add(trackId: String, trackTitle: String, tag: String): Boolean {
        val cleanId = trackId.trim()
        val cleanTag = normalizeMoodTag(tag)
        if (cleanId.isEmpty() || cleanTag.isEmpty()) return false
        val current = all().toMutableList()
        val existing = current.indexOfFirst { it.trackId == cleanId && moodTagKey(it.tag) == moodTagKey(cleanTag) }
        val row = TrackMoodTag(cleanId, trackTitle, cleanTag)
        if (existing >= 0) current[existing] = row else current.add(row)
        persist(current)
        return true
    }

    @Synchronized
    fun remove(trackId: String, tag: String) {
        val key = moodTagKey(tag)
        persist(all().filterNot { it.trackId == trackId && moodTagKey(it.tag) == key })
    }

    @Synchronized
    fun tracksForTag(tag: String): List<TrackMoodTag> = moodTracks(all(), tag)

    private fun persist(rows: List<TrackMoodTag>) {
        val array = JSONArray()
        rows.forEach { row ->
            array.put(JSONObject().put("trackId", row.trackId).put("trackTitle", row.trackTitle).put("tag", row.tag))
        }
        // commit() gives callers durable-write status; never touch the app's main storage keys.
        check(prefs.edit().putString(KEY, array.toString()).commit()) { "Could not persist mood tags" }
    }

    private companion object {
        const val PREFS = "track_mood_tags_v1"
        const val KEY = "assignments"
    }
}

/**
 * Optional integration surface. Supply the available tracks; the host handles playback by passing
 * the selected collection to onPlayTracks (typically its existing queue/player callback).
 * Tag changes persist immediately in TrackMoodTagStore.
 */
@Composable
fun TrackMoodTagsPanel(
    tracks: List<LocalTrack>,
    onPlayTracks: (List<LocalTrack>) -> Unit,
    modifier: Modifier = Modifier,
    store: TrackMoodTagStore = rememberTrackMoodTagStore()
) {
    var revision by remember { mutableStateOf(0) }
    var draftTag by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    // Reading revision intentionally refreshes the persistent store-backed panel after mutations.
    @Suppress("UNUSED_VARIABLE") val refresh = revision
    val tags = store.tagNames()
    val activeTag = selectedTag?.takeIf { selected -> tags.any { moodTagKey(it) == moodTagKey(selected) } }
    val matchingIds = activeTag?.let { store.tracksForTag(it).mapTo(hashSetOf()) { row -> row.trackId } }.orEmpty()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tags.isEmpty()) {
            Text("아직 무드 태그가 없습니다. 곡마다 '＋'를 눌러 분위기를 붙여 보세요.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                tags.forEach { tag ->
                    val active = activeTag == tag
                    MoodChip(
                        text = if (active) "▶ $tag" else tag,
                        active = active,
                        onClick = { selectedTag = if (active) null else tag }
                    )
                }
            }
            activeTag?.let { tag ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "${matchingIds.count { id -> tracks.any { it.id == id } }}곡",
                        color = Muted,
                        fontSize = 10.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        val byId = tracks.associateBy { it.id }
                        val collection = store.tracksForTag(tag).mapNotNull { byId[it.trackId] }
                        if (collection.isNotEmpty()) onPlayTracks(collection)
                    }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("'$tag' 모음 재생", color = Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MoodTextField(
                value = draftTag,
                onValueChange = { draftTag = it },
                placeholder = "새 무드 태그",
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    val tag = normalizeMoodTag(draftTag)
                    if (activeTag != null && tag.isNotBlank()) {
                        tracks.filter { it.id in matchingIds }.forEach { store.add(it.id, it.title, tag) }
                        draftTag = ""
                        revision++
                    }
                },
                enabled = activeTag != null && normalizeMoodTag(draftTag).isNotBlank()
            ) { Text("모음에 추가", color = if (activeTag != null) Accent else Muted, fontSize = 11.sp, maxLines = 1) }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items(tracks, key = { it.id }) { track ->
                var perTrackInput by remember(track.id) { mutableStateOf("") }
                var adding by remember(track.id) { mutableStateOf(false) }
                Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            track.title,
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { adding = !adding }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                if (adding) Icons.Filled.Close else Icons.Filled.Add,
                                if (adding) "태그 입력 닫기" else "곡에 태그 지정",
                                tint = if (adding) Muted else SecondaryAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    val currentTags = store.tagsForTrack(track.id)
                    if (currentTags.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            currentTags.forEach { tag ->
                                MoodChip(text = "$tag  ×", active = false, small = true, onClick = { store.remove(track.id, tag); revision++ })
                            }
                        }
                    }
                    if (adding) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            MoodTextField(
                                value = perTrackInput,
                                onValueChange = { perTrackInput = it },
                                placeholder = "이 곡의 분위기",
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    if (store.add(track.id, track.title, perTrackInput)) {
                                        perTrackInput = ""
                                        adding = false
                                        revision++
                                    }
                                },
                                enabled = normalizeMoodTag(perTrackInput).isNotBlank()
                            ) { Text("추가", color = Accent, fontSize = 11.sp) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodChip(text: String, active: Boolean, small: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .glass(
                shape = RoundedCornerShape(50),
                tint = if (active) Accent else Color.White,
                tintAlpha = if (active) 0.16f else 0.045f,
                strokeAlpha = if (active) 0.34f else 0.12f
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (small) 9.dp else 11.dp, vertical = if (small) 3.dp else 6.dp)
    ) {
        Text(
            text,
            color = if (active) Accent else Muted,
            fontSize = if (small) 9.5.sp else 10.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun MoodTextField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
        placeholder = { Text(placeholder, fontSize = 11.sp) },
        shape = RoundedCornerShape(12.dp),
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
}

@Composable
private fun rememberTrackMoodTagStore(): TrackMoodTagStore {
    val context = LocalContext.current
    return remember(context.applicationContext) { TrackMoodTagStore(context.applicationContext) }
}
