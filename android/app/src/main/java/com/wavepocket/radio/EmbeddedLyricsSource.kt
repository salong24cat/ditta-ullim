package com.wavepocket.radio

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Reads only leading embedded metadata (never buffers or scans the audio payload).
 * Supports ID3v2.3/v2.4 USLT and FLAC Vorbis-comment LYRICS/SYNCEDLYRICS.
 * Returns the stored lyric text unchanged, including any timestamps, or null on absent/invalid data.
 */
internal object EmbeddedLyricsSource {
    const val MAX_METADATA_BYTES = 1_048_576
    const val MAX_TEXT_FRAME_BYTES = 262_144

    /** [extension] is optional; recognized signatures take precedence over it. */
    fun extract(input: InputStream, extension: String? = null): String? = runCatching {
        val reader = BoundedReader(input, MAX_METADATA_BYTES)
        val prefix = reader.readExactOrNull(4) ?: return null
        when {
            prefix.copyOfRange(0, 3).contentEquals(ID3_SIGNATURE) -> readId3(reader, prefix[3].toInt() and 0xff)
            prefix.contentEquals(FLAC_SIGNATURE) -> readFlac(reader)
            extension.equals("mp3", true) -> null // MP3 without an ID3 header is not searched/scanned.
            extension.equals("flac", true) -> null
            else -> null
        }
    }.getOrNull()?.takeIf(String::isNotBlank)

    private fun readId3(reader: BoundedReader, major: Int): String? {
        val rest = reader.readExactOrNull(6) ?: return null // revision, flags, tag size
        if (major !in 3..4) return null // v2.2 and unsupported revisions intentionally rejected
        val flags = rest[1].toInt() and 0xff
        if ((flags and 0x80) != 0) return null // tag-level unsynchronisation not decoded
        val tagSize = synchsafe(rest, 2) ?: return null
        if (tagSize > MAX_METADATA_BYTES - 10) return null
        var remaining = tagSize
        while (remaining >= 10) {
            val header = reader.readExactOrNull(10) ?: return null
            remaining -= 10
            if (header.all { it.toInt() == 0 }) return null // padding
            val id = header.copyOfRange(0, 4).toString(Charsets.ISO_8859_1)
            val frameSize = if (major == 4) synchsafe(header, 4) ?: -1 else uint32(header, 4)
            if (frameSize < 0 || frameSize > remaining || frameSize > MAX_TEXT_FRAME_BYTES) return null
            if (id == "USLT") {
                val formatFlags = header[9].toInt() and 0xff
                if (major == 3 && formatFlags and 0xe0 != 0) return null
                if (major == 4 && formatFlags and 0x4d != 0) return null
                val body = reader.readExactOrNull(frameSize) ?: return null
                return decodeUslt(body)
            }
            if (!reader.skipExact(frameSize)) return null
            remaining -= frameSize
        }
        return null
    }

