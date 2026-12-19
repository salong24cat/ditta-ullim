package com.wavepocket.pocketcass

import android.graphics.Color as GColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay

/** 데모 화면 모드. 카세트(메인) · 앨범 아트 뷰 · 미니 플레이어(접힘). */
private enum class DemoScreenMode { CASSETTE, ALBUM, COLLAPSED }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(GColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(GColor.TRANSPARENT)
        )
        setContent { PocketCassDemoApp() }
    }
}

/**
 * 시뮬레이션 플레이어([DemoPlayer], 순수 로직·단위 테스트 대상)의 상태를 Compose가
 * 관찰할 수 있게 비춰 주는 얇은 상태 홀더. 로직은 모두 [DemoPlayer] 안에 있다.
 */
@Stable
internal class DemoPlayerUiState(val player: DemoPlayer) {
    var index by mutableIntStateOf(player.index)
        private set
    var isPlaying by mutableStateOf(player.isPlaying)
        private set
    var positionMs by mutableLongStateOf(player.positionMs)
        private set

    val count: Int get() = player.count
    val durationMs: Long get() = player.durationMs
    val progress: Float get() = player.progress

    private fun sync() {
        index = player.index
        isPlaying = player.isPlaying
        positionMs = player.positionMs
    }

    fun togglePlayback() {
        player.togglePlayback()
        sync()
    }

    fun next() {
        player.next()
        sync()
    }

    fun previous() {
        player.previous()
        sync()
    }

    fun stop() {
        player.stop()
        sync()
    }

    fun tick() {
        player.tick()
        sync()
    }
}

@Composable
internal fun PocketCassDemoApp() {
    val context = LocalContext.current.applicationContext
    var showSnowfall by remember { mutableStateOf(PocketCassSettings.isSnowfallEnabled(context)) }
    var insertSound by remember { mutableStateOf(PocketCassSettings.isInsertSoundEnabled(context)) }
    var showSettings by remember { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(DemoScreenMode.CASSETTE) }
    // 카세트 화면 진입 횟수(entryKey). 카세트 화면에 새로 들어올 때마다 로딩 연출을 다시 재생한다.
    var cassetteEntry by rememberSaveable { mutableIntStateOf(1) }
    // 이미 로딩 연출을 소비한 entryKey — 재구성(activity 재생성)에서 중복 재생을 막는다.
    var cassetteEntryPlayed by rememberSaveable { mutableIntStateOf(0) }

    val state = remember { DemoPlayerUiState(DemoPlayer(sampleTracks())) }
    // 외부 네트워크·파일 없이 앱 안에서 그려 내는 코믹 아트 8장.
    val artworks = remember {
        state.player.tracks.mapIndexed { i, track -> DemoArtwork.create(i, track.title, track.artist) }
    }

    // 2.5초마다 한 틱 진행. 곡이 끝나면 DemoPlayer가 다음 곡으로 넘긴다.
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) return@LaunchedEffect
        while (true) {
            delay(DemoPlayer.DEFAULT_TICK_MS)
            state.tick()
        }
    }

    // 앨범 아트 뷰·미니 플레이어에서 카세트 화면으로 돌아온다. 돌아올 때마다 로딩 연출을 재생한다.
    val returnToCassette: () -> Unit = {
        if (mode != DemoScreenMode.CASSETTE) {
            mode = DemoScreenMode.CASSETTE
            cassetteEntry += 1
        }
    }
    BackHandler(enabled = mode != DemoScreenMode.CASSETTE) { returnToCassette() }

    val updateSnowfall: (Boolean) -> Unit = { enabled ->
        showSnowfall = enabled
        PocketCassSettings.setSnowfallEnabled(context, enabled)
    }
    val updateInsertSound: (Boolean) -> Unit = { enabled ->
        insertSound = enabled
        PocketCassSettings.setInsertSoundEnabled(context, enabled)
    }

    val index = state.index
    val current = state.player.tracks[index]
    val currentArtwork = artworks[index]
    val previousTrack = state.player.trackAt(-1)
    val nextTrack = state.player.trackAt(1)
    val previousCard = CassetteCard(
        number = previousTrack.number,
        title = previousTrack.title,
        artist = previousTrack.artist,
        artwork = artworks[previousTrack.number - 1]
    )
    val nextCard = CassetteCard(
        number = nextTrack.number,
        title = nextTrack.title,
        artist = nextTrack.artist,
        artwork = artworks[nextTrack.number - 1]
    )
    val indexText = "${index + 1} / ${state.count}"

    when (mode) {
        DemoScreenMode.CASSETTE -> PocketCassScreen(
            title = current.title,
            artist = current.artist,
            artwork = currentArtwork,
            previous = previousCard,
            next = nextCard,
            queuePosition = index + 1,
            queueCount = state.count,
            progress = state.progress,
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            isPlaying = state.isPlaying,
            showSnowfall = showSnowfall,
            onTogglePlayback = state::togglePlayback,
            onStop = state::stop,
            onSkipPrevious = state::previous,
            onSkipNext = state::next,
            onShowAlbum = { mode = DemoScreenMode.ALBUM },
            onSettings = { showSettings = true },
            onCollapse = { mode = DemoScreenMode.COLLAPSED },
            entryKey = cassetteEntry,
            entryAlreadyPlayed = cassetteEntryPlayed == cassetteEntry,
            onEntrySequenceConsumed = { cassetteEntryPlayed = cassetteEntry }
        )

        DemoScreenMode.ALBUM -> DemoAlbumArtView(
            track = current,
            artwork = currentArtwork,
            indexText = indexText,
            progress = state.progress,
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            isPlaying = state.isPlaying,
            showSnowfall = showSnowfall,
            onTogglePlayback = state::togglePlayback,
            onStop = state::stop,
            onPrevious = state::previous,
            onNext = state::next,
            onInsertCassette = { returnToCassette() },
            onSettings = { showSettings = true }
        )

        DemoScreenMode.COLLAPSED -> DemoMiniPlayer(
            track = current,
            artwork = currentArtwork,
            indexText = indexText,
            progress = state.progress,
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            isPlaying = state.isPlaying,
            showSnowfall = showSnowfall,
            onTogglePlayback = state::togglePlayback,
            onExpand = { returnToCassette() },
            onSettings = { showSettings = true }
        )
    }

    if (showSettings) {
        PocketCassSettingsDialog(
            showSnowfall = showSnowfall,
            onSnowfallChange = updateSnowfall,
            insertSound = insertSound,
            onInsertSoundChange = updateInsertSound,
            onDismiss = { showSettings = false }
        )
    }
}

