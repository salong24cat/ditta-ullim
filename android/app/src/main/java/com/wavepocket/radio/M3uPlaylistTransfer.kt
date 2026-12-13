package com.wavepocket.radio

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
import java.util.UUID

/** One M3U entry. The URI is preserved as a playback source, not opened during parsing. */
data class M3uEntry(val uri: String, val title: String, val durationSeconds: Int = -1)

data class M3uImportResult(val tracks: List<LocalTrack>, val warnings: List<String>)

/** Pure parser/writer for UTF-8 M3U and extended M3U playlists. */
object M3uPlaylistCodec {
    fun parse(text: String, playlistUri: String? = null): M3uImportResult {
        val base = playlistUri?.let(::parentUri)
        val entries = mutableListOf<LocalTrack>()
        val warnings = mutableListOf<String>()
        var pendingTitle: String? = null
        var pendingDuration = -1
        text.removePrefix("\uFEFF").lineSequence().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEachIndexed
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val payload = line.substringAfter(':')
                pendingDuration = payload.substringBefore(',').trim().toIntOrNull()?.takeIf { it >= 0 } ?: -1
                pendingTitle = payload.substringAfter(',', "").trim().takeIf(String::isNotEmpty)
                return@forEachIndexed
            }
            if (line.startsWith('#')) return@forEachIndexed
            val resolved = resolveEntry(line, base)
            if (resolved == null) {
                warnings += "${index + 1}행: 지원하지 않거나 잘못된 항목을 건너뜀"
            } else {
                val fileName = resolved.substringAfterLast('/').substringAfterLast('\\').substringBefore('?')
                entries += LocalTrack(
                    id = UUID.randomUUID().toString(), uri = resolved,
                    title = pendingTitle?.takeIf(String::isNotBlank) ?: fileName.ifBlank { resolved },
                    artist = "알 수 없는 아티스트", fileName = fileName,
                    mimeType = when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
                        "m3u8" -> "application/vnd.apple.mpegurl"
                        else -> null
                    }
                )
            }
            pendingTitle = null
            pendingDuration = -1
        }
        return M3uImportResult(entries, warnings)
    }

    fun write(tracks: List<LocalTrack>, extended: Boolean = true): String = buildString {
        appendLine(if (extended) "#EXTM3U" else "#M3U")
        tracks.forEach { track ->
            val source = track.uri.trim()
            if (source.isEmpty() || source.any { it == '\n' || it == '\r' } || track.title.any { it == '\n' || it == '\r' }) return@forEach
            if (extended) {
                val title = track.title.trim().ifBlank { track.fileName.ifBlank { source } }
                appendLine("#EXTINF:-1,$title")
            }
            appendLine(source)
        }
    }

    private fun parentUri(value: String): URI? = runCatching {
        val u = URI(value)
        if (u.scheme == null) null else URI(u.scheme, u.authority, u.path.substringBeforeLast('/', "" ) + "/", null, null)
    }.getOrNull()

    private fun resolveEntry(value: String, base: URI?): String? {
        if (value.any { it == '\u0000' }) return null
        return try {
            val candidate = URI(value)
            if (candidate.isAbsolute) {
                when (candidate.scheme.lowercase(Locale.ROOT)) {
                    "http", "https", "content", "file" -> candidate.toString()
                    else -> null
                }
            } else {
                val root = base ?: return null // Relative paths need the playlist document's location.
                // An individual SAF document grant does not authorize its siblings, and a URI
                // path is not a reliable DocumentsProvider child document ID.
                if (root.scheme.equals("content", ignoreCase = true)) return null
                val result = root.resolve(candidate).normalize()
                if (result.scheme.lowercase(Locale.ROOT) in setOf("http", "https", "content", "file")) result.toString() else null
            }
        } catch (_: URISyntaxException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

/** Reads via SAF. Persistable read access is attempted only when the picker grants it. */
object M3uSafTransfer {
    suspend fun import(context: Context, uri: Uri): M3uImportResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            runCatching { resolver.takePersistableUriPermission(uri, flags) }
            val text = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: throw IOException("선택한 재생목록을 읽을 수 없습니다.")
            M3uPlaylistCodec.parse(text, uri.toString())
        } catch (e: SecurityException) {
            throw IOException("파일 접근 권한이 없어 재생목록을 읽을 수 없습니다.", e)
        }
    }

    suspend fun export(context: Context, uri: Uri, tracks: List<LocalTrack>) = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(M3uPlaylistCodec.write(tracks, extended = true))
            } ?: throw IOException("선택한 위치에 재생목록을 저장할 수 없습니다.")
        } catch (e: SecurityException) {
            throw IOException("저장 위치에 접근할 권한이 없습니다.", e)
        }
    }
}

/** Drop-in SAF controls. Import callback receives parsed tracks and non-fatal malformed-entry warnings. */
@Composable
fun M3uPlaylistTransferActions(
    tracksToExport: List<LocalTrack>,
    onImported: (M3uImportResult) -> Unit,
    onError: (Throwable) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { M3uSafTransfer.import(context, uri) }
                .onSuccess(onImported).onFailure(onError)
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        if (uri != null) scope.launch {
            runCatching { M3uSafTransfer.export(context, uri, tracksToExport) }
                .onFailure(onError)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        M3uGlassButton(
            label = "M3U 가져오기",
            icon = Icons.Filled.QueueMusic,
            tint = Accent,
            modifier = Modifier.weight(1f)
        ) { importLauncher.launch(arrayOf("audio/*", "application/vnd.apple.mpegurl", "application/x-mpegURL", "text/plain")) }
        M3uGlassButton(
            label = "M3U 내보내기 (${tracksToExport.size}곡)",
            icon = Icons.Filled.Share,
            tint = SecondaryAccent,
            modifier = Modifier.weight(1f)
        ) { exportLauncher.launch("playlist.m3u8") }
    }
}

@Composable
private fun M3uGlassButton(label: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .glass(shape = RoundedCornerShape(14.dp), tint = tint, tintAlpha = 0.10f, strokeAlpha = 0.24f)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