    private fun decodeUslt(data: ByteArray): String? {
        if (data.size < 4) return null
        val encoding = data[0].toInt() and 0xff
        val charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16 // BOM required by decoder semantics
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> return null
        }
        val width = if (encoding == 1 || encoding == 2) 2 else 1
        val descriptorEnd = terminator(data, 4, width) ?: return null
        val textStart = descriptorEnd + width
        if (textStart > data.size) return null
        return strictDecode(charset, data, textStart, data.size - textStart)?.trim()?.takeIf(String::isNotBlank)
    }

    private fun readFlac(reader: BoundedReader): String? {
        var totalMetadata = 0
        while (true) {
            val header = reader.readExactOrNull(4) ?: return null
            val last = (header[0].toInt() and 0x80) != 0
            val type = header[0].toInt() and 0x7f
            val length = ((header[1].toInt() and 0xff) shl 16) or
                ((header[2].toInt() and 0xff) shl 8) or (header[3].toInt() and 0xff)
            totalMetadata += 4 + length
            if (totalMetadata > MAX_METADATA_BYTES || length > MAX_TEXT_FRAME_BYTES && type == 4) return null
            if (type == 4) {
                val block = reader.readExactOrNull(length) ?: return null
                return parseVorbisComments(block)
            }
            // The first STREAMINFO block must exist; encountering audio or an unsupported chain
            // boundary before comments means there is no safely discoverable leading comment.
            if (!reader.skipExact(length)) return null
            if (last) return null
        }
    }

    private fun parseVorbisComments(bytes: ByteArray): String? {
        var p = 0
        fun readLeLength(): Int? {
            if (p + 4 > bytes.size) return null
            val n = (bytes[p].toInt() and 0xff) or ((bytes[p + 1].toInt() and 0xff) shl 8) or
                ((bytes[p + 2].toInt() and 0xff) shl 16) or ((bytes[p + 3].toInt() and 0xff) shl 24)
            p += 4
            if (n < 0 || n > bytes.size - p) return null
            return n
        }
        val vendorLength = readLeLength() ?: return null
        if (strictDecode(Charsets.UTF_8, bytes, p, vendorLength) == null) return null
        p += vendorLength
        if (p + 4 > bytes.size) return null
        val count = (bytes[p].toInt() and 0xff) or ((bytes[p + 1].toInt() and 0xff) shl 8) or
            ((bytes[p + 2].toInt() and 0xff) shl 16) or ((bytes[p + 3].toInt() and 0xff) shl 24)
        p += 4
        if (count < 0 || count > (bytes.size - p) / 4) return null
        var lyrics: String? = null
        repeat(count) {
            val n = readLeLength() ?: return null
            val field = strictDecode(Charsets.UTF_8, bytes, p, n) ?: return null
            p += n
            val eq = field.indexOf('=')
            if (eq > 0 && field.substring(0, eq).equals("LYRICS", true) ||
                eq > 0 && field.substring(0, eq).equals("SYNCEDLYRICS", true)) {
                if (lyrics == null) lyrics = field.substring(eq + 1).takeIf(String::isNotBlank)
            }
        }
        if (p != bytes.size) return null
        return lyrics
    }

    private fun terminator(bytes: ByteArray, start: Int, width: Int): Int? {
        var i = start
        while (i + width <= bytes.size) {
            val found = if (width == 1) bytes[i].toInt() == 0 else bytes[i].toInt() == 0 && bytes[i + 1].toInt() == 0
            if (found) return i
            i += width
        }
        return null
    }

    private fun strictDecode(charset: Charset, bytes: ByteArray, offset: Int, length: Int): String? = try {
        charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, offset, length)).toString()
    } catch (_: CharacterCodingException) { null }

    private fun synchsafe(b: ByteArray, offset: Int): Int? {
        if (offset < 0 || offset + 4 > b.size) return null
        var value = 0
        for (i in offset until offset + 4) {
            val n = b[i].toInt() and 0xff
            if (n and 0x80 != 0) return null
            value = (value shl 7) or n
        }
        return value
    }

    private fun uint32(b: ByteArray, offset: Int): Int {
        val n = ((b[offset].toInt() and 0xff).toLong() shl 24) or
            ((b[offset + 1].toInt() and 0xff).toLong() shl 16) or
            ((b[offset + 2].toInt() and 0xff).toLong() shl 8) or (b[offset + 3].toInt() and 0xff).toLong()
        return if (n > Int.MAX_VALUE) -1 else n.toInt()
    }

    private class BoundedReader(private val input: InputStream, private val limit: Int) {
        private var consumed = 0
        fun readExactOrNull(size: Int): ByteArray? {
            if (size < 0 || size > limit - consumed) return null
            val result = ByteArray(size)
            var offset = 0
            while (offset < size) {
                val n = input.read(result, offset, size - offset)
                if (n < 0) return null
                if (n == 0) continue
                offset += n
                consumed += n
            }
            return result
        }
        fun skipExact(size: Int): Boolean {
            if (size < 0 || size > limit - consumed) return false
            val scratch = ByteArray(4096)
            var left = size
            while (left > 0) {
                val n = input.read(scratch, 0, minOf(left, scratch.size))
                if (n < 0) return false
                if (n == 0) continue
                left -= n
                consumed += n
            }
            return true
        }
    }

    private val ID3_SIGNATURE = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte())
    private val FLAC_SIGNATURE = byteArrayOf('f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte())
}
