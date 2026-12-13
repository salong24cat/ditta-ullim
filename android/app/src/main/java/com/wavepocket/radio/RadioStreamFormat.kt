package com.wavepocket.radio

import java.io.EOFException
import java.io.InputStream
import java.util.Locale

internal data class RecordingStreamFormat(val mimeType: String, val extension: String)
internal fun recordingFileMime(fileName: String): String =
    if (fileName.endsWith(".aac", ignoreCase = true)) "audio/aac" else "audio/mpeg"

/** Only formats whose container framing is safe to preserve byte-for-byte are accepted. */
internal fun recordingStreamFormat(contentType: String?, url: String): RecordingStreamFormat {
    val mime = contentType.orEmpty().substringBefore(';').trim().lowercase(Locale.ROOT)
    if (url.substringBefore('?').substringBefore('#').endsWith(".m3u8", ignoreCase = true) ||
        mime.contains("mpegurl") || mime == "application/vnd.apple.mpegurl") {
        throw IllegalArgumentException("HLS 녹음은 아직 지원하지 않습니다. 일반 MP3/AAC 라디오 스트림 URL을 사용하세요.")
    }
    return when (mime) {
        "audio/mpeg", "audio/mp3", "audio/x-mpeg" -> RecordingStreamFormat("audio/mpeg", "mp3")
        "audio/aac", "audio/aacp", "audio/x-aac", "audio/adts", "audio/vnd.dlna.adts" -> RecordingStreamFormat("audio/aac", "aac")
        else -> throw IllegalArgumentException("지원되는 스트림 형식(MP3 또는 ADTS AAC)을 확인할 수 없습니다. 현재 형식: ${mime.ifBlank { "미확인" }}")
    }
}

/** ADTS syncword, layer=0 and a plausible frame length. Rejects raw AAC and arbitrary sync-like data. */
internal fun isAdtsHeader(bytes: ByteArray): Boolean {
    if (bytes.size < 7) return false
    val b0 = bytes[0].toInt() and 0xff
    val b1 = bytes[1].toInt() and 0xff
    if (b0 != 0xff || (b1 and 0xf6) != 0xf0) return false
    val frameLength = ((bytes[3].toInt() and 0x03) shl 11) or
        ((bytes[4].toInt() and 0xff) shl 3) or ((bytes[5].toInt() and 0xe0) ushr 5)
    val headerLength = if ((b1 and 1) != 0) 7 else 9
    return frameLength >= headerLength
}

/** Copies audio bytes while consuming ICY metadata blocks; EOF inside a metadata block is malformed. */
internal fun copyIcyAudio(input: InputStream, writeAudio: (ByteArray, Int) -> Unit, metaint: Int, active: () -> Boolean = { true }) {
    require(metaint >= 0) { "Invalid icy-metaint" }
    val buffer = ByteArray(16 * 1024)
    if (metaint == 0) {
        while (active()) {
            val n = input.read(buffer)
            if (n < 0) return
            if (n > 0) writeAudio(buffer, n)
        }
        return
    }
    while (active()) {
        var remaining = metaint
        while (remaining > 0 && active()) {
            val n = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (n < 0) return // clean EOF at end of audio
            if (n == 0) continue
            writeAudio(buffer, n)
            remaining -= n
        }
        if (!active()) return
        val lengthByte = input.read()
        if (lengthByte < 0) return
        var metadataRemaining = lengthByte * 16
        while (metadataRemaining > 0 && active()) {
            val n = input.read(buffer, 0, minOf(buffer.size, metadataRemaining))
            if (n < 0) throw EOFException("ICY metadata block ended unexpectedly")
            if (n == 0) continue
            metadataRemaining -= n
        }
        if (!active()) return
    }
}

internal fun adtsProbeSize(bytes: ByteArray, count: Int): ByteArray {
    val result = ByteArray(7)
    bytes.copyInto(result, endIndex = minOf(count, result.size))
    return result
}
