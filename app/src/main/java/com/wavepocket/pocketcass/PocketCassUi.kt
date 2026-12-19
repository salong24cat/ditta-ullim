package com.wavepocket.pocketcass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** 물리 트랜스포트 바의 가로:세로 비율 (레퍼런스 310:75). */
private const val TRANSPORT_BAR_ASPECT = 4.15f

/** 시스템 애니메이션 배율(개발자 옵션의 애니메이션 끔)이 꺼져 있으면 false. */
internal fun systemAnimationsEnabled(): Boolean =
    runCatching { android.animation.ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
private val POCKET_CLOCK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

/** 케이스 컬렉션 한 칸에 표시할 곡 정보. */
internal data class CassetteCard(
    val number: Int,
    val title: String,
    val artist: String,
    val artwork: ImageBitmap?
)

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
 * PocketCass XMAS 60 풀스크린 플레이어 (독립 데모).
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
    showSnowfall: Boolean,
    onTogglePlayback: () -> Unit,
    onStop: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onShowAlbum: () -> Unit,
    onSettings: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    entryKey: Int = 1,
    entryAlreadyPlayed: Boolean = false,
    onEntrySequenceConsumed: () -> Unit = {}
) {
    val rhythm = rememberDemoRhythm(isPlaying)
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
    // 스킨 순환은 데크 롱프레스로 옮긴다(탭은 짧은 재삽입).
    val cycleTheme: () -> Unit = {
        themeIndex = (themeIndex + 1) % themes.size
        badge = themes[themeIndex].label
    }
    val clock = rememberClockText()
    val hasPrevious = previous != null
    val hasNext = next != null
    val hasTrack = durationMs > 0L || queueCount > 0
    val indexText = if (queueCount > 0) "${queuePosition.coerceAtLeast(1)} / $queueCount" else "— / —"
    val canSkip = queueCount > 1

    // ---------------------------------------------------------------
    // 프론트 로딩 카세트 삽입 연출(1850ms) · 재삽입(1100ms) · 곡 전환 브리프(920ms)
    // ---------------------------------------------------------------
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val animationsEnabled = remember { systemAnimationsEnabled() }
    val controller = remember(entryKey) { CassetteLoadController(animationsEnabled) }
    val startFrame = remember(entryKey) {
        if (entryAlreadyPlayed || !animationsEnabled) {
            CassetteLoadSequence.endFrame(CassetteLoadMode.INSERT)
        } else {
            CassetteLoadSequence.frameAt(CassetteLoadMode.INSERT, 0)
        }
    }
    var frame by remember(entryKey) { mutableStateOf(startFrame) }
    var trigger by remember(entryKey) { mutableIntStateOf(0) }
    var triggerMode by remember(entryKey) { mutableStateOf(CassetteLoadMode.INSERT) }
    var liveMessage by remember { mutableStateOf("") }
    val soundPlayer = remember(context) { InsertSoundPlayer(context) }
    DisposableEffect(soundPlayer) {
        onDispose { soundPlayer.release() }
    }
    LaunchedEffect(liveMessage) {
        if (liveMessage.isNotEmpty()) {
            delay(2500L)
            liveMessage = ""
        }
    }

    // 라벨(현재 곡 앨범 아트웍): 곡이 바뀌면 이전 곡 표지를 들고 있다가 빼내는 동안 교체한다.
    val initialTransitionKey = remember { queuePosition }
    var lastShownArtwork by remember(entryKey) { mutableStateOf(artwork) }
    // queuePosition이 바뀌는 순간의 이전 곡 아트웍을 붙잡아 둔다.
    val capturedOldArtwork = remember(queuePosition) { lastShownArtwork }
    var settledQueue by remember(entryKey) { mutableIntStateOf(initialTransitionKey) }
    val pendingSwap = queuePosition != settledQueue && queuePosition != initialTransitionKey
    val oldLabelVisible = (frame.mode == CassetteLoadMode.TRACK_SWAP && !frame.labelSwapped) ||
        (pendingSwap && frame.stage == CassetteLoadStage.COMPLETE && frame.labelSwapped)
    val deckArtwork: ImageBitmap? = if (oldLabelVisible) capturedOldArtwork else artwork
    LaunchedEffect(frame.labelSwapped, artwork, queuePosition) {
        if (frame.labelSwapped && queuePosition != settledQueue) {
            settledQueue = queuePosition
            lastShownArtwork = artwork
        }
    }
    LaunchedEffect(queuePosition) {
        if (queuePosition != initialTransitionKey) {
            triggerMode = CassetteLoadMode.TRACK_SWAP
            trigger += 1
        }
    }

    // 화면이 백그라운드로 가면 시퀀스를 취소하고 끝 상태로 점프한다.
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (controller.active) {
                    soundPlayer.stop()
                    frame = controller.skip()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(entryKey, trigger) {
        val isEntry = trigger == 0
        if (isEntry && entryAlreadyPlayed) {
            controller.markPlayed()
            frame = CassetteLoadSequence.endFrame(CassetteLoadMode.INSERT)
            return@LaunchedEffect
        }
        val started = if (isEntry) {
            controller.onEnter()
        } else {
            when (triggerMode) {
                CassetteLoadMode.REINSERT -> controller.requestReinsert()
                CassetteLoadMode.TRACK_SWAP -> controller.requestTrackSwap()
                CassetteLoadMode.INSERT -> false
            }
        }
        if (isEntry) onEntrySequenceConsumed()
        frame = controller.frame
        if (!started) return@LaunchedEffect

        val mode = controller.mode
        val soundAt = CassetteLoadTimeline.soundStartMs(mode)
        val sealAt = CassetteLoadTimeline.sealMs(mode)
        var soundPlayed = false
        var sealHapticPlayed = false
        var completedNaturally = false
        try {
            var startNanos = 0L
            withFrameNanos { startNanos = it }
            while (true) {
                val now = withFrameNanos { it }
                if (!controller.active) break
                val elapsed = ((now - startNanos) / 1_000_000L).toInt()
                val f = controller.advanceTo(elapsed)
                frame = f
                if (!soundPlayed && elapsed >= soundAt) {
                    soundPlayed = true
                    if (PocketCassSettings.isInsertSoundEnabled(context)) soundPlayer.play(mode)
                }
                if (!sealHapticPlayed && elapsed >= sealAt) {
                    sealHapticPlayed = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                if (!controller.active) {
                    completedNaturally = true
                    break
                }
            }
        } finally {
            if (controller.active) soundPlayer.stop()
        }
        if (completedNaturally && mode == CassetteLoadMode.INSERT) {
            liveMessage = "카세트를 넣었습니다"
        }
    }

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val stackRect = remember { mutableStateOf<Rect?>(null) }
    val windowRect = remember { mutableStateOf<Rect?>(null) }
    val controlsEnabled = frame.controlsEnabled
    val deckVisual = remember(frame) {
        DeckLoadVisual(
            flapOpen = frame.flapOpen,
            clipLift = frame.clipLift,
            cassetteAlpha = frame.cassetteAlpha,
            cassetteSlide = frame.cassetteSlide,
            cassetteScale = frame.cassetteScale,
            dim = frame.deckDim,
            led = frame.led,
            reelsActive = frame.reelsActive
        )
    }
    val requestReinsert: () -> Unit = {
        if (controlsEnabled) {
            triggerMode = CassetteLoadMode.REINSERT
            trigger += 1
        }
    }
    val skipSequence: () -> Unit = {
        if (!controlsEnabled) {
            soundPlayer.stop()
            frame = controller.skip()
        }
    }
    val latestSkip by rememberUpdatedState(skipSequence)
    val onStackRect: (Rect) -> Unit = { stackRect.value = it }
    val onWindowRect: (Rect) -> Unit = { windowRect.value = it }

    Box(
        modifier.fillMaxSize()
            .onGloballyPositioned { rootOrigin = it.localToRoot(Offset.Zero) }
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
        BoxWithConstraints(
            Modifier.fillMaxSize().systemBarsPadding().graphicsLayer {
                // "찰깍" 순간의 미세한 화면 흔들림(±1~2dp, 60ms)
                translationX = frame.shakeX * density
                translationY = frame.shakeY * density
            }
        ) {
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
                        queuePosition = queuePosition,
                        queueCount = queueCount,
                        onPrevious = onSkipPrevious,
                        onNext = onSkipNext,
                        onSettings = onSettings,
                        onCollapse = onCollapse,
                        currentCaseAlpha = frame.stackCurrentAlpha,
                        stackSettle = frame.stackSettle,
                        onCurrentCaseRect = onStackRect,
                        modifier = Modifier.weight(0.47f).fillMaxHeight()
                    )
                    DeckPane(
                        theme = theme,
                        rhythm = rhythm,
                        title = title,
                        isPlaying = isPlaying,
                        hasTrack = hasTrack,
                        progress = progress,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        canSkip = canSkip,
                        clock = clock,
                        badge = badge,
                        artwork = deckArtwork,
                        deckVisual = deckVisual,
                        controlsEnabled = controlsEnabled,
                        onCycleTheme = cycleTheme,
                        onDeckTap = requestReinsert,
                        onEject = onShowAlbum,
                        onPrevious = onSkipPrevious,
                        onTogglePlayback = onTogglePlayback,
                        onStop = onStop,
                        onNext = onSkipNext,
                        onDeckWindowRect = onWindowRect,
                        modifier = Modifier.weight(0.53f).fillMaxHeight()
                    )
                }
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("POCKETCASS", color = Color(0xFFD7D9DC), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                            Text("CASSETTE COLLECTION", color = Color(0xFF70747A), fontSize = 7.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp)
                        }
                        Text(clock, color = Color(0xFFF2F3F5), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        WifiGlyph(Modifier.width(20.dp).height(18.dp))
                        Spacer(Modifier.width(4.dp))
                        PocketIconButton(Icons.Filled.KeyboardArrowDown, "플레이어 접기", onCollapse, tint = Color(0xFF9EA2A8), iconSize = 20.dp, buttonSize = 34.dp)
                        PocketIconButton(Icons.Outlined.Settings, "설정", onSettings, tint = Color(0xFFC9CCD0), iconSize = 18.dp, buttonSize = 34.dp)
                    }
                    Spacer(Modifier.height(4.dp))
                    // v1.0.3: 기기 판이 가로로 눕은 넓은 판(폭:높이 ≈ 1.6)이 되어 화면 폭을 거의 다 쓴다.
                    // zIndex(1f): 아래 컬렉션 스택이 어떤 경우에도 데크 위로 겹쳐 그려지지 않게 한다.
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(0.52f).zIndex(1f)) {
                        val positionRowSpace = 40.dp
                        val deckW = minOf(
                            maxWidth,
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
                                title = title,
                                artwork = deckArtwork,
                                modifier = Modifier.fillMaxWidth().aspectRatio(CASSETTE_DECK_ASPECT),
                                onTap = requestReinsert,
                                onLongPress = cycleTheme,
                                load = deckVisual,
                                onWindowRect = onWindowRect
                            )
                            Spacer(Modifier.height(8.dp))
                            TransportButtonBar(
                                isPlaying = isPlaying,
                                canSkip = canSkip,
                                onPrevious = onSkipPrevious,
                                onTogglePlayback = onTogglePlayback,
                                onStop = onStop,
                                onNext = onSkipNext,
                                onEject = onShowAlbum,
                                onEjectLong = null,
                                enabled = controlsEnabled,
                                modifier = Modifier.fillMaxWidth().aspectRatio(TRANSPORT_BAR_ASPECT)
                            )
                            Spacer(Modifier.height(6.dp))
                            PlaybackPositionRow(
                                isPlaying = isPlaying,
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
                        transitionKey = queuePosition,
                        transitionCount = queueCount,
                        onPrevious = onSkipPrevious,
                        onNext = onSkipNext,
                        currentCaseAlpha = frame.stackCurrentAlpha,
                        settle = frame.stackSettle,
                        onCurrentCaseRect = onStackRect,
                        modifier = Modifier.fillMaxWidth().weight(0.48f)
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
                        onCollapse = onCollapse
                    )
                }
            }
        }

        // 스택에서 뽑아 든 카세트가 데크 앞 슬롯 높이로 날아가는 오버레이(INSERT 비행 중에만)
        if (frame.mode == CassetteLoadMode.INSERT && frame.flyAlpha > 0.003f) {
            val srcRoot = stackRect.value
            val winRoot = windowRect.value
            if (srcRoot != null && winRoot != null) {
                val winLocal = winRoot.translate(-rootOrigin.x, -rootOrigin.y)
                val targetBox = DeckGeometry.cassetteRectInWindow(
                    windowLeft = winLocal.left,
                    windowTop = winLocal.top,
                    windowWidth = winLocal.width,
                    windowHeight = winLocal.height,
                    slide = CassetteLoadTimeline.INSERT_SLIDE_START,
                    scale = CassetteLoadTimeline.INSERT_SCALE_START
                )
                FlyingCassetteOverlay(
                    sourceRect = srcRoot.translate(-rootOrigin.x, -rootOrigin.y),
                    targetRect = Rect(targetBox.left, targetBox.top, targetBox.right, targetBox.bottom),
                    flightT = frame.flightT,
                    alpha = frame.flyAlpha,
                    theme = theme,
                    title = title,
                    artwork = artwork,
                    progress = progress,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 시퀀스 중 화면 아무데나 터치하면 즉시 끝 상태로 점프(애니메이션 취소)
        if (!controlsEnabled) {
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    detectTapGestures(onTap = { latestSkip() })
                }
            )
        }

        // 눈 내림 효과는 설정에서 끄면 컴포지션에서 빠져 프레임 루프와 Canvas 드로잉이 모두 멈춘다.
        if (showSnowfall) {
            SnowfallBackground(isPlaying = isPlaying, rhythm = rhythm, modifier = Modifier.fillMaxSize())
        }

        // 접근성: 시퀀스가 끝나면 "카세트를 넣었습니다"를 한 번 안내(liveRegion)
        Box(
            Modifier.size(1.dp).semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = liveMessage
            }
        )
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
    queuePosition: Int,
    queueCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSettings: () -> Unit,
    onCollapse: () -> Unit,
    currentCaseAlpha: Float,
    stackSettle: Float,
    onCurrentCaseRect: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.pocketPane().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("POCKETCASS", color = Color(0xFFD7D9DC), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Spacer(Modifier.height(1.dp))
                Text("CASSETTE COLLECTION", color = Color(0xFF70747A), fontSize = 7.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp)
            }
            PocketIconButton(Icons.Outlined.Settings, "설정", onSettings, tint = Color(0xFFC9CCD0), iconSize = 18.dp, buttonSize = 34.dp)
        }
        Spacer(Modifier.height(4.dp))
        CassetteCaseStack(
            currentTitle = title,
            currentArtwork = artwork,
            previous = previous,
            next = next,
            transitionKey = queuePosition,
            transitionCount = queueCount,
            onPrevious = onPrevious,
            onNext = onNext,
            currentCaseAlpha = currentCaseAlpha,
            settle = stackSettle,
            onCurrentCaseRect = onCurrentCaseRect,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Spacer(Modifier.height(2.dp))
        TrackInfoRow(
            title = title,
            artist = artist,
            indexText = indexText,
            hasPrevious = previous != null,
            hasNext = next != null,
            onPrevious = onPrevious,
            onNext = onNext,
            onCollapse = onCollapse
        )
    }
}

