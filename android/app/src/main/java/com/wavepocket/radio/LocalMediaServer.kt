package com.wavepocket.radio

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.min

data class PublishedMedia(val url: String, val mimeType: String)

/** Serves only explicitly published audio URIs to a Cast receiver on the current Wi-Fi. */
class LocalMediaServer(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val cacheDirectory = File(appContext.cacheDir, "cast-media")
    private val published = ConcurrentHashMap<String, PublishedSource>()
    private val clients = Executors.newFixedThreadPool(4) { task ->
        Thread(task, "wavepocket-cast-client").apply { isDaemon = true }
    }
    private val random = SecureRandom()

    @Volatile private var serverSocket: ServerSocket? = null

    /** Call from an IO dispatcher. Returns null when no reachable Wi-Fi IPv4 address exists. */
    fun publish(uri: Uri, mimeTypeOverride: String? = null): PublishedMedia? {
        val sourceMimeType = preferredAudioMimeType(mimeTypeOverride, uri.lastPathSegment.orEmpty())
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val file = uri.path?.let(::File) ?: return null
            return publishFile(file, sourceMimeType ?: mimeTypeForFile(file.name))
        }
        val baseUrl = ensureServer() ?: return null
        pruneExpired()
        val token = newToken()
        val rawMimeType = sourceMimeType ?: mimeTypeFor(uri)
        val mimeType = castAudioContentType(rawMimeType, displayNameFor(uri), sniffPrefix(uri)) ?: rawMimeType
        val length = descriptorLength(uri).takeIf { it >= 0L } ?: queriedLength(uri)
        val source = if (length >= 0L) {
            PublishedSource(uri, null, mimeType, length, System.currentTimeMillis() + TOKEN_TTL_MS)
        } else {
            spoolToCache(uri, token, mimeType)?.let { file ->
                PublishedSource(null, file, mimeType, file.length(), System.currentTimeMillis() + TOKEN_TTL_MS)
            }
        } ?: return null
        published[token] = source
        val socket = serverSocket ?: return null
        val address = wifiIpv4Address() ?: return null
        return PublishedMedia("http://$address:${socket.localPort}/media/$token", mimeType)
    }

    /** Publishes a downloaded audio file, for example an FTP item, to the same temporary LAN server. */
    fun publishFile(file: File, mimeType: String): PublishedMedia? {
        ensureServer() ?: return null
        if (!file.isFile || file.length() <= 0L) return null
        pruneExpired()
        val token = newToken()
        val contentType = castAudioContentType(mimeType, file.name, sniffPrefix(file)) ?: mimeType
        published[token] = PublishedSource(null, file, contentType, file.length(), System.currentTimeMillis() + TOKEN_TTL_MS)
        val socket = serverSocket ?: return null
        val address = wifiIpv4Address() ?: return null
        return PublishedMedia("http://$address:${socket.localPort}/media/$token", contentType)
    }

    /** Tokens expire after an hour; this also removes any temporary cache copies. */
    fun revokeAll() {
        val expiration = System.currentTimeMillis()
        published.entries.forEach { entry ->
            val source = entry.value
            if (published.replace(entry.key, source, source.copy(expiresAt = expiration))) {
                source.cacheFile?.delete()
            }
        }
        published.clear()
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        published.values.forEach { it.cacheFile?.delete() }
        published.clear()
        clients.shutdownNow()
    }

    @Synchronized
    private fun ensureServer(): String? {
        var socket = serverSocket
        if (socket == null || socket.isClosed) {
            if (wifiIpv4Address() == null) return null
            socket = runCatching {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(0), 16)
                }
            }.getOrNull() ?: return null
            serverSocket = socket
            val listeningSocket = socket
            Thread({ acceptClients(listeningSocket) }, "wavepocket-cast-server").apply {
                isDaemon = true
                start()
            }
        }
        return "http://${wifiIpv4Address() ?: return null}:${socket.localPort}"
    }

    private fun acceptClients(listener: ServerSocket) {
        while (!listener.isClosed) {
            try {
                val client = listener.accept()
                clients.execute { handleClient(client) }
            } catch (_: IOException) {
                if (!listener.isClosed) Thread.sleep(100)
            } catch (_: RuntimeException) {
                if (!listener.isClosed) Thread.sleep(100)
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                client.soTimeout = CLIENT_TIMEOUT_MS
                val input = BufferedInputStream(client.getInputStream())
                val requestLine = readLineLimited(input, MAX_LINE_BYTES) ?: return
                val parts = requestLine.split(' ', limit = 3)
                if (parts.size < 2) {
                    respond(client, 400, "Bad Request", mapOf("Content-Length" to "0"))
                    return
                }
                val method = parts[0].uppercase()
                val path = parts[1].substringBefore('?').substringBefore('#')
                val headers = readHeaders(input) ?: run {
                    respond(client, 431, "Request Header Fields Too Large", mapOf("Content-Length" to "0"))
                    return
                }
                val token = path.removePrefix("/media/").takeIf {
                    path.startsWith("/media/") && it.matches(Regex(TOKEN_PATTERN))
                }
                val source = token?.let(published::get)?.takeIf { it.expiresAt >= System.currentTimeMillis() }
                if (source == null) {
                    respond(client, 404, "Not Found", mapOf("Content-Length" to "0", "Connection" to "close"))
                    return
                }
                if (method == "OPTIONS") {
                    respond(client, 204, "No Content", mapOf(
                        "Allow" to "GET, HEAD, OPTIONS",
                        "Content-Length" to "0",
                        "Connection" to "close"
                    ))
                    return
                }
                if (method != "GET" && method != "HEAD") {
                    respond(client, 405, "Method Not Allowed", mapOf(
                        "Allow" to "GET, HEAD, OPTIONS",
                        "Content-Length" to "0",
                        "Connection" to "close"
                    ))
                    return
                }

                val rangeHeader = headers["range"]
                val range = if (rangeHeader == null) null else parseRange(rangeHeader, source.length)
                if (rangeHeader != null && range == null) {
                    respond(client, 416, "Range Not Satisfiable", mapOf(
                        "Accept-Ranges" to "bytes",
                        "Content-Range" to "bytes */${source.length}",
                        "Content-Length" to "0",
                        "Connection" to "close"
                    ))
                    return
                }

                val start = range?.first ?: 0L
                val end = range?.last ?: (source.length - 1L)
                val responseLength = if (source.length == 0L) 0L else end - start + 1L
                val responseHeaders = linkedMapOf(
                    "Content-Type" to source.mimeType,
                    "Content-Length" to responseLength.toString(),
                    "Accept-Ranges" to "bytes",
                    "Cache-Control" to "no-store",
                    "Connection" to "close"
                )
                val status = if (range == null) 200 else 206
                val reason = if (range == null) "OK" else "Partial Content"
                if (range != null) responseHeaders["Content-Range"] = "bytes $start-$end/${source.length}"
                writeHeaders(client, status, reason, responseHeaders)
                if (method == "GET" && responseLength > 0L) streamBody(client, source, start, responseLength)
            } catch (_: IOException) {
                // Cast receivers may close a range request early when seeking; that is expected.
            } catch (_: SecurityException) {
                runCatching { respond(client, 403, "Forbidden", mapOf("Content-Length" to "0")) }
            } catch (_: Exception) {
                runCatching { respond(client, 500, "Internal Server Error", mapOf("Content-Length" to "0")) }
            }
        }
    }

    private fun streamBody(socket: Socket, source: PublishedSource, start: Long, length: Long) {
        val output = socket.getOutputStream()
        source.openAt(resolver, start).use { input ->
            val buffer = ByteArray(32 * 1024)
            var remaining = length
            while (remaining > 0L) {
                val read = input.read(buffer, 0, min(buffer.size.toLong(), remaining).toInt())
                if (read < 0) break
                output.write(buffer, 0, read)
                remaining -= read
            }
            output.flush()
        }
    }

    private fun readHeaders(input: InputStream): Map<String, String>? {
        val result = HashMap<String, String>()
        var totalBytes = 0
        var lineCount = 0
        while (true) {
            val line = readLineLimited(input, MAX_LINE_BYTES) ?: return null
            totalBytes += line.length + 2
            lineCount++
            if (totalBytes > MAX_HEADER_BYTES || lineCount > MAX_HEADER_COUNT) return null
            if (line.isEmpty()) return result
            val colon = line.indexOf(':')
            if (colon > 0) result[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
    }

    private fun readLineLimited(input: InputStream, limit: Int): String? {
        val bytes = ByteArrayOutputStream()
        while (bytes.size() <= limit) {
            val value = input.read()
            if (value < 0) return if (bytes.size() == 0) null else bytes.toString(Charsets.US_ASCII.name())
            if (value == '\n'.code) break
            if (value != '\r'.code) bytes.write(value)
        }
        if (bytes.size() > limit) throw IOException("HTTP line too long")
        return bytes.toString(Charsets.US_ASCII.name())
    }

    private fun parseRange(header: String, total: Long): ByteRange? {
        if (total <= 0L || !header.startsWith("bytes=", ignoreCase = true)) return null
        val spec = header.substringAfter('=').trim()
        if (spec.contains(',')) return null
        val dash = spec.indexOf('-')
        if (dash < 0 || dash != spec.lastIndexOf('-')) return null
        val left = spec.substring(0, dash).trim()
        val right = spec.substring(dash + 1).trim()
        if (left.isEmpty()) {
            val suffixLength = right.toLongOrNull()?.takeIf { it > 0L } ?: return null
            val actualLength = min(suffixLength, total)
            return ByteRange(total - actualLength, total - 1L)
        }
        val first = left.toLongOrNull()?.takeIf { it >= 0L } ?: return null
        if (first >= total) return null
        val last = if (right.isEmpty()) total - 1L else right.toLongOrNull()?.takeIf { it >= first }?.let { min(it, total - 1L) } ?: return null
        return ByteRange(first, last)
    }

    private fun descriptorLength(uri: Uri): Long = runCatching {
        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    }.getOrDefault(-1L)

    private fun queriedLength(uri: Uri): Long = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0).takeIf { it >= 0L } ?: -1L else -1L
        } ?: -1L
    }.getOrDefault(-1L)

    private fun mimeTypeFor(uri: Uri): String {
        resolver.getType(uri)?.takeIf { it.startsWith("audio/", ignoreCase = true) }?.let { return it }
        return mimeTypeForFile(displayNameFor(uri))
    }

    private fun displayNameFor(uri: Uri): String = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.takeIf(String::isNotBlank) ?: uri.lastPathSegment.orEmpty()

    private fun sniffPrefix(uri: Uri): ByteArray? = readPrefix { resolver.openInputStream(uri) }

    private fun sniffPrefix(file: File): ByteArray? = readPrefix { FileInputStream(file) }

    private fun readPrefix(open: () -> InputStream?): ByteArray? = runCatching {
        open()?.use { input ->
            val buffer = ByteArray(OGG_SNIFF_BYTES)
            var total = 0
            while (total < buffer.size) {
                val count = input.read(buffer, total, buffer.size - total)
                if (count <= 0) break
                total += count
            }
            buffer.takeIf { total > 0 }?.copyOf(total)
        }
    }.getOrNull()

    private fun mimeTypeForFile(fileName: String): String {
        audioMimeTypeForFileName(fileName)?.let { return it }
        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?.takeIf { it.startsWith("audio/", ignoreCase = true) }
            ?: "application/octet-stream"
    }

    private fun spoolToCache(uri: Uri, token: String, mimeType: String): File? = runCatching {
        cacheDirectory.mkdirs()
        val file = File(cacheDirectory, "$token.media")
        resolver.openInputStream(uri)?.use { input -> file.outputStream().buffered().use { output -> input.copyTo(output) } }
            ?: return null
        file.takeIf { it.isFile && it.length() > 0L }
    }.getOrNull()

    private fun wifiIpv4Address(): String? = runCatching {
        val connectivity = appContext.getSystemService(ConnectivityManager::class.java) ?: return null
        connectivity.allNetworks.asSequence()
            .filter { network -> connectivity.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
            .flatMap { network -> connectivity.getLinkProperties(network)?.linkAddresses.orEmpty().asSequence() }
            .mapNotNull { it.address as? Inet4Address }
            .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()

    private fun newToken(): String = ByteArray(TOKEN_BYTES).also(random::nextBytes).joinToString("") { "%02x".format(it) }

    private fun pruneExpired() {
        val now = System.currentTimeMillis()
        val expired = published.entries.filter { it.value.expiresAt < now }
        expired.forEach { (token, source) ->
            if (published.remove(token, source)) source.cacheFile?.delete()
        }
    }

    private fun respond(socket: Socket, status: Int, reason: String, headers: Map<String, String>) =
        writeHeaders(socket, status, reason, headers)

    private fun writeHeaders(socket: Socket, status: Int, reason: String, headers: Map<String, String>) {
        val output = socket.getOutputStream()
        output.write("HTTP/1.1 $status $reason\r\n".toByteArray(Charsets.US_ASCII))
        headers.forEach { (name, value) -> output.write("$name: $value\r\n".toByteArray(Charsets.US_ASCII)) }
        output.write("\r\n".toByteArray(Charsets.US_ASCII))
        output.flush()
    }

    private data class ByteRange(val first: Long, val last: Long)

    private data class PublishedSource(
        val uri: Uri?,
        val cacheFile: File?,
        val mimeType: String,
        val length: Long,
        val expiresAt: Long
    ) {
        fun openAt(resolver: android.content.ContentResolver, start: Long): InputStream {
            val file = cacheFile
            if (file != null) return FileInputStream(file).apply { channel.position(start) }
            val sourceUri = uri ?: throw IOException("Missing media source")
            val stream = resolver.openAssetFileDescriptor(sourceUri, "r")?.createInputStream()
                ?: resolver.openInputStream(sourceUri)
                ?: throw IOException("Unable to open local audio")
            var skipped = 0L
            while (skipped < start) {
                val step = stream.skip(start - skipped)
                if (step > 0L) {
                    skipped += step
                } else {
                    if (stream.read() < 0) throw IOException("Unable to seek to requested range")
                    skipped++
                }
            }
            return stream
        }
    }

    private companion object {
        const val TOKEN_BYTES = 16
        const val TOKEN_TTL_MS = 60L * 60L * 1000L
        const val CLIENT_TIMEOUT_MS = 30_000
        const val OGG_SNIFF_BYTES = 16 * 1024
        const val MAX_LINE_BYTES = 4_096
        const val MAX_HEADER_BYTES = 16_384
        const val MAX_HEADER_COUNT = 64
        const val TOKEN_PATTERN = "[0-9a-f]{32}"
    }
}
