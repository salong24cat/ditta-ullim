package com.wavepocket.radio

import java.net.URI
import java.security.MessageDigest

/** A virtual library node; IDs are opaque hashes and titles never include a full URI/path. */
internal data class LibraryBrowseNode(
    val id: String,
    val title: String,
    val trackIds: List<String>,
    val isFolder: Boolean
)

internal object LibraryBrowseTree {
    private const val PREFIX = "library-node:"

    fun children(tracks: List<LocalTrack>, parentId: String, musicId: String, trackPrefix: String): List<LibraryBrowseNode> {
        val groups = tracks.filter { it.uri.isNotBlank() }.groupBy(::groupKey)
        if (parentId == musicId) {
            val grouped = groups.entries.sortedBy { it.key.lowercase() }.map { (key, members) ->
                LibraryBrowseNode(nodeId(key), displayName(key), members.map { trackPrefix + it.id }, true)
            }
            val groupedIds = groups.values.flatten().mapTo(HashSet()) { it.id }
            val ungrouped = tracks.filter { it.uri.isNotBlank() && it.id !in groupedIds }
                .map { LibraryBrowseNode(trackPrefix + it.id, it.title, listOf(trackPrefix + it.id), false) }
            return grouped + ungrouped
        }
        val members = groups.entries.firstOrNull { nodeId(it.key) == parentId }?.value ?: return emptyList()
        return members.map { track ->
            LibraryBrowseNode(trackPrefix + track.id, track.title, listOf(trackPrefix + track.id), false)
        }
    }

    fun isNodeId(id: String): Boolean = id.startsWith(PREFIX)
    fun nodeTitle(tracks: List<LocalTrack>, id: String): String? {
        val key = tracks.filter { it.uri.isNotBlank() }.map(::groupKey).distinct().firstOrNull { nodeId(it) == id } ?: return null
        return displayName(key)
    }

    private fun groupKey(track: LocalTrack): String {
        val uri = runCatching { URI(track.uri) }.getOrNull()
        if (uri?.scheme.equals("file", true)) {
            val path = uri?.path.orEmpty()
            val parent = path.substringBeforeLast('/', "").trimEnd('/')
            if (parent.isNotBlank()) return "dir:" + parent
        }
        // SAF/MediaStore/remote URIs often contain opaque IDs. Never expose URI segments as names.
        val album = track.album.trim()
        return if (album.isNotEmpty()) "album:$album" else "track:${track.id}"
    }

    private fun displayName(key: String): String = when {
        key.startsWith("dir:") -> key.removePrefix("dir:").substringAfterLast('/').ifBlank { "내 음악" }
        key.startsWith("album:") -> key.removePrefix("album:").ifBlank { "앨범 없음" }
        else -> "기타"
    }

    private fun nodeId(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        return PREFIX + digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
