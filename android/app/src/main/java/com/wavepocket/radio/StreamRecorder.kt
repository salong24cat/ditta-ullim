package com.wavepocket.radio

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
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
    fun start(url: String, onStarted: (File) -> Unit, onError: (String) -> Unit, onFinished: (File?) -> Unit) {
        if (running) return
        running = true
        val activeRunId = ++runId
        outputFile = null
        thread(name = "WavePocketRecorder", isDaemon = true) {
            var localConnection: HttpURLConnection? = null
            var localFile: File? = null
            try {
                val streamUrl = runBlocking { resolveRadioPlaylistUrl(url) }
                if (!isActive(activeRunId)) return@thread
                val opened = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Icy-MetaData", "1")
                    setRequestProperty("User-Agent", "Dittawoollim/1.0 Android")
                }
                localConnection = opened
                synchronized(this) {
                    if (!isActive(activeRunId)) return@thread
                    connection = opened
                }
                opened.connect()
                if (!isActive(activeRunId)) return@thread
                val response = opened.responseCode
                if (response !in 200..299) throw IllegalStateException("스트림 응답 오류: HTTP $response")
                val format = recordingStreamFormat(opened.contentType, streamUrl)
                val metaint = opened.getHeaderField("icy-metaint")?.let {
                    it.toIntOrNull()?.takeIf { value -> value > 0 }
                        ?: throw IllegalArgumentException("ICY 메타데이터 간격이 올바르지 않습니다.")
                } ?: 0
                if (format.extension == "aac" && metaint in 1..6) {
                    throw IllegalArgumentException("ICY 메타데이터 간격이 너무 짧아 AAC 동기화 헤더를 안전하게 확인할 수 없습니다.")
                }
                val musicDir = appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: appContext.filesDir
                val dir = File(musicDir, "디따울림").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                val recordingFile = File.createTempFile("디따울림-$stamp-", ".${format.extension}", dir)
                localFile = recordingFile
                synchronized(this) {
                    if (!isActive(activeRunId)) return@thread
                    outputFile = recordingFile
                    onStarted(recordingFile)
                }
                opened.inputStream.use { input ->
                    FileOutputStream(recordingFile).use { output ->
                        val streamInput: java.io.InputStream = if (format.extension == "aac") {
                            val probe = ByteArray(7)
                            var count = 0
                            while (count < probe.size) {
                                val n = input.read(probe, count, probe.size - count)
                                if (n < 0) break
                                if (n > 0) count += n
                            }
                            if (count != probe.size || !isAdtsHeader(probe)) {
                                throw IllegalArgumentException("AAC 스트림에서 ADTS 프레임 동기화 헤더를 확인할 수 없습니다.")
                            }
                            PrefixInputStream(probe.copyOf(count), input)
                        } else input
                        copyIcyAudio(streamInput, { bytes, n -> if (isActive(activeRunId)) output.write(bytes, 0, n) }, metaint, active = { isActive(activeRunId) })
                    }
                }
            } catch (e: Exception) {
                if (isActive(activeRunId)) onError(e.message ?: "녹음을 시작하지 못했습니다.")
            } finally {
                localConnection?.disconnect()
                val readyFile = localFile?.takeIf { it.exists() && it.length() > 0L }
                if (readyFile == null) localFile?.delete()
                val current = synchronized(this) {
                    if (runId == activeRunId) {
                        running = false
                        connection = null
                        outputFile = readyFile
                        true
                    } else {
                        false
                    }
                }
                if (current) onFinished(readyFile)
            }
        }
    }

    @Synchronized fun stop() {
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

    private class PrefixInputStream(private val prefix: ByteArray, private val delegate: java.io.InputStream) : java.io.InputStream() {
        private var position = 0
        override fun read(): Int = if (position < prefix.size) prefix[position++].toInt() and 0xff else delegate.read()
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (position < prefix.size) {
                val count = minOf(length, prefix.size - position)
                prefix.copyInto(buffer, offset, position, position + count)
                position += count
                return count
            }
            return delegate.read(buffer, offset, length)
        }
        override fun close() = delegate.close()
    }
}
