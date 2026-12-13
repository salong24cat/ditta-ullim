package com.wavepocket.radio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Log
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

internal data class AudioPipelineSnapshot(
    val hasMedia: Boolean,
    val title: String,
    val source: String,
    val format: String,
    val decoder: String,
    val resampling: String,
    val transport: String,
    val outputCandidates: String,
    val systemOutput: String,
    val buffer: String,
    val equalizer: String,
    val directOutput: String
)

/** Captures the input format and decoder reported by Media3; these are not output-device measurements. */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
internal object AudioPipelineDiagnostics {
    internal data class InputFormat(
        val mimeType: String? = null,
        val sampleRateHz: Int = 0,
        val channelCount: Int = 0,
        val bitrate: Int = 0
    )

    @Volatile private var inputFormat = InputFormat()
    @Volatile private var decoderName: String? = null
    private val snapshotFailureLogged = AtomicBoolean(false)

    fun onAudioInputFormatChanged(format: Format) {
        inputFormat = InputFormat(
            mimeType = format.sampleMimeType,
            sampleRateHz = format.sampleRate,
            channelCount = format.channelCount,
            bitrate = format.bitrate
        )
        decoderName = null
    }

    fun onAudioDecoderInitialized(name: String) {
        decoderName = name.takeIf(String::isNotBlank)
    }

    fun reset() {
        inputFormat = InputFormat()
        decoderName = null
        snapshotFailureLogged.set(false)
    }

    fun emptySnapshot() = AudioPipelineSnapshot(
        hasMedia = false,
        title = "재생 정보를 불러오는 중",
        source = "—",
        format = "—",
        decoder = "—",
        resampling = "—",
        transport = "—",
        outputCandidates = "—",
        systemOutput = "—",
        buffer = "—",
        equalizer = "—",
        directOutput = "—"
    )

    fun snapshot(context: Context, player: Player, track: LocalTrack?): AudioPipelineSnapshot = try {
        captureSnapshot(context, player, track).also { snapshotFailureLogged.set(false) }
    } catch (failure: Exception) {
        if (snapshotFailureLogged.compareAndSet(false, true)) {
            Log.w("AudioPipelineDiagnostics", "오디오 경로 상태를 읽지 못했습니다.", failure)
        }
        emptySnapshot().copy(
            title = "진단 정보를 일시적으로 불러오지 못했습니다",
            source = "확인 불가",
            format = "확인 불가",
            decoder = "확인 불가",
            resampling = "확인 불가",
            transport = "확인 불가",
            outputCandidates = "확인 불가",
            systemOutput = "확인 불가",
            buffer = "확인 불가",
            equalizer = "확인 불가",
            directOutput = "재생은 계속되며 상세 표시만 생략했습니다."
        )
    }

