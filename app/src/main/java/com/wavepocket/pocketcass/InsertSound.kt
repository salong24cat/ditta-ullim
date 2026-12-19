package com.wavepocket.pocketcass

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * 프론트 로딩 "넣는 소리" 합성: 모터가 빨아들이는 낮은 윙(~0.25초) + 두 번의 "탁" + 마지막 "찰깍".
 * 외부 음원 파일 없이 16bit PCM 44.1kHz 모노 버퍼를 메모리에서 직접 합성한다(순수 Kotlin, 단위 테스트 대상).
 */
internal object InsertSoundSynth {
    const val SAMPLE_RATE = 44100
    private const val TWO_PI = 6.2831855f

    /** 전체 스케일 기준이 되는 최대 진폭(0.90 = -0.9dBFS). */
    private const val PEAK_TARGET = 0.90f

    /**
     * "찰깍" 뒤 잔향 길이(ms).
     */
    const val SEAL_TAIL_MS = 180

    /**
     * 클립 하나로 합성된 PCM(ShortArray, 16bit mono 44.1kHz).
     * @param offsetsMs [첫 "탁", 둘째 "탁", 마지막 "찰깍"]의 클립 시작 기준 오프셋(ms). 모터 윙은 0ms부터 [motorMs] 동안.
     */
    fun closingClip(offsetsMs: IntArray, motorMs: Int = CassetteLoadTimeline.MOTOR_MS): ShortArray {
        require(offsetsMs.size == 3) { "offsetsMs must be [latch1, latch2, seal]" }
        require(offsetsMs.all { it >= 0 }) { "offsets must be non-negative" }
        val totalMs = offsetsMs[2] + SEAL_TAIL_MS
        val totalSamples = totalMs * SAMPLE_RATE / 1000 + 1
        val mix = FloatArray(totalSamples)
        addMotorWhirr(mix, durationMs = motorMs, gain = 1.0f)
        addLatch(mix, at = offsetsMs[0] * SAMPLE_RATE / 1000, gain = 0.62f, pitchHz = 1760f, seed = 0x1A2B3C4D)
        addLatch(mix, at = offsetsMs[1] * SAMPLE_RATE / 1000, gain = 0.74f, pitchHz = 1480f, seed = 0x5E6F7A81)
        addSeal(mix, at = offsetsMs[2] * SAMPLE_RATE / 1000, gain = 1.0f, seed = 0x2C3D4E5F)
        var peak = 0f
        for (v in mix) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val norm = if (peak > PEAK_TARGET) PEAK_TARGET / peak else 1f
        return ShortArray(totalSamples) { i ->
            (mix[i] * norm * 32767f).coerceIn(-32767f, 32767f).toInt().toShort()
        }
    }

    /** 모터가 테이프를 빨아들이는 낮은 허밍 + 바람소리(0.25초). */
    private fun addMotorWhirr(mix: FloatArray, durationMs: Int, gain: Float) {
        val n = durationMs * SAMPLE_RATE / 1000
        var noise = 0x13579BDF
        var lowpass = 0f
        val durSec = durationMs / 1000f
        for (i in 0 until n) {
            val idx = i
            if (idx >= mix.size) break
            val t = i / SAMPLE_RATE.toFloat()
            val attack = (t / 0.014f).coerceAtMost(1f)
            val release = ((durSec - t) / 0.040f).coerceIn(0f, 1f)
            val env = attack * release
            // 회전수가 올라가는 듯한 미세한 피치 상승 + 떨림
            val rise = 1f + 0.10f * (t / durSec)
            val wobble = 1f + 0.035f * sin(TWO_PI * 17f * t)
            val f = 52f * rise * wobble
            val hum = sin(TWO_PI * f * t) * 0.55f +
                sin(TWO_PI * f * 2f * t) * 0.24f +
                sin(TWO_PI * f * 3f * t) * 0.10f
            noise = noise * 1664525 + 1013904223
            val white = (noise ushr 8) / 8388608f - 1f
            lowpass += (white - lowpass) * 0.055f
            val whistle = sin(TWO_PI * (330f + 140f * (t / durSec)) * t) * 0.05f
            val s = (hum * 0.46f + lowpass * 1.5f + whistle) * env * 0.34f * gain
            mix[idx] += s
        }
    }

