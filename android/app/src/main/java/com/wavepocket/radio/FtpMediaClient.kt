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
import org.apache.commons.net.ftp.FTPReply
import org.apache.commons.net.ftp.FTPSClient

data class FtpEntry(val name: String, val path: String, val isDirectory: Boolean, val sizeBytes: Long)

data class FtpPrefetchProgress(val completedFiles: Int, val totalFiles: Int, val completedBytes: Long, val totalBytes: Long, val currentName: String)
data class FtpPrefetchResult(val files: List<File>, val totalBytes: Long)

internal const val FTP_AUDIO_CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L
internal const val FTP_AUDIO_CACHE_PARTIAL_MAX_AGE_MS = 60L * 60L * 1000L
internal const val FTP_AUDIO_CACHE_MAX_BYTES = 512L * 1024L * 1024L
internal const val FTP_PREFETCH_MAX_FILES = 100
internal const val FTP_PREFETCH_MAX_DIRECTORIES = 2_000
internal const val FTP_PREFETCH_MAX_BYTES = 1024L * 1024L * 1024L
internal const val FTP_PREFETCH_MAX_FILE_BYTES = 256L * 1024L * 1024L
private const val FTP_AUDIO_CACHE_EVICTION_MIN_AGE_MS = 60L * 60L * 1000L

class FtpMediaClient(context: Context) {
    private val cacheDirectory = File(context.applicationContext.cacheDir, "ftp-audio")
    private val musicDirectory = File(context.applicationContext.filesDir, "Music/FTP")

    init { pruneFtpAudioCache(cacheDirectory) }

    fun listDirectory(server: FtpServer, password: String, path: String): List<FtpEntry> = withClient(server, password) { client ->
        listAudioEntries(client, path)
    }