@Composable
private fun DeckPane(
    theme: PocketCassTheme,
    rhythm: () -> Float,
    title: String,
    isPlaying: Boolean,
    hasTrack: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    canSkip: Boolean,
    clock: String,
    badge: String?,
    artwork: ImageBitmap?,
    deckVisual: DeckLoadVisual,
    controlsEnabled: Boolean,
    onCycleTheme: () -> Unit,
    onDeckTap: () -> Unit,
    onEject: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onDeckWindowRect: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.pocketPane()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
            val positionRowSpace = 40.dp
            // 가로 데크 판(폭:높이 ≈ 1.6): 가용 폭을 최대한 쓰고, 높이가 모자라면 비율에 맞춰 줄인다.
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
                    title = title,
                    artwork = artwork,
                    modifier = Modifier.fillMaxWidth().aspectRatio(CASSETTE_DECK_ASPECT),
                    onTap = onDeckTap,
                    onLongPress = onCycleTheme,
                    load = deckVisual,
                    onWindowRect = onDeckWindowRect
                )
                Spacer(Modifier.height(8.dp))
                TransportButtonBar(
                    isPlaying = isPlaying,
                    canSkip = canSkip,
                    onPrevious = onPrevious,
                    onTogglePlayback = onTogglePlayback,
                    onStop = onStop,
                    onNext = onNext,
                    onEject = onEject,
                    onEjectLong = null,
                    enabled = controlsEnabled,
                    modifier = Modifier.fillMaxWidth().aspectRatio(TRANSPORT_BAR_ASPECT)
                )
                Spacer(Modifier.height(6.dp))
                PlaybackPositionRow(
                    isPlaying = isPlaying,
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

internal fun formatPocketTime(milliseconds: Long): String {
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
 * 시뮬레이션 재생 상태(재생 중·일시정지·정지)와 재생 위치(진행률·경과/전체 시간)를
 * 카세트 데크 아래에 표시합니다.
 */
@Composable
private fun PlaybackPositionRow(
    isPlaying: Boolean,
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
            if (seekable) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
            } else {
                Text(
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
    onCollapse: () -> Unit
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
        Spacer(Modifier.width(4.dp))
        CollapsePill(onCollapse)
    }
}

/** 하단 '접기' 버튼: 화면을 미니 플레이어 바로 접는다. */
@Composable
private fun CollapsePill(onCollapse: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .height(30.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = "플레이어 접기", onClick = onCollapse)
            .padding(start = 10.dp, end = 5.dp)
            .semantics(mergeDescendants = true) { contentDescription = "플레이어 접기" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("접기", color = Color(0xFFC9CCD0), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color(0xFFC9CCD0), modifier = Modifier.size(16.dp))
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

/** 스택에 표시할 세 칸(이전 곡 · 현재 곡 · 다음 곡)의 스냅샷. */
internal data class CaseStackSnapshot(
    val previous: CassetteCard?,
    val currentTitle: String,
    val currentArtwork: ImageBitmap?,
    val next: CassetteCard?,
    val key: String
)

/** 곡이 넘어갈 때 스택이 위(다음 곡) 또는 아래(이전 곡)로 밀려나는 거리(스택 높이 대비 비율). */
private const val STACK_PUSH_TRAVEL = 0.20f
private const val STACK_PUSH_DURATION_MS = 460

/**
 * 3단 입체 카세트 케이스 스택.
 * 가운데 현재 곡이 정면으로 펼쳐지고 위·아래에 이전/다음 곡이 스파인으로 보인다.
 * 곡이 바뀌면 새 스택이 아래에서 위로 밀려 올라오고(old는 위로 밀려 나감) 자리를 잡는다.
 * 세로 스와이프로도 곡을 넘길 수 있다(아래로 끌면 이전 곡, 위로 끌면 다음 곡).
 */
@Composable
internal fun CassetteCaseStack(
    currentTitle: String,
    currentArtwork: ImageBitmap?,
    previous: CassetteCard?,
    next: CassetteCard?,
    transitionKey: Int,
    transitionCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    currentCaseAlpha: Float = 1f,
    settle: Float = 0f,
    onCurrentCaseRect: ((Rect) -> Unit)? = null
) {
    val snapshot = CaseStackSnapshot(previous, currentTitle, currentArtwork, next, key = "$transitionKey|$currentTitle")
    val latestSnapshot by rememberUpdatedState(snapshot)
    var settled by remember { mutableStateOf(snapshot) }
    var settledKey by remember { mutableIntStateOf(transitionKey) }
    var outgoing by remember { mutableStateOf<CaseStackSnapshot?>(null) }
    var slideDirection by remember { mutableIntStateOf(1) }
    val push = remember { Animatable(1f) }

    LaunchedEffect(transitionKey) {
        if (transitionKey == settledKey) {
            // 곡은 그대로인데 제목·아트만 바뀐 경우는 애니메이션 없이 반영한다.
            settled = latestSnapshot
            return@LaunchedEffect
        }
        val old = settled
        // 바로 이전 곡으로 간 경우에만 아래로(이전 곡 방향) 밀고, 그 외(다음 곡·연속 건너뛰기)는 위로 민다.
        val backward = transitionCount > 0 && transitionKey == (settledKey - 1 + transitionCount) % transitionCount
        slideDirection = if (backward) -1 else 1
        outgoing = old
        push.snapTo(0f)
        push.animateTo(1f, tween(durationMillis = STACK_PUSH_DURATION_MS, easing = FastOutSlowInEasing))
        settled = latestSnapshot
        settledKey = transitionKey
        outgoing = null
        push.snapTo(1f)
    }

    BoxWithConstraints(modifier) {
        val stack = CaseStackGeometry.stackSize(maxWidth.value, maxHeight.value)
        val stackW = stack.width.dp
        val stackH = stack.height.dp
        val latestPrevious by rememberUpdatedState(onPrevious)
        val latestNext by rememberUpdatedState(onNext)
        val latestOnCaseRect by rememberUpdatedState(onCurrentCaseRect)
        val travelPx = with(LocalDensity.current) { (stackH * STACK_PUSH_TRAVEL).toPx() }
        val settleAmount = settle.coerceIn(0f, 1f)
        val settlePx = with(LocalDensity.current) { (settleAmount * 4f).dp.toPx() }
        val settleScale = 1f - settleAmount * 0.025f
        Box(
            Modifier
                .size(stackW, stackH)
                .align(Alignment.Center)
                // 곡 전환 때 위로 밀려 나가는 스택 카드가 스택 영역 밖(데크 판 위)을 덮지 못하게 자기 영역에서 자른다.
                .clipToBounds()
                .onGloballyPositioned { coords ->
                    val cb = latestOnCaseRect ?: return@onGloballyPositioned
                    val b = coords.boundsInRoot()
                    val top = b.top + b.height * CaseStackGeometry.CUR_TOP
                    val bottom = b.top + b.height * CaseStackGeometry.curBottom()
                    cb(Rect(b.left, top, b.right, bottom))
                }
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragCancel = { total = 0f },
                        onDragEnd = {
                            when (CaseStackGeometry.dragIntent(total, 36.dp.toPx())) {
                                CaseStackGeometry.DragIntent.PREVIOUS -> latestPrevious()
                                CaseStackGeometry.DragIntent.NEXT -> latestNext()
                                CaseStackGeometry.DragIntent.NONE -> Unit
                            }
                            total = 0f
                        },
                        onVerticalDrag = { change, dragAmount ->
                            total += dragAmount
                            change.consume()
                        }
                    )
                }
        ) {
            val old = outgoing
            if (old == null) {
                CaseStackLayer(
                    snapshot = snapshot,
                    stackWidth = stackW,
                    stackHeight = stackH,
                    currentCaseAlpha = currentCaseAlpha,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        translationY = settlePx
                        scaleX = settleScale
                        scaleY = settleScale
                    }
                )
            } else {
                val t = push.value
                val dir = slideDirection
                CaseStackLayer(
                    snapshot = old,
                    stackWidth = stackW,
                    stackHeight = stackH,
                    currentCaseAlpha = currentCaseAlpha,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        translationY = -dir * travelPx * t
                        alpha = 1f - t
                    }
                )
                CaseStackLayer(
                    snapshot = snapshot,
                    stackWidth = stackW,
                    stackHeight = stackH,
                    currentCaseAlpha = currentCaseAlpha,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        translationY = dir * travelPx * (1f - t)
                        alpha = t
                    }
                )
            }
        }
    }
}