    /** 짧은 기계식 "탁" — 금속성 몸체 + 노이즈 타격. */
    private fun addLatch(mix: FloatArray, at: Int, gain: Float, pitchHz: Float, seed: Int) {
        val dur = (SAMPLE_RATE * 0.060f).toInt()
        var noise = seed
        for (i in 0 until dur) {
            val idx = at + i
            if (idx < 0 || idx >= mix.size) continue
            val t = i / SAMPLE_RATE.toFloat()
            val attack = (t / 0.0012f).coerceAtMost(1f)
            val env = exp(-t / 0.0075f) * attack
            val body = sin(TWO_PI * pitchHz * t) * 0.70f + sin(TWO_PI * pitchHz * 1.63f * t) * 0.22f
            val thock = sin(TWO_PI * 230f * t) * exp(-t / 0.018f) * 0.36f
            noise = noise * 1664525 + 1013904223
            val white = (noise ushr 8) / 8388608f - 1f
            val burst = white * exp(-t / 0.0022f) * 0.42f
            mix[idx] += ((body + thock) * env + burst * attack) * gain * 0.62f
        }
    }

    /** 마지막 무거운 "찰깍" — 날카로운 금속 클릭 + 중간 몸체 + 낮은 쿵. */
    private fun addSeal(mix: FloatArray, at: Int, gain: Float, seed: Int) {
        val dur = (SAMPLE_RATE * 0.170f).toInt()
        var noise = seed
        var phase = 0f
        for (i in 0 until dur) {
            val idx = at + i
            if (idx < 0 || idx >= mix.size) continue
            val t = i / SAMPLE_RATE.toFloat()
            val attack = (t / 0.0010f).coerceAtMost(1f)
            noise = noise * 1664525 + 1013904223
            val white = (noise ushr 8) / 8388608f - 1f
            // 날카로운 클릭(금속 래치)
            val click = sin(TWO_PI * 3300f * t) * exp(-t / 0.0035f) * 0.55f +
                white * exp(-t / 0.0018f) * 0.60f
            // 중간 몸체
            val mid = sin(TWO_PI * 880f * t) * exp(-t / 0.011f) * 0.55f
            // 낮은 쿵(주파수 하강)
            val f = 58f + 92f * exp(-t / 0.030f)
            phase += TWO_PI * f / SAMPLE_RATE
            val thump = sin(phase) * exp(-t / 0.050f) * 0.80f
            val env = attack
            mix[idx] += (click + mid + thump * 0.7f) * env * gain * 0.66f
        }
    }
}

/**
 * [InsertSoundSynth]가 합성한 PCM을 AudioTrack(정적 모드)으로 재생한다.
 * - STREAM_MUSIC 상당(AudioAttributes.USAGE_MEDIA / CONTENT_TYPE_SONIFICATION)으로만 재생하고 오디오 포커스를 요청하지 않는다.
 * - 무음/진동 모드에서는 아예 재생하지 않아 소리가 새지 않는다.
 * - 권한 필요 없음(앱 권한 없는 데모 상태 유지).
 */
internal class InsertSoundPlayer(context: Context) {
    private val appContext = context.applicationContext
    private var track: AudioTrack? = null
    private val clips = HashMap<CassetteLoadMode, ShortArray>()

    fun play(mode: CassetteLoadMode) {
        val audioManager = runCatching {
            appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()
        if (audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            // 무음·진동 모드에서는 소리를 내지 않는다(애니메이션은 그대로).
            return
        }
        val pcm = clips.getOrPut(mode) {
            InsertSoundSynth.closingClip(CassetteLoadTimeline.clickOffsetsMs(mode))
        }
        stop()
        val built = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(InsertSoundSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return
        val written = runCatching { built.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING) }.getOrDefault(-1)
        if (written <= 0) {
            runCatching { built.release() }
            return
        }
        runCatching {
            built.setVolume(0.9f)
            built.play()
        }
        track = built
    }

    /** 재생 중인 소리를 즉시 멈추고 자원을 돌려준다(스킵·백그라운드 전환·화면 해제). */
    fun stop() {
        val t = track ?: return
        track = null
        runCatching { if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop() }
        runCatching { t.release() }
    }

    fun release() = stop()
}
