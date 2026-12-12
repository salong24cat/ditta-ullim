package com.wavepocket.radio

import android.content.Context
import android.net.Uri
import java.io.InputStream

/** Original FLAC source properties, read from STREAMINFO rather than decoded PCM output. */
data class FlacStreamInfo(val sampleRateHz: Int, val bitsPerSample: Int)

fun readFlacStreamInfo(context: Context, uri: Uri): FlacStreamInfo? = runCatching {
    context.contentResolver.openInputStream(uri)?.use(::parseFlacStreamInfo)
}.getOrNull()

internal fun parseFlacStreamInfo(input: InputStream): FlacStreamInfo? {
    var signature = readExactly(input, 3) ?: return null
    if (signature.contentEquals(ID3_SIGNATURE)) {
        val id3Tail = readExactly(input, 7) ?: return null
        val sizeBytes = id3Tail.copyOfRange(3, 7)
        if (sizeBytes.any { (it.toInt() and 0x80) != 0 }) return null
        val id3Size = ((sizeBytes[0].toInt() and 0x7F) shl 21) or
            ((sizeBytes[1].toInt() and 0x7F) shl 14) or
            ((sizeBytes[2].toInt() and 0x7F) shl 7) or
            (sizeBytes[3].toInt() and 0x7F)
        if (!skipExactly(input, id3Size.toLong())) return null
        signature = readExactly(input, 4) ?: return null
    } else {
        signature += readExactly(input, 1) ?: return null
    }
    if (!signature.contentEquals(FLAC_SIGNATURE)) return null

    val header = readExactly(input, 4) ?: return null
    val blockType = header[0].toInt() and 0x7F
    val blockLength = ((header[1].toInt() and 0xFF) shl 16) or
        ((header[2].toInt() and 0xFF) shl 8) or
        (header[3].toInt() and 0xFF)
    if (blockType != STREAMINFO_BLOCK_TYPE || blockLength != STREAMINFO_LENGTH) return null

    val streamInfo = readExactly(input, STREAMINFO_LENGTH) ?: return null
    var packedAudioProperties = 0L
    for (index in PACKED_PROPERTIES_OFFSET until PACKED_PROPERTIES_OFFSET + PACKED_PROPERTIES_LENGTH) {
        packedAudioProperties = (packedAudioProperties shl 8) or (streamInfo[index].toLong() and 0xFFL)
    }
    val sampleRateHz = ((packedAudioProperties ushr 44) and SAMPLE_RATE_MASK).toInt()
    val bitsPerSample = (((packedAudioProperties ushr 36) and BITS_PER_SAMPLE_MASK).toInt()) + 1
    if (sampleRateHz <= 0 || bitsPerSample !in MIN_BITS_PER_SAMPLE..MAX_BITS_PER_SAMPLE) return null
    return FlacStreamInfo(sampleRateHz, bitsPerSample)
}

private fun readExactly(input: InputStream, count: Int): ByteArray? {
    val bytes = ByteArray(count)
    var offset = 0
    while (offset < count) {
        val read = input.read(bytes, offset, count - offset)
        if (read < 0) return null
        if (read == 0) continue
        offset += read
    }
    return bytes
}

private fun skipExactly(input: InputStream, count: Long): Boolean {
    var remaining = count
    while (remaining > 0L) {
        val skipped = input.skip(remaining)
        if (skipped > 0L) {
            remaining -= skipped
        } else {
            if (input.read() < 0) return false
            remaining--
        }
    }
    return true
}

private val FLAC_SIGNATURE = byteArrayOf(0x66, 0x4C, 0x61, 0x43)
private val ID3_SIGNATURE = byteArrayOf(0x49, 0x44, 0x33)
private const val STREAMINFO_BLOCK_TYPE = 0
private const val STREAMINFO_LENGTH = 34
private const val PACKED_PROPERTIES_OFFSET = 10
private const val PACKED_PROPERTIES_LENGTH = 8
private const val SAMPLE_RATE_MASK = 0xFFFFFL
private const val BITS_PER_SAMPLE_MASK = 0x1FL
private const val MIN_BITS_PER_SAMPLE = 4
private const val MAX_BITS_PER_SAMPLE = 32
