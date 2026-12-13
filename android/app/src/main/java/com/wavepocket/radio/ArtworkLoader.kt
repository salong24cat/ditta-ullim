package com.wavepocket.radio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * Loads album art from the embedded tag, falling back to a cover/folder image next to the file,
 * caches the result per URI and downscales oversized pictures so lists and players stay smooth.
 */
internal object ArtworkLoader {
    private const val MAX_EDGE_PX = 1024
    private const val MAX_BYTES = 380_000
    private const val MAX_ENTRIES = 96
    private const val MAX_DISK_ENTRIES = 128
    private val coverNames = listOf("cover", "folder", "album", "albumart", "front", "artwork")
    private val extensions = listOf("jpg", "jpeg", "png", "webp")
    private val cache = object : LinkedHashMap<String, ByteArray?>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray?>): Boolean = size > MAX_ENTRIES
    }

    fun load(context: Context, uri: Uri): ByteArray? {
        val key = uri.toString()
        synchronized(cache) {
            if (cache.containsKey(key)) return cache[key]
        }
        readDiskCache(context, key)?.let { bytes ->
            synchronized(cache) { cache[key] = bytes }
            return bytes
        }
        val local = runCatching { read(context, uri) }.getOrNull()
        val bytes = local ?: if (Looper.myLooper() != Looper.getMainLooper()) runCatching {
            onlinePicture(context, uri)
        }.getOrNull() else null
        // Keep a main-thread miss retryable from a later background load.
        if (bytes != null || Looper.myLooper() != Looper.getMainLooper()) synchronized(cache) { cache[key] = bytes }
        if (bytes != null) writeDiskCache(context, key, bytes)
        return bytes
    }

    fun cached(uri: Uri): ByteArray? = synchronized(cache) { cache[uri.toString()] }

    private fun readDiskCache(context: Context, key: String): ByteArray? = runCatching {
        val file = cacheFile(context, key)
        if (!file.isFile || file.length() <= 0L || file.length() > MAX_BYTES) return null
        file.setLastModified(System.currentTimeMillis())
        file.readBytes().takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun writeDiskCache(context: Context, key: String, bytes: ByteArray) {
        runCatching {
            val directory = File(context.filesDir, "album-art-cache")
            if (!directory.exists() && !directory.mkdirs()) return
            val destination = cacheFile(context, key)
            val temporary = File(directory, "${destination.name}.tmp")
            temporary.writeBytes(bytes)
            if (!temporary.renameTo(destination)) {
                destination.writeBytes(bytes)
                temporary.delete()
            }
            directory.listFiles()
                ?.filter { it.isFile && it.extension == "jpg" }
                ?.sortedByDescending(File::lastModified)
                ?.drop(MAX_DISK_ENTRIES)
                ?.forEach(File::delete)
        }
    }

    private fun cacheFile(context: Context, key: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return File(File(context.filesDir, "album-art-cache"), "$digest.jpg")
    }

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
        val raw = embedded ?: folderPicture(uri) ?: return null
        return shrink(raw)
    }

    private fun folderPicture(uri: Uri): ByteArray? {
        if (!uri.scheme.equals("file", true)) return null
        val path = uri.path ?: return null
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
                if (bytes != null && bytes.isNotEmpty()) return bytes
            }
            directory = directory.parentFile
            depth++
        }
        return null
    }

    private fun onlinePicture(context: Context, uri: Uri): ByteArray? {
        val metadata = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) to
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull() ?: return null
        val (title, artist) = metadata
        if (title.isNullOrBlank() || artist.isNullOrBlank()) return null
        return OnlineArtworkMatcher.find(title, artist)?.let(::shrink)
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
}