    private fun captureSnapshot(context: Context, player: Player, track: LocalTrack?): AudioPipelineSnapshot {
        val item = runCatching { player.currentMediaItem }.getOrNull()
        val title = item?.mediaMetadata?.title?.toString()?.takeIf(String::isNotBlank)
            ?: track?.title.orEmpty()
        val uri = item?.localConfiguration?.uri ?: track?.uri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val source = when (uri?.scheme?.lowercase(Locale.ROOT)) {
            "content", "file" -> "기기 로컬 파일"
            "http", "https" -> "인터넷 스트림"
            "ftp" -> "FTP/FTPS 파일"
            else -> if (item == null) "재생 중인 항목 없음" else "미디어 항목"
        }
        val measured = inputFormat
        val mime = measured.mimeType
            ?: uri?.lastPathSegment?.let(::audioMimeTypeForFileName)
            ?: track?.mimeType
        val format = formatAudioFormatLabel(mime, track?.sampleRateHz, track?.bitsPerSample, measured)
        // A file tag is not evidence of the format currently being consumed by the decoder.
        val sampleRate = measured.sampleRateHz.takeIf { it > 0 } ?: 0

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val outputRate = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 0
        val framesPerBuffer = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 0
        val remote = runCatching { player.deviceInfo.playbackType == androidx.media3.common.DeviceInfo.PLAYBACK_TYPE_REMOTE }.getOrDefault(false)
        val transport = if (remote) "Cast 원격 재생" else "ExoPlayer → Android AudioTrack"
        val connectedOutputs = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.filter(AudioDeviceInfo::isSink)
                ?.map { deviceLabel(it.type) }
                ?.distinct()
                .orEmpty()
        }.getOrDefault(emptyList())
        val outputCandidates = if (remote) {
            "Cast 수신기"
        } else if (connectedOutputs.isEmpty()) {
            "Android 시스템 라우팅"
        } else {
            connectedOutputs.joinToString(" · ")
        }
        val systemOutput = when {
            remote -> "출력 샘플 형식은 Cast 수신기가 결정"
            outputRate > 0 -> "시스템 기본 ${formatSampleRate(outputRate)} · 실제 경로별 값은 Android가 관리"
            else -> "출력 샘플레이트는 시스템이 관리"
        }
        val resampling = when {
            remote -> "Cast 수신기에서 처리"
            sampleRate > 0 && outputRate > 0 && sampleRate == outputRate -> "입력·시스템 기준 모두 ${formatSampleRate(sampleRate)}"
            sampleRate > 0 && outputRate > 0 -> "${formatSampleRate(sampleRate)} → 시스템 기준 ${formatSampleRate(outputRate)} (필요 시 변환)"
            sampleRate > 0 -> "입력 ${formatSampleRate(sampleRate)} → 출력 변환은 Android가 관리"
            else -> "재생 후 실제 입력 형식을 측정합니다"
        }
        val mediaBufferedMs = runCatching {
            val position = player.currentPosition
            val buffered = player.bufferedPosition
            (buffered - position).coerceAtLeast(0L)
        }.getOrDefault(0L)
        val buffer = buildString {
            if (framesPerBuffer > 0 && outputRate > 0) {
                val quantumMs = (framesPerBuffer * 1000L / outputRate).coerceAtLeast(1L)
                append("시스템 출력 단위 $framesPerBuffer frames · 약 ${quantumMs}ms")
            } else {
                append("시스템 출력 버퍼 크기는 공개 API에서 확인할 수 없음")
            }
            append("\n미디어 버퍼 ${mediaBufferedMs}ms")
        }
        val equalizer = when {
            remote -> "${AudioEqualizerManager.currentPreset.label} 설정 · Cast 수신기에는 적용되지 않음"
            AudioEqualizerManager.isEnabled && AudioEqualizerManager.isSupported -> "${AudioEqualizerManager.currentPreset.label} 적용 중 · ${AudioEqualizerManager.currentDeviceBands} bands"
            AudioEqualizerManager.isEnabled -> "${AudioEqualizerManager.currentPreset.label} 저장됨 · 현재 출력 효과 미연결"
            else -> "꺼짐 · ${AudioEqualizerManager.currentPreset.label} 설정 저장됨"
        }
        val decoder = when {
            remote -> "Cast 수신기에서 디코딩"
            item == null -> "—"
            decoderName != null -> decoderName!!
            else -> "재생 시작 후 확인"
        }
        return AudioPipelineSnapshot(
            hasMedia = item != null,
            title = title.ifBlank { "제목 없음" },
            source = source,
            format = format,
            decoder = decoder,
            resampling = resampling,
            transport = transport,
            outputCandidates = outputCandidates,
            systemOutput = systemOutput,
            buffer = buffer,
            equalizer = equalizer,
            directOutput = if (remote) {
                "Bit-perfect 상태는 Cast 수신기에서 결정됩니다."
            } else {
                "직접/bit-perfect 출력은 사용하지 않습니다. ExoPlayer가 AudioTrack과 Android 시스템 믹서를 통과합니다."
            }
        )
    }

    private fun formatSampleRate(sampleRateHz: Int): String =
        if (sampleRateHz >= 1000) String.format(Locale.US, "%.1f kHz", sampleRateHz / 1000f) else "$sampleRateHz Hz"

    internal fun formatAudioFormatLabel(
        mimeType: String?,
        fileSampleRateHz: Int?,
        fileBitDepth: Int?,
        input: InputFormat
    ): String = buildList {
        add(mimeType?.substringAfter('/')?.substringBefore(';')?.uppercase(Locale.ROOT) ?: "형식 확인 중")
        val fileDetails = buildList {
            fileSampleRateHz?.takeIf { it > 0 }?.let { add(formatSampleRate(it)) }
            fileBitDepth?.takeIf { it in 1..64 }?.let { add("${it}bit") }
        }
        if (fileDetails.isNotEmpty()) add("파일: ${fileDetails.joinToString(" / ")}")
        val inputDetails = buildList {
            input.sampleRateHz.takeIf { it > 0 }?.let { add(formatSampleRate(it)) }
            input.channelCount.takeIf { it > 0 }?.let { add(if (it == 1) "모노" else "${it}채널") }
        }
        if (inputDetails.isNotEmpty()) add("Media3 입력: ${inputDetails.joinToString(" / ")}")
        // Format.bitrate is stream/container metadata; it is not a live bitrate measurement.
        if (input.bitrate > 0) add("명시된 비트레이트 ${input.bitrate / 1000} kbps")
    }.joinToString(" · ")

    private fun deviceLabel(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> "내장 스피커"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "수화부"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth 통화 오디오"
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLE_BROADCAST -> "Bluetooth LE 오디오"
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "유선 이어폰"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB 오디오"
        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC -> "HDMI 오디오"
        AudioDeviceInfo.TYPE_LINE_ANALOG, AudioDeviceInfo.TYPE_LINE_DIGITAL, AudioDeviceInfo.TYPE_AUX_LINE -> "라인 출력"
        AudioDeviceInfo.TYPE_DOCK, AudioDeviceInfo.TYPE_DOCK_ANALOG -> "도킹 출력"
        else -> "기타 오디오 출력"
    }
}
