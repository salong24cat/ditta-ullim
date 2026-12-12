package com.wavepocket.radio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

/**
 * Loads album art from the embedded tag, falling back to a cover/folder image next to the file,
 * downscales oversized pictures, and keeps every result in a two-level cache:
 *
 *  - a small in-memory LRU for lists,
 *  - `filesDir/artwork_cache/` on disk, so covers come back instantly after the app is restarted
 *    even when the original document grant has expired ("앱을 다시 켜면 앨범 이미지가 사라짐").
 */
internal object ArtworkLoader {
    private const val MAX_EDGE_PX = 1024
    private const val MAX_BYTES = 380_000
    private const val MAX_ENTRIES = 96
    private const val CACHE_DIR = "artwork_cache"
    private const val MAX_DISK_FILES = 240
    private const val MAX_KEY_LENGTH = 64
    private val coverNames = listOf("cover", "folder", "album", "albumart", "front", "artwork")
    private val extensions = listOf("jpg", "jpeg", "png", "webp")
    private val cache = object : LinkedHashMap<String, ByteArray?>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray?>): Boolean = size > MAX_ENTRIES
    }

    /**
     * Returns the cover for [uri]. [cacheKey] should be a stable per-track id so the disk copy is
     * found again after a restart; without one a key derived from the URI is used.
     */
    fun load(context: Context, uri: Uri, cacheKey: String? = null): ByteArray? {
        val key = safeKey(cacheKey, uri)
        synchronized(cache) {
            if (cache.containsKey(key)) return cache[key]
        }
        diskRead(context, key)?.let { stored ->
            synchronized(cache) { cache[key] = stored }
            return stored
        }
        val raw = runCatching { read(context, uri) }.getOrNull()
        val bytes = if (raw != null && raw.isNotEmpty()) raw else null
        if (bytes != null) {
            // Only successes are cached: a provider hiccup must not hide the cover forever.
            diskWrite(context, key, bytes)
            synchronized(cache) { cache[key] = bytes }
        }
        return bytes
    }

    /** Disk-only lookup: gives a cover back without touching the (possibly expired) document URI. */
    fun cached(context: Context, cacheKey: String): ByteArray? = diskRead(context, safeKey(cacheKey, null))

    private fun read(context: Context, uri: Uri): ByteArray? {
        val embedded = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.embeddedPicture
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
        val raw = embedded ?: folderPicture(context, uri) ?: return null
        return shrink(raw)
    }

    /** Folder art: directly next to a file:// path, or next to a copied import in private storage. */
    private fun folderPicture(context: Context, uri: Uri): ByteArray? {
        val path = when {
            uri.scheme.equals("file", true) -> uri.path
            else -> AudioImport.findImportedCopy(context, uri)?.absolutePath
        } ?: return null
        var directory = File(path).parentFile
        var depth = 0
        while (directory != null && depth < 2) {
            val match = runCatching {
                directory.listFiles()?.firstOrNull { file ->
                    file.isFile && runCatching {
                        val name = file.name.substringBeforeLast('.').lowercase(Locale.ROOT)
                        val extension = file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        (name in coverNames || name.startsWith("cover")) && extension in extensions
                    }.getOrDefault(false)
                }
            }.getOrNull()
            if (match != null) {
                val bytes = runCatching { match.readBytes() }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) return shrink(bytes)
            }
            directory = directory.parentFile
            depth++
        }
        return null
    }

    private fun shrink(bytes: ByteArray): ByteArray {
        if (bytes.size <= MAX_BYTES) return bytes
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
        var sample = 1
        while (bounds.outWidth > 0 && bounds.outHeight > 0 &&
            (bounds.outWidth / sample > MAX_EDGE_PX || bounds.outHeight / sample > MAX_EDGE_PX)
        ) {
            sample *= 2
        }
        val bitmap = runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull() ?: return bytes
        val out = try {
            ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
        } finally {
            bitmap.recycle()
        }
        return out.takeIf { it.isNotEmpty() } ?: bytes
    }

    private fun cacheDirectory(context: Context): File? {
        val directory = File(context.applicationContext.filesDir, CACHE_DIR)
        if (!directory.isDirectory && !directory.mkdirs()) return null
        return directory
    }

    private fun diskRead(context: Context, key: String): ByteArray? {
        val directory = cacheDirectory(context) ?: return null
        val file = File(directory, "$key.img")
        if (!file.isFile || file.length() <= 0L) return null
        return runCatching { file.readBytes().takeIf { it.isNotEmpty() } }.getOrNull()
    }

    private fun diskWrite(context: Context, key: String, bytes: ByteArray) {
        val directory = cacheDirectory(context) ?: return
        runCatching {
            val target = File(directory, "$key.img")
            val partial = File(directory, "$key.img.part")
            partial.writeBytes(bytes)
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) partial.delete()
        }
        runCatching { prune(directory) }
    }

    /** Keeps the disk cache bounded; oldest covers go first. */
    private fun prune(directory: File) {
        val files = runCatching { directory.listFiles { file -> file.isFile }?.toList() }.getOrNull() ?: return
        if (files.size <= MAX_DISK_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_DISK_FILES)
            .forEach { file -> runCatching { file.delete() } }
    }

    private fun safeKey(cacheKey: String?, uri: Uri?): String {
        val raw = cacheKey?.takeIf { it.isNotBlank() }
            ?: uri?.toString()?.let { text -> "uri-" + Integer.toHexString(text.hashCode()) + "-" + text.length }
            ?: "unknown"
        val cleaned = raw.map { character ->
            if (character.isLetterOrDigit() || character in "._-") character else '_'
        }.joinToString("")
        return if (cleaned.length <= MAX_KEY_LENGTH) cleaned else cleaned.take(MAX_KEY_LENGTH)
    }
}
