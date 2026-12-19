package com.wavepocket.radio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * 실시간 PCM 레벨 파형. 음악 파형은 재생 화면의 주인공이므로
 * 낮은 높이의 얇은 막대로 두고, 표시할 수 없을 때만 한 줄 안내를 붙인다.
 */
@Composable
internal fun LiveAudioWaveform(
    isPlaying: Boolean,
    isCasting: Boolean,
    visualPolicy: BatterySaverVisualPolicy
) {
    var bars by remember { mutableStateOf(FloatArray(28)) }
    var available by remember { mutableStateOf(false) }
    val refreshHz = visualPolicy.waveformRefreshHz
    DisposableEffect(isPlaying, isCasting, visualPolicy.captureWaveform) {
        ListeningAudioSettings.captureWaveform = isPlaying && !isCasting && visualPolicy.captureWaveform
        onDispose { ListeningAudioSettings.captureWaveform = false }
    }
    LaunchedEffect(isPlaying, isCasting, refreshHz) {
        while (true) {
            val fresh = isPlaying && isPcmFresh(System.nanoTime(), ListeningAudioSettings.lastPcmBufferNanos)
            available = ListeningAudioSettings.pcmOptIn && ListeningAudioSettings.pcmAvailable && fresh && ListeningAudioSettings.audioSessionId > 0 && !isCasting
            bars = if (isPlaying && available) ListeningAudioSettings.levels.copyOf() else FloatArray(28)
            delay(1_000L / refreshHz)
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 5.dp)) {
        val barColor = SecondaryAccent
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val gap = 2.5.dp.toPx()
            val width = ((size.width - gap * (bars.size - 1)) / bars.size).coerceAtLeast(1f)
            bars.forEachIndexed { i, level ->
                val height = size.height * (0.10f + level.coerceIn(0f, 1f) * 0.90f)
                val alpha = if (available) 0.85f else 0.35f
                drawRoundRect(
                    barColor.copy(alpha = alpha),
                    Offset(i * (width + gap), (size.height - height) / 2),
                    Size(width, height),
                    CornerRadius(width / 2)
                )
            }
        }
        if (!available) {
            Text(
                when {
                    isCasting -> "Cast 수신기에서는 파형을 표시할 수 없습니다"
                    !ListeningAudioSettings.pcmOptIn -> "실험적 PCM 오디오 처리를 켜면 지원되는 로컬 재생에서 파형을 표시합니다"
                    ListeningAudioSettings.audioSessionId == 0 -> "실시간 파형은 로컬 재생을 시작하면 나타납니다"
                    else -> "현재 출력 형식은 실시간 파형을 지원하지 않습니다"
                },
                color = Muted.copy(alpha = 0.75f),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 소리 조절(음량 평준화·모노·좌우 밸런스) 시트. 설정 저장 로직은 그대로 둔다. */
@Composable
internal fun ListeningAudioDialog(isCasting: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var pcmOptIn by remember { mutableStateOf(ListeningAudioSettings.pcmOptIn) }
    var normalized by remember { mutableStateOf(ListeningAudioSettings.normalize) }
    var mono by remember { mutableStateOf(ListeningAudioSettings.mono) }
    var balance by remember { mutableFloatStateOf(ListeningAudioSettings.balance) }
    var bass by remember(context) {
        AudioEnhancementManager.loadSettings(context)
        mutableFloatStateOf(AudioEnhancementManager.currentBassStrength.toFloat())
    }
    var space by remember(context) { mutableFloatStateOf(AudioEnhancementManager.currentSpaceStrength.toFloat()) }
    GlassSheet(onDismiss = onDismiss) {
        Text("소리 조절", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(
            if (isCasting) "Cast 수신기에는 적용되지 않습니다." else "폰에서 직접 재생할 때만 적용됩니다.",
            color = Muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 3.dp)
        )
        SheetSectionLabel("오디오 처리")
        Row(
            Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("실험적 PCM 처리 사용", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("16-bit 모노·스테레오에만 적용 · 다채널 음원은 원본 그대로", color = Muted, fontSize = 10.5.sp)
            }
            Switch(checked = pcmOptIn, onCheckedChange = {
                pcmOptIn = it
                ListeningAudioSettings.pcmOptIn = it
                ListeningAudioSettings.save(context)
            }, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF06070C), checkedTrackColor = SecondaryAccent))
        }
        Text(
            if (pcmOptIn) "PCM 사용을 선택했습니다. 설정에서 ‘디따울림 종료’ 후 다시 열어야 출력 경로가 바뀝니다. 소리가 나지 않으면 끄고 같은 방법으로 다시 여세요."
            else "파형·평준화·모노·밸런스는 지원되는 PCM에 적용됩니다. 켜거나 끈 뒤 설정에서 ‘디따울림 종료’ 후 다시 열어야 출력 경로가 바뀝니다. 저장된 값은 유지됩니다.",
            color = Muted,
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
        SheetSectionLabel("음량")
        Row(
            Modifier.fillMaxWidth()
                .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("음량 평준화", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("재생 중 소리 크기를 부드럽게 보정", color = Muted, fontSize = 10.5.sp)
            }
            Switch(
                checked = normalized,
                enabled = pcmOptIn,
                onCheckedChange = { normalized = it; ListeningAudioSettings.normalize = it; ListeningAudioSettings.save(context) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF06070C), checkedTrackColor = SecondaryAccent)
            )
        }
        SheetSectionLabel("채널")
        Row(
            Modifier.fillMaxWidth()
                .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("모노 출력", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("한쪽만 들을 때 양쪽 소리를 합칩니다", color = Muted, fontSize = 10.5.sp)
            }
            Switch(
                checked = mono,
                enabled = pcmOptIn,
                onCheckedChange = { mono = it; ListeningAudioSettings.mono = it; ListeningAudioSettings.save(context) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF06070C), checkedTrackColor = SecondaryAccent)
            )
        }
        SheetSectionLabel("좌우 밸런스")
        Column(
            Modifier.fillMaxWidth()
                .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Slider(
                value = balance,
                enabled = pcmOptIn,
                onValueChange = { balance = it; ListeningAudioSettings.balance = it; ListeningAudioSettings.save(context) },
                valueRange = -1f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = SecondaryAccent,
                    activeTrackColor = SecondaryAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                )
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("왼쪽", color = Muted, fontSize = 10.sp)
                Text(
                    if (!balance.isFinite() || abs(balance) < .05f) "중앙" else if (balance < 0) "왼쪽 ${(abs(balance) * 100).toInt()}%" else "오른쪽 ${(balance * 100).toInt()}%",
                    color = SecondaryAccent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text("오른쪽", color = Muted, fontSize = 10.sp)
            }
            Text(
                "모노 음원에는 밸런스가 적용되지 않습니다",
                color = Muted.copy(alpha = 0.85f),
                fontSize = 9.5.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }
        SheetSectionLabel("베이스 & 공간감")
        AudioEnhancementSlider(
            title = "베이스 부스트",
            description = "저음을 더해요 · 0%는 끔",
            value = bass,
            onValueChange = { bass = it; AudioEnhancementManager.setBassStrength(context, it.toInt()) }
        )
        AudioEnhancementSlider(
            title = "공간감",
            description = "기기의 Virtualizer 효과 · 0%는 끔",
            value = space,
            onValueChange = { space = it; AudioEnhancementManager.setSpaceStrength(context, it.toInt()) }
        )
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("닫기", color = Muted)
        }
    }
}