    /** Recursively downloads audio below exactly [folderPath] into durable app-private Music/FTP. */
    fun prefetchFolder(
        server: FtpServer,
        password: String,
        folderPath: String,
        isCancelled: () -> Boolean = { false },
        onProgress: (FtpPrefetchProgress) -> Unit = {}
    ): FtpPrefetchResult = withClient(server, password) { client ->
        val queue = ArrayDeque<String>()
        val visited = HashSet<String>()
        val candidates = ArrayList<FtpEntry>()
        queue.add(normalizeRemotePath(folderPath))
        while (queue.isNotEmpty()) {
            checkPrefetchCancellation(isCancelled)
            val directory = queue.removeFirst()
            val canonical = normalizeRemotePath(directory)
            if (!visited.add(canonical)) continue
            if (visited.size > FTP_PREFETCH_MAX_DIRECTORIES) throw IOException("폴더 수가 제한(${FTP_PREFETCH_MAX_DIRECTORIES})을 초과합니다.")
            for (entry in listAudioEntries(client, canonical)) {
                checkPrefetchCancellation(isCancelled)
                if (entry.isDirectory) {
                    if (visited.size + queue.size >= FTP_PREFETCH_MAX_DIRECTORIES) {
                        throw IOException("폴더 수가 제한(${FTP_PREFETCH_MAX_DIRECTORIES})을 초과합니다.")
                    }
                    queue.add(entry.path)
                } else {
                    if (entry.sizeBytes > FTP_PREFETCH_MAX_FILE_BYTES) throw IOException("파일이 개별 다운로드 제한(256 MiB)을 초과합니다: ${entry.name}")
                    candidates.add(entry)
                    if (candidates.size > FTP_PREFETCH_MAX_FILES) throw IOException("폴더 오디오가 최대 파일 수(${FTP_PREFETCH_MAX_FILES})를 초과합니다.")
                }
            }
        }
        val totalBytes = candidates.fold(0L) { sum, entry ->
            if (entry.sizeBytes < 0 || sum > FTP_PREFETCH_MAX_BYTES - entry.sizeBytes) throw IOException("폴더 다운로드 예상 크기가 1 GiB 제한을 초과합니다.")
            sum + entry.sizeBytes
        }
        if (!musicDirectory.exists() && !musicDirectory.mkdirs()) throw IOException("앱 음악 폴더를 만들 수 없습니다.")
        val downloaded = ArrayList<File>()
        var actualBytes = 0L
        try {
            candidates.forEachIndexed { index, entry ->
                checkPrefetchCancellation(isCancelled)
                val destination = uniquePrefetchDestination(entry.name)
                val partial = File(musicDirectory, ".${UUID.randomUUID()}.part")
                try {
                    var fileBytes = 0L
                    FileOutputStream(partial).use { output ->
                        val input = client.retrieveFileStream(entry.path)
                            ?: throw IOException("FTP 파일 다운로드를 시작할 수 없습니다 (${client.replyCode}).")
                        input.use { source ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                checkPrefetchCancellation(isCancelled)
                                val count = source.read(buffer)
                                if (count < 0) break
                                fileBytes += count
                                actualBytes += count
                                if (fileBytes > FTP_PREFETCH_MAX_FILE_BYTES || actualBytes > FTP_PREFETCH_MAX_BYTES) {
                                    throw IOException("실제 다운로드 데이터가 허용 크기를 초과했습니다.")
                                }
                                output.write(buffer, 0, count)
                                onProgress(FtpPrefetchProgress(index, candidates.size, actualBytes, totalBytes, entry.name))
                            }
                        }
                    }
                    if (!client.completePendingCommand()) throw IOException("FTP 파일 다운로드가 완료되지 않았습니다 (${client.replyCode}).")
                    checkPrefetchCancellation(isCancelled)
                    // Atomic same-filesystem move; destination is selected with CREATE_NEW semantics.
                    val finalFile = reserveUniqueName(entry.name)
                    if (!partial.renameTo(finalFile)) {
                        finalFile.delete()
                        throw IOException("다운로드 파일을 앱 음악 폴더에 저장할 수 없습니다.")
                    }
                    downloaded.add(finalFile)
                } finally {
                    partial.delete()
                }
            }
        } catch (error: Exception) {
            downloaded.forEach(File::delete)
            throw error
        }
        onProgress(FtpPrefetchProgress(downloaded.size, candidates.size, actualBytes, totalBytes, ""))
        FtpPrefetchResult(downloaded, actualBytes)
    }

    fun downloadToCache(server: FtpServer, password: String, remotePath: String): File = withClient(server, password) { client ->
        pruneFtpAudioCache(cacheDirectory)
        if (!client.changeWorkingDirectory("/")) throw IOException("FTP 서버 루트 폴더에 접근할 수 없습니다.")
        val digest = MessageDigest.getInstance("SHA-256").digest("${server.id}\n$remotePath".toByteArray(Charsets.UTF_8))
            .take(8).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        val extension = audioExtension(remotePath) ?: "audio"
        cacheDirectory.mkdirs()
        val temporary = File(cacheDirectory, "${UUID.randomUUID()}.part")
        val destination = File(cacheDirectory, "$digest-${UUID.randomUUID()}.$extension")
        try {
            FileOutputStream(temporary).use { output ->
                if (!client.retrieveFile(remotePath, output)) throw IOException("FTP 파일 다운로드 실패 (${client.replyCode}).")
            }
            if (!temporary.renameTo(destination)) throw IOException("다운로드 파일을 캐시에 저장하지 못했습니다.")
            destination
        } catch (error: Exception) { temporary.delete(); destination.delete(); throw error }
    }

    private fun listAudioEntries(client: FTPClient, path: String): List<FtpEntry> {
        if (!client.changeWorkingDirectory("/")) throw IOException("FTP 서버 루트 폴더에 접근할 수 없습니다.")
        val files = client.listFiles(path)
        if (files.isEmpty() && client.replyCode >= 400) throw IOException("폴더 목록을 가져오지 못했습니다 (${client.replyCode}).")
        return files.asSequence().filter { it.name.isNotBlank() && it.name != "." && it.name != ".." }
            .filter { it.isDirectory || (it.isFile && isAudioFile(it.name)) }
            .map { FtpEntry(it.name, childPath(path, it.name), it.isDirectory, it.size) }
            .sortedWith(compareBy<FtpEntry>({ !it.isDirectory }, { it.name.lowercase(Locale.ROOT) })).toList()
    }

    private fun uniquePrefetchDestination(name: String): File {
        val safe = safeAudioFilename(name) ?: throw IOException("안전하지 않은 오디오 파일명입니다.")
        var candidate = File(musicDirectory, safe)
        var suffix = 1
        while (candidate.exists()) {
            val stem = safe.substringBeforeLast('.', safe)
            val ext = safe.substringAfterLast('.', "")
            candidate = File(musicDirectory, "$stem ($suffix)${if (ext.isBlank()) "" else ".$ext"}")
            suffix++
        }
        return candidate
    }

    private fun reserveUniqueName(name: String): File {
        var candidate = uniquePrefetchDestination(name)
        var suffix = 1
        while (!candidate.createNewFile()) {
            val safe = safeAudioFilename(name) ?: throw IOException("안전하지 않은 오디오 파일명입니다.")
            val stem = safe.substringBeforeLast('.', safe); val ext = safe.substringAfterLast('.', "")
            candidate = File(musicDirectory, "$stem (${suffix++})${if (ext.isBlank()) "" else ".$ext"}")
        }
        return candidate
    }

    private fun isAudioFile(name: String): Boolean = audioExtension(name) != null
    fun mimeTypeForFile(file: File): String = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase(Locale.ROOT))
        ?: when (file.extension.lowercase(Locale.ROOT)) {
            "flac" -> "audio/flac"; "mp3" -> "audio/mpeg"; "m4a", "aac" -> "audio/mp4"
            "wav" -> "audio/wav"; "ogg", "opus" -> "audio/ogg"; else -> "application/octet-stream"
        }
    private fun childPath(parent: String, name: String): String = if (parent.isBlank() || parent == "/") "/$name" else "${parent.trimEnd('/')}/$name"

    private fun <T> withClient(server: FtpServer, password: String, block: (FTPClient) -> T): T {
        val client: FTPClient = if (server.useFtps) FTPSClient("TLS", server.port == 990) else FTPClient()
        client.setControlEncoding(server.filenameEncoding); client.setAutodetectUTF8(server.filenameEncoding.equals("UTF-8", ignoreCase = true))
        client.setConnectTimeout(CONNECT_TIMEOUT_MS); client.setDefaultTimeout(CONTROL_TIMEOUT_MS); client.setDataTimeout(DATA_TIMEOUT_MS)
        try {
            client.connect(server.host, server.port)
            if (!FTPReply.isPositiveCompletion(client.replyCode)) throw IOException("FTP 서버 연결이 거부되었습니다 (${client.replyCode}).")
            if (!client.login(server.username, password)) throw IOException("FTP 로그인에 실패했습니다 (${client.replyCode}).")
            if (client is FTPSClient) { client.execPBSZ(0); client.execPROT("P") }
            client.enterLocalPassiveMode(); client.setFileType(FTP.BINARY_FILE_TYPE); client.setBufferSize(BUFFER_SIZE)
            return block(client)
        } catch (error: Exception) {
            if (error is IOException) throw error
            throw IOException("FTP 서버에 연결하지 못했습니다: ${error.localizedMessage ?: "네트워크 오류"}", error)
        } finally {
            if (client.isConnected) { runCatching { client.logout() }; runCatching { client.disconnect() } }
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000; const val CONTROL_TIMEOUT_MS = 15_000; const val DATA_TIMEOUT_MS = 30_000; const val BUFFER_SIZE = 64 * 1024
    }
}

