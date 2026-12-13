package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPipelineDiagnosticsTest {
    @Test
    fun fileMetadataIsLabeledSeparatelyFromMedia3Input() {
        val label = AudioPipelineDiagnostics.formatAudioFormatLabel(
            mimeType = "audio/flac",
            fileSampleRateHz = 96_000,
            fileBitDepth = 24,
            input = AudioPipelineDiagnostics.InputFormat(
                mimeType = "audio/flac",
                sampleRateHz = 48_000,
                channelCount = 2,
                bitrate = 1_411_200
            )
        )

        assertTrue(label.contains("FLAC"))
        assertTrue(label.contains("파일: 96.0 kHz / 24bit"))
        assertTrue(label.contains("Media3 입력: 48.0 kHz / 2채널"))
        assertTrue(label.contains("명시된 비트레이트 1411 kbps"))
        assertFalse(label.contains("16bit 소스"))
        assertFalse(label.contains("실측"))
    }

    @Test
    fun unknownValuesAreNotInferredOrInvented() {
        val label = AudioPipelineDiagnostics.formatAudioFormatLabel(
            mimeType = null,
            fileSampleRateHz = null,
            fileBitDepth = null,
            input = AudioPipelineDiagnostics.InputFormat()
        )

        assertEquals("형식 확인 중", label)
        assertFalse(label.contains("kbps"))
        assertFalse(label.contains("bit"))
    }

    @Test
    fun zeroAndNegativeFileMetadataAreOmitted() {
        val label = AudioPipelineDiagnostics.formatAudioFormatLabel(
            mimeType = "audio/flac",
            fileSampleRateHz = 0,
            fileBitDepth = -1,
            input = AudioPipelineDiagnostics.InputFormat()
        )
        assertEquals("FLAC", label)
    }
}