@Composable
private fun AudioEnhancementSlider(
    title: String,
    description: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(description, color = Muted, fontSize = 10.sp)
            }
            Text("${value.toInt()}%", color = SecondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = SecondaryAccent,
                activeTrackColor = SecondaryAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}

/** 주행 모드: 큰 글씨와 큰 버튼만 남긴 화면. 좌우로 밀어 곡을 넘긴다. */
@Composable
internal fun DrivingModeDialog(title: String, artist: String, isPlaying: Boolean, onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var drag by remember { mutableFloatStateOf(0f) }
        Box(
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF07060F), Color(0xFF0A0A18), Color(0xFF081019), Color(0xFF04100E))
                    )
                )
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(SecondaryAccent.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset.Unspecified
                        )
                    )
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(onDragEnd = {
                            if (drag > 100f) onPrevious() else if (drag < -100f) onNext()
                            drag = 0f
                        }, onHorizontalDrag = { _, amount -> drag += amount })
                    }
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    if (isPlaying) "주행 모드 · 재생 중" else "주행 모드 · 일시정지",
                    color = SecondaryAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(28.dp))
                Column(
                    Modifier.fillMaxWidth()
                        .glass(shape = RoundedCornerShape(26.dp), tint = SecondaryAccent, tintAlpha = 0.08f, strokeAlpha = 0.26f)
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        title,
                        color = TextPrimary,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(artist, color = Muted, fontSize = 16.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(30.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevious, modifier = Modifier.size(72.dp)) {
                        Icon(Icons.Filled.SkipPrevious, "이전 곡", tint = TextPrimary, modifier = Modifier.size(44.dp))
                    }
                    Box(
                        Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Accent, SecondaryAccent)))
                            .clickable(onClick = onToggle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (isPlaying) "일시정지" else "재생",
                            tint = Color(0xFF06070C),
                            modifier = Modifier.size(50.dp)
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(72.dp)) {
                        Icon(Icons.Filled.SkipNext, "다음 곡", tint = TextPrimary, modifier = Modifier.size(44.dp))
                    }
                }
                Spacer(Modifier.height(28.dp))
                Row(
                    Modifier.fillMaxWidth()
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("좌우로 밀어 곡 이동 · 조작은 정차 중에", color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 8.dp)) {
                    Text("주행 모드 닫기", color = SecondaryAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
