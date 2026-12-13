package com.wavepocket.radio

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.URI
import java.util.Locale

/** Stable, conservative identity used only to suggest duplicate library entries. */
data class DuplicateTrackGroup(val key: String, val tracks: List<LocalTrack>)

enum class TrackUriHealth {
    /** A local file URI was checked and the target exists. */
    AVAILABLE,
    /** A local file URI was checked and its target does not exist. */
    MISSING_FILE,
    /** The content provider reported that the document/media object is absent. */
    MISSING_CONTENT,
    /** The URI exists but app access is currently unavailable; this is not proof of absence. */
    PERMISSION_REQUIRED,
    /** Remote/network URI (including FTP): do not probe offline or label as broken. */
    NETWORK_UNCHECKED,
    /** Unsupported/empty/malformed URI: cannot safely classify as a missing file. */
    UNVERIFIABLE,
    /** Provider I/O or other transient failure; retain the item for later retry. */
    CHECK_FAILED
}

data class TrackUriCheck(val track: LocalTrack, val health: TrackUriHealth, val detail: String? = null)

/**
 * Library-only maintenance primitives. These functions never delete audio bytes. Callers should
 * show proposed track IDs to the user, then update AppData.tracks/playlists explicitly.
 */
object LibraryMaintenance {
    /**
     * Group duplicate records by canonical source URI, ignoring fragments and harmless file path
     * spelling differences. Does not infer duplicates from titles/tags or remove any record.
     */
    fun findDuplicateTracks(tracks: List<LocalTrack>): List<DuplicateTrackGroup> = tracks
        .mapNotNull { track -> canonicalIdentity(track.uri)?.let { it to track } }
        .groupBy({ it.first }, { it.second })
        .filterValues { it.size > 1 }
        .toSortedMap()
        .map { (key, entries) -> DuplicateTrackGroup(key, entries) }

    /**
     * Inspect only local `file:` and Android `content:` URIs. Network protocols are deliberately
     * left unchecked: a timeout, offline device or inaccessible FTP server does not mean missing.
     */
    fun checkUris(context: Context, tracks: List<LocalTrack>): List<TrackUriCheck> = tracks.map { track ->
        checkUri(context, track)
    }

    fun checkUri(context: Context, track: LocalTrack): TrackUriCheck {
        val uri = runCatching { Uri.parse(track.uri) }.getOrNull()
            ?: return TrackUriCheck(track, TrackUriHealth.UNVERIFIABLE, "URI를 해석할 수 없습니다.")
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        return when (schemeHealth(scheme)) {
            TrackUriHealth.NETWORK_UNCHECKED -> TrackUriCheck(track, TrackUriHealth.NETWORK_UNCHECKED, "네트워크 연결 없이 존재 여부를 판정하지 않습니다.")
            TrackUriHealth.UNVERIFIABLE -> TrackUriCheck(track, TrackUriHealth.UNVERIFIABLE, "로컬 파일 URI가 아닙니다.")
            else -> when (scheme) {
            "file" -> {
                val path = uri.path
                if (path.isNullOrBlank()) TrackUriCheck(track, TrackUriHealth.UNVERIFIABLE, "파일 경로가 비어 있습니다.")
                else if (File(path).exists()) TrackUriCheck(track, TrackUriHealth.AVAILABLE)
                else TrackUriCheck(track, TrackUriHealth.MISSING_FILE, "파일이 존재하지 않습니다.")
            }
            "content" -> checkContentUri(context.contentResolver, uri, track)
            else -> TrackUriCheck(track, TrackUriHealth.UNVERIFIABLE, "URI 스킴을 판정할 수 없습니다.")
            }
        }
    }

    /** Pure scheme classifier, useful for UI previews without contacting remote hosts. */
    fun schemeHealth(rawScheme: String?): TrackUriHealth = when (rawScheme?.lowercase(Locale.ROOT)) {
        "file", "content" -> TrackUriHealth.AVAILABLE
        "http", "https", "ftp", "ftps", "smb", "rtsp", "rtmp" -> TrackUriHealth.NETWORK_UNCHECKED
        else -> TrackUriHealth.UNVERIFIABLE
    }

    /** Applies only a user's explicit library-item removal selection; audio files are untouched. */
    fun removeLibraryEntries(data: AppData, trackIds: Set<String>): AppData {
        if (trackIds.isEmpty()) return data
        return data.copy(
            tracks = data.tracks.filterNot { it.id in trackIds },
            playlists = data.playlists.map { playlist ->
                playlist.copy(trackIds = playlist.trackIds.filterNot { it in trackIds })
            }
        )
    }

    private fun checkContentUri(resolver: ContentResolver, uri: Uri, track: LocalTrack): TrackUriCheck {
        return try {
            val descriptor = resolver.openAssetFileDescriptor(uri, "r")
            if (descriptor == null) TrackUriCheck(track, TrackUriHealth.CHECK_FAILED, "콘텐츠 제공자가 파일을 열지 못했습니다.")
            else descriptor.use { TrackUriCheck(track, TrackUriHealth.AVAILABLE) }
        } catch (error: SecurityException) {
            TrackUriCheck(track, TrackUriHealth.PERMISSION_REQUIRED, error.localizedMessage)
        } catch (error: FileNotFoundException) {
            TrackUriCheck(track, TrackUriHealth.MISSING_CONTENT, error.localizedMessage)
        } catch (error: IOException) {
            TrackUriCheck(track, TrackUriHealth.CHECK_FAILED, error.localizedMessage)
        } catch (error: RuntimeException) {
            // Provider implementations can throw non-I/O runtime exceptions during transient failures.
            TrackUriCheck(track, TrackUriHealth.CHECK_FAILED, error.localizedMessage)
        }
    }

    private fun canonicalIdentity(raw: String): String? {
        if (raw.isBlank()) return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        return when (scheme) {
            "file" -> uri.path?.let { path ->
                runCatching { File(path).canonicalFile.toURI().normalize().toString() }
                    .getOrElse { "file:${File(path).absoluteFile.normalize().path}" }
            }
            "content", "http", "https", "ftp", "ftps", "smb", "rtsp", "rtmp" ->
                raw.substringBefore('#').replaceFirst(Regex("^[^:]+:"), "$scheme:")
            else -> null
        }
    }
}
