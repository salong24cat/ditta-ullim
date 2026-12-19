package com.wavepocket.radio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.Locale

internal data class ImportPreviewCandidate(
    val key: String,
    val displayName: String,
    val sizeBytes: Long?,
    val track: LocalTrack?
)

internal data class ExistingImportFile(
    val displayName: String,
    val sizeBytes: Long?
)

internal data class ImportPreviewEntry(
    val key: String,
    val displayName: String,
    val sizeBytes: Long?,
    val track: LocalTrack?,
    val isZeroByte: Boolean,
    val isDuplicateSuspect: Boolean,
    val initiallySelected: Boolean
)

/**
 * Marks exact filename+known-size matches as suspects only; it never removes or merges a track.
 * Unknown sizes are deliberately not treated as zero and cannot produce duplicate matches.
 */
internal fun classifyImportPreview(
    candidates: List<ImportPreviewCandidate>,
    existingFiles: List<ExistingImportFile>
): List<ImportPreviewEntry> {
    fun identity(name: String, size: Long?): Pair<String, Long>? {
        val normalizedName = name.trim().lowercase(Locale.ROOT)
        val knownSize = size?.takeIf { it >= 0L }
        return if (normalizedName.isNotEmpty() && knownSize != null) normalizedName to knownSize else null
    }

    val seen = existingFiles.mapNotNull { identity(it.displayName, it.sizeBytes) }.toMutableSet()
    return candidates.map { candidate ->
        val size = candidate.sizeBytes?.takeIf { it >= 0L }
        val match = identity(candidate.displayName, size)
        val duplicateSuspect = match != null && match in seen
        if (match != null) seen += match
        val zeroByte = size == 0L
        val canImport = candidate.track != null && !zeroByte
        ImportPreviewEntry(
            key = candidate.key,
            displayName = candidate.displayName.trim().ifBlank { "이름 없는 파일" },
            sizeBytes = size,
            track = candidate.track,
            isZeroByte = zeroByte,
            isDuplicateSuspect = duplicateSuspect,
            initiallySelected = canImport && !duplicateSuspect
        )
    }
}

/** Reads only provider metadata and track tags; no file hash or audio-content scan is performed. */
internal fun loadImportPreviewEntries(
    context: Context,
    uris: List<Uri>,
    existingTracks: List<LocalTrack>
): List<ImportPreviewEntry> {
    val resolver = context.contentResolver
    fun readName(uri: Uri): String = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
        }
    }.getOrNull()?.takeIf(String::isNotBlank)
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
        ?: "오디오 파일"

    fun readSize(uri: Uri): Long? {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            return uri.path?.let(::File)?.takeIf(File::exists)?.length()
        }
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (column >= 0 && cursor.moveToFirst() && !cursor.isNull(column)) cursor.getLong(column).takeIf { it >= 0L } else null
            }
        }.getOrNull()
    }

    val uniqueUris = uris.distinctBy(Uri::toString)
    val candidates = uniqueUris.mapIndexed { index, uri ->
        val name = readName(uri)
        val size = readSize(uri)
        val track = if (size == 0L) null else runCatching { readTrackMetadata(context, uri) }.getOrNull()
        ImportPreviewCandidate(
            key = "$index:${uri}",
            displayName = track?.fileName?.takeIf(String::isNotBlank) ?: name,
            sizeBytes = size,
            track = track
        )
    }

    val candidateNames = candidates.map { it.displayName.trim().lowercase(Locale.ROOT) }.filter(String::isNotEmpty).toSet()
    val existingFiles = existingTracks.asSequence()
        .filter { it.fileName.trim().lowercase(Locale.ROOT) in candidateNames }
        .map { track -> ExistingImportFile(track.fileName, readSize(Uri.parse(track.uri))) }
        .toList()

    return classifyImportPreview(candidates, existingFiles)
}

internal fun formatImportSize(sizeBytes: Long): String {
    val size = sizeBytes.coerceAtLeast(0L)
    return when {
        size < 1024L -> "$size B"
        size < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", size / 1024.0)
        size < 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", size / (1024.0 * 1024.0))
        else -> String.format(Locale.ROOT, "%.2f GB", size / (1024.0 * 1024.0 * 1024.0))
    }
}
