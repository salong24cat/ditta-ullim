package com.wavepocket.radio

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** 물리 트랜스포트 바의 가로:세로 비율 (레퍼런스 310:75). */
private const val TRANSPORT_BAR_ASPECT = 4.15f
private const val POCKET_CASE_ASPECT = 0.70f
private val POCKET_CLOCK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

/** 케이스 컬렉션 한 칸에 표시할 곡 정보. */
internal data class CassetteCard(
    val number: Int,
    val title: String,
    val artist: String,
    val artwork: ImageBitmap?
)

/** 이전/다음 곡 앨범 아트를 백그라운드에서 읽어 옵니다. */
@Composable
internal fun rememberTrackArtwork(uri: String?): ImageBitmap? {
    val context = LocalContext.current
    val state = produceState<ImageBitmap?>(initialValue = null, key1 = uri) {
        value = if (uri.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                ArtworkLoader.load(context, Uri.parse(uri))?.let { bytes ->
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return state.value
}

/**
 * 재생 중 오디오 리듬 레벨(0..1). PCM 파형 데이터가 살아 있으면 실제 레벨을 쓰고,
 * 없으면(일반 출력·Cast) 부드러운 비트 펄스로 대신합니다. 값은 Canvas 드로잉에서만 읽습니다.
 */
@Composable
internal fun rememberRhythmLevel(isPlaying: Boolean, isCasting: Boolean): () -> Float {
    val level = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, isCasting) {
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
                    val fresh = !isCasting && isPcmFresh(System.nanoTime(), ListeningAudioSettings.lastPcmBufferNanos)
                    val target = if (fresh) {
                        val bars = ListeningAudioSettings.levels
                        var sum = 0f
                        var peak = 0f
                        for (value in bars) {
                            val a = value.coerceIn(0f, 1f)
                            sum += a * a
                            if (a > peak) peak = a
                        }
                        val rms = sqrt(sum / bars.size.coerceAtLeast(1))
                        (rms * 2.6f + peak * 0.45f).coerceIn(0f, 1f)
                    } else {
                        phase += dt * (96f / 60f)
                        val wave = 0.5f + 0.5f * sin(phase * 6.28318f)
                        val beat = wave * wave
                        val bass = AudioEnhancementManager.currentBassStrength
                        (0.16f + 0.44f * beat) * (0.85f + bass / 400f)
                    }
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

private data class SnowFlake(
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    val alpha: Float,
    val speed: Float,
    val swaySpeed: Float,
    val phase: Float,
    val twinkleSpeed: Float,
    val depth: Float
)

private fun createSnowflakes(): List<SnowFlake> {
    val random = java.util.Random(20261219L)
    return List(86) {
        SnowFlake(
            x = random.nextFloat(),
            y = random.nextFloat(),
            radiusDp = 0.8f + random.nextFloat() * 1.9f,
            alpha = 0.26f + random.nextFloat() * 0.56f,
            speed = 0.55f + random.nextFloat() * 1.25f,
            swaySpeed = 0.35f + random.nextFloat() * 0.85f,
            phase = random.nextFloat() * 6.28318f,
            twinkleSpeed = 0.6f + random.nextFloat() * 1.6f,
            depth = 0.35f + random.nextFloat() * 1.2f
        )
    }
}

/**
 * PocketCass 스노우폴. 재생 중 리듬 레벨에 따라 낙하 속도·좌우 흔들림·반짝임이 실시간으로 반응합니다.
 * 배경 위에 겹쳐 그리는 레이어라서 배경색은 칠하지 않습니다.
 */
@Composable
internal fun SnowfallBackground(
    isPlaying: Boolean,
    rhythm: () -> Float,
    modifier: Modifier = Modifier
) {
    val flakes = remember { createSnowflakes() }
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                time.floatValue += dt * (if (isPlaying) 1f else 0.42f)
            }
        }
    }
    Canvas(modifier) {
        val t = time.floatValue
        val beat = rhythm().coerceIn(0f, 1f)
        val flow = 1f + beat * 1.5f
        val w = size.width
        val h = size.height
        flakes.forEach { flake ->
            val radius = flake.radiusDp.dp.toPx()
            val yNorm = (flake.y + t * flake.speed * 0.042f * flow) % 1f
            val sway = sin(t * flake.swaySpeed * (1f + beat * 0.8f) + flake.phase) * (5f + 20f * beat) * flake.depth.dp.toPx()
            val x = flake.x * w + sway
            val y = yNorm * h
            val twinkle = 0.55f + 0.45f * sin(t * flake.twinkleSpeed * (1.5f + beat * 2.4f) + flake.phase * 1.7f)
            val alpha = (flake.alpha * (0.55f + 0.45f * twinkle) * (0.8f + 0.3f * beat)).coerceIn(0f, 1f)
            if (alpha <= 0.01f) return@forEach
            drawCircle(Color(0xFFDDE4EE).copy(alpha = alpha * 0.10f), radius * (2.8f + beat * 1.6f), Offset(x, y))
            drawCircle(Color(0xFFF5F8FF).copy(alpha = alpha), radius, Offset(x, y))
        }
    }
}

private fun Modifier.pocketPane(): Modifier {
    val shape = RoundedCornerShape(22.dp)
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xF01D1E22), Color(0xF0121316))), shape)
        .border(1.dp, Color.White.copy(alpha = 0.055f), shape)
}