/** 스택 한 겹(캔버스 그림 + 스파인 라벨)을 그린다. 전환 중에는 위·아래로 밀리는 두 겹으로 쓴다. */
@Composable
private fun CaseStackLayer(
    snapshot: CaseStackSnapshot,
    stackWidth: Dp,
    stackHeight: Dp,
    modifier: Modifier = Modifier,
    currentCaseAlpha: Float = 1f
) {
    Box(modifier.clipToBounds()) {
        Canvas(Modifier.fillMaxSize()) {
            drawCaseStackCanvas(
                previous = snapshot.previous,
                currentArtwork = snapshot.currentArtwork,
                next = snapshot.next,
                currentCaseAlpha = currentCaseAlpha
            )
        }
        val stackHv = stackHeight.value
        val stackWv = stackWidth.value
        val labelTitleSize: TextUnit = (stackHv * 0.042f).coerceIn(9f, 15f).sp
        val labelSmallSize: TextUnit = (stackHv * 0.032f).coerceIn(7.5f, 11f).sp
        snapshot.previous?.let { card ->
            CaseLabelRow(
                card = card,
                titleSize = labelTitleSize,
                smallSize = labelSmallSize,
                modifier = Modifier
                    .offset(x = (stackWv * 0.085f).dp, y = (stackHv * 0.026f).dp)
                    .width((stackWv * 0.83f).dp)
                    .height((stackHv * 0.068f).dp)
            )
        }
        snapshot.next?.let { card ->
            CaseLabelRow(
                card = card,
                titleSize = labelTitleSize,
                smallSize = labelSmallSize,
                modifier = Modifier
                    .offset(x = (stackWv * 0.085f).dp, y = (stackHv * 0.902f).dp)
                    .width((stackWv * 0.83f).dp)
                    .height((stackHv * 0.068f).dp)
            )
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
    next: CassetteCard?,
    currentCaseAlpha: Float = 1f
) {
    val stackWidth = size.width
    val stackHeight = size.height
    val centerX = stackWidth / 2f

    val prevTop = stackHeight * CaseStackGeometry.PREV_TOP
    val prevHeight = stackHeight * CaseStackGeometry.PREV_HEIGHT
    val curTop = stackHeight * CaseStackGeometry.CUR_TOP
    val curHeight = stackHeight * CaseStackGeometry.CUR_HEIGHT
    val nextTop = stackHeight * CaseStackGeometry.NEXT_TOP
    val nextHeight = stackHeight * CaseStackGeometry.NEXT_HEIGHT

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
    // 카세트를 집어 드는 동안(삽입 연출)에는 이 케이스가 사라진 뒤 들어오고, 문이 닫히면 다시 돌아온다.
    val caseAlpha = currentCaseAlpha.coerceIn(0f, 1f)
    if (caseAlpha > 0.003f) {
        val outerLeft = centerX - stackWidth / 2f
        val outerTop = curTop
        val layered = caseAlpha < 0.999f
        if (layered) {
            val layerPaint = Paint().apply { alpha = caseAlpha }
            val bounds = Rect(
                outerLeft - 8.dp.toPx(),
                outerTop - 8.dp.toPx(),
                outerLeft + stackWidth + 8.dp.toPx(),
                outerTop + curHeight + 8.dp.toPx()
            )
            drawContext.canvas.saveLayer(bounds, layerPaint)
        }
        drawCurrentCase(
            currentArtwork = currentArtwork,
            stackWidth = stackWidth,
            curHeight = curHeight,
            outerLeft = outerLeft,
            outerTop = outerTop
        )
        if (layered) drawContext.canvas.restore()
    }
}

/** 3단 스택 가운데의 현재 곡 케이스(투명 플라스틱 + 앨범 아트) 한 겹. */
private fun DrawScope.drawCurrentCase(
    currentArtwork: ImageBitmap?,
    stackWidth: Float,
    curHeight: Float,
    outerLeft: Float,
    outerTop: Float
) {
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
    onEjectLong: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(10.dp)
    // 로딩 시퀀스 동안에는 비활성(알파 0.4)으로 두고, TalkBack이 비활성 버튼을 읽지 않도록
    // 접근성 트리에서도 통째로 숨긴다. 끝나면 다시 활성화된다.
    val containerModifier = if (enabled) {
        modifier.alpha(1f)
    } else {
        modifier.alpha(0.4f).clearAndSetSemantics { }
    }
    Box(
        containerModifier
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
                enabled = enabled && canSkip,
                onClick = onPrevious,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PhysicalTransportButton(
                glyph = if (isPlaying) TransportGlyph.PAUSE else TransportGlyph.PLAY,
                enabled = enabled,
                accent = isPlaying,
                onClick = onTogglePlayback,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PhysicalTransportButton(
                glyph = TransportGlyph.STOP,
                enabled = enabled,
                onClick = onStop,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PhysicalTransportButton(
                glyph = TransportGlyph.FORWARD,
                enabled = enabled && canSkip,
                onClick = onNext,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PhysicalTransportButton(
                glyph = TransportGlyph.EJECT,
                enabled = enabled,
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
    accent: Boolean = false,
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
                if (accent) {
                    // 재생 중 표시: 버튼 아래쪽에 민트빛 글로우 바
                    val cy = size.height
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Accent.copy(alpha = 0.42f), Color.Transparent),
                            center = Offset(size.width / 2f, cy),
                            radius = size.width * 0.50f
                        ),
                        radius = size.width * 0.50f,
                        center = Offset(size.width / 2f, cy)
                    )
                    val barW = size.width * 0.58f
                    val barH = 2.4.dp.toPx()
                    drawRoundRect(
                        color = Accent,
                        topLeft = Offset((size.width - barW) / 2f, cy - barH * 1.4f),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barH / 2f)
                    )
                }
                drawTransportGlyph(
                    glyph,
                    when {
                        accent -> Accent
                        enabled -> Color(0xFFF4F5F7)
                        else -> Color(0xFFF4F5F7).copy(alpha = 0.30f)
                    }
                )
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
