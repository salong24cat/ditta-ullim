package com.wavepocket.radio

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.Locale

/**
 * Offline-only lyric lookup for a selected local track. Call [find] on an IO dispatcher.
 * Looks for a same-folder sibling LRC first, then supported leading embedded tags.
 * Returns the existing LyricsResult type so synchronized timestamps remain available.
 */
internal class OfflineLyricsSources(
    private val context: Context,
    private val maxLyricsBytes: Int = DEFAULT_MAX_LYRICS_BYTES
) {
    init { require(maxLyricsBytes in 1..MAX_ALLOWED_LYRICS_BYTES) }

    fun find(track: LocalTrack): LyricsResult? {
        val uri = runCatching { Uri.parse(track.uri) }.getOrNull() ?: return null
        val audioName = track.fileName.takeIf(String::isNotBlank) ?: queryDisplayName(context, uri).orEmpty()
        val sibling = readSiblingLrc(context, uri, audioName, maxLyricsBytes)
        if (!sibling.isNullOrBlank()) {
            val synced = sibling.takeIf { parseSyncedLyrics(it).isNotEmpty() }
            val plain = synced?.let { parseSyncedLyrics(it).joinToString("\n") { line -> line.text } } ?: sibling
            return LyricsResult(plainLyrics = plain, syncedLyrics = synced, source = "Local LRC")
        }
        val extension = audioName.substringAfterLast('.', "").takeIf(String::isNotBlank)
        val embedded = runCatching {
            context.contentResolver.openInputStream(uri)?.use { EmbeddedLyricsSource.extract(it, extension) }
        }.getOrNull()?.takeIf(String::isNotBlank) ?: return null
        val synced = embedded.takeIf { parseSyncedLyrics(it).isNotEmpty() }
        val plain = synced?.let { parseSyncedLyrics(it).joinToString("\n") { line -> line.text } } ?: embedded
        return LyricsResult(plainLyrics = plain, syncedLyrics = synced, source = "Embedded tags")
    }

    companion object {
        const val DEFAULT_MAX_LYRICS_BYTES = 512 * 1024
        const val MAX_ALLOWED_LYRICS_BYTES = 2 * 1024 * 1024
    }
}

/** Pure filename helper, exposed internally for unit tests and provider-independent use. */
internal fun lrcSiblingName(audioName: String): String? {
    val name = audioName.substringAfterLast('/').substringAfterLast('\\').trim()
    if (name.isBlank()) return null
    val stem = name.substringBeforeLast('.', name).takeIf(String::isNotBlank) ?: return null
    return "$stem.lrc"
}

/** Read up to [maxBytes] only; a larger file is rejected rather than partially parsed. */
internal fun readBoundedUtf8(input: InputStream, maxBytes: Int): String? {
    if (maxBytes <= 0) return null
    return runCatching {
        val output = ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer, 0, minOf(buffer.size, maxBytes + 1 - total))
            if (count < 0) break
            total += count
            if (total > maxBytes) return null
            output.write(buffer, 0, count)
        }
        output.toByteArray().toString(Charsets.UTF_8).trim().takeIf(String::isNotBlank)
    }.getOrNull()
}

private fun readSiblingLrc(context: Context, audioUri: Uri, knownName: String, maxBytes: Int): String? {
    val audioName = knownName.takeIf(String::isNotBlank) ?: queryDisplayName(context, audioUri).orEmpty()
    val siblingName = lrcSiblingName(audioName) ?: return null
    return when (audioUri.scheme?.lowercase(Locale.ROOT)) {
        "file" -> runCatching {
            val audioFile = File(audioUri.path ?: return null)
            val sibling = File(audioFile.parentFile ?: return null, siblingName)
            if (!sibling.isFile || sibling.length() > maxBytes) return null
            sibling.inputStream().use { readBoundedUtf8(it, maxBytes) }
        }.getOrNull()
        "content" -> readSafSibling(context, audioUri, siblingName, maxBytes)
        else -> null
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
    }
}.getOrNull()

private fun readSafSibling(context: Context, audioUri: Uri, siblingName: String, maxBytes: Int): String? {
    // Direct document URIs do not themselves provide a portable parent operation. A tree URI
    // grants authority to enumerate children; only infer a parent when the provider's document
    // ID has the conventional slash-delimited form. Opaque IDs are intentionally unsupported.
    val authority = audioUri.authority ?: return null
    val treeUri = runCatching { DocumentsContract.buildTreeDocumentUri(authority, DocumentsContract.getTreeDocumentId(audioUri)) }.getOrNull()
        ?: audioUri.takeIf { it.pathSegments.any { segment -> segment == "tree" } }
        ?: return null
    val documentId = runCatching { DocumentsContract.getDocumentId(audioUri) }.getOrNull() ?: return null
    val parentId = documentId.substringBeforeLast('/', "").takeIf(String::isNotBlank) ?: return null
    val childrenUri = runCatching { DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId) }.getOrNull() ?: return null
    val resolver = context.contentResolver
    return runCatching {
        resolver.query(childrenUri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idColumn < 0 || nameColumn < 0) return null
            var match: Uri? = null
            var checked = 0
            while (cursor.moveToNext() && checked++ < MAX_SAF_SIBLING_CANDIDATES) {
                if (!cursor.getString(nameColumn).equals(siblingName, ignoreCase = true)) continue
                match = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idColumn))
                break
            }
            val found = match ?: return null
            resolver.openInputStream(found)?.use { input -> readBoundedUtf8(input, maxBytes) }
        }
    }.getOrNull()
}

private const val MAX_SAF_SIBLING_CANDIDATES = 2_000