/**
 * PocketCass XMAS 60 풀스크린 플레이어.
 * 가로: 좌(3단 케이스 컬렉션) + 우(세로형 데크 & 5개 물리 버튼) 2열.
 * 세로: 상단 데크 + 물리 버튼, 하단 3단 케이스/트랙 컨트롤.
 */
@Composable
internal fun PocketCassScreen(
    title: String,
    artist: String,
    artwork: ImageBitmap?,
    previous: CassetteCard?,
    next: CassetteCard?,
    queuePosition: Int,
    queueCount: Int,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isCasting: Boolean,
    isLive: Boolean,
    showSnowfall: Boolean,
    onTogglePlayback: () -> Unit,
    onStop: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    onExitCassette: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rhythm = rememberRhythmLevel(isPlaying, isCasting)
    val themes = remember { PocketCassTheme.values() }
    var themeIndex by rememberSaveable { mutableStateOf(0) }
    val theme = themes[themeIndex % themes.size]
    var badge by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(badge) {
        if (badge != null) {
            delay(1500L)
            badge = null
        }
    }
    val cycleTheme: () -> Unit = {
        themeIndex = (themeIndex + 1) % themes.size
        badge = themes[themeIndex].label
    }
    val clock = rememberClockText()
    val hasPrevious = previous != null
    val hasNext = next != null
    val hasTrack = isPlaying || durationMs > 0L || queueCount > 0
    val indexText = if (queueCount > 0) "${queuePosition.coerceAtLeast(1)} / $queueCount" else "— / —"
    val canSkip = queueCount > 1

    Box(
        modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0D0E11), Color(0xFF15171A), Color(0xFF0A0B0D))))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                        radius = size.maxDimension * 0.72f
                    )
                )
            }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val landscape = maxWidth > maxHeight
            if (landscape) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CollectionPane(
                        title = title,
                        artist = artist,
                        artwork = artwork,
                        previous = previous,
                        next = next,
                        indexText = indexText,
                        hasPrevious = hasPrevious,
                        hasNext = hasNext,
                        onPrevious = onSkipPrevious,
                        onNext = onSkipNext,
                        onMore = onMore,
                        onClose = onClose,
                        modifier = Modifier.weight(0.47f).fillMaxHeight()
                    )
                    DeckPane(
                        theme = theme,
                        rhythm = rhythm,
                        isPlaying = isPlaying,
                        isCasting = isCasting,
                        isLive = isLive,
                        hasTrack = hasTrack,
                        progress = progress,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        canSkip = canSkip,
                        clock = clock,
                        badge = badge,
                        onCycleTheme = cycleTheme,
                        onExitCassette = onExitCassette,
                        onPrevious = onSkipPrevious,
                        onTogglePlayback = onTogglePlayback,
                        onStop = onStop,
                        onNext = onSkipNext,
                        modifier = Modifier.weight(0.53f).fillMaxHeight()
                    )
                }
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DITTA ULLIM", color = Color(0xFFD7D9DC), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                            Text("CASSETTE COLLECTION", color = Color(0xFF70747A), fontSize = 7.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp)
                        }
                        Text(clock, color = Color(0xFFF2F3F5), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        WifiGlyph(Modifier.width(20.dp).height(18.dp))
                        Spacer(Modifier.width(4.dp))
                        PocketIconButton(Icons.Filled.KeyboardArrowDown, "플레이어 닫기", onClose, tint = Color(0xFF9EA2A8), iconSize = 20.dp, buttonSize = 34.dp)
                        PocketIconButton(Icons.Outlined.Settings, "더보기", onMore, tint = Color(0xFFC9CCD0), iconSize = 18.dp, buttonSize = 34.dp)
                    }
                    Spacer(Modifier.height(4.dp))
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(0.56f)) {
                        val positionRowSpace = 40.dp
                        val deckW = minOf(
                            maxWidth * 0.62f,
                            (maxHeight - positionRowSpace) / (1f / CASSETTE_DECK_ASPECT + 1f / TRANSPORT_BAR_ASPECT + 0.02f)
                        )
                        Column(
                            Modifier.align(Alignment.Center).width(deckW),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CassetteDeckView(
                                isPlaying = isPlaying,
                                progress = progress,
                                theme = theme,
                                rhythm = rhythm,
                                modifier = Modifier.fillMaxWidth().aspectRatio(CASSETTE_DECK_ASPECT),
                                onTap = cycleTheme
                            )
                            Spacer(Modifier.height(8.dp))
                            TransportButtonBar(
                                isPlaying = isPlaying,
                                canSkip = canSkip,
                                onPrevious = onSkipPrevious,
                                onTogglePlayback = onTogglePlayback,
                                onStop = onStop,
                                onNext = onSkipNext,
                                onEject = cycleTheme,
                                onEjectLong = onExitCassette,
                                modifier = Modifier.fillMaxWidth().aspectRatio(TRANSPORT_BAR_ASPECT)
                            )
                            Spacer(Modifier.height(6.dp))
                            PlaybackPositionRow(
                                isPlaying = isPlaying,
                                isCasting = isCasting,
                                isLive = isLive,
                                hasTrack = hasTrack,
                                progress = progress,
                                positionMs = positionMs,
                                durationMs = durationMs,
                                modifier = Modifier.fillMaxWidth()
                            )
                            badge?.let { text ->
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text,
                                    color = Color(0xFFE7E9EC),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.Black.copy(alpha = 0.5f))
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    CassetteCaseStack(
                        currentTitle = title,
                        currentArtwork = artwork,
                        previous = previous,
                        next = next,
                        onPrevious = onSkipPrevious,
                        onNext = onSkipNext,
                        modifier = Modifier.fillMaxWidth().weight(0.44f)
                    )
                    Spacer(Modifier.height(2.dp))
                    TrackInfoRow(
                        title = title,
                        artist = artist,
                        indexText = indexText,
                        hasPrevious = hasPrevious,
                        hasNext = hasNext,
                        onPrevious = onSkipPrevious,
                        onNext = onSkipNext,
                        onMore = onMore
                    )
                }
            }
        }
        // 눈 내림 효과는 설정에서 끄면 컴포지션에서 빠져 프레임 루프와 Canvas 드로잉이 모두 멈춘다.
        if (showSnowfall) {
            SnowfallBackground(isPlaying = isPlaying, rhythm = rhythm, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun CollectionPane(
    title: String,
    artist: String,
    artwork: ImageBitmap?,
    previous: CassetteCard?,
    next: CassetteCard?,
    indexText: String,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.pocketPane().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("DITTA ULLIM", color = Color(0xFFD7D9DC), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Spacer(Modifier.height(1.dp))
                Text("CASSETTE COLLECTION", color = Color(0xFF70747A), fontSize = 7.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp)
            }
            PocketIconButton(Icons.Filled.KeyboardArrowDown, "플레이어 닫기", onClose, tint = Color(0xFF9EA2A8), iconSize = 19.dp, buttonSize = 32.dp)
            PocketIconButton(Icons.Outlined.Settings, "더보기", onMore, tint = Color(0xFFC9CCD0), iconSize = 18.dp, buttonSize = 34.dp)
        }
        Spacer(Modifier.height(4.dp))
        CassetteCaseStack(
            currentTitle = title,
            currentArtwork = artwork,
            previous = previous,
            next = next,
            onPrevious = onPrevious,
            onNext = onNext,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Spacer(Modifier.height(2.dp))
        TrackInfoRow(
            title = title,
            artist = artist,
            indexText = indexText,
            hasPrevious = hasPrevious,
            hasNext = hasNext,
            onPrevious = onPrevious,
            onNext = onNext,
            onMore = onMore
        )
    }
}

@Composable
private fun DeckPane(
    theme: PocketCassTheme,
    rhythm: () -> Float,
    isPlaying: Boolean,
    isCasting: Boolean,
    isLive: Boolean,
    hasTrack: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    canSkip: Boolean,
    clock: String,
    badge: String?,
    onCycleTheme: () -> Unit,
    onExitCassette: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.pocketPane()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
            val positionRowSpace = 40.dp
            val deckW = minOf(
                maxWidth - 46.dp,
                (maxHeight - positionRowSpace) / (1f / CASSETTE_DECK_ASPECT + 1f / TRANSPORT_BAR_ASPECT + 0.02f)
            )
            Column(
                Modifier.align(Alignment.Center).width(deckW),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CassetteDeckView(
                    isPlaying = isPlaying,
                    progress = progress,
                    theme = theme,
                    rhythm = rhythm,
                    modifier = Modifier.fillMaxWidth().aspectRatio(CASSETTE_DECK_ASPECT),
                    onTap = onCycleTheme
                )
                Spacer(Modifier.height(8.dp))
                TransportButtonBar(
                    isPlaying = isPlaying,
                    canSkip = canSkip,
                    onPrevious = onPrevious,
                    onTogglePlayback = onTogglePlayback,
                    onStop = onStop,
                    onNext = onNext,
                    onEject = onCycleTheme,
                    onEjectLong = onExitCassette,
                    modifier = Modifier.fillMaxWidth().aspectRatio(TRANSPORT_BAR_ASPECT)
                )
                Spacer(Modifier.height(6.dp))
                PlaybackPositionRow(
                    isPlaying = isPlaying,
                    isCasting = isCasting,
                    isLive = isLive,
                    hasTrack = hasTrack,
                    progress = progress,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Column(Modifier.align(Alignment.TopEnd), horizontalAlignment = Alignment.End) {
                Text(clock, color = Color(0xFFF2F3F5), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                WifiGlyph(Modifier.width(24.dp).height(22.dp))
            }
            badge?.let { text ->
                Text(
                    text,
                    color = Color(0xFFE7E9EC),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    modifier = Modifier.align(Alignment.TopCenter)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

private fun formatPocketTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * 실제 재생 상태(재생 중·일시정지·정지/Cast)와 실제 재생 위치(진행률·경과/전체 시간)를
 * 카세트 데크 아래에 표시합니다. 값은 MainActivity의 재생 상태·위치에서만 옵니다.
 */
@Composable
private fun PlaybackPositionRow(
    isPlaying: Boolean,
    isCasting: Boolean,
    isLive: Boolean,
    hasTrack: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    val seekable = durationMs > 0L
    val fraction = if (seekable) progress.coerceIn(0f, 1f) else 0f
    val accentColor = Accent
    val secondaryColor = SecondaryAccent
    val statusText = when {
        isCasting && isPlaying -> "CAST · 재생 중"
        isCasting -> "CAST · 일시정지"
        isPlaying -> "재생 중"
        hasTrack -> "일시정지"
        else -> "정지"
    }
    val statusColor = if (isPlaying) accentColor else Color(0xFF9A9DA2)
    val railHeight = 3.dp
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val cy = size.height / 2f
            val rail = railHeight.toPx()
            val top = cy - rail / 2f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.13f),
                topLeft = Offset(0f, top),
                size = Size(size.width, rail),
                cornerRadius = CornerRadius(rail / 2f)
            )
            if (fraction > 0f) {
                val filled = size.width * fraction
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(accentColor, secondaryColor)),
                    topLeft = Offset(0f, top),
                    size = Size(filled, rail),
                    cornerRadius = CornerRadius(rail / 2f)
                )
                val thumbR = 2.8.dp.toPx()
                val thumbX = if (size.width > thumbR * 2f) filled.coerceIn(thumbR, size.width - thumbR) else size.width / 2f
                drawCircle(
                    color = Color(0xFFF5F8FF),
                    radius = thumbR,
                    center = Offset(thumbX, cy)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                statusText,
                color = statusColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
            Spacer(Modifier.weight(1f))
            when {
                seekable -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        formatPocketTime(positionMs),
                        color = Color(0xFFECEDEF),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Text(
                        " / ",
                        color = Color(0xFF6E7278),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                    Text(
                        formatPocketTime(durationMs),
                        color = Color(0xFF9A9DA2),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
                isLive -> Text(
                    "LIVE · 실시간",
                    color = secondaryColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1
                )
                else -> Text(
                    "--:-- / --:--",
                    color = Color(0xFF6E7278),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TrackInfoRow(
    title: String,
    artist: String,
    indexText: String,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onMore: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                title.ifBlank { "재생 중인 곡 없음" },
                color = Color(0xFFECEDEF),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                artist.ifBlank { "—" },
                color = Color(0xFF9A9DA2),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        PocketIconButton(Icons.Filled.MoreHoriz, "더보기", onMore, tint = Color(0xFFB9BCC0), iconSize = 20.dp, buttonSize = 32.dp)
        Spacer(Modifier.width(4.dp))
        Text(indexText, color = Color(0xFF9A9DA2), fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        PocketIconButton(
            Icons.Filled.KeyboardArrowUp,
            "이전 곡",
            onPrevious,
            enabled = hasPrevious,
            tint = if (hasPrevious) Color(0xFFD5D7DA) else Color(0xFF5C5F64),
            iconSize = 20.dp,
            buttonSize = 30.dp
        )
        PocketIconButton(
            Icons.Filled.KeyboardArrowDown,
            "다음 곡",
            onNext,
            enabled = hasNext,
            tint = if (hasNext) Color(0xFFD5D7DA) else Color(0xFF5C5F64),
            iconSize = 20.dp,
            buttonSize = 30.dp
        )
    }
}

@Composable
private fun PocketIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color(0xFFC9CCD0),
    iconSize: Dp = 18.dp,
    buttonSize: Dp = 34.dp
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(buttonSize)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun rememberClockText(): String {
    var text by remember { mutableStateOf(LocalTime.now().format(POCKET_CLOCK_FORMAT)) }
    LaunchedEffect(Unit) {
        while (true) {
            text = LocalTime.now().format(POCKET_CLOCK_FORMAT)
            delay(1000L)
        }
    }
    return text
}

@Composable
private fun WifiGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val baseY = h * 0.72f
        val color = Color(0xFFF2F3F5)
        val stroke = Stroke(width = (w * 0.085f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
        drawCircle(color, w * 0.075f, Offset(cx, baseY))
        listOf(0.24f, 0.44f, 0.64f).forEach { ratio ->
            val r = w * ratio
            drawArc(color, startAngle = -136f, sweepAngle = 92f, useCenter = false, topLeft = Offset(cx - r, baseY - r), size = Size(r * 2f, r * 2f), style = stroke)
        }
        drawCircle(Color.White.copy(alpha = 0.45f), w * 0.035f, Offset(cx - w * 0.20f, h * 0.94f))
        drawCircle(Color.White.copy(alpha = 0.45f), w * 0.035f, Offset(cx, h * 0.97f))
        drawCircle(Color.White.copy(alpha = 0.45f), w * 0.035f, Offset(cx + w * 0.20f, h * 0.94f))
    }
}

// ---------------------------------------------------------------------------
// 3단 입체 카세트 케이스 컬렉션
// ---------------------------------------------------------------------------

@Composable
internal fun CassetteCaseStack(
    currentTitle: String,
    currentArtwork: ImageBitmap?,
    previous: CassetteCard?,
    next: CassetteCard?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier) {
        val stackH = minOf(maxHeight, maxWidth / POCKET_CASE_ASPECT)
        val stackW = stackH * POCKET_CASE_ASPECT
        val latestPrevious by rememberUpdatedState(onPrevious)
        val latestNext by rememberUpdatedState(onNext)
        Box(
            Modifier
                .size(stackW, stackH)
                .align(Alignment.Center)
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragCancel = { total = 0f },
                        onDragEnd = {
                            if (total > 36.dp.toPx()) latestPrevious() else if (total < -36.dp.toPx()) latestNext()
                            total = 0f
                        },
                        onVerticalDrag = { change, dragAmount ->
                            total += dragAmount
                            change.consume()
                        }
                    )
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCaseStackCanvas(previous = previous, currentArtwork = currentArtwork, next = next)
            }
            val labelTitleSize: TextUnit = (stackH.value * 0.042f).coerceIn(9f, 15f).sp
            val labelSmallSize: TextUnit = (stackH.value * 0.032f).coerceIn(7.5f, 11f).sp
            previous?.let { card ->
                CaseLabelRow(
                    card = card,
                    titleSize = labelTitleSize,
                    smallSize = labelSmallSize,
                    modifier = Modifier
                        .offset(x = stackW * 0.085f, y = stackH * 0.026f)
                        .width(stackW * 0.83f)
                        .height(stackH * 0.068f)
                )
            }
            next?.let { card ->
                CaseLabelRow(
                    card = card,
                    titleSize = labelTitleSize,
                    smallSize = labelSmallSize,
                    modifier = Modifier
                        .offset(x = stackW * 0.085f, y = stackH * 0.902f)
                        .width(stackW * 0.83f)
                        .height(stackH * 0.068f)
                )
            }
            if (currentArtwork == null) {
                // 앨범 아트가 없을 때 현재 케이스 위에 아무 표시도 하지 않고 플레이스홀더 원만 그립니다.
                Box(Modifier.size(1.dp))
            }
        }
    }
}

@Composable
private fun CaseLabelRow(
    card: CassetteCard,
    titleSize: TextUnit,
    smallSize: TextUnit,
    modifier: Modifier = Modifier
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            card.number.toString(),
            color = Color(0xFF3A3D42).copy(alpha = 0.80f),
            fontSize = smallSize,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            " | ",
            color = Color(0xFF3A3D42).copy(alpha = 0.45f),
            fontSize = smallSize,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Text(
            card.title.ifBlank { "—" },
            color = Color(0xFF1F2125),
            fontSize = titleSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            card.artist,
            color = Color(0xFF33363B).copy(alpha = 0.78f),
            fontSize = smallSize,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.55f, fill = false)
        )
    }
}

private fun DrawScope.drawRotatedArtwork(bitmap: ImageBitmap?, left: Float, top: Float, width: Float, height: Float, alpha: Float = 1f) {
    if (bitmap == null || width <= 0f || height <= 0f) return
    val center = Offset(left + width / 2f, top + height / 2f)
    rotate(-90f, pivot = center) {
        val scale = max(width / bitmap.height.toFloat(), height / bitmap.width.toFloat())
        val dstW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val dstH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        drawImage(
            image = bitmap,
            dstOffset = IntOffset((center.x - dstW / 2f).roundToInt(), (center.y - dstH / 2f).roundToInt()),
            dstSize = IntSize(dstW, dstH),
            alpha = alpha
        )
    }
}

private fun DrawScope.drawCaseStackCanvas(
    previous: CassetteCard?,
    currentArtwork: ImageBitmap?,
    next: CassetteCard?
) {
    val stackWidth = size.width
    val stackHeight = size.height
    val centerX = stackWidth / 2f

    val prevTop = stackHeight * 0.010f
    val prevHeight = stackHeight * 0.200f
    val curTop = stackHeight * 0.280f
    val curHeight = stackHeight * 0.450f
    val nextTop = stackHeight * 0.765f
    val nextHeight = stackHeight * 0.230f

    // --- 이전 곡 (위쪽, 입체 스파인) ---
    val prevTopHalf = stackWidth * 0.500f
    val prevBottomHalf = stackWidth * 0.462f
    val prevPath = Path().apply {
        moveTo(centerX - prevTopHalf, prevTop)
        lineTo(centerX + prevTopHalf, prevTop)
        lineTo(centerX + prevBottomHalf, prevTop + prevHeight)
        lineTo(centerX - prevBottomHalf, prevTop + prevHeight)
        close()
    }
    if (previous != null) {
        clipPath(prevPath) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF2C3036), Color(0xFF1B1D21))),
                topLeft = Offset(centerX - prevTopHalf, prevTop),
                size = Size(stackWidth, prevHeight)
            )
            drawRotatedArtwork(previous.artwork, centerX - prevTopHalf, prevTop, stackWidth, prevHeight, alpha = 0.95f)
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.02f), Color.Black.copy(alpha = 0.36f))),
                topLeft = Offset(centerX - prevTopHalf, prevTop),
                size = Size(stackWidth, prevHeight)
            )
            // 스파인 라벨 띠 (위 48%)
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFF6F2EB).copy(alpha = 0.93f), Color(0xFFE6E0D5).copy(alpha = 0.80f))),
                topLeft = Offset(centerX - prevTopHalf, prevTop),
                size = Size(stackWidth, prevHeight * 0.48f)
            )
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.White.copy(alpha = 0.08f))),
                topLeft = Offset(centerX - prevTopHalf, prevTop),
                size = Size(stackWidth, prevHeight)
            )
        }
        drawPath(
            prevPath,
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.18f))),
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawLine(
            Color.Black.copy(alpha = 0.55f),
            Offset(centerX - prevBottomHalf, prevTop + prevHeight + 1.dp.toPx()),
            Offset(centerX + prevBottomHalf, prevTop + prevHeight + 1.dp.toPx()),
            strokeWidth = 2.dp.toPx()
        )
    } else {
        drawPath(prevPath, Color(0xFF191B1E).copy(alpha = 0.55f))
        drawPath(prevPath, Color.White.copy(alpha = 0.09f), style = Stroke(width = 1.dp.toPx()))
    }

    // --- 다음 곡 (아래쪽, 입체 스파인) ---
    val nextTopHalf = stackWidth * 0.436f
    val nextBottomHalf = stackWidth * 0.500f
    val nextPath = Path().apply {
        moveTo(centerX - nextTopHalf, nextTop)
        lineTo(centerX + nextTopHalf, nextTop)
        lineTo(centerX + nextBottomHalf, nextTop + nextHeight)
        lineTo(centerX - nextBottomHalf, nextTop + nextHeight)
        close()
    }
    if (next != null) {
        clipPath(nextPath) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF2C3036), Color(0xFF1B1D21))),
                topLeft = Offset(centerX - stackWidth / 2f, nextTop),
                size = Size(stackWidth, nextHeight)
            )
            drawRotatedArtwork(next.artwork, centerX - stackWidth / 2f, nextTop, stackWidth, nextHeight, alpha = 0.97f)
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.0f))),
                topLeft = Offset(centerX - stackWidth / 2f, nextTop),
                size = Size(stackWidth, nextHeight * 0.54f)
            )
            val bandTop = nextTop + nextHeight * 0.54f
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFEDE8DF).copy(alpha = 0.88f), Color(0xFFF7F3EC).copy(alpha = 0.95f))),
                topLeft = Offset(centerX - stackWidth / 2f, bandTop),
                size = Size(stackWidth, nextHeight * 0.46f)
            )
            drawLine(
                Color.White.copy(alpha = 0.45f),
                Offset(centerX - stackWidth / 2f, bandTop),
                Offset(centerX + stackWidth / 2f, bandTop),
                strokeWidth = 1.dp.toPx()
            )
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent, Color.White.copy(alpha = 0.10f))),
                topLeft = Offset(centerX - stackWidth / 2f, nextTop),
                size = Size(stackWidth, nextHeight)
            )
        }
        drawPath(
            nextPath,
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.20f))),
            style = Stroke(width = 1.6.dp.toPx())
        )
    } else {
        drawPath(nextPath, Color(0xFF191B1E).copy(alpha = 0.55f))
        drawPath(nextPath, Color.White.copy(alpha = 0.09f), style = Stroke(width = 1.dp.toPx()))
    }

    // --- 현재 곡 (가운데, 투명 플라스틱 케이스 + 앨범 아트) ---
    val outerLeft = centerX - stackWidth / 2f
    val outerTop = curTop
    val outerRadius = curHeight * 0.048f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(outerLeft, outerTop + curHeight * 0.035f),
        size = Size(stackWidth, curHeight * 0.96f),
        cornerRadius = CornerRadius(outerRadius)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF3C4147).copy(alpha = 0.62f), Color(0xFF23272B).copy(alpha = 0.70f)),
            startY = outerTop,
            endY = outerTop + curHeight
        ),
        topLeft = Offset(outerLeft, outerTop),
        size = Size(stackWidth, curHeight),
        cornerRadius = CornerRadius(outerRadius)
    )
    val frame = curHeight * 0.055f
    val innerLeft = outerLeft + frame
    val innerTop = outerTop + frame
    val innerWidth = stackWidth - frame * 2f
    val innerHeight = curHeight - frame * 2f
    val innerRadius = curHeight * 0.030f
    val innerPath = Path().apply {
        addRoundRect(RoundRect(Rect(innerLeft, innerTop, innerLeft + innerWidth, innerTop + innerHeight), CornerRadius(innerRadius)))
    }
    clipPath(innerPath) {
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF25303A), Color(0xFF12211E))),
            topLeft = Offset(innerLeft, innerTop),
            size = Size(innerWidth, innerHeight)
        )
        if (currentArtwork != null) {
            drawRotatedArtwork(currentArtwork, innerLeft, innerTop, innerWidth, innerHeight)
        } else {
            val discCenter = Offset(innerLeft + innerWidth / 2f, innerTop + innerHeight / 2f)
            drawCircle(Color.White.copy(alpha = 0.05f), innerHeight * 0.36f, discCenter)
            drawCircle(Color.White.copy(alpha = 0.07f), innerHeight * 0.24f, discCenter)
            drawCircle(Color.White.copy(alpha = 0.09f), innerHeight * 0.12f, discCenter)
            drawCircle(Color.White.copy(alpha = 0.14f), innerHeight * 0.03f, discCenter)
        }
        // 유리 반사광
        val sheenPath = Path().apply {
            moveTo(innerLeft, innerTop)
            lineTo(innerLeft + innerWidth * 0.42f, innerTop)
            lineTo(innerLeft + innerWidth * 0.10f, innerTop + innerHeight)
            lineTo(innerLeft, innerTop + innerHeight)
            close()
        }
        drawPath(
            sheenPath,
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.02f)),
                start = Offset(innerLeft, innerTop),
                end = Offset(innerLeft + innerWidth, innerTop + innerHeight)
            )
        )
        drawLine(
            Color.White.copy(alpha = 0.22f),
            Offset(innerLeft + innerWidth * 0.42f, innerTop),
            Offset(innerLeft + innerWidth * 0.10f, innerTop + innerHeight),
            strokeWidth = 1.dp.toPx()
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f))),
            topLeft = Offset(innerLeft, innerTop + innerHeight * 0.84f),
            size = Size(innerWidth, innerHeight * 0.16f)
        )
    }
    // 플라스틱 케이스 테두리
    drawRoundRect(
        color = Color.White.copy(alpha = 0.12f),
        topLeft = Offset(outerLeft - 2.dp.toPx(), outerTop - 2.dp.toPx()),
        size = Size(stackWidth + 4.dp.toPx(), curHeight + 4.dp.toPx()),
        cornerRadius = CornerRadius(outerRadius + 2.dp.toPx()),
        style = Stroke(width = 1.dp.toPx())
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.68f), Color.White.copy(alpha = 0.22f))),
        topLeft = Offset(outerLeft, outerTop),
        size = Size(stackWidth, curHeight),
        cornerRadius = CornerRadius(outerRadius),
        style = Stroke(width = 1.8.dp.toPx())
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = Offset(innerLeft, innerTop),
        size = Size(innerWidth, innerHeight),
        cornerRadius = CornerRadius(innerRadius),
        style = Stroke(width = 1.2.dp.toPx())
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = Offset(innerLeft + 2.dp.toPx(), innerTop + 2.dp.toPx()),
        size = Size(innerWidth - 4.dp.toPx(), innerHeight - 4.dp.toPx()),
        cornerRadius = CornerRadius(innerRadius),
        style = Stroke(width = 1.dp.toPx())
    )
}

