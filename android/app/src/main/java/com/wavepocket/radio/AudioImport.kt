package com.wavepocket.radio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local audio import that does not depend on SAF grants surviving.
 *
 * Samsung "내 파일" (and several other document providers) do not honour
 * [android.content.ContentResolver.takePersistableUriPermission]; they hand back a content:// URI
 * that can be read until the app process dies. The library used to store that raw URI, so the
 * files appeared in the list but refused to open on the next launch ("음악을 불러왔는데 재생이
 * 안 됨"). Every picked file is therefore copied into `filesDir/imported_audio/` and the track
 * points at that private copy, which the app can always open.
 *
 * If copying is impossible the original URI is kept, and metadata failures fall back to the file
 * name so the song still shows up and can be played.
 */
internal object AudioImport {
    private const val IMPORT_DIR = "imported_audio"
    private const val MAX_NAME_LENGTH = 96
    private val audioExtensions = setOf(
        "mp3", "flac", "m4a", "aac", "wav", "wave", "ogg", "opus", "wma", "alac",
        "aiff", "aif", "aifc", "dsf", "dff", "ape", "mpc", "mp4", "m4b", "3gp", "amr", "mid", "midi"
    )
    private val audioMimeTypes = setOf(
        "application/ogg", "application/x-ogg", "application/octet-stream"
    )

    fun importDirectory(context: Context): File {
        val directory = File(context.applicationContext.filesDir, IMPORT_DIR)
        if (!directory.isDirectory) runCatching { directory.mkdirs() }
        return directory
    }

    /** Display name reported by the provider, falling back to the last path segment. */
    fun displayName(context: Context, uri: Uri): String? {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.takeIf(String::isNotBlank)
        return queried
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
            ?: uri.lastPathSegment?.substringAfterLast(':')?.takeIf(String::isNotBlank)
    }

    /**
     * Copies one picked document into private storage and returns the track for it, or null when
     * the document is not audio / cannot be read at all.
     */
    suspend fun importTrack(context: Context, uri: Uri): LocalTrack? = withContext(Dispatchers.IO) {
        val name = displayName(context, uri) ?: "audio"
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (!looksLikeAudio(name, mime)) return@withContext null
        // Best effort only: some providers throw, which is exactly why we copy.
        persistReadPermission(context, uri)

        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        if (scheme == "file") {
            val direct = uri.path?.takeIf(String::isNotBlank)?.let(::File)
            if (direct != null && direct.isFile && direct.length() > 0L) {
                return@withContext readTrackFrom(context, Uri.fromFile(direct), name, mime, direct)
            }
        }

        val copy = copyIntoPrivateStorage(context, uri, name)
        if (copy != null) {
            return@withContext readTrackFrom(context, Uri.fromFile(copy), name, mime, copy)
        }
        // Copy failed: still add the song when the grant is readable right now.
        val readable = runCatching {
            context.contentResolver.openInputStream(uri)?.use { true } ?: false
        }.getOrDefault(false)
        if (!readable) return@withContext null
        readTrackFrom(context, uri, name, mime, null)
    }

    /**
     * Migration for tracks saved before this version: a content:// URI without a persisted read
     * grant will break after the process restarts, so keep a private copy while it is readable.
     * Returns the updated track, or null when nothing had to change.
     */
    suspend fun ensureDurableCopy(context: Context, track: LocalTrack): LocalTrack? =
        withContext(Dispatchers.IO) {
            val uri = runCatching { Uri.parse(track.uri) }.getOrNull() ?: return@withContext null
            val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
            // file:// tracks already live on storage the app can read; nothing to migrate.
            if (scheme != "content") return@withContext null
            val persisted = runCatching {
                context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
            }.getOrDefault(false)
            if (persisted) return@withContext null
            val name = track.fileName.ifBlank { displayName(context, uri) ?: "audio" }
            val copy = copyIntoPrivateStorage(context, uri, name) ?: return@withContext null
            track.copy(uri = Uri.fromFile(copy).toString(), fileName = name)
        }

    /** Looks for the private copy of a document URI (used to re-link a moved/migrated track). */
    fun findImportedCopy(context: Context, storedUri: Uri): File? {
        val prefix = fileNamePrefix(storedUri)
        val directory = importDirectory(context)
        return runCatching {
            directory.listFiles()?.firstOrNull { file ->
                file.isFile && file.length() > 0L && file.name.startsWith("$prefix-")
            }
        }.getOrNull()
    }

    private fun readTrackFrom(
        context: Context,
        playUri: Uri,
        displayName: String,
        mime: String?,
        localFile: File?
    ): LocalTrack {
        var title: String? = null
        var artist: String? = null
        var album = ""
        val retriever = MediaMetadataRetriever()
        try {
            runCatching { retriever.setDataSource(context, playUri) }
            title = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) }
                .getOrNull()?.takeIf(String::isNotBlank)
            artist = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) }
                .getOrNull()?.takeIf(String::isNotBlank)
            album = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) }
                .getOrNull().orEmpty()
        } finally {
            runCatching { retriever.release() }
        }
        val flacInfo = if (localFile != null) {
            runCatching { localFile.inputStream().use(::parseFlacStreamInfo) }.getOrNull()
        } else {
            runCatching { readFlacStreamInfo(context, playUri) }.getOrNull()
        }
        val track = LocalTrack(
            uri = playUri.toString(),
            // A tag read failure must never drop the song: fall back to the file name.
            title = title ?: fileNameWithoutExtension(displayName).ifBlank { displayName },
            artist = artist ?: "알 수 없는 아티스트",
            album = album,
            sampleRateHz = flacInfo?.sampleRateHz,
            bitsPerSample = flacInfo?.bitsPerSample,
            mimeType = mime?.takeIf { it.startsWith("audio/", ignoreCase = true) }
                ?: mimeFromName(displayName),
            fileName = displayName
        )
        return repairTrackTags(track, koreanTagRepairEnabled(context))
    }

    private fun copyIntoPrivateStorage(context: Context, uri: Uri, displayName: String): File? {
        val directory = importDirectory(context)
        if (!directory.isDirectory) return null
        val target = File(directory, "${fileNamePrefix(uri)}-${safeFileName(displayName)}")
        if (target.isFile && target.length() > 0L) return target
        val partial = File(directory, target.name + ".part")
        var copied = false
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                partial.outputStream().use { output -> input.copyTo(output, DEFAULT_BUFFER_SIZE) }
                copied = true
            }
        } catch (_: Exception) {
            copied = false
        }
        if (!copied || partial.length() <= 0L) {
            runCatching { partial.delete() }
            return null
        }
        runCatching { if (target.exists()) target.delete() }
        val renamed = runCatching { partial.renameTo(target) }.getOrDefault(false)
        if (!renamed) {
            runCatching { partial.delete() }
            return null
        }
        return target.takeIf { it.isFile && it.length() > 0L }
    }

    private fun looksLikeAudio(displayName: String, mimeType: String?): Boolean {
        val extension = extensionOf(displayName)
        val mime = mimeType.orEmpty().lowercase(Locale.ROOT)
        if (mime.startsWith("audio/")) return true
        if (extension.isNotEmpty()) return extension in audioExtensions
        // No extension and no MIME: the provider hid both, so let it through rather than drop it.
        return mime.isEmpty() || mime in audioMimeTypes
    }

    private fun mimeFromName(displayName: String): String? = when (extensionOf(displayName)) {
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "m4a", "m4b", "mp4", "alac" -> "audio/mp4"
        "aac" -> "audio/aac"
        "wav", "wave" -> "audio/wav"
        "ogg", "opus" -> "audio/ogg"
        "wma" -> "audio/x-ms-wma"
        "aiff", "aif", "aifc" -> "audio/aiff"
        "amr" -> "audio/amr"
        "3gp" -> "audio/3gpp"
        else -> null
    }

    private fun extensionOf(displayName: String): String {
        val extension = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (extension.length in 1..5 && extension.all { it.isLetterOrDigit() }) extension else ""
    }

    private fun fileNameWithoutExtension(displayName: String): String =
        displayName.substringBeforeLast('.', displayName).trim()

    private fun safeFileName(displayName: String): String {
        val cleaned = displayName.map { character ->
            when {
                character.isLetterOrDigit() -> character
                character in "._- ()[]" -> character
                else -> '_'
            }
        }.joinToString("").trim().trim('.')
        val fallback = cleaned.ifBlank { "audio" }
        return if (fallback.length <= MAX_NAME_LENGTH) fallback else fallback.take(MAX_NAME_LENGTH)
    }

    /** Stable short prefix so the same document never produces two copies. */
    private fun fileNamePrefix(uri: Uri): String {
        val text = uri.toString()
        return Integer.toHexString(text.hashCode()).plus("-").plus(text.length.toString())
    }
}
