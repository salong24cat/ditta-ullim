package com.wavepocket.radio

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class StreamRecorder(context: Context) {
    private val appContext = context.applicationContext
    @Volatile private var running = false
    @Volatile private var runId = 0L
    @Volatile private var connection: HttpURLConnection? = null
    @Volatile var outputFile: File? = null
        private set

    @Synchronized
    fun start(
        url: String,
        onStarted: (File) -> Unit,
        onError: (String) -> Unit,
        onFinished: (File?) -> Unit
    ) {
        if (running) return
        running = true
        val activeRunId = ++runId
        outputFile = null
        thread(name = "WavePocketRecorder", isDaemon = true) {
            var localConnection: HttpURLConnection? = null
            var localFile: File? = null
            try {
                val openedConnection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Icy-MetaData", "1")
                    setRequestProperty("User-Agent", "Dittawoollim/1.0 Android")
                }
                localConnection = openedConnection
                synchronized(this) {
                    if (!isActive(activeRunId)) return@thread
                    connection = openedConnection
                }
                openedConnection.connect()
                if (!isActive(activeRunId)) return@thread
                val response = openedConnection.responseCode
                if (response !in 200..299) throw IllegalStateException("스트림 응답 오류: HTTP $response")

                val type = openedConnection.contentType.orEmpty().lowercase(Locale.ROOT)
                if (url.substringBefore('?').endsWith(".m3u8", ignoreCase = true) ||
                    type.contains("mpegurl") || type.contains("vnd.apple.mpegurl")) {
                    throw IllegalArgumentException("HLS 녹음은 아직 지원하지 않습니다. MP3 Icecast/Shoutcast URL을 사용하세요.")
                }
                if (!type.contains("audio/mpeg") && !type.contains("audio/mp3")) {
                    throw IllegalArgumentException("MP3(audio/mpeg)로 확인된 스트림만 녹음할 수 있습니다. 현재 형식: ${type.ifBlank { "미확인" }}")
                }
                if (!isActive(activeRunId)) return@thread

                val musicDir = appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: appContext.filesDir
                val dir = File(musicDir, "디따울림").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                val recordingFile = File.createTempFile("디따울림-$stamp-", ".mp3", dir)
                localFile = recordingFile
                synchronized(this) {
                    if (!isActive(activeRunId)) return@thread
                    outputFile = recordingFile
                    onStarted(recordingFile)
                }

                val metaint = openedConnection.getHeaderField("icy-metaint")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                openedConnection.inputStream.use { input ->
                    FileOutputStream(recordingFile).use { output ->
                        if (metaint == 0) {
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (isActive(activeRunId)) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                            }
                        } else {
                            val buffer = ByteArray(16 * 1024)
                            while (isActive(activeRunId)) {
                                var audioRemaining = metaint
                                while (audioRemaining > 0 && isActive(activeRunId)) {
                                    val count = input.read(buffer, 0, minOf(buffer.size, audioRemaining))
                                    if (count < 0) return@thread
                                    output.write(buffer, 0, count)
                                    audioRemaining -= count
                                }
                                if (!isActive(activeRunId)) break
                                val lengthByte = input.read()
                                if (lengthByte < 0) break
                                var metadataRemaining = lengthByte * 16
                                while (metadataRemaining > 0 && isActive(activeRunId)) {
                                    val skipped = input.skip(metadataRemaining.toLong()).toInt()
                                    if (skipped > 0) {
                                        metadataRemaining -= skipped
                                    } else {
                                        if (input.read() < 0) break
                                        metadataRemaining--
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive(activeRunId)) onError(e.message ?: "녹음을 시작하지 못했습니다.")
            } finally {
                localConnection?.disconnect()
                val readyFile = localFile?.takeIf { it.exists() && it.length() > 0L }
                if (readyFile == null) localFile?.delete()
                val isCurrentRun = synchronized(this) {
                    if (runId != activeRunId) {
                        false
                    } else {
                        running = false
                        connection = null
                        outputFile = readyFile
                        true
                    }
                }
                if (isCurrentRun) onFinished(readyFile)
            }
        }
    }

    @Synchronized
    fun stop() {
        running = false
        connection?.disconnect()
        connection = null
    }

    private fun isActive(id: Long): Boolean = running && runId == id

    suspend fun copyTo(destination: android.net.Uri, context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        if (running) return@withContext Result.failure<Unit>(IllegalStateException("녹음이 끝난 뒤 파일을 저장할 수 있습니다."))
        val source = outputFile?.takeIf { it.isFile && it.length() > 0L }
            ?: return@withContext Result.failure<Unit>(IllegalStateException("완료된 녹음 파일이 없습니다."))
        runCatching {
            context.contentResolver.openOutputStream(destination, "w")?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
                Unit
            } ?: error("저장 위치를 열 수 없습니다.")
        }
    }
}
