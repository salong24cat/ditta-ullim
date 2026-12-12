package com.wavepocket.radio

import android.content.Context
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPFile
import org.apache.commons.net.ftp.FTPReply
import org.apache.commons.net.ftp.FTPSClient


data class FtpEntry(val name: String, val path: String, val isDirectory: Boolean, val sizeBytes: Long)

internal const val FTP_AUDIO_CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L
internal const val FTP_AUDIO_CACHE_PARTIAL_MAX_AGE_MS = 60L * 60L * 1000L
internal const val FTP_AUDIO_CACHE_MAX_BYTES = 512L * 1024L * 1024L
private const val FTP_AUDIO_CACHE_EVICTION_MIN_AGE_MS = 60L * 60L * 1000L

class FtpMediaClient(context: Context) {
    private val cacheDirectory = File(context.applicationContext.cacheDir, "ftp-audio")

    init {
        pruneFtpAudioCache(cacheDirectory)
    }

    fun listDirectory(server: FtpServer, password: String, path: String): List<FtpEntry> = withClient(server, password) { client ->
        val files = client.listFiles(path)
        if (files.isEmpty() && client.replyCode >= 400) {
            throw IOException("폴더 목록을 가져오지 못했습니다 (${client.replyCode}).")
        }
        files.asSequence()
            .filter { it.name.isNotBlank() && it.name != "." && it.name != ".." }
            .filter { it.isDirectory || (it.isFile && isAudioFile(it.name)) }
            .map { file ->
                FtpEntry(file.name, childPath(path, file.name), file.isDirectory, file.size)
            }
            .sortedWith(compareBy<FtpEntry>({ !it.isDirectory }, { it.name.lowercase(Locale.ROOT) }))
            .toList()
    }

    fun downloadToCache(server: FtpServer, password: String, remotePath: String): File = withClient(server, password) { client ->
        pruneFtpAudioCache(cacheDirectory)
        if (!client.changeWorkingDirectory("/")) {
            throw IOException("FTP 서버 루트 폴더에 접근할 수 없습니다.")
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${server.id}\n$remotePath".toByteArray(Charsets.UTF_8))
            .take(8)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        val extension = remotePath.substringAfterLast('.', "").lowercase(Locale.ROOT)
            .takeIf { it.matches(Regex("[a-z0-9]{1,8}")) }
            ?: "audio"
        cacheDirectory.mkdirs()
        val temporary = File(cacheDirectory, "${UUID.randomUUID()}.part")
        val destination = File(cacheDirectory, "$digest-${UUID.randomUUID()}.$extension")
        try {
            FileOutputStream(temporary).use { output ->
                if (!client.retrieveFile(remotePath, output)) {
                    throw IOException("FTP 파일 다운로드 실패 (${client.replyCode}).")
                }
            }
            if (!temporary.renameTo(destination)) {
                throw IOException("다운로드 파일을 캐시에 저장하지 못했습니다.")
            }
            destination
        } catch (error: Exception) {
            temporary.delete()
            destination.delete()
            throw error
        }
    }

    private fun <T> withClient(server: FtpServer, password: String, block: (FTPClient) -> T): T {
        val client: FTPClient = if (server.useFtps) FTPSClient("TLS", server.port == 990) else FTPClient()
        client.setControlEncoding(server.filenameEncoding)
        client.setAutodetectUTF8(server.filenameEncoding.equals("UTF-8", ignoreCase = true))
        client.setConnectTimeout(CONNECT_TIMEOUT_MS)
        client.setDefaultTimeout(CONTROL_TIMEOUT_MS)
        client.setDataTimeout(DATA_TIMEOUT_MS)
        try {
            client.connect(server.host, server.port)
            if (!FTPReply.isPositiveCompletion(client.replyCode)) {
                throw IOException("FTP 서버 연결이 거부되었습니다 (${client.replyCode}).")
            }
            if (!client.login(server.username, password)) {
                throw IOException("FTP 로그인에 실패했습니다 (${client.replyCode}).")
            }
            if (client is FTPSClient) {
                client.execPBSZ(0)
                client.execPROT("P")
            }
            client.enterLocalPassiveMode()
            client.setFileType(FTP.BINARY_FILE_TYPE)
            client.setBufferSize(BUFFER_SIZE)
            return block(client)
        } catch (error: Exception) {
            if (error is IOException) throw error
            throw IOException("FTP 서버에 연결하지 못했습니다: ${error.localizedMessage ?: "네트워크 오류"}", error)
        } finally {
            if (client.isConnected) {
                runCatching { client.logout() }
                runCatching { client.disconnect() }
            }
        }
    }

    private fun isAudioFile(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase(Locale.ROOT) in AUDIO_EXTENSIONS

    fun mimeTypeForFile(file: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase(Locale.ROOT))
            ?: when (file.extension.lowercase(Locale.ROOT)) {
                "flac" -> "audio/flac"
                "mp3" -> "audio/mpeg"
                "m4a", "aac" -> "audio/mp4"
                "wav" -> "audio/wav"
                "ogg", "opus" -> "audio/ogg"
                else -> "application/octet-stream"
            }

    private fun childPath(parent: String, name: String): String =
        if (parent.isBlank() || parent == "/") "/$name" else "${parent.trimEnd('/')}/$name"

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val CONTROL_TIMEOUT_MS = 15_000
        const val DATA_TIMEOUT_MS = 30_000
        const val BUFFER_SIZE = 64 * 1024
        val AUDIO_EXTENSIONS = setOf("mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "wma", "aiff", "aif")
    }
}

/** Removes stale FTP downloads and bounds retained cache size without evicting fresh playback files. */
internal fun pruneFtpAudioCache(
    directory: File,
    nowMillis: Long = System.currentTimeMillis(),
    maxCacheBytes: Long = FTP_AUDIO_CACHE_MAX_BYTES
): Int {
    val initialFiles = directory.listFiles()?.filter(File::isFile) ?: return 0
    var removed = 0
    initialFiles.forEach { file ->
        val age = nowMillis - file.lastModified()
        val maxAge = if (file.extension.equals("part", ignoreCase = true)) {
            FTP_AUDIO_CACHE_PARTIAL_MAX_AGE_MS
        } else {
            FTP_AUDIO_CACHE_MAX_AGE_MS
        }
        if (age >= maxAge && file.delete()) removed++
    }

    val retainedAudio = directory.listFiles()
        ?.filter { it.isFile && !it.extension.equals("part", ignoreCase = true) }
        ?.sortedBy(File::lastModified)
        .orEmpty()
    var totalBytes = retainedAudio.sumOf(File::length)
    if (totalBytes > maxCacheBytes) {
        for (file in retainedAudio) {
            if (totalBytes <= maxCacheBytes) break
            if (nowMillis - file.lastModified() < FTP_AUDIO_CACHE_EVICTION_MIN_AGE_MS) continue
            val length = file.length()
            if (file.delete()) {
                totalBytes -= length
                removed++
            }
        }
    }
    return removed
}
