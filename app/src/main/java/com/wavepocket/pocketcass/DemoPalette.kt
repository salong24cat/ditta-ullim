package com.wavepocket.pocketcass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.sin

/**
 * PocketCass 독립 데모의 강조색. 디따울림 'CLEAN' 테마와 같은 색(민트/라벤더)을 씁니다.
 * CassetteDeckView.kt가 이 이름 그대로 참조합니다.
 */
internal val Accent: Color = Color(0xFF2FE3B4)
internal val SecondaryAccent: Color = Color(0xFFA98BFF)

/**
 * 실제 오디오(PCM)가 없는 데모용 리듬 레벨(0..1).
 * 재생 중일 때만 96 BPM의 부드러운 비트 펄스를 만들어 데크 릴·테이프·눈송이 반응에 씁니다.
 * 정지하면 0으로 가라앉고 프레임 루프를 빠져나갑니다.
 */
@Composable
internal fun rememberDemoRhythm(isPlaying: Boolean): () -> Float {
    val level = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        var smoothed = if (isPlaying) 0.30f else 0f
        var phase = 0f
        var last = withFrameNanos { it }
        while (true) {
            var finished = false
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                last = now
                if (!isPlaying) {
                    smoothed *= (1f - dt * 6f).coerceAtLeast(0f)
                    if (smoothed < 0.004f) {
                        smoothed = 0f
                        finished = true
                    }
                    level.floatValue = smoothed
                } else {
                    phase += dt * (96f / 60f)
                    val wave = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())
                    val beat = wave * wave
                    val target = 0.16f + 0.44f * beat
                    smoothed += (target - smoothed) * (if (target > smoothed) 0.30f else 0.10f)
                    level.floatValue = smoothed.coerceIn(0f, 1f)
                }
            }
            if (finished) break
        }
    }
    val read: () -> Float = remember { { level.floatValue } }
    return read
}
