package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioMimeTypeTest {
    @Test
    fun mapsCommonTelegramAudioExtensionsToCastMimeTypes() {
        assertEquals("audio/mpeg", audioMimeTypeForFileName("song.mp3"))
        assertEquals("audio/flac", audioMimeTypeForFileName("song.FLAC"))
        assertEquals("audio/mp4", audioMimeTypeForFileName("song.m4a"))
        assertEquals("audio/ogg", audioMimeTypeForFileName("song.opus"))
        assertEquals("audio/wav", audioMimeTypeForFileName("song.wav"))
    }

    @Test
    fun doesNotGuessForUnknownExtensions() {
        assertNull(audioMimeTypeForFileName("song.unknown"))
        assertNull(audioMimeTypeForFileName("song"))
    }

    @Test
    fun prefersTelegramSourceMimeOverFilenameExtension() {
        assertEquals("audio/mpeg", preferredAudioMimeType("audio/mpeg", "song.flac"))
        assertEquals("audio/flac", preferredAudioMimeType("application/octet-stream", "song.flac"))
        assertEquals("audio/ogg", preferredAudioMimeType(null, "song.opus"))
    }

    @Test
    fun specifiesOpusCodecForTelegramOpusFiles() {
        assertEquals("audio/ogg; codecs=\"opus\"", castAudioContentType("audio/ogg", "song.opus"))
        assertEquals("audio/ogg; codecs=\"opus\"", castAudioContentType("audio/opus", "track.audio"))
    }

    @Test
    fun detectsOggCodecFromContainerHeader() {
        val opusHeader = "OggS".toByteArray() + byteArrayOf(0, 2, 3) + "OpusHead".toByteArray()
        val vorbisHeader = "OggS".toByteArray() + byteArrayOf(0, 2, 3) + byteArrayOf(1) + "vorbis".toByteArray()

        assertEquals("audio/ogg; codecs=\"opus\"", castAudioContentType("audio/ogg", "track.ogg", opusHeader))
        assertEquals("audio/ogg; codecs=\"vorbis\"", castAudioContentType("application/octet-stream", "track.bin", vorbisHeader))
    }

    @Test
    fun leavesOtherAudioTypesUntouched() {
        assertEquals("audio/mpeg", castAudioContentType("audio/mpeg", "song.mp3"))
        assertEquals("audio/ogg", castAudioContentType("audio/ogg", "song.ogg"))
    }

    @Test
    fun normalizesFlacAliasesAndContainerHeaderForCast() {
        assertEquals("audio/flac", castAudioContentType("audio/x-flac", "track.flac"))
        assertEquals("audio/flac", castAudioContentType("application/x-flac", "track.bin"))
        assertEquals("audio/flac", castAudioContentType("application/octet-stream", "track.bin", "fLaC".toByteArray()))
    }
}
