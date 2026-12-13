package com.wavepocket.radio

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.util.Locale

internal data class AlbumGroup(
    val key: String,
    val title: String,
    val artist: String,
    val tracks: List<LocalTrack>
)

/** Adds each selected track once to each chosen playlist; the same track may belong to many playlists. */
internal fun addTracksToPlaylists(
    playlists: List<Playlist>,
    trackIds: Collection<String>,
    playlistIds: Set<String>
): List<Playlist> {
    val selectedIds = trackIds.filter(String::isNotBlank).distinct()
    if (selectedIds.isEmpty() || playlistIds.isEmpty()) return playlists
    return playlists.map { playlist ->
        if (playlist.id !in playlistIds) playlist
        else playlist.copy(trackIds = (playlist.trackIds + selectedIds).distinct())
    }
}

/** Groups tagged albums together; files without album tags appear as individual single-track albums. */
internal fun groupTracksByAlbum(tracks: List<LocalTrack>): List<AlbumGroup> {
    val grouped = tracks.groupBy { track ->
        val album = track.album.trim().ifBlank { track.title.trim().ifBlank { track.fileName } }
        val artist = track.artist.trim().ifBlank { "알 수 없는 아티스트" }
        "${album.lowercase(Locale.ROOT)}\u0000${artist.lowercase(Locale.ROOT)}"
    }
    return grouped.map { (key, albumTracks) ->
        val first = albumTracks.first()
        AlbumGroup(
            key = key,
            title = first.album.trim().ifBlank { first.title.trim().ifBlank { first.fileName } },
            artist = first.artist.trim().ifBlank { "알 수 없는 아티스트" },
            tracks = albumTracks.sortedWith(compareBy<LocalTrack> { it.title.lowercase(Locale.ROOT) }.thenBy { it.fileName.lowercase(Locale.ROOT) })
        )
    }.sortedWith(compareBy<AlbumGroup> { it.title.lowercase(Locale.ROOT) }.thenBy { it.artist.lowercase(Locale.ROOT) })
}

/** Finds supported audio files inside a user-selected Storage Access Framework folder. */
internal fun scanAudioFolder(context: Context, treeUri: Uri, maxFiles: Int = 2_000): List<Uri> {
    val resolver = context.contentResolver
    val visited = HashSet<String>()
    val found = LinkedHashSet<Uri>()
    val audioExtensions = setOf(
        "mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "wma", "alac", "aiff", "aif", "dsf", "dff", "mp4", "3gp"
    )

    fun walk(documentId: String, depth: Int) {
        if (depth > 32 || found.size >= maxFiles || !visited.add(documentId)) return
        val childrenUri = runCatching { DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId) }.getOrNull() ?: return
        runCatching {
            resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    OpenableColumns.DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val mimeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext() && found.size < maxFiles) {
                    if (idColumn < 0) continue
                    val childId = cursor.getString(idColumn) ?: continue
                    val name = if (nameColumn >= 0) cursor.getString(nameColumn).orEmpty() else ""
                    val mime = if (mimeColumn >= 0) cursor.getString(mimeColumn).orEmpty() else ""
                    when {
                        mime == DocumentsContract.Document.MIME_TYPE_DIR -> walk(childId, depth + 1)
                        mime.startsWith("audio/", ignoreCase = true) || name.substringAfterLast('.', "").lowercase(Locale.ROOT) in audioExtensions -> {
                            runCatching { DocumentsContract.buildDocumentUriUsingTree(treeUri, childId) }
                                .getOrNull()?.let(found::add)
                        }
                    }
                }
            }
        }
    }

    val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()
    walk(rootId, 0)
    return found.toList()
}