// ---------------------------------------------------------------------------
// 공통 배경·버튼
// ---------------------------------------------------------------------------

private fun Modifier.pocketDemoBackdrop(): Modifier = this
    .fillMaxSize()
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

@Composable
private fun RoundPillButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    icon: ImageVector? = null,
    label: String? = null,
    size: Int = 52
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = if (label != null) RoundedCornerShape(50) else CircleShape
    val background = if (accent) {
        Brush.verticalGradient(listOf(Color(0xFF37F0C0), Color(0xFF20B893)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF2B2E33), Color(0xFF191B1E)))
    }
    Row(
        modifier
            .height(if (label != null) 44.dp else size.dp)
            .then(if (label != null) Modifier else Modifier.width(size.dp))
            .clip(shape)
            .background(background, shape)
            .border(1.dp, Color.White.copy(alpha = if (accent) 0.30f else 0.12f), shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
            .semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
            .padding(horizontal = if (label != null) 16.dp else 0.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (accent) Color(0xFF07231C) else Color(0xFFE6E8EB),
                modifier = Modifier.size(if (label != null) 18.dp else 24.dp)
            )
        }
        if (label != null) {
            Spacer(Modifier.width(4.dp))
            Text(label, color = if (accent) Color(0xFF07231C) else Color(0xFFE6E8EB), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SettingsGearButton(onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = "설정 열기", onClick = onSettings)
            .semantics(mergeDescendants = true) { contentDescription = "설정" },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Outlined.Settings, contentDescription = null, tint = Color(0xFFC9CCD0), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun DemoProgressRail(
    isPlaying: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    val fraction = if (durationMs > 0L) progress.coerceIn(0f, 1f) else 0f
    val accentColor = Accent
    val secondaryColor = SecondaryAccent
    val statusText = when {
        isPlaying -> "재생 중"
        durationMs > 0L -> "일시정지"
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
                drawCircle(color = Color(0xFFF5F8FF), radius = thumbR, center = Offset(thumbX, cy))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(statusColor))
            Spacer(Modifier.width(5.dp))
            Text(statusText, color = statusColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Text(
                "${formatPocketTime(positionMs)} / ${formatPocketTime(durationMs)}",
                color = Color(0xFF9A9DA2),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

// ---------------------------------------------------------------------------
// ⏏ 앨범 아트 뷰 (심플 모드)
// ---------------------------------------------------------------------------

@Composable
private fun DemoAlbumArtView(
    track: DemoTrack,
    artwork: ImageBitmap,
    indexText: String,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    showSnowfall: Boolean,
    onTogglePlayback: () -> Unit,
    onStop: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onInsertCassette: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rhythm = rememberDemoRhythm(isPlaying)
    Box(modifier.pocketDemoBackdrop()) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("POCKETCASS", color = Color(0xFFD7D9DC), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("ALBUM VIEW", color = Color(0xFF70747A), fontSize = 7.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp)
                }
                RoundPillButton(
                    onClick = onInsertCassette,
                    contentDescription = "카세트 넣기 · 카세트 화면으로 돌아가기",
                    icon = Icons.Filled.KeyboardArrowUp,
                    label = "카세트 넣기"
                )
                Spacer(Modifier.width(4.dp))
                SettingsGearButton(onSettings)
            }
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(1f).padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                val side = minOf(maxWidth, maxHeight)
                val shape = RoundedCornerShape(20.dp)
                Image(
                    bitmap = artwork,
                    contentDescription = "앨범 아트 · ${track.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(side)
                        .clip(shape)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                )
            }
            Text(
                track.title,
                color = Color(0xFFECEDEF),
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(track.artist, color = Color(0xFF9A9DA2), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text("   ·   ", color = Color(0xFF5C5F64), fontSize = 12.sp)
                Text(indexText, color = Color(0xFF9A9DA2), fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(12.dp))
            DemoProgressRail(
                isPlaying = isPlaying,
                progress = progress,
                positionMs = positionMs,
                durationMs = durationMs,
                modifier = Modifier.fillMaxWidth(0.9f)
            )
            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundPillButton(onClick = onPrevious, contentDescription = "이전 곡", icon = Icons.Filled.SkipPrevious, size = 48)
                RoundPillButton(
                    onClick = onTogglePlayback,
                    contentDescription = if (isPlaying) "일시정지" else "재생",
                    icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    accent = true,
                    size = 60
                )
                RoundPillButton(onClick = onStop, contentDescription = "정지", icon = Icons.Filled.Stop, size = 48)
                RoundPillButton(onClick = onNext, contentDescription = "다음 곡", icon = Icons.Filled.SkipNext, size = 48)
            }
            Spacer(Modifier.height(8.dp))
        }
        if (showSnowfall) {
            SnowfallBackground(isPlaying = isPlaying, rhythm = rhythm, modifier = Modifier.fillMaxSize())
        }
    }
}

// ---------------------------------------------------------------------------
// 접기 → 미니 플레이어
// ---------------------------------------------------------------------------

@Composable
private fun DemoMiniPlayer(
    track: DemoTrack,
    artwork: ImageBitmap,
    indexText: String,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    showSnowfall: Boolean,
    onTogglePlayback: () -> Unit,
    onExpand: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rhythm = rememberDemoRhythm(isPlaying)
    Box(modifier.pocketDemoBackdrop()) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("POCKETCASS", color = Color(0xFFD7D9DC), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("MINI PLAYER", color = Color(0xFF70747A), fontSize = 7.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp)
                }
                SettingsGearButton(onSettings)
            }
            Spacer(Modifier.weight(1f))
            val interaction = remember { MutableInteractionSource() }
            val cardShape = RoundedCornerShape(22.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(Brush.verticalGradient(listOf(Color(0xF01D1E22), Color(0xF0121316))), cardShape)
                    .border(1.dp, Color.White.copy(alpha = 0.055f), cardShape)
                    .clickable(interactionSource = interaction, indication = null, onClickLabel = "플레이어 펼치기", onClick = onExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val artShape = RoundedCornerShape(12.dp)
                    Image(
                        bitmap = artwork,
                        contentDescription = "앨범 아트 · ${track.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(artShape).border(1.dp, Color.White.copy(alpha = 0.14f), artShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = Color(0xFFECEDEF), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, color = Color(0xFF9A9DA2), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(indexText, color = Color(0xFF9A9DA2), fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                    RoundPillButton(
                        onClick = onTogglePlayback,
                        contentDescription = if (isPlaying) "일시정지" else "재생",
                        icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        accent = true,
                        size = 48
                    )
                    Spacer(Modifier.width(8.dp))
                    RoundPillButton(
                        onClick = onExpand,
                        contentDescription = "플레이어 펼치기",
                        icon = Icons.Filled.KeyboardArrowUp,
                        label = "펼치기"
                    )
                }
                Spacer(Modifier.height(8.dp))
                DemoProgressRail(
                    isPlaying = isPlaying,
                    progress = progress,
                    positionMs = positionMs,
                    durationMs = durationMs
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "접힌 상태입니다. '펼치기'를 누르면 카세트 화면으로 돌아갑니다.",
                color = Color(0xFF70747A),
                fontSize = 10.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
        }
        if (showSnowfall) {
            SnowfallBackground(isPlaying = isPlaying, rhythm = rhythm, modifier = Modifier.fillMaxSize())
        }
    }
}

// ---------------------------------------------------------------------------
// 설정 시트 (눈 내림 효과 · 넣는 소리)
// ---------------------------------------------------------------------------

@Composable
private fun PocketCassSettingsDialog(
    showSnowfall: Boolean,
    onSnowfallChange: (Boolean) -> Unit,
    insertSound: Boolean,
    onInsertSoundChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        val panelShape = RoundedCornerShape(24.dp)
        val rowShape = RoundedCornerShape(14.dp)
        val rowInteraction = remember { MutableInteractionSource() }
        val soundRowInteraction = remember { MutableInteractionSource() }
        val closeInteraction = remember { MutableInteractionSource() }
        Column(
            Modifier
                .width(340.dp)
                .clip(panelShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF1D2026), Color(0xFF121418))), panelShape)
                .border(1.dp, Color.White.copy(alpha = 0.12f), panelShape)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text("PocketCass 설정", color = Color(0xFFECEDEF), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text("XMAS 60 독립 데모", color = Color(0xFF70747A), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(14.dp))

            // 접근성: 행 전체가 하나의 스위치(contentDescription + stateDescription), 최소 높이 52dp.
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(rowShape)
                    .background(Color.White.copy(alpha = 0.045f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), rowShape)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "눈 내림 효과"
                        stateDescription = if (showSnowfall) "켜짐" else "꺼짐"
                        role = Role.Switch
                    }
                    .clickable(interactionSource = rowInteraction, indication = null, role = Role.Switch) {
                        onSnowfallChange(!showSnowfall)
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("눈 내림 효과", color = Color(0xFFECEDEF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (showSnowfall) "켜짐 · 화면에 눈송이가 내립니다" else "꺼짐 · 눈 내림 레이어가 멈춥니다",
                        color = Color(0xFF9A9DA2),
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = showSnowfall,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF07231C),
                        checkedTrackColor = Accent,
                        checkedBorderColor = Accent,
                        uncheckedThumbColor = Color(0xFF9EA2A8),
                        uncheckedTrackColor = Color(0xFF2B2E33),
                        uncheckedBorderColor = Color(0xFF5C5F64)
                    ),
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }
            Spacer(Modifier.height(10.dp))
            // 넣는 소리: 카세트 삽입 "탁-탁-찰깍" 합성음(모터 윙 포함) 스위치. 같은 설계(52dp, Switch 역할, 상태 설명).
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(rowShape)
                    .background(Color.White.copy(alpha = 0.045f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), rowShape)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "넣는 소리"
                        stateDescription = if (insertSound) "켜짐" else "꺼짐"
                        role = Role.Switch
                    }
                    .clickable(interactionSource = soundRowInteraction, indication = null, role = Role.Switch) {
                        onInsertSoundChange(!insertSound)
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("넣는 소리", color = Color(0xFFECEDEF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (insertSound) "켜짐 · 카세트를 넣을 때 탁-탁-찰깍 소리가 납니다" else "꺼짐 · 소리 없이 연출만 재생합니다",
                        color = Color(0xFF9A9DA2),
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = insertSound,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF07231C),
                        checkedTrackColor = Accent,
                        checkedBorderColor = Accent,
                        uncheckedThumbColor = Color(0xFF9EA2A8),
                        uncheckedTrackColor = Color(0xFF2B2E33),
                        uncheckedBorderColor = Color(0xFF5C5F64)
                    ),
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "끄면 눈 내림 효과가 화면 구성에서 빠져 애니메이션 루프가 실제로 멈추고, 켜면 바로 나타납니다. 넣는 소리를 꺼도 프론트 로딩 연출과 진동은 그대로이고 소리만 나지 않습니다. 앱을 다시 열어도 설정이 유지됩니다.",
                color = Color(0xFF70747A),
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .align(Alignment.End)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(interactionSource = closeInteraction, indication = null, role = Role.Button, onClick = onDismiss)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "설정 닫기" },
                contentAlignment = Alignment.Center
            ) {
                Text("닫기", color = Color(0xFFECEDEF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
