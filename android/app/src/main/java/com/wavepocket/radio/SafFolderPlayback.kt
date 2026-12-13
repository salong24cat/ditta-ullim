package com.wavepocket.radio

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** SAF entry in the currently displayed directory. [documentId] is scoped to the selected tree. */
internal data class SafFolderEntry(val documentId: String, val displayName: String, val isDirectory: Boolean)

/** Pure sorting/filtering helper so provider rows are deterministic and easy to test. */
internal fun orderSafFolderEntries(entries: List<SafFolderEntry>): List<SafFolderEntry> =
    entries.sortedWith(compareByDescending<SafFolderEntry> { it.isDirectory }
        .thenBy { it.displayName.trim().lowercase() }
        .thenBy { it.documentId })

internal fun isSafAudioEntry(name: String, mimeType: String): Boolean =
    mimeType.startsWith("audio/", ignoreCase = true) || name.substringAfterLast('.', "").lowercase() in SAF_AUDIO_EXTENSIONS

/** Walks only the requested directory subtree with cycle/depth/file-count guards. */
internal fun scanSafFolderTree(context: android.content.Context, treeUri: Uri, startId: String, maxFiles: Int = 2_000): List<Uri> {
    val visited = hashSetOf<String>()
    val found = linkedSetOf<Uri>()
    fun walk(parent: String, depth: Int) {
        if (depth > 32 || found.size >= maxFiles || !visited.add(parent)) return
        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parent)
        runCatching {
            context.contentResolver.query(childUri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                OpenableColumns.DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext() && found.size < maxFiles) {
                    if (idCol < 0) continue
                    val id = cursor.getString(idCol) ?: continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    when {
                        mime == DocumentsContract.Document.MIME_TYPE_DIR -> walk(id, depth + 1)
                        isSafAudioEntry(name, mime) -> runCatching { DocumentsContract.buildDocumentUriUsingTree(treeUri, id) }.getOrNull()?.let(found::add)
                    }
                }
            }
        }
    }
    walk(startId, 0)
    return found.toList()
}

/** Lists direct children only; callers can navigate into a directory by its document ID. */
internal fun querySafFolderEntries(context: android.content.Context, treeUri: Uri, parentId: String): List<SafFolderEntry> {
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
    val rows = mutableListOf<SafFolderEntry>()
    context.contentResolver.query(
        children,
        arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, OpenableColumns.DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
        null, null, null
    )?.use { cursor ->
        val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameCol = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        while (cursor.moveToNext()) {
            if (idCol < 0) continue
            val id = cursor.getString(idCol) ?: continue
            val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else id
            val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
            val directory = mime == DocumentsContract.Document.MIME_TYPE_DIR
            if (directory || isSafAudioEntry(name, mime)) {
                rows += SafFolderEntry(id, name, directory)
            }
        }
    }
    return orderSafFolderEntries(rows)
}

private val SAF_AUDIO_EXTENSIONS = setOf("mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "wma", "alac", "aiff", "aif", "dsf", "dff", "mp4", "3gp")

/**
 * Standalone screen. Host owns playback and should pass its queue/play-all callback as [onPlayTracks].
 * The SAF picker grants read-only access; no storage runtime permission or manifest declaration is needed.
 */
@Composable
internal fun SafFolderPlaybackScreen(
    modifier: Modifier = Modifier,
    onPlayTracks: (List<LocalTrack>) -> Unit,
    onError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val folderPrefs = remember(context) { context.getSharedPreferences("saf_folder_playback", android.content.Context.MODE_PRIVATE) }
    var treeUri by remember { mutableStateOf(folderPrefs.getString("tree_uri", null)?.let(Uri::parse)) }
    var currentId by remember {
        mutableStateOf(treeUri?.let { runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull() })
    }
    var currentName by remember { mutableStateOf(if (treeUri == null) "" else "선택한 폴더") }
    var busy by remember { mutableStateOf(false) }
    val rows = remember { mutableStateListOf<SafFolderEntry>() }
    val backStack = remember { mutableStateListOf<Pair<String, String>>() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val persisted = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.isSuccess
            if (!persisted) onError("선택한 폴더의 권한을 장기 보관하지 못했습니다. 현재 세션에서만 사용할 수 있습니다.")
            treeUri = uri
            folderPrefs.edit().apply {
                if (persisted) putString("tree_uri", uri.toString()) else remove("tree_uri")
            }.apply()
            val root = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
            if (root == null) onError("폴더 식별자를 읽을 수 없습니다.") else {
                currentId = root
                currentName = "선택한 폴더"
                backStack.clear()
            }
        }
    }
    LaunchedEffect(treeUri, currentId) {
        val uri = treeUri
        val id = currentId
        if (uri != null && id != null) runCatching {
            withContext(Dispatchers.IO) { querySafFolderEntries(context, uri, id) }
        }.onSuccess { rows.clear(); rows.addAll(it) }
            .onFailure { onError("폴더 내용을 읽지 못했습니다: ${it.localizedMessage.orEmpty()}") }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (backStack.isNotEmpty()) IconButton(onClick = {
                val previous = backStack.removeAt(backStack.lastIndex)
                currentId = previous.first; currentName = previous.second
            }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.ArrowBack, contentDescription = "상위 폴더", tint = Muted, modifier = Modifier.size(18.dp)) }
            Column(Modifier.weight(1f)) {
                Text("폴더에서 재생", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    currentName.ifBlank { "폴더를 선택하세요" },
                    color = Muted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GlassPill(onClick = { picker.launch(null) }) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = Accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (treeUri == null) "폴더 선택" else "변경", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        if (treeUri != null) {
            Button(
                enabled = !busy,
                onClick = {
                    val selectedTree = treeUri ?: return@Button
                    val selectedId = currentId ?: return@Button
                    busy = true
                    scope.launch {
                        val tracks = withContext(Dispatchers.IO) {
                            scanSafFolderTree(context, selectedTree, selectedId).mapNotNull { uri -> runCatching { readTrackMetadata(context, uri) }.getOrNull() }
                        }
                        busy = false
                        if (tracks.isEmpty()) onError("이 폴더 계층에서 재생 가능한 음악을 찾지 못했습니다.") else onPlayTracks(tracks)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Color(0xFF06070C),
                    disabledContainerColor = Color.White.copy(alpha = 0.06f),
                    disabledContentColor = Muted
                )
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (busy) "음악 찾는 중…" else "이 폴더 음악 전체 재생", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(rows, key = SafFolderEntry::documentId) { entry ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.04f, strokeAlpha = 0.12f)
                            .clickable(enabled = entry.isDirectory) {
                                val id = currentId ?: return@clickable
                                backStack.add(id to currentName)
                                currentId = entry.documentId
                                currentName = entry.displayName
                            }
                            .padding(horizontal = 11.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (entry.isDirectory) Icons.Default.Folder else Icons.Default.LibraryMusic,
                            contentDescription = null,
                            tint = if (entry.isDirectory) Accent else Muted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            entry.displayName,
                            color = if (entry.isDirectory) TextPrimary else TextPrimary.copy(alpha = 0.80f),
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 10.dp).weight(1f)
                        )
                        if (entry.isDirectory) Text("열기", color = Accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(top = 10.dp)
                    .glass(shape = RoundedCornerShape(18.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                    .padding(18.dp)
            ) {
                Text("폴더를 고르면 그 안의 음악을 모아 재생합니다", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "앨범 폴더를 고르면 하위 폴더까지 찾아 전체를 재생합니다. 폴더 읽기 권한은 기기에 보관됩니다.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
