package com.wavepocket.pocketcass

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 외부 음원 없이 합성하는 "넣는 소리"([InsertSoundSynth]) 단위 테스트. */
class InsertSoundSynthTest {

    private fun rms(pcm: ShortArray, fromMs: Int, toMs: Int): Double {
        val sr = InsertSoundSynth.SAMPLE_RATE
        val from = (fromMs * sr / 1000).coerceIn(0, pcm.size)
        val to = (toMs * sr / 1000).coerceIn(0, pcm.size)
        if (to <= from) return 0.0
        var sum = 0.0
        for (i in from until to) {
            val v = pcm[i].toDouble() / 32767.0
            sum += v * v
        }
        return kotlin.math.sqrt(sum / (to - from))
    }

    private fun peak(pcm: ShortArray): Int = pcm.maxOf { abs(it.toInt()) }

    @Test
    fun closingClip_lengthLevelAndDeterminism() {
        val offsets = intArrayOf(730, 790, 837)
        val pcm = InsertSoundSynth.closingClip(offsets)
        val expected = (offsets[2] + InsertSoundSynth.SEAL_TAIL_MS) * InsertSoundSynth.SAMPLE_RATE / 1000 + 1
        assertEquals(expected, pcm.size)
        assertEquals(44100, InsertSoundSynth.SAMPLE_RATE)

        val peak = peak(pcm)
        assertTrue("클리핑 없이 충분히 큰 레벨이어야 한다: $peak", peak in 19000..29500)
        // 같은 입력 → 같은 출력(결정적)
        val again = InsertSoundSynth.closingClip(offsets)
        assertArrayEquals(pcm, again)

        // 모터 윙(0~250ms) 구간에 에너지가 있고, 모터가 끝난 뒤 첫 클릭 전에는 정적이다
        assertTrue("모터 윙 에너지: ${rms(pcm, 20, 220)}", rms(pcm, 20, 220) > 0.01)
        assertTrue("클릭 사이 정적: ${rms(pcm, 300, 700)}", rms(pcm, 300, 700) < 1e-4)
        // 꼬리 끝은 무음으로 잦아든다
        assertTrue("끝부분 정적", rms(pcm, offsets[2] + InsertSoundSynth.SEAL_TAIL_MS - 10, offsets[2] + InsertSoundSynth.SEAL_TAIL_MS) < 0.01)
    }

    @Test
    fun clickTransients_landOnLatchAndSealOffsets() {
        for (mode in CassetteLoadMode.values()) {
            val offsets = CassetteLoadTimeline.clickOffsetsMs(mode)
            val pcm = InsertSoundSynth.closingClip(offsets)
            for ((k, at) in offsets.withIndex()) {
                val before = rms(pcm, (at - 25).coerceAtLeast(0), (at - 4).coerceAtLeast(0))
                val atClick = rms(pcm, at, at + 25)
                assertTrue("mode=$mode click#$k at=${at}ms: atClick=$atClick before=$before", atClick > 0.02 && atClick > before * 3)
            }
            // 마지막 "찰깍"이 가장 무겁다
            val latch2 = rms(pcm, offsets[1], offsets[1] + 30)
            val seal = rms(pcm, offsets[2], offsets[2] + 30)
            assertTrue("찰깍이 둘째 탁보다 무거워야 한다: seal=$seal latch2=$latch2", seal > latch2)
        }
    }
}