// ---------------------------------------------------------------------------
// 5개 물리 메탈 버튼 바
// ---------------------------------------------------------------------------

private enum class TransportGlyph { REWIND, PLAY, PAUSE, STOP, FORWARD, EJECT }

@Composable
private fun TransportButtonBar(
    isPlaying: Boolean,
    canSkip: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onEject: () -> Unit,
    onEjectLong: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF27282C), Color(0xFF17181B))), shape)
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = 5.dp.toPx()
            var y = step * 0.8f
            while (y < size.height) {
                var x = step * 0.5f
                while (x < size.width) {
                    drawCircle(Color.Black.copy(alpha = 0.14f), 0.8.dp.toPx(), Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        Row(
            Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhysicalTransportButton(
                glyph = TransportGlyph.REWIND,
                enabled = canSkip,
                onClick = onPrevious,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PhysicalTransportButton(
                glyph = if (isPlaying) TransportGlyph.PAUSE else TransportGlyph.PLAY,
                onClick = onTogglePlayback,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PhysicalTransportButton(
                glyph = TransportGlyph.STOP,
                onClick = onStop,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PhysicalTransportButton(
                glyph = TransportGlyph.FORWARD,
                enabled = canSkip,
                onClick = onNext,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PhysicalTransportButton(
                glyph = TransportGlyph.EJECT,
                warm = true,
                onClick = onEject,
                onLongClick = onEjectLong,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhysicalTransportButton(
    glyph: TransportGlyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    warm: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val down = pressed && enabled
    val sink by animateDpAsState(targetValue = if (down) 1.6.dp else 0.dp, label = "pocketcass-button-sink")
    val brightness by animateFloatAsState(targetValue = if (down) 0.76f else 1f, label = "pocketcass-button-bright")
    val topColor = if (warm) Color(0xFF5E554A) else Color(0xFF575A5F)
    val midColor = if (warm) Color(0xFF3C362E) else Color(0xFF35383C)
    val bottomColor = if (warm) Color(0xFF29251F) else Color(0xFF222427)
    val buttonShape = RoundedCornerShape(9.dp)

    Box(modifier.padding(top = 1.5.dp).offset(y = sink)) {
        Box(
            Modifier.matchParentSize().offset(y = 2.dp)
                .clip(buttonShape)
                .background(Color.Black.copy(alpha = 0.55f))
        )
        Box(
            Modifier.fillMaxSize()
                .clip(buttonShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            topColor.copy(alpha = brightness),
                            midColor.copy(alpha = brightness),
                            bottomColor.copy(alpha = brightness)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.36f * brightness),
                            Color.White.copy(alpha = 0.06f),
                            Color.Black.copy(alpha = 0.35f)
                        )
                    ),
                    shape = buttonShape
                )
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    },
                    onLongClick = if (onLongClick != null) {
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    } else {
                        null
                    }
                )
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawLine(
                    Color.White.copy(alpha = 0.24f * brightness),
                    Offset(size.width * 0.16f, 2.dp.toPx()),
                    Offset(size.width * 0.84f, 2.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawTransportGlyph(glyph, if (enabled) Color(0xFFF4F5F7) else Color(0xFFF4F5F7).copy(alpha = 0.30f))
            }
        }
    }
}

private fun DrawScope.drawTransportGlyph(glyph: TransportGlyph, color: Color) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val u = minOf(w, h)

    fun triangle(centerX: Float, halfW: Float, halfH: Float, pointLeft: Boolean) {
        val path = Path().apply {
            if (pointLeft) {
                moveTo(centerX - halfW, cy)
                lineTo(centerX + halfW, cy - halfH)
                lineTo(centerX + halfW, cy + halfH)
            } else {
                moveTo(centerX + halfW, cy)
                lineTo(centerX - halfW, cy - halfH)
                lineTo(centerX - halfW, cy + halfH)
            }
            close()
        }
        drawPath(path, color)
    }

    when (glyph) {
        TransportGlyph.REWIND -> {
            triangle(cx - u * 0.105f, u * 0.155f, u * 0.205f, pointLeft = true)
            triangle(cx + u * 0.105f, u * 0.155f, u * 0.205f, pointLeft = true)
        }
        TransportGlyph.FORWARD -> {
            triangle(cx - u * 0.105f, u * 0.155f, u * 0.205f, pointLeft = false)
            triangle(cx + u * 0.105f, u * 0.155f, u * 0.205f, pointLeft = false)
        }
        TransportGlyph.PLAY -> triangle(cx + u * 0.020f, u * 0.205f, u * 0.235f, pointLeft = false)
        TransportGlyph.PAUSE -> {
            val barW = u * 0.135f
            val barH = u * 0.46f
            drawRoundRect(color, Offset(cx - u * 0.105f - barW / 2f, cy - barH / 2f), Size(barW, barH), CornerRadius(u * 0.035f))
            drawRoundRect(color, Offset(cx + u * 0.105f - barW / 2f, cy - barH / 2f), Size(barW, barH), CornerRadius(u * 0.035f))
        }
        TransportGlyph.STOP -> {
            val side = u * 0.38f
            drawRoundRect(color, Offset(cx - side / 2f, cy - side / 2f), Size(side, side), CornerRadius(u * 0.05f))
        }
        TransportGlyph.EJECT -> {
            val tri = Path().apply {
                moveTo(cx, cy - u * 0.255f)
                lineTo(cx + u * 0.235f, cy + u * 0.105f)
                lineTo(cx - u * 0.235f, cy + u * 0.105f)
                close()
            }
            drawPath(tri, color)
            drawRoundRect(color, Offset(cx - u * 0.235f, cy + u * 0.165f), Size(u * 0.47f, u * 0.070f), CornerRadius(u * 0.022f))
        }
    }
}