internal fun normalizeRemotePath(path: String): String {
    val stack = ArrayDeque<String>()
    path.split('/').forEach { part ->
        when (part) {
            "", "." -> Unit
            ".." -> if (stack.isNotEmpty()) stack.removeLast()
            else -> stack.addLast(part)
        }
    }
    return "/" + stack.joinToString("/")
}

internal fun checkPrefetchCancellation(isCancelled: () -> Boolean) { if (isCancelled()) throw IOException("다운로드가 취소되었습니다.") }

internal fun audioExtension(name: String): String? = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    .takeIf { it in setOf("mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "wma", "aiff", "aif") }

internal fun safeAudioFilename(name: String): String? {
    if (audioExtension(name) == null) return null
    val cleaned = name.substringAfterLast('/').substringAfterLast('\\').filter { it >= ' ' && it != '\u007f' }
        .replace(Regex("[^A-Za-z0-9가-힣._() -]"), "_").trim().trim('.').take(160)
    return cleaned.takeIf { it.isNotBlank() && it.substringBeforeLast('.', "").isNotBlank() }
}

/** Removes stale FTP playback downloads and bounds retained cache size. */
internal fun pruneFtpAudioCache(directory: File, nowMillis: Long = System.currentTimeMillis(), maxCacheBytes: Long = FTP_AUDIO_CACHE_MAX_BYTES): Int {
    val initialFiles = directory.listFiles()?.filter(File::isFile) ?: return 0
    var removed = 0
    initialFiles.forEach { file ->
        val age = nowMillis - file.lastModified()
        val maxAge = if (file.extension.equals("part", true)) FTP_AUDIO_CACHE_PARTIAL_MAX_AGE_MS else FTP_AUDIO_CACHE_MAX_AGE_MS
        if (age >= maxAge && file.delete()) removed++
    }
    val retainedAudio = directory.listFiles()?.filter { it.isFile && !it.extension.equals("part", true) }?.sortedBy(File::lastModified).orEmpty()
    var totalBytes = retainedAudio.sumOf(File::length)
    if (totalBytes > maxCacheBytes) for (file in retainedAudio) {
        if (totalBytes <= maxCacheBytes) break
        if (nowMillis - file.lastModified() < FTP_AUDIO_CACHE_EVICTION_MIN_AGE_MS) continue
        val length = file.length(); if (file.delete()) { totalBytes -= length; removed++ }
    }
    return removed
}
