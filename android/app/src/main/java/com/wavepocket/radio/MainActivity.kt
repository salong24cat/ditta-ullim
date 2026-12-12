package com.wavepocket.radio

import android.Manifest
import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Shapes
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.cast.MediaRouteButtonFactory
import androidx.mediarouter.app.MediaRouteButton
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.roundToInt
import java.time.LocalDate
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private enum class VisualTheme(val title: String, val subtitle: String) {
    CLEAN("클린 뮤직", "차콜 · 글래스 · 미니멀"),
    SOFT_NEO("SOFT NEO", "CHARCOAL · LIME · PERIWINKLE"),
    MEMPHIS("MODERN MEMPHIS", "SHAPES · GRAPHIC · POP"),
    ARCADE("WINDOWS 95 × ARCADE", "PIXEL · RETRO · NEON")
}

private data class UiPalette(
    val theme: VisualTheme,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val accent: Color,
    val secondary: Color,
    val tertiary: Color,
    val muted: Color,
    val text: Color,
    val outline: Color
)

private fun paletteFor(theme: VisualTheme): UiPalette = when (theme) {
    VisualTheme.CLEAN -> UiPalette(theme, Color(0xFF06070C), Color(0xFF101322), Color(0xFF1B1F31), Color(0xFFA98BFF), Color(0xFF4FE3C1), Color(0xFFF777AE), Color(0xFF9A9DB4), Color(0xFFF6F4FF), Color(0xFF2B2F45))
    VisualTheme.SOFT_NEO -> UiPalette(theme, Color(0xFF17191F), Color(0xFF252832), Color(0xFF343945), Color(0xFFC9F36A), Color(0xFFAFBCFF), Color(0xFFFFD45C), Color(0xFFAEB3BF), Color(0xFFF7F7F1), Color(0xFF4D5360))
    VisualTheme.MEMPHIS -> UiPalette(theme, Color(0xFF191922), Color(0xFF272738), Color(0xFF39394D), Color(0xFFFF6D72), Color(0xFFA9B4FF), Color(0xFFFFDE59), Color(0xFFB5B6C7), Color(0xFFFFFCF4), Color(0xFFFFDE59))
    VisualTheme.ARCADE -> UiPalette(theme, Color(0xFF071C24), Color(0xFF0D3540), Color(0xFF1A5360), Color(0xFFFF4FA3), Color(0xFF28D8D2), Color(0xFFF5EE58), Color(0xFFA9CDD0), Color(0xFFF4FCF7), Color(0xFF28D8D2))
}

private val LocalThemePalette = staticCompositionLocalOf { paletteFor(VisualTheme.CLEAN) }
private val ThemeMonoFont: FontFamily @Composable get() = FontFamily.Monospace
private val ThemeDisplayFont: FontFamily @Composable get() = if (LocalThemePalette.current.theme == VisualTheme.ARCADE) FontFamily.Monospace else FontFamily.SansSerif
internal val Background: Color @Composable get() = LocalThemePalette.current.background
internal val SurfaceColor: Color @Composable get() = LocalThemePalette.current.surface
internal val SurfaceRaised: Color @Composable get() = LocalThemePalette.current.surfaceRaised
internal val Accent: Color @Composable get() = LocalThemePalette.current.accent
internal val SecondaryAccent: Color @Composable get() = LocalThemePalette.current.secondary
internal val TertiaryAccent: Color @Composable get() = LocalThemePalette.current.tertiary
internal val Muted: Color @Composable get() = LocalThemePalette.current.muted
internal val TextPrimary: Color @Composable get() = LocalThemePalette.current.text
internal val OutlineColor: Color @Composable get() = LocalThemePalette.current.outline

// ───────────────────────────── glass / cosmic design system ─────────────────────────────

private val GlassBase = Color(0xFF0B0E18)
private val GlassDialogBase = Color(0xEE0C0F1C)
private val GlassDialogShape = RoundedCornerShape(26.dp)

private fun glassDialogModifier(): Modifier = Modifier.border(
    1.dp,
    Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.26f),
        0.5f to Color.White.copy(alpha = 0.10f),
        1f to Color.White.copy(alpha = 0.04f)
    ),
    GlassDialogShape
)
private val CosmicViolet = Color(0xFF9B7BFF)
private val CosmicEmerald = Color(0xFF2FE3B4)
private val CosmicRose = Color(0xFFF05A9E)
private val CosmicDeep = Color(0xFF06070C)

private fun DrawScope.cosmicGlow(color: Color, center: Offset, radius: Float, alpha: Float) {
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.40f), Color.Transparent),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

/** Deep space + emerald sea gradient with a few faint stars, used as the app backdrop. */
private fun Modifier.cosmicCanvas(): Modifier = drawWithCache {
    val starField = java.util.Random(20261213L).let { random ->
        List(58) { Triple(random.nextFloat(), random.nextFloat(), 0.5f + random.nextFloat() * 1.2f) }
    }
    onDrawBehind {
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF07060F),
                0.42f to Color(0xFF0A0A18).copy(alpha = 1f),
                0.72f to Color(0xFF081019),
                1f to Color(0xFF04100E),
                startY = 0f,
                endY = size.height
            )
        )
        cosmicGlow(CosmicViolet, Offset(size.width * 0.10f, size.height * 0.02f), size.width * 0.95f, 0.30f)
        cosmicGlow(CosmicRose, Offset(size.width * 0.98f, size.height * 0.14f), size.width * 0.62f, 0.15f)
        cosmicGlow(CosmicEmerald, Offset(size.width * 0.94f, size.height * 0.70f), size.width * 0.80f, 0.16f)
        cosmicGlow(Color(0xFF2563EB), Offset(size.width * 0.02f, size.height * 0.94f), size.width * 0.72f, 0.17f)
        starField.forEach { (x, y, radius) ->
            drawCircle(Color.White.copy(alpha = 0.15f), radius, Offset(size.width * x, size.height * y))
        }
    }
}

/** Translucent liquid-glass layer: dark tint + top-left to bottom-right 1dp light edge. */
private fun Modifier.glass(
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = Color.White,
    tintAlpha: Float = 0.06f,
    strokeAlpha: Float = 0.34f
): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(
            listOf(
                GlassBase.copy(alpha = 0.80f),
                GlassBase.copy(alpha = 0.62f),
                GlassBase.copy(alpha = 0.46f)
            )
        )
    )
    .background(Brush.verticalGradient(listOf(tint.copy(alpha = tintAlpha), Color.Transparent)))
    .border(
        1.dp,
        Brush.linearGradient(
            0f to Color.White.copy(alpha = strokeAlpha),
            0.45f to Color.White.copy(alpha = strokeAlpha * 0.28f),
            1f to Color.White.copy(alpha = 0.04f)
        ),
        shape
    )

/** Hairline seek / volume bar with a white thumb, used instead of the chunky Material slider. */
@Composable
private fun ThinSeekBar(
    fraction: Float,
    enabled: Boolean,
    accentStart: Color,
    accentEnd: Color,
    onScrub: (Float) -> Unit,
    modifier: Modifier = Modifier,
    trackHeight: Dp = 3.dp,
    thumbRadius: Dp = 6.dp
) {
    var widthPx by remember { mutableStateOf(1f) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val shown = (dragFraction ?: fraction).coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(26.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downFraction = (down.position.x / widthPx).coerceIn(0f, 1f)
                    dragFraction = downFraction
                    onScrub(downFraction)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        val moved = (change.position.x / widthPx).coerceIn(0f, 1f)
                        dragFraction = moved
                        onScrub(moved)
                        change.consume()
                    }
                    dragFraction = null
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            val centerY = size.height / 2f
            val thickness = trackHeight.toPx()
            val corner = CornerRadius(thickness / 2f)
            val thumbPx = thumbRadius.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.15f),
                topLeft = Offset(0f, centerY - thickness / 2f),
                size = Size(size.width, thickness),
                cornerRadius = corner
            )
            if (shown > 0.001f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(accentStart, accentEnd)),
                    topLeft = Offset(0f, centerY - thickness / 2f),
                    size = Size(size.width * shown, thickness),
                    cornerRadius = corner
                )
            }
            if (enabled) {
                val thumbX = (size.width * shown).coerceIn(thumbPx, (size.width - thumbPx).coerceAtLeast(thumbPx))
                drawCircle(Color.White, radius = thumbPx, center = Offset(thumbX, centerY))
                drawCircle(accentEnd.copy(alpha = 0.22f), radius = thumbPx * 2.1f, center = Offset(thumbX, centerY))
            }
        }
    }
}

@Composable
private fun GlassPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Center,
    content: @Composable RowScope.() -> Unit
) {
    val accent = Accent
    val secondary = SecondaryAccent
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (emphasized) Brush.linearGradient(listOf(accent, secondary))
                else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.03f)))
            )
            .border(
                1.dp,
                if (emphasized) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = horizontalArrangement,
        content = content
    )
}

@Composable
private fun StageChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(
        modifier
            .glass(shape = RoundedCornerShape(18.dp), tint = tint, tintAlpha = 0.10f, strokeAlpha = 0.22f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = if (enabled) TextPrimary else Muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Compact tool chip with a short token instead of an icon (EQ · speed · A-B · ambience). */
@Composable
private fun ToolChip(
    token: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Accent
    Column(
        modifier
            .glass(
                shape = RoundedCornerShape(16.dp),
                tint = if (active) accent else Color.White,
                tintAlpha = if (active) 0.12f else 0.04f,
                strokeAlpha = if (active) 0.30f else 0.14f
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            token,
            color = if (active) accent else Color.White.copy(alpha = 0.88f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            color = if (active) TextPrimary else Muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Dark translucent glass sheet that rises from the bottom edge (reference sheet styling). */
@Composable
internal fun GlassSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(
                        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                        tintAlpha = 0.09f,
                        strokeAlpha = 0.34f
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .navigationBarsPadding()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Box(
                    Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(2.dp))
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(Modifier.height(16.dp))
                content()
            }
        }
    }
}

@Composable
private fun GlassMiniPlayer(
    title: String,
    artist: String,
    artworkBytes: ByteArray?,
    isPlaying: Boolean,
    progress: Float,
    onTogglePlayback: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val accent = Accent
    val secondary = SecondaryAccent
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .glass(shape = RoundedCornerShape(22.dp), tintAlpha = 0.09f, strokeAlpha = 0.28f)
            .clickable(onClick = onOpenPlayer)
    ) {
        Row(
            Modifier.fillMaxWidth().height(62.dp).padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Artwork(bytes = artworkBytes, size = 42.dp, borderColor = Color.White.copy(alpha = 0.16f), borderWidth = 1.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(artist.ifBlank { "디따울림" }, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onTogglePlayback, modifier = Modifier.size(46.dp)) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "일시정지" else "재생",
                    tint = TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "재생 화면 열기", tint = Muted, modifier = Modifier.size(20.dp))
        }
        Canvas(Modifier.fillMaxWidth().height(2.dp)) {
            drawRect(Color.White.copy(alpha = 0.08f))
            if (progress > 0.001f) {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(accent, secondary)),
                    size = Size(size.width * progress.coerceIn(0f, 1f), size.height)
                )
            }
        }
    }
}

@Composable
private fun SplashOverlay(
    iconAlpha: Float,
    iconScale: Float,
    glowStrength: Float,
    titleAlpha: Float
) {
    val pulseTransition = rememberInfiniteTransition(label = "splash-pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash-pulse-value"
    )
    Box(
        Modifier.fillMaxSize().cosmicCanvas().alpha(iconAlpha.coerceIn(0f, 1f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = (glowStrength * pulse).coerceIn(0f, 1f) }
                        .drawWithCache {
                            val brush = Brush.radialGradient(
                                colors = listOf(
                                    CosmicViolet.copy(alpha = 0.58f),
                                    CosmicEmerald.copy(alpha = 0.24f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.minDimension / 2f
                            )
                            onDrawBehind {
                                drawCircle(
                                    brush = brush,
                                    radius = size.minDimension / 2f,
                                    center = Offset(size.width / 2f, size.height / 2f)
                                )
                            }
                        }
                )
                Image(
                    painter = painterResource(R.drawable.ic_launcher_art),
                    contentDescription = "디따울림",
                    modifier = Modifier
                        .size(184.dp)
                        .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                        .clip(RoundedCornerShape(42.dp))
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "디따울림",
                color = Color(0xFFF6F4FF),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                modifier = Modifier.alpha(titleAlpha.coerceIn(0f, 1f))
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "WAVE POCKET",
                color = CosmicEmerald,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.4.sp,
                modifier = Modifier.alpha((titleAlpha * 0.9f).coerceIn(0f, 1f))
            )
        }
    }
}

class MainActivity : FragmentActivity() {
    var castPlayer by mutableStateOf<MediaController?>(null)
        private set
    var controllerError by mutableStateOf<String?>(null)
        private set
    private var controllerFuture: ListenableFuture<MediaController>? = null

    var pendingStationId by mutableStateOf<String?>(null)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingStationId = intent.getStringExtra(EXTRA_STATION_ID)
        setContent {
            var showSplash by rememberSaveable { mutableStateOf(true) }
            val splashIconAlpha = remember { Animatable(0f) }
            val splashIconScale = remember { Animatable(0.80f) }
            val splashGlow = remember { Animatable(0f) }
            val splashTitle = remember { Animatable(0f) }
            val splashExit = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                if (!showSplash) return@LaunchedEffect
                launch { splashIconAlpha.animateTo(1f, tween(durationMillis = 520, easing = LinearOutSlowInEasing)) }
                launch { splashGlow.animateTo(1f, tween(durationMillis = 760, easing = LinearOutSlowInEasing)) }
                launch { splashTitle.animateTo(1f, tween(durationMillis = 560, delayMillis = 260, easing = LinearOutSlowInEasing)) }
                splashIconScale.animateTo(1f, tween(durationMillis = 1180, easing = FastOutSlowInEasing))
                delay(120)
                splashExit.animateTo(1f, tween(durationMillis = 440, easing = FastOutSlowInEasing))
                showSplash = false
            }
            Box(Modifier.fillMaxSize().background(CosmicDeep)) {
                val activePlayer = castPlayer
                if (activePlayer != null) {
                    WavePocketApp(this@MainActivity, activePlayer)
                } else {
                    ControllerConnectionScreen(controllerError, ::retryController)
                }
                if (showSplash) {
                    SplashOverlay(
                        iconAlpha = splashIconAlpha.value * (1f - splashExit.value),
                        iconScale = splashIconScale.value * (1f - 0.10f * splashExit.value),
                        glowStrength = splashGlow.value * (1f - splashExit.value),
                        titleAlpha = splashTitle.value * (1f - splashExit.value)
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        connectController()
    }

    private fun connectController() {
        controllerError = null
        val future = runCatching {
            val token = SessionToken(this, ComponentName(this, ScheduledPlaybackService::class.java))
            MediaController.Builder(this, token).buildAsync()
        }.getOrElse {
            controllerError = "재생 서비스에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요."
            return
        }
        controllerFuture = future
        future.addListener({
            val result = runCatching { future.get() }
            if (controllerFuture !== future) {
                result.getOrNull()?.release()
            } else {
                result.onSuccess { controller ->
                    castPlayer = controller
                    controllerError = null
                }.onFailure {
                    castPlayer = null
                    controllerError = "재생 서비스에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요."
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun retryController() {
        if (!isFinishing && !isDestroyed) connectController()
    }

    override fun onStop() {
        controllerFuture = null
        castPlayer?.release()
        castPlayer = null
        super.onStop()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingStationId = intent.getStringExtra(EXTRA_STATION_ID)
    }

    fun consumePendingStation() {
        pendingStationId = null
    }

    companion object {
        const val EXTRA_STATION_ID = "wavepocket_station_id"
    }
}

@Composable
private fun ControllerConnectionScreen(error: String?, onRetry: () -> Unit) {
    val palette = paletteFor(VisualTheme.CLEAN)
    Column(
        Modifier.fillMaxSize().cosmicCanvas().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_art),
            contentDescription = "디따울림",
            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(20.dp))
        )
        Spacer(Modifier.height(16.dp))
        Text("디따울림", color = palette.text, fontSize = 23.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif, letterSpacing = 1.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            error ?: "재생 서비스를 연결하고 있어요.",
            color = palette.muted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        if (error != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(18.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.background
                )
            ) { Text("다시 연결") }
        }
    }
}

private enum class Screen { RADIO, LIBRARY, SCHEDULE, SETTINGS }

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@Composable
private fun WavePocketApp(activity: MainActivity, player: MediaController) {
    val context = LocalContext.current
    val themePrefs = remember { context.getSharedPreferences("ui_theme", Context.MODE_PRIVATE) }
    var selectedTheme by remember {
        val stored = themePrefs.getString("selected", VisualTheme.CLEAN.name) ?: VisualTheme.CLEAN.name
        mutableStateOf(runCatching { VisualTheme.valueOf(stored) }.getOrDefault(VisualTheme.CLEAN))
    }
    val palette = paletteFor(selectedTheme)
    fun selectTheme(theme: VisualTheme) {
        selectedTheme = theme
        themePrefs.edit().putString("selected", theme.name).apply()
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val storage = remember { AppStorage(context) }
    val mediaServer = remember { (context.applicationContext as WavePocketApplication).localMediaServer }
    val ftpMediaClient = remember { FtpMediaClient(context) }
    val ftpCredentialStore = remember { FtpCredentialStore(context) }
    val telegramClient = remember { (context.applicationContext as WavePocketApplication).telegramSavedMessagesClient }
    val dataState = remember { mutableStateOf(storage.load()) }
    var data by dataState
    fun commit(next: AppData) {
        data = next
        storage.save(next)
    }

    suspend fun publishForPlayback(uri: Uri, mimeType: String? = null): Pair<PublishedMedia, FlacStreamInfo?>? {
        if (uri.scheme.equals("ftp", ignoreCase = true)) {
            val serverId = uri.host ?: return null
            val server = dataState.value.ftpServers.firstOrNull { it.id == serverId } ?: return null
            val password = ftpCredentialStore.read(server.id) ?: return null
            val remotePath = uri.path?.takeIf(String::isNotBlank) ?: return null
            return withContext(Dispatchers.IO) {
                val file = ftpMediaClient.downloadToCache(server, password, remotePath)
                val flacInfo = file.inputStream().use(::parseFlacStreamInfo)
                val published = mediaServer.publishFile(file, ftpMediaClient.mimeTypeForFile(file)) ?: return@withContext null
                published to flacInfo
            }
        }
        return withContext(Dispatchers.IO) { mediaServer.publish(uri, mimeType)?.let { it to null } }
    }

    fun updateFlacInfo(uri: String, info: FlacStreamInfo) {
        val current = dataState.value
        val updatedTracks = current.tracks.map { track ->
            if (track.uri == uri) track.copy(sampleRateHz = info.sampleRateHz, bitsPerSample = info.bitsPerSample) else track
        }
        if (updatedTracks != current.tracks) commit(current.copy(tracks = updatedTracks))
    }

    LaunchedEffect(data.tracks) {
        val tracksMissingFlacInfo = data.tracks.filter { it.sampleRateHz == null || it.bitsPerSample == null }
        if (tracksMissingFlacInfo.isEmpty()) return@LaunchedEffect
        val discovered = withContext(Dispatchers.IO) {
            tracksMissingFlacInfo.mapNotNull { track ->
                readFlacStreamInfo(context, Uri.parse(track.uri))?.let { track.id to it }
            }.toMap()
        }
        if (discovered.isNotEmpty()) {
            val current = dataState.value
            val updatedTracks = current.tracks.map { track ->
                discovered[track.id]?.let { info ->
                    track.copy(sampleRateHz = info.sampleRateHz, bitsPerSample = info.bitsPerSample)
                } ?: track
            }
            if (updatedTracks != current.tracks) commit(current.copy(tracks = updatedTracks))
        }
    }

    var screen by rememberSaveable { mutableStateOf(Screen.RADIO) }
    var isPlaying by remember { mutableStateOf(false) }
    var isCasting by remember { mutableStateOf(false) }
    var nowTitle by remember { mutableStateOf("재생할 방송이나 음악을 선택하세요") }
    var nowArtist by remember { mutableStateOf("") }
    var artworkBytes by remember { mutableStateOf<ByteArray?>(null) }
    var activeStation by remember { mutableStateOf<Station?>(null) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var selectedPlaylistId by remember { mutableStateOf(data.playlists.firstOrNull()?.id.orEmpty()) }
    var showAddStation by remember { mutableStateOf(false) }
    var editingStation by remember { mutableStateOf<Station?>(null) }
    var showFtpBrowser by remember { mutableStateOf(false) }
    var showTelegramDialog by remember { mutableStateOf(false) }
    var showNewPlaylist by remember { mutableStateOf(false) }
    var showStationPicker by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(storage.recoveryWarning) {
        storage.recoveryWarning?.let { notice = it }
    }
    var pendingSchedulePermissionRequest by remember { mutableStateOf<ScheduledPlay?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingFile by remember { mutableStateOf<java.io.File?>(null) }
    val recorder = remember { StreamRecorder(context) }
    val scope = rememberCoroutineScope()
    var playPositionMs by remember { mutableStateOf(0L) }
    var playDurationMs by remember { mutableStateOf(0L) }
    var queuePosition by remember { mutableStateOf(0) }
    var queueCount by remember { mutableStateOf(0) }
    var currentTrackId by remember { mutableStateOf<String?>(null) }
    var isShuffleEnabled by remember { mutableStateOf(player.shuffleModeEnabled) }
    var repeatMode by remember { mutableStateOf(player.repeatMode) }
    val volumePreferences = remember { context.getSharedPreferences(PLAYBACK_VOLUME_PREFS, Context.MODE_PRIVATE) }
    var preferredVolume by remember {
        mutableStateOf(
            normalizedPlaybackVolume(
                runCatching { volumePreferences.getFloat(PLAYBACK_VOLUME_KEY, DEFAULT_PLAYBACK_VOLUME) }.getOrNull()
            )
        )
    }
    var outputVolume by remember { mutableStateOf(preferredVolume) }
    var sleepTimerDeadlineMs by remember {
        mutableStateOf(runCatching { volumePreferences.getLong(SLEEP_TIMER_DEADLINE_KEY, 0L) }.getOrDefault(0L))
    }
    var sleepRemainingSeconds by remember {
        mutableStateOf(sleepTimerRemainingSeconds(sleepTimerDeadlineMs, System.currentTimeMillis()))
    }
    val streakPrefs = remember { context.getSharedPreferences("listening_streak", Context.MODE_PRIVATE) }
    var playStreak by remember {
        mutableStateOf(playStreakForDisplay(streakPrefs.getString("last_day", null), streakPrefs.getInt("days", 0), LocalDate.now()))
    }

    // ── 1.1 features: equalizer, speed / A-B loop, ambience, receipt, backup, tag repair ──
    val toolPrefs = remember { context.getSharedPreferences(PLAYBACK_TOOL_PREFS, Context.MODE_PRIVATE) }
    var playbackSpeed by remember {
        mutableStateOf(normalizedPlaybackSpeed(runCatching { toolPrefs.getFloat(PLAYBACK_SPEED_KEY, 1f) }.getOrNull()))
    }
    var abAnchorMs by remember { mutableStateOf<Long?>(null) }
    var abRange by remember { mutableStateOf<AbRepeatRange?>(null) }
    val ambientEngine = remember { AmbientNoiseEngine(context) }
    var ambientLevels by remember { mutableStateOf(ambientEngine.volumesSnapshot()) }
    var ambientMaster by remember { mutableStateOf(ambientEngine.masterVolume()) }
    var eqEnabled by remember { mutableStateOf(AudioEqualizerManager.isEnabled) }
    var eqPreset by remember { mutableStateOf(AudioEqualizerManager.currentPreset) }
    var eqGains by remember { mutableStateOf(AudioEqualizerManager.currentGains) }
    var eqSupported by remember { mutableStateOf(AudioEqualizerManager.isSupported) }
    LaunchedEffect(Unit) {
        AudioEqualizerManager.loadSettings(context)
        eqEnabled = AudioEqualizerManager.isEnabled
        eqPreset = AudioEqualizerManager.currentPreset
        eqGains = AudioEqualizerManager.currentGains
        eqSupported = AudioEqualizerManager.isSupported
    }
    DisposableEffect(Unit) {
        onDispose { ambientEngine.release() }
    }
    val receiptStore = remember { ListeningReceiptStore(context) }
    val receiptTracker = remember {
        ListeningSessionTracker(
            record = { entry -> scope.launch(Dispatchers.IO) { receiptStore.record(entry) } },
            clock = System::currentTimeMillis
        )
    }
    var showReceipt by remember { mutableStateOf(false) }
    val receiptEntries = remember(showReceipt) { if (showReceipt) receiptStore.entries() else emptyList() }
    var repairTags by remember { mutableStateOf(koreanTagRepairEnabled(context)) }

    fun repairedTag(value: String): String =
        if (repairTags) repairBrokenKoreanTag(value) ?: value else value

    fun readOutputVolume(): Float = runCatching {
        val info = player.deviceInfo
        if (info.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE && info.maxVolume > info.minVolume) {
            ((player.deviceVolume - info.minVolume).toFloat() / (info.maxVolume - info.minVolume)).coerceIn(0f, 1f)
        } else player.volume.coerceIn(0f, 1f)
    }.getOrDefault(1f)

    fun applyOutputVolume(value: Float) {
        val normalized = normalizedPlaybackVolume(value)
        runCatching {
            val info = player.deviceInfo
            if (info.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE && info.maxVolume > info.minVolume) {
                player.setDeviceVolume(info.minVolume + (normalized * (info.maxVolume - info.minVolume)).roundToInt())
            } else player.volume = normalized
        }
        outputVolume = normalized
    }

    fun setOutputVolume(value: Float) {
        val normalized = normalizedPlaybackVolume(value)
        preferredVolume = normalized
        volumePreferences.edit().putFloat(PLAYBACK_VOLUME_KEY, normalized).apply()
        applyOutputVolume(normalized)
    }

    fun setSleepTimer(minutes: Int) {
        val deadline = sleepTimerDeadline(System.currentTimeMillis(), minutes)
        sleepTimerDeadlineMs = deadline
        sleepRemainingSeconds = sleepTimerRemainingSeconds(deadline, System.currentTimeMillis())
        volumePreferences.edit().putLong(SLEEP_TIMER_DEADLINE_KEY, deadline).apply()
        val intent = Intent(context, ScheduledPlaybackService::class.java).apply {
            action = ScheduledPlaybackService.ACTION_SET_SLEEP_TIMER
            putExtra(ScheduledPlaybackService.EXTRA_SLEEP_TIMER_DEADLINE, deadline)
        }
        runCatching { context.startService(intent) }.onFailure {
            volumePreferences.edit().remove(SLEEP_TIMER_DEADLINE_KEY).apply()
            sleepTimerDeadlineMs = 0L
            sleepRemainingSeconds = 0L
            notice = "취침 타이머를 시작하지 못했습니다."
        }
    }

    fun cancelSleepTimer() {
        sleepTimerDeadlineMs = 0L
        sleepRemainingSeconds = 0L
        volumePreferences.edit().remove(SLEEP_TIMER_DEADLINE_KEY).apply()
        runCatching {
            context.startService(Intent(context, ScheduledPlaybackService::class.java).setAction(ScheduledPlaybackService.ACTION_CANCEL_SLEEP_TIMER))
        }
        notice = "취침 타이머를 취소했습니다."
    }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val today = LocalDate.now()
        val previousDay = streakPrefs.getString("last_day", null)
        if (previousDay != today.toString()) {
            val next = nextPlayStreak(previousDay, streakPrefs.getInt("days", 0), today)
            streakPrefs.edit().putString("last_day", today.toString()).putInt("days", next).apply()
            playStreak = next
        }
    }

    fun persistSchedule(item: ScheduledPlay) {
        try {
            AlarmScheduler.schedule(context, item)
            val current = dataState.value
            commit(current.copy(schedules = (current.schedules + item).sortedBy { it.atMillis }))
            notice = "예약 재생을 저장했습니다. 해당 시각에 선택된 출력으로 자동 재생됩니다."
        } catch (_: SecurityException) {
            notice = "정확한 예약 재생 권한이 필요합니다. 알람 및 리마인더 권한을 허용한 뒤 다시 예약해 주세요."
        }
    }

    val exactAlarmPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val item = pendingSchedulePermissionRequest
        pendingSchedulePermissionRequest = null
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (item != null && (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms())) {
            persistSchedule(item)
        } else if (item != null) {
            notice = "알람 및 리마인더 권한이 없어 예약을 저장하지 않았습니다."
        }
    }

    fun requestSchedule(item: ScheduledPlay) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarms.canScheduleExactAlarms()) {
            pendingSchedulePermissionRequest = item
            val settingsIntent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .setData(Uri.parse("package:${context.packageName}"))
            runCatching { exactAlarmPermissionLauncher.launch(settingsIntent) }
                .onFailure {
                    pendingSchedulePermissionRequest = null
                    notice = "Android 설정에서 디따울림의 알람 및 리마인더 권한을 허용한 뒤 예약해 주세요."
                }
        } else {
            persistSchedule(item)
        }
    }

    suspend fun fadeTo(value: Float, seconds: Int) {
        val start = outputVolume
        val target = if (value >= 1f) preferredVolume else normalizedPlaybackVolume(value)
        val steps = 16
        if (seconds <= 0) applyOutputVolume(target)
        else repeat(steps) { index ->
            applyOutputVolume(start + (target - start) * ((index + 1).toFloat() / steps))
            delay(max(1L, seconds * 1000L / steps))
        }
    }

    fun playMedia(uri: String, title: String, artist: String, station: Station? = null, artwork: ByteArray? = null, mimeType: String? = null, trackId: String? = null) {
        scope.launch {
            playerError = null
            val sourceUri = Uri.parse(uri)
            val mediaItem = try {
                if (sourceUri.scheme.equals("http", ignoreCase = true) || sourceUri.scheme.equals("https", ignoreCase = true)) {
                    createMediaItem(uri, title, artist, artwork, mediaId = trackId.orEmpty())
                } else {
                    val prepared = publishForPlayback(sourceUri, mimeType)
                    if (prepared == null) {
                        val message = if (sourceUri.scheme.equals("ftp", ignoreCase = true)) {
                            "FTP 연결 또는 파일 다운로드에 실패했습니다. 서버 정보와 FTPS 설정을 확인해 주세요."
                        } else {
                            "파일을 Cast 기기로 공유하지 못했습니다. 파일 접근 권한과 휴대폰·Cast 기기의 같은 Wi‑Fi 연결을 확인해 주세요."
                        }
                        playerError = message
                        if (sourceUri.scheme.equals("ftp", ignoreCase = true)) notice = message
                        return@launch
                    }
                    prepared.second?.let { updateFlacInfo(uri, it) }
                    createMediaItem(prepared.first, title, artist, artwork, mediaId = trackId.orEmpty())
                }
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                val message = if (sourceUri.scheme.equals("ftp", ignoreCase = true)) {
                    "FTP 재생 실패: ${failure.localizedMessage ?: "서버 또는 파일을 확인해 주세요."}"
                } else {
                    "파일을 열지 못했습니다. 저장 권한이 만료되었거나 원본을 사용할 수 없습니다. 파일을 다시 선택해 주세요."
                }
                playerError = message
                if (sourceUri.scheme.equals("ftp", ignoreCase = true)) notice = message
                return@launch
            }
            val fadeSeconds = data.fadeSeconds
            try {
                if (player.isPlaying && fadeSeconds > 0) fadeTo(0f, fadeSeconds)
                val targetVolume = preferredVolume
                player.setMediaItem(mediaItem)
                applyOutputVolume(if (fadeSeconds > 0) 0f else targetVolume)
                player.prepare()
                player.playWhenReady = true
                if (fadeSeconds > 0) {
                    var waited = 0
                    while (player.playbackState == Player.STATE_BUFFERING && waited < 8_000) {
                        delay(100)
                        waited += 100
                    }
                    fadeTo(1f, fadeSeconds)
                }
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                playerError = "재생을 시작하지 못했습니다: ${failure.localizedMessage ?: "다시 시도해 주세요."}"
                return@launch
            }
            activeStation = station
            currentTrackId = trackId
            nowTitle = title
            nowArtist = artist
            artworkBytes = artwork
            if (sourceUri.scheme.equals("ftp", ignoreCase = true)) notice = "FTP 파일 재생을 시작했습니다."
        }
    }

    fun playPlaylist(tracks: List<LocalTrack>) {
        if (tracks.isEmpty()) return
        scope.launch {
            playerError = null
            val publishedTracks = try {
                withContext(Dispatchers.IO) {
                    tracks.map { track -> mediaServer.publish(Uri.parse(track.uri), track.mimeType) }
                }
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                playerError = "플레이리스트 파일을 열지 못했습니다. 접근 권한이 만료되었을 수 있습니다. 해당 곡을 다시 선택해 주세요."
                return@launch
            }
            if (publishedTracks.any { it == null }) {
                playerError = "플레이리스트의 로컬 파일을 공유하지 못했습니다. 휴대폰과 Cast 기기가 같은 Wi‑Fi인지 확인해 주세요."
                return@launch
            }
            val fadeSeconds = data.fadeSeconds
            try {
                if (player.isPlaying && fadeSeconds > 0) fadeTo(0f, fadeSeconds)
                val targetVolume = preferredVolume
                val items = tracks.zip(publishedTracks.filterNotNull()).map { (track, published) ->
                    createMediaItem(published, track.title, track.artist, mediaId = track.id)
                }
                player.setMediaItems(items)
                applyOutputVolume(if (fadeSeconds > 0) 0f else targetVolume)
                player.prepare()
                player.playWhenReady = true
                if (fadeSeconds > 0) {
                    var waited = 0
                    while (player.playbackState == Player.STATE_BUFFERING && waited < 8_000) {
                        delay(100)
                        waited += 100
                    }
                    fadeTo(1f, fadeSeconds)
                }
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                playerError = "플레이리스트 재생을 시작하지 못했습니다: ${failure.localizedMessage ?: "다시 시도해 주세요."}"
                return@launch
            }
            activeStation = null
            currentTrackId = player.currentMediaItem?.mediaId?.takeIf { id -> tracks.any { it.id == id } }
            nowTitle = tracks.first().title
            nowArtist = tracks.first().artist
            artworkBytes = readArtwork(context, Uri.parse(tracks.first().uri))
        }
    }

    fun playStation(station: Station) {
        if (!station.permissionConfirmed) {
            notice = "앱 사용 허가가 확인된 방송국만 재생할 수 있습니다."
            return
        }
        playMedia(station.url, station.name, "인터넷 라디오", station)
    }

    val activePlayer = player
    DisposableEffect(activePlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
                isCasting = deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() }?.let { nowTitle = repairedTag(it) }
                mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() }?.let { nowArtist = repairedTag(it) }
                mediaMetadata.artworkData?.let { artworkBytes = it }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentTrackId = mediaItem?.mediaId?.takeIf { id -> dataState.value.tracks.any { it.id == id } }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                isShuffleEnabled = shuffleModeEnabled
            }

            override fun onRepeatModeChanged(mode: Int) {
                repeatMode = mode
            }

            override fun onMetadata(metadata: Metadata) {
                for (index in 0 until metadata.length()) {
                    val entry = metadata[index]
                    if (entry is IcyInfo) {
                        val text = entry.title?.trim().orEmpty()
                        if (text.isNotBlank()) {
                            val pieces = text.split(" - ", limit = 2)
                            if (pieces.size == 2) {
                                nowArtist = repairedTag(pieces[0].trim())
                                nowTitle = repairedTag(pieces[1].trim())
                            } else {
                                nowTitle = repairedTag(text)
                            }
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = error.localizedMessage ?: "재생 중 오류가 발생했습니다."
                isPlaying = false
            }
        }
        activePlayer.addListener(listener)
        onDispose {
            activePlayer.removeListener(listener)
        }
    }

    LaunchedEffect(player, isCasting) {
        applyOutputVolume(preferredVolume)
        while (true) {
            isPlaying = player.isPlaying
            playPositionMs = runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
            playDurationMs = runCatching { player.duration.takeIf { it > 0L } ?: 0L }.getOrDefault(0L)
            queueCount = runCatching { player.mediaItemCount.coerceAtLeast(0) }.getOrDefault(0)
            queuePosition = runCatching { (player.currentMediaItemIndex + 1).coerceAtLeast(1) }.getOrDefault(1)
            currentTrackId = player.currentMediaItem?.mediaId?.takeIf { id -> dataState.value.tracks.any { it.id == id } }
            isShuffleEnabled = player.shuffleModeEnabled
            repeatMode = player.repeatMode
            val loopTarget = abRepeatSeekTarget(playPositionMs, abRange)
            if (loopTarget != null) runCatching { player.seekTo(loopTarget) }
            val playerSpeed = runCatching { player.playbackParameters.speed }.getOrDefault(1f)
            if (abs(playerSpeed - playbackSpeed) > 0.01f) {
                runCatching { player.playbackParameters = PlaybackParameters(playbackSpeed) }
            }
            if (player.isPlaying) receiptTracker.update(nowTitle, nowArtist, activeStation != null) else receiptTracker.flush()
            eqSupported = AudioEqualizerManager.isSupported
            val storedDeadline = runCatching { volumePreferences.getLong(SLEEP_TIMER_DEADLINE_KEY, 0L) }.getOrDefault(0L)
            if (sleepTimerDeadlineMs > 0L && storedDeadline == 0L) notice = "취침 타이머가 끝나 재생을 멈췄습니다."
            sleepTimerDeadlineMs = storedDeadline
            sleepRemainingSeconds = sleepTimerRemainingSeconds(storedDeadline, System.currentTimeMillis())
            outputVolume = readOutputVolume()
            delay(300)
        }
    }

    LaunchedEffect(activity.pendingStationId, data.stations) {
        val id = activity.pendingStationId ?: return@LaunchedEffect
        data.stations.firstOrNull { it.id == id }?.let(::playStation)
        activity.consumePendingStation()
    }

    val exportRecording = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mpeg")) { destination ->
        if (destination == null) return@rememberLauncherForActivityResult
        scope.launch {
            recorder.copyTo(destination, context)
                .onSuccess { notice = "녹음 파일을 내보냈습니다." }
                .onFailure { notice = "파일 저장 실패: ${it.localizedMessage}" }
        }
    }

    var pendingBackup by remember { mutableStateOf<AppBackup?>(null) }

    fun applyBackup(backup: AppBackup) {
        commit(backup.data)
        backup.settings["theme"]?.let { stored ->
            runCatching { VisualTheme.valueOf(stored) }.getOrNull()?.let { theme -> selectTheme(theme) }
        }
        backup.settings["playbackSpeed"]?.toFloatOrNull()?.let { speed ->
            playbackSpeed = normalizedPlaybackSpeed(speed)
            toolPrefs.edit().putFloat(PLAYBACK_SPEED_KEY, playbackSpeed).apply()
        }
        backup.settings["repairKoreanTags"]?.toBooleanStrictOrNull()?.let { enabled ->
            repairTags = enabled
            setKoreanTagRepairEnabled(context, enabled)
        }
        backup.settings["ambientMaster"]?.toFloatOrNull()?.let { value ->
            ambientEngine.setMasterVolume(value)
            ambientMaster = ambientEngine.masterVolume()
        }
        backup.equalizer?.let { restored -> AudioEqualizerManager.restore(context, restored) }
        eqEnabled = AudioEqualizerManager.isEnabled
        eqPreset = AudioEqualizerManager.currentPreset
        eqGains = AudioEqualizerManager.currentGains
        val now = System.currentTimeMillis()
        backup.data.schedules.filter { it.atMillis > now }.forEach { item ->
            runCatching { AlarmScheduler.schedule(context, item) }
        }
        notice = "백업을 불러왔습니다. FTP 비밀번호는 보안상 다시 입력해야 합니다."
    }

    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { destination ->
        if (destination == null) return@rememberLauncherForActivityResult
        scope.launch {
            val now = System.currentTimeMillis()
            val payload = buildBackupJson(
                AppBackup(
                    data = dataState.value,
                    equalizer = AudioEqualizerManager.snapshot(context),
                    settings = mapOf(
                        "theme" to selectedTheme.name,
                        "playbackSpeed" to playbackSpeed.toString(),
                        "repairKoreanTags" to repairTags.toString(),
                        "ambientMaster" to ambientMaster.toString()
                    ),
                    exportedAtMs = now
                )
            )
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openOutputStream(destination) ?: return@runCatching false
                    stream.use { output -> output.write(payload.toByteArray(Charsets.UTF_8)) }
                    true
                }.getOrDefault(false)
            }
            notice = if (saved) "백업 파일을 저장했습니다." else "백업 파일을 저장하지 못했습니다."
        }
    }

    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader -> reader.readText() }
                }.getOrNull()
            }
            if (text.isNullOrBlank()) {
                notice = "백업 파일을 읽지 못했습니다."
                return@launch
            }
            val parsed = parseBackupJson(text)
            if (parsed == null) {
                notice = "디따울림 백업 파일이 아니거나 형식이 올바르지 않습니다."
            } else {
                pendingBackup = parsed
            }
        }
    }

    CompositionLocalProvider(LocalThemePalette provides palette) {
        SideEffect {
            activity.window.statusBarColor = palette.background.toArgb()
            activity.window.navigationBarColor = palette.background.toArgb()
            val bars = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
            bars.isAppearanceLightStatusBars = false
            bars.isAppearanceLightNavigationBars = false
        }
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.background,
                secondary = palette.secondary,
                tertiary = palette.tertiary,
                background = palette.background,
                surface = palette.surface,
                surfaceVariant = palette.surfaceRaised,
                onBackground = palette.text,
                onSurface = palette.text,
                onSurfaceVariant = palette.muted,
                outline = palette.outline
            ),
            shapes = when (selectedTheme) {
                VisualTheme.CLEAN -> Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(22.dp), large = RoundedCornerShape(30.dp))
                VisualTheme.SOFT_NEO -> Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp))
                VisualTheme.MEMPHIS -> Shapes(small = RoundedCornerShape(4.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(18.dp))
                VisualTheme.ARCADE -> Shapes(small = RoundedCornerShape(0.dp), medium = RoundedCornerShape(3.dp), large = RoundedCornerShape(3.dp))
            }
        ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().then(
                if (palette.theme == VisualTheme.CLEAN) Modifier.cosmicCanvas() else Modifier.background(palette.background)
            ),
            containerColor = Color.Transparent,
            bottomBar = {
                Column(Modifier.fillMaxWidth()) {
                    val hasMedia = activeStation != null || currentTrackId != null || isPlaying
                    if (screen != Screen.RADIO && hasMedia) {
                        GlassMiniPlayer(
                            title = nowTitle,
                            artist = nowArtist,
                            artworkBytes = artworkBytes,
                            isPlaying = isPlaying,
                            progress = if (playDurationMs > 0L) playPositionMs.toFloat() / playDurationMs else 0f,
                            onTogglePlayback = { if (player.isPlaying) player.pause() else player.play() },
                            onOpenPlayer = { screen = Screen.RADIO }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    NavigationBar(
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth().glass(
                            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                            tintAlpha = 0.07f,
                            strokeAlpha = 0.26f
                        )
                    ) {
                    NavigationBarItem(
                        selected = screen == Screen.RADIO,
                        onClick = { screen = Screen.RADIO },
                        icon = { Icon(Icons.Filled.Radio, contentDescription = null) },
                        label = { Text("라디오", fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = palette.accent,
                            selectedTextColor = palette.accent,
                            indicatorColor = Color.White.copy(alpha = 0.10f),
                            unselectedIconColor = palette.muted,
                            unselectedTextColor = palette.muted
                        )
                    )
                    NavigationBarItem(
                        selected = screen == Screen.LIBRARY,
                        onClick = { screen = Screen.LIBRARY },
                        icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = null) },
                        label = { Text("음악", fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = palette.accent,
                            selectedTextColor = palette.accent,
                            indicatorColor = Color.White.copy(alpha = 0.10f),
                            unselectedIconColor = palette.muted,
                            unselectedTextColor = palette.muted
                        )
                    )
                    NavigationBarItem(
                        selected = screen == Screen.SCHEDULE,
                        onClick = { screen = Screen.SCHEDULE },
                        icon = { Icon(Icons.Filled.Alarm, contentDescription = null) },
                        label = { Text("예약", fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = palette.accent,
                            selectedTextColor = palette.accent,
                            indicatorColor = Color.White.copy(alpha = 0.10f),
                            unselectedIconColor = palette.muted,
                            unselectedTextColor = palette.muted
                        )
                    )
                    NavigationBarItem(
                        selected = screen == Screen.SETTINGS,
                        onClick = { screen = Screen.SETTINGS },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text("설정", fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = palette.accent,
                            selectedTextColor = palette.accent,
                            indicatorColor = Color.White.copy(alpha = 0.10f),
                            unselectedIconColor = palette.muted,
                            unselectedTextColor = palette.muted
                        )
                    )
                    }
                }
            }
        ) { insets ->
            Crossfade(targetState = screen, animationSpec = tween(durationMillis = 180), label = "screen-transition") { currentScreen ->
                when (currentScreen) {
                Screen.RADIO -> RadioScreen(
                    modifier = Modifier.padding(insets),
                    data = data,
                    nowTitle = nowTitle,
                    nowArtist = nowArtist,
                    artworkBytes = artworkBytes,
                    isPlaying = isPlaying,
                    isCasting = isCasting,
                    activeStation = activeStation,
                    playerError = playerError,
                    isRecording = isRecording,
                    recordingFile = recordingFile,
                    notice = notice,
                    playPositionMs = playPositionMs,
                    playDurationMs = playDurationMs,
                    queuePosition = queuePosition,
                    queueCount = queueCount,
                    isFavorite = data.tracks.firstOrNull { it.id == currentTrackId }?.isFavorite == true,
                    isShuffleEnabled = isShuffleEnabled,
                    repeatMode = repeatMode,
                    outputVolume = outputVolume,
                    sleepRemainingSeconds = sleepRemainingSeconds,
                    playStreak = playStreak,
                    onNoticeShown = { notice = null },
                    onAddStation = { showAddStation = true },
                    onEditStation = { editingStation = it },
                    onPlayStation = ::playStation,
                    onTogglePlayback = {
                        if (player.isPlaying) player.pause() else player.play()
                    },
                    onStop = {
                        scope.launch {
                            if (data.fadeSeconds > 0) {
                                fadeTo(0f, data.fadeSeconds)
                            }
                            player.stop()
                            applyOutputVolume(preferredVolume)
                            isPlaying = false
                            activeStation = null
                            currentTrackId = null
                            nowTitle = "재생할 방송이나 음악을 선택하세요"
                            nowArtist = ""
                            artworkBytes = null
                        }
                    },
                    onToggleShuffle = {
                        player.shuffleModeEnabled = !player.shuffleModeEnabled
                        isShuffleEnabled = player.shuffleModeEnabled
                        notice = if (isShuffleEnabled) "셔플 재생을 켰습니다." else "셔플 재생을 껐습니다."
                    },
                    onToggleRepeat = {
                        player.repeatMode = nextRepeatMode(player.repeatMode)
                        repeatMode = player.repeatMode
                        notice = when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> "현재 곡 반복을 켰습니다."
                            Player.REPEAT_MODE_ALL -> "전체 재생목록 반복을 켰습니다."
                            else -> "반복 재생을 껐습니다."
                        }
                    },
                    onSetSleepTimer = ::setSleepTimer,
                    onCancelSleepTimer = ::cancelSleepTimer,
                    onToggleFavorite = {
                        val id = currentTrackId
                        val current = dataState.value
                        val track = id?.let { trackId -> current.tracks.firstOrNull { it.id == trackId } }
                        if (track == null) {
                            notice = "즐겨찾기는 현재 재생 중인 라이브러리 곡에서 사용할 수 있습니다."
                        } else {
                            commit(current.copy(tracks = toggleTrackFavorite(current.tracks, track.id)))
                            notice = if (track.isFavorite) "즐겨찾기에서 삭제했습니다." else "즐겨찾기에 추가했습니다."
                        }
                    },
                    onSkipPrevious = { player.seekToPreviousMediaItem() },
                    onSkipNext = { player.seekToNextMediaItem() },
                    onSeek = { target -> player.seekTo(target.coerceIn(0L, playDurationMs.coerceAtLeast(0L))) },
                    onVolumeChange = ::setOutputVolume,
                    onToggleRecording = {
                        val station = activeStation
                        if (isRecording) {
                            recorder.stop()
                            notice = "녹음 파일을 마무리하고 있습니다."
                        } else if (station == null) {
                            notice = "먼저 등록한 인터넷 라디오를 재생해 주세요."
                        } else {
                            isRecording = true
                            recordingFile = null
                            recorder.start(
                                station.url,
                                onStarted = { file ->
                                    scope.launch {
                                        recordingFile = file
                                        isRecording = true
                                        notice = "녹음을 시작했습니다."
                                    }
                                },
                                onError = { message ->
                                    scope.launch {
                                        isRecording = false
                                        recordingFile = null
                                        notice = message
                                    }
                                },
                                onFinished = { file ->
                                    scope.launch {
                                        isRecording = false
                                        if (file != null) {
                                            recordingFile = file
                                            notice = "녹음을 마쳤습니다. 저장 버튼으로 파일을 내보내세요."
                                        } else {
                                            recordingFile = null
                                            notice = "녹음된 오디오가 없어 파일을 저장하지 않았습니다."
                                        }
                                    }
                                }
                            )
                        }
                    },
                    onExportRecording = {
                        val completedFile = recordingFile
                        if (isRecording || completedFile == null) {
                            notice = "녹음이 완료된 뒤 파일을 저장할 수 있습니다."
                        } else {
                            exportRecording.launch(completedFile.name)
                        }
                    },
                    onFadeChanged = { seconds -> commit(data.copy(fadeSeconds = seconds)) },
                    playbackSpeed = playbackSpeed,
                    abRange = abRange,
                    abAnchorMs = abAnchorMs,
                    eqEnabled = eqEnabled,
                    eqPreset = eqPreset,
                    eqGains = eqGains,
                    eqSupported = eqSupported,
                    ambientLevels = ambientLevels,
                    ambientMaster = ambientMaster,
                    onSpeedSelected = { speed ->
                        playbackSpeed = normalizedPlaybackSpeed(speed)
                        toolPrefs.edit().putFloat(PLAYBACK_SPEED_KEY, playbackSpeed).apply()
                        runCatching { player.playbackParameters = PlaybackParameters(playbackSpeed) }
                        notice = "재생 속도를 ${formatPlaybackSpeed(playbackSpeed)}로 바꿨습니다."
                    },
                    onAbPressed = {
                        val position = playPositionMs
                        val anchor = abAnchorMs
                        when {
                            playDurationMs <= 0L -> notice = "곡을 재생할 때만 A-B 구간 반복을 쓸 수 있습니다."
                            anchor == null -> {
                                abAnchorMs = position
                                abRange = null
                                notice = "A 지점 ${formatAbRepeatTime(position)}을 잡았습니다. B 지점에서 다시 누르세요."
                            }
                            else -> {
                                val range = abRepeatFromAnchor(anchor, position)
                                if (range == null) {
                                    notice = "구간이 너무 짧습니다. 1초 이상 떨어진 지점을 골라 주세요."
                                } else {
                                    abRange = range
                                    notice = "${describeAbRepeat(range)} 구간을 반복합니다."
                                }
                                abAnchorMs = null
                            }
                        }
                    },
                    onAbClear = {
                        abRange = null
                        abAnchorMs = null
                        notice = "A-B 구간 반복을 해제했습니다."
                    },
                    onEqEnabledChanged = { enabled ->
                        eqEnabled = enabled
                        AudioEqualizerManager.setEnabled(context, enabled)
                        notice = if (enabled) "이퀄라이저를 켰습니다." else "이퀄라이저를 껐습니다."
                    },
                    onEqPresetSelected = { option ->
                        AudioEqualizerManager.selectPreset(context, option)
                        eqPreset = AudioEqualizerManager.currentPreset
                        eqGains = AudioEqualizerManager.currentGains
                        eqEnabled = AudioEqualizerManager.isEnabled
                    },
                    onEqGainChanged = { index, gain ->
                        AudioEqualizerManager.setBandGain(context, index, gain)
                        eqGains = AudioEqualizerManager.currentGains
                        eqPreset = AudioEqualizerManager.currentPreset
                    },
                    onAmbientLayerChanged = { index, value ->
                        val layer = AmbientLayer.values().getOrNull(index)
                        if (layer != null) {
                            ambientEngine.setLayerVolume(layer, value)
                            ambientLevels = ambientEngine.volumesSnapshot()
                        }
                    },
                    onAmbientMasterChanged = { value ->
                        ambientEngine.setMasterVolume(value)
                        ambientMaster = ambientEngine.masterVolume()
                    },
                    onAmbientStop = {
                        ambientEngine.stopAllLayers()
                        ambientLevels = ambientEngine.volumesSnapshot()
                        notice = "자연음을 모두 껐습니다."
                    },
                    onOpenReceipt = { showReceipt = true }
                )
                Screen.LIBRARY -> LibraryScreen(
                    modifier = Modifier.padding(insets),
                    data = data,
                    ftpServers = data.ftpServers,
                    selectedPlaylistId = selectedPlaylistId,
                    onSelectPlaylist = { selectedPlaylistId = it },
                    onSharePlaylist = { playlist, tracks ->
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, playlist.name)
                            putExtra(Intent.EXTRA_TEXT, buildPlaylistShareText(playlist.name, tracks))
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "플레이리스트 공유")) }
                            .onFailure { notice = "플레이리스트 공유를 시작하지 못했습니다." }
                    },
                    onOpenFtp = { showFtpBrowser = true },
                    onOpenTelegram = { showTelegramDialog = true },
                    notice = notice,
                    onNoticeShown = { notice = null },
                    onCreatePlaylist = { showNewPlaylist = true },
                    onAddAudio = { /* launcher below */ },
                    onPlayTrack = { track ->
                        playMedia(track.uri, track.title, track.artist, artwork = readArtwork(context, Uri.parse(track.uri)), mimeType = track.mimeType, trackId = track.id)
                    },
                    onPlayPlaylist = ::playPlaylist,
                    onRemoveTrack = { trackId ->
                        val updated = data.playlists.map { playlist ->
                            if (playlist.id == selectedPlaylistId) playlist.copy(trackIds = playlist.trackIds - trackId) else playlist
                        }
                        commit(data.copy(playlists = updated))
                    },
                    onDeletePlaylist = { playlist ->
                        if (data.playlists.size <= 1) {
                            notice = "마지막 플레이리스트는 삭제할 수 없습니다."
                        } else {
                            commit(data.copy(playlists = data.playlists - playlist))
                            selectedPlaylistId = data.playlists.first { it.id != playlist.id }.id
                        }
                    },
                    onPersistTracks = { added ->
                        val existing = data.tracks.map { it.uri }.toSet()
                        val fresh = added.filter { it.uri !in existing }
                        val newTracks = data.tracks + fresh
                        val selected = data.playlists.firstOrNull { it.id == selectedPlaylistId }
                            ?: data.playlists.firstOrNull()
                        val nextPlaylists = if (selected == null) {
                            listOf(Playlist(name = "내 플레이리스트", trackIds = fresh.map { it.id }))
                        } else {
                            data.playlists.map {
                                if (it.id == selected.id) it.copy(trackIds = (it.trackIds + fresh.map(LocalTrack::id)).distinct()) else it
                            }
                        }
                        commit(data.copy(tracks = newTracks, playlists = nextPlaylists))
                        if (selected == null) selectedPlaylistId = nextPlaylists.first().id
                        if (fresh.isEmpty()) notice = "선택한 파일은 이미 라이브러리에 있습니다."
                    }
                )
                Screen.SCHEDULE -> ScheduleScreen(
                    modifier = Modifier.padding(insets),
                    data = data,
                    onAddSchedule = { station ->
                        val now = Calendar.getInstance()
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                val item = ScheduledPlay(
                                    stationId = station.id,
                                    stationName = station.name,
                                    atMillis = nextOccurrence(hour, minute)
                                )
                                requestSchedule(item)
                            },
                            now.get(Calendar.HOUR_OF_DAY),
                            now.get(Calendar.MINUTE),
                            false
                        ).show()
                    },
                    onDeleteSchedule = { item ->
                        AlarmScheduler.cancel(context, item)
                        commit(data.copy(schedules = data.schedules - item))
                    },
                    onPickStation = { showStationPicker = true }
                )
                Screen.SETTINGS -> SettingsScreen(
                    modifier = Modifier.padding(insets),
                    data = data,
                    selectedTheme = selectedTheme,
                    onThemeChanged = ::selectTheme,
                    onFadeChanged = { seconds -> commit(data.copy(fadeSeconds = seconds)) },
                    onRoutePicker = { notice = "기기별 출력은 Android의 미디어 출력 메뉴 또는 아래 출력 선택 버튼에서 고르세요." },
                    repairTags = repairTags,
                    eqSupported = eqSupported,
                    onRepairTagsChanged = { enabled ->
                        repairTags = enabled
                        setKoreanTagRepairEnabled(context, enabled)
                        notice = if (enabled) "한글 태그 자동 보정을 켰습니다." else "한글 태그 자동 보정을 껐습니다."
                    },
                    onOpenReceipt = { showReceipt = true },
                    onExportBackup = { exportBackup.launch(backupFileName(System.currentTimeMillis())) },
                    onImportBackup = { importBackup.launch(arrayOf("application/json", "text/plain")) }
                )
                }
            }
        }
    }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val tracks = uris.mapNotNull { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                readTrackMetadata(context, uri)
            }.getOrNull()
        }
        if (tracks.isNotEmpty()) {
            val existing = data.tracks.map { it.uri }.toSet()
            val fresh = tracks.filter { it.uri !in existing }
            val target = data.playlists.firstOrNull { it.id == selectedPlaylistId }
                ?: data.playlists.firstOrNull()
            val updatedTracks = data.tracks + fresh
            val updatedPlaylists = if (target == null) {
                listOf(Playlist(name = "내 플레이리스트", trackIds = fresh.map { it.id }))
            } else data.playlists.map { playlist ->
                if (playlist.id == target.id) playlist.copy(trackIds = (playlist.trackIds + fresh.map { it.id }).distinct()) else playlist
            }
            commit(data.copy(tracks = updatedTracks, playlists = updatedPlaylists))
            if (target == null) selectedPlaylistId = updatedPlaylists.first().id
            notice = "${fresh.size}개 파일을 플레이리스트에 추가했습니다."
        }
    }

    if (showAddStation) {
        AddStationDialog(
            onDismiss = { showAddStation = false },
            onSave = { name, url ->
                val station = Station(name = name, url = url, permissionConfirmed = true)
                commit(data.copy(stations = data.stations + station))
                showAddStation = false
                notice = "방송국을 등록했습니다."
            }
        )
    }
    editingStation?.let { station ->
        EditStationDialog(
            station = station,
            onDismiss = { editingStation = null },
            onSave = { name, url, permissionConfirmed ->
                val updatedStation = station.copy(name = name, url = url, permissionConfirmed = permissionConfirmed)
                val current = dataState.value
                val stations = current.stations.map { if (it.id == station.id) updatedStation else it }
                val schedules = current.schedules.map { if (it.stationId == station.id) it.copy(stationName = name) else it }
                commit(current.copy(stations = stations, schedules = schedules))
                if (activeStation?.id == station.id) {
                    activeStation = updatedStation
                    nowTitle = name
                    if (url != station.url) playStation(updatedStation)
                }
                editingStation = null
                notice = "방송국 정보를 수정했습니다."
            }
        )
    }
    if (showFtpBrowser) {
        FtpBrowserDialog(
            servers = data.ftpServers,
            credentialStore = ftpCredentialStore,
            ftpClient = ftpMediaClient,
            onSaveServer = { server, passwordUpdate ->
                val credentialReady = if (passwordUpdate == null) {
                    ftpCredentialStore.read(server.id) != null
                } else {
                    runCatching { ftpCredentialStore.save(server.id, passwordUpdate) }.isSuccess
                }
                if (credentialReady) {
                    val current = dataState.value
                    val alreadySaved = current.ftpServers.any { it.id == server.id }
                    val updatedServers = if (alreadySaved) {
                        current.ftpServers.map { if (it.id == server.id) server else it }
                    } else current.ftpServers + server
                    commit(current.copy(ftpServers = updatedServers))
                    notice = if (alreadySaved) "FTP 서버 설정을 수정했습니다." else "FTP 서버를 등록했습니다."
                } else {
                    notice = "FTP 비밀번호를 기기에 안전하게 저장하거나 읽지 못했습니다."
                }
                credentialReady
            },
            onDeleteServer = { server ->
                ftpCredentialStore.delete(server.id)
                val current = dataState.value
                commit(current.copy(ftpServers = current.ftpServers.filterNot { it.id == server.id }))
                notice = "FTP 서버와 저장된 비밀번호를 삭제했습니다."
            },
            onPlayFile = { server, entry ->
                val ftpUri = Uri.Builder().scheme("ftp").authority(server.id).path(entry.path).build().toString()
                val title = entry.name.substringBeforeLast('.').ifBlank { entry.name }
                playMedia(ftpUri, title, server.name)
                notice = "FTP 파일을 내려받아 재생하는 중입니다."
            },
            onDismiss = { showFtpBrowser = false }
        )
    }
    if (showTelegramDialog) {
        TelegramSavedMessagesDialog(
            client = telegramClient,
            onDismiss = { showTelegramDialog = false },
            onImport = { track ->
                val current = dataState.value
                val selected = current.playlists.firstOrNull { it.id == selectedPlaylistId } ?: current.playlists.firstOrNull()
                val updatedPlaylists = if (selected == null) {
                    listOf(Playlist(name = "내 플레이리스트", trackIds = listOf(track.id)))
                } else {
                    current.playlists.map { playlist ->
                        if (playlist.id == selected.id) playlist.copy(trackIds = (playlist.trackIds + track.id).distinct()) else playlist
                    }
                }
                commit(current.copy(tracks = current.tracks + track, playlists = updatedPlaylists))
                if (selected == null) selectedPlaylistId = updatedPlaylists.first().id
                notice = "Telegram 음악을 플레이리스트에 추가했습니다."
            }
        )
    }
    if (showNewPlaylist) {
        NewPlaylistDialog(
            onDismiss = { showNewPlaylist = false },
            onCreate = { name ->
                val playlist = Playlist(name = name)
                commit(data.copy(playlists = data.playlists + playlist))
                selectedPlaylistId = playlist.id
                showNewPlaylist = false
            }
        )
    }
    if (showStationPicker) {
        StationPickerDialog(
            stations = data.stations,
            onDismiss = { showStationPicker = false },
            onSelect = { station ->
                showStationPicker = false
                val now = Calendar.getInstance()
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        val item = ScheduledPlay(stationId = station.id, stationName = station.name, atMillis = nextOccurrence(hour, minute))
                        requestSchedule(item)
                    },
                    now.get(Calendar.HOUR_OF_DAY),
                    now.get(Calendar.MINUTE),
                    false
                ).show()
            }
        )
    }

    if (showReceipt) {
        ListeningReceiptDialog(
            entries = receiptEntries,
            nowMillis = System.currentTimeMillis(),
            onDismiss = { showReceipt = false },
            onShare = { text ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "디따울림 청취 영수증")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                runCatching { context.startActivity(Intent.createChooser(shareIntent, "청취 영수증 공유")) }
                    .onFailure { notice = "청취 영수증 공유를 시작하지 못했습니다." }
            }
        )
    }

    pendingBackup?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingBackup = null },
            containerColor = GlassDialogBase,
            shape = GlassDialogShape,
            modifier = glassDialogModifier(),
            title = { Text("백업 불러오기", color = TextPrimary) },
            text = {
                Text(
                    "방송국 ${backup.data.stations.size}개 · 곡 ${backup.data.tracks.size}개 · 예약 ${backup.data.schedules.size}개로 현재 목록을 바꿉니다. 계속할까요?",
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val restored = pendingBackup
                    pendingBackup = null
                    if (restored != null) applyBackup(restored)
                }) { Text("불러오기") }
            },
            dismissButton = { TextButton(onClick = { pendingBackup = null }) { Text("취소") } }
        )
    }
}

private fun createMediaItem(media: PublishedMedia, title: String, artist: String, artwork: ByteArray? = null, mediaId: String = ""): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setArtworkData(artwork, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        .build()
    return MediaItem.Builder()
        .setMediaId(mediaId)
        .setUri(media.url)
        // Media3 CastPlayer uses this MIME as the receiver's Cast MediaInfo content type.
        .setMimeType(media.mimeType)
        .setMediaMetadata(metadata)
        .build()
}

private fun createMediaItem(uri: String, title: String, artist: String, artwork: ByteArray? = null, mediaId: String = ""): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setArtworkData(artwork, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        .build()
    return MediaItem.Builder().setMediaId(mediaId).setUri(uri).setMediaMetadata(metadata).build()
}

@Composable
private fun Modifier.filmGrain(): Modifier {
    val palette = LocalThemePalette.current
    return drawWithCache {
        val random = java.util.Random(27L)
        val specks = List((size.width * size.height / 2400f).toInt()) {
            Triple(random.nextFloat() * size.width, random.nextFloat() * size.height, 0.45f + random.nextFloat() * 0.5f)
        }
        onDrawBehind {
            when (palette.theme) {
                VisualTheme.CLEAN -> Unit
                VisualTheme.SOFT_NEO -> specks.forEach { (x, y, radius) ->
                    drawCircle(palette.text.copy(alpha = 0.035f), radius, Offset(x, y))
                }
                VisualTheme.MEMPHIS -> {
                    drawCircle(palette.tertiary.copy(alpha = 0.10f), size.minDimension * 0.15f, Offset(size.width * 0.98f, size.height * 0.06f))
                    drawCircle(palette.secondary.copy(alpha = 0.11f), size.minDimension * 0.08f, Offset(size.width * 0.04f, size.height * 0.38f))
                    val triangle = Path().apply {
                        moveTo(size.width * 0.82f, size.height * 0.25f)
                        lineTo(size.width * 0.95f, size.height * 0.17f)
                        lineTo(size.width * 0.99f, size.height * 0.32f)
                        close()
                    }
                    drawPath(triangle, palette.accent.copy(alpha = 0.12f))
                    specks.forEach { (x, y, radius) -> drawCircle(palette.text.copy(alpha = 0.025f), radius, Offset(x, y)) }
                }
                VisualTheme.ARCADE -> {
                    var y = 0f
                    val step = 10.dp.toPx()
                    while (y < size.height) {
                        drawLine(palette.secondary.copy(alpha = 0.055f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        y += step
                    }
                    drawRect(palette.accent.copy(alpha = 0.08f), Offset(size.width * 0.91f, size.height * 0.11f), Size(18.dp.toPx(), 18.dp.toPx()))
                    drawRect(palette.tertiary.copy(alpha = 0.08f), Offset(size.width * 0.04f, size.height * 0.61f), Size(12.dp.toPx(), 12.dp.toPx()))
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RadioScreen(
    modifier: Modifier,
    data: AppData,
    nowTitle: String,
    nowArtist: String,
    artworkBytes: ByteArray?,
    isPlaying: Boolean,
    isCasting: Boolean,
    activeStation: Station?,
    playerError: String?,
    isRecording: Boolean,
    recordingFile: java.io.File?,
    notice: String?,
    playPositionMs: Long,
    playDurationMs: Long,
    queuePosition: Int,
    queueCount: Int,
    isFavorite: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: Int,
    outputVolume: Float,
    sleepRemainingSeconds: Long,
    playStreak: Int,
    onNoticeShown: () -> Unit,
    onAddStation: () -> Unit,
    onEditStation: (Station) -> Unit,
    onPlayStation: (Station) -> Unit,
    onTogglePlayback: () -> Unit,
    onStop: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleRecording: () -> Unit,
    onExportRecording: () -> Unit,
    onFadeChanged: (Int) -> Unit,
    playbackSpeed: Float,
    abRange: AbRepeatRange?,
    abAnchorMs: Long?,
    eqEnabled: Boolean,
    eqPreset: EqualizerPreset,
    eqGains: List<Float>,
    eqSupported: Boolean,
    ambientLevels: List<Float>,
    ambientMaster: Float,
    onSpeedSelected: (Float) -> Unit,
    onAbPressed: () -> Unit,
    onAbClear: () -> Unit,
    onEqEnabledChanged: (Boolean) -> Unit,
    onEqPresetSelected: (EqualizerPreset) -> Unit,
    onEqGainChanged: (Int, Float) -> Unit,
    onAmbientLayerChanged: (Int, Float) -> Unit,
    onAmbientMasterChanged: (Float) -> Unit,
    onAmbientStop: () -> Unit,
    onOpenReceipt: () -> Unit
) {
    val palette = LocalThemePalette.current
    val clean = palette.theme == VisualTheme.CLEAN
    val cardShape = RoundedCornerShape(26.dp)
    val artShape = RoundedCornerShape(28.dp)
    val seekable = playDurationMs > 0L
    val progress = if (seekable) (playPositionMs.toFloat() / playDurationMs).coerceIn(0f, 1f) else 0f
    var stationSearchQuery by rememberSaveable { mutableStateOf("") }
    var showSleepTimerOptions by rememberSaveable { mutableStateOf(false) }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    var showPlaybackTools by rememberSaveable { mutableStateOf(false) }
    var showAmbientMixer by rememberSaveable { mutableStateOf(false) }
    var showLpMode by rememberSaveable { mutableStateOf(false) }
    val ambientIsOn = ambientLevels.any { it > 0.001f }
    val filteredStations = filterStationsForSearch(data.stations, stationSearchQuery)
    val stageArtwork = remember(artworkBytes) {
        artworkBytes?.let { bytes ->
            runCatching { android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }
    val queueText = when {
        queueCount > 0 && clean -> "대기열 $queuePosition / $queueCount"
        queueCount > 0 -> "QUEUE ${queuePosition.toString().padStart(2, '0')} / ${queueCount.toString().padStart(2, '0')}"
        clean -> "대기열 비어 있음"
        else -> "QUEUE --"
    }

    Column(modifier.fillMaxSize().filmGrain().padding(horizontal = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark(size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("디따울림", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                Text(
                    "WAVE POCKET · RADIO",
                    color = Muted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.8.sp
                )
            }
            AudioOutputButton()
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 18.dp)
        ) {
            item {
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (clean) "지금 재생 중" else "NOW PLAYING",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            queueText,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .glass(shape = RoundedCornerShape(50), tintAlpha = 0.10f, strokeAlpha = 0.20f)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(artShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1A1330), Color(0xFF0C1A28), Color(0xFF07201C))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (showLpMode) {
                            LpTurntableView(
                                artwork = stageArtwork,
                                isPlaying = isPlaying,
                                accent = palette.accent,
                                secondary = palette.secondary,
                                modifier = Modifier.fillMaxSize().padding(12.dp)
                            )
                        } else if (stageArtwork != null) {
                            Image(
                                bitmap = stageArtwork,
                                contentDescription = "앨범 아트",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    if (activeStation != null) Icons.Filled.Radio else Icons.Filled.LibraryMusic,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.55f),
                                    modifier = Modifier.size(52.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (activeStation != null) activeStation.name else "디따울림",
                                    color = Color.White.copy(alpha = 0.84f),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (activeStation != null) "LIVE STREAM" else "WAVE POCKET",
                                    color = Color.White.copy(alpha = 0.40f),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.sp
                                )
                            }
                        }
                        Box(
                            Modifier.matchParentSize().border(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.26f),
                                        Color.White.copy(alpha = 0.04f),
                                        palette.secondary.copy(alpha = 0.20f)
                                    )
                                ),
                                artShape
                            )
                        )
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .glass(shape = RoundedCornerShape(50), tintAlpha = 0.14f, strokeAlpha = 0.26f)
                                .clickable { showLpMode = !showLpMode }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                if (showLpMode) "앨범 아트" else "LP 모드",
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                nowTitle,
                                color = TextPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    nowArtist.ifBlank { activeStation?.name ?: "음악을 선택해 주세요" },
                                    color = Muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isCasting) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (clean) "외부 기기" else "CAST",
                                        color = palette.secondary,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        modifier = Modifier
                                            .glass(
                                                shape = RoundedCornerShape(50),
                                                tint = palette.secondary,
                                                tintAlpha = 0.16f,
                                                strokeAlpha = 0.24f
                                            )
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) "즐겨찾기 해제" else "즐겨찾기 추가",
                                tint = if (isFavorite) palette.tertiary else Muted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    if (seekable) {
                        ThinSeekBar(
                            fraction = progress,
                            enabled = true,
                            accentStart = palette.accent,
                            accentEnd = palette.secondary,
                            onScrub = { value -> onSeek((value * playDurationMs).toLong().coerceIn(0L, playDurationMs)) },
                            trackHeight = 3.dp,
                            thumbRadius = 5.dp
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatPlaybackTime(playPositionMs), color = TextPrimary.copy(alpha = 0.86f), fontSize = 10.sp, fontFamily = ThemeMonoFont)
                            Text(formatPlaybackTime(playDurationMs), color = Muted, fontSize = 10.sp, fontFamily = ThemeMonoFont)
                        }
                    } else if (activeStation != null) {
                        ThinSeekBar(
                            fraction = 0f,
                            enabled = false,
                            accentStart = palette.tertiary,
                            accentEnd = palette.secondary,
                            onScrub = {},
                            trackHeight = 3.dp,
                            thumbRadius = 5.dp
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (clean) "실시간 방송 · 탐색할 수 없어요" else "LIVE STREAM · SEEK UNAVAILABLE",
                                color = palette.tertiary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isPlaying) {
                                Text(
                                    "LIVE",
                                    color = palette.tertiary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    } else {
                        ThinSeekBar(
                            fraction = 0f,
                            enabled = false,
                            accentStart = palette.accent,
                            accentEnd = palette.secondary,
                            onScrub = {},
                            trackHeight = 3.dp,
                            thumbRadius = 5.dp
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("--:--", color = Muted, fontSize = 10.sp, fontFamily = ThemeMonoFont)
                            Text("--:--", color = Muted, fontSize = 10.sp, fontFamily = ThemeMonoFont)
                        }
                        Text(
                            if (queueCount > 0) "재생 정보를 불러오는 중" else "곡을 선택하면 진행 상황이 표시됩니다.",
                            color = Muted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onToggleShuffle, enabled = queueCount > 1, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = if (isShuffleEnabled) "셔플 끄기" else "셔플 켜기",
                                tint = if (isShuffleEnabled && queueCount > 1) palette.accent else Muted.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = onSkipPrevious, enabled = queueCount > 1, modifier = Modifier.size(54.dp)) {
                            Icon(
                                Icons.Filled.SkipPrevious,
                                contentDescription = "이전 곡",
                                tint = if (queueCount > 1) Color.White else Color.White.copy(alpha = 0.28f),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        IconButton(onClick = onTogglePlayback, modifier = Modifier.size(84.dp)) {
                            Crossfade(
                                targetState = isPlaying,
                                animationSpec = tween(durationMillis = 180),
                                label = "play-pause"
                            ) { playing ->
                                Icon(
                                    if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (playing) "일시정지" else "재생",
                                    tint = Color.White,
                                    modifier = Modifier.size(58.dp)
                                )
                            }
                        }
                        IconButton(onClick = onSkipNext, enabled = queueCount > 1, modifier = Modifier.size(54.dp)) {
                            Icon(
                                Icons.Filled.SkipNext,
                                contentDescription = "다음 곡",
                                tint = if (queueCount > 1) Color.White else Color.White.copy(alpha = 0.28f),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = onToggleRepeat, enabled = queueCount > 0, modifier = Modifier.size(44.dp)) {
                            val repeatDescription = when (repeatMode) {
                                Player.REPEAT_MODE_ONE -> "한 곡 반복 중"
                                Player.REPEAT_MODE_ALL -> "전체 반복 중"
                                else -> "반복 재생 켜기"
                            }
                            Icon(
                                if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                contentDescription = repeatDescription,
                                tint = if (repeatMode != Player.REPEAT_MODE_OFF) palette.accent else Muted.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToolChip(
                            token = "EQ",
                            label = if (eqEnabled) eqPreset.label else "이퀄라이저",
                            active = eqEnabled,
                            onClick = { showEqualizer = true },
                            modifier = Modifier.weight(1f)
                        )
                        ToolChip(
                            token = formatPlaybackSpeed(playbackSpeed),
                            label = "속도",
                            active = normalizedPlaybackSpeed(playbackSpeed) != 1f,
                            onClick = { showPlaybackTools = true },
                            modifier = Modifier.weight(1f)
                        )
                        ToolChip(
                            token = "A-B",
                            label = describeAbRepeat(abRange),
                            active = abRange != null || abAnchorMs != null,
                            onClick = { showPlaybackTools = true },
                            modifier = Modifier.weight(1f)
                        )
                        ToolChip(
                            token = "~",
                            label = if (ambientIsOn) "자연음 켜짐" else "자연음",
                            active = ambientIsOn,
                            onClick = { showAmbientMixer = true },
                            modifier = Modifier.weight(1f)
                        )
                        ToolChip(
                            token = "R",
                            label = "영수증",
                            active = false,
                            onClick = onOpenReceipt,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(10.dp))
                        ThinSeekBar(
                            fraction = outputVolume,
                            enabled = true,
                            accentStart = palette.secondary,
                            accentEnd = palette.accent,
                            onScrub = onVolumeChange,
                            modifier = Modifier.weight(1f),
                            trackHeight = 3.dp,
                            thumbRadius = 4.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${(outputVolume * 100).toInt()}%",
                            color = Muted,
                            fontSize = 10.sp,
                            fontFamily = ThemeMonoFont,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(34.dp)
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StageChip(
                            icon = Icons.Filled.Stop,
                            label = if (clean) "정지" else "STOP",
                            tint = palette.tertiary,
                            onClick = onStop,
                            modifier = Modifier.weight(1f)
                        )
                        StageChip(
                            icon = Icons.Filled.Alarm,
                            label = if (sleepRemainingSeconds > 0L) formatSleepTimerTime(sleepRemainingSeconds) else if (clean) "취침 타이머" else "SLEEP",
                            tint = palette.secondary,
                            onClick = { showSleepTimerOptions = true },
                            modifier = Modifier.weight(1f)
                        )
                        StageChip(
                            icon = Icons.Filled.CheckCircle,
                            label = if (clean) "${playStreak}일 연속" else "${playStreak} DAYS",
                            tint = palette.accent,
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    WaveformVisualizer(isPlaying = isPlaying, modifier = Modifier.fillMaxWidth().height(30.dp))
                }
            }

            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass(shape = cardShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (clean) "내 라디오" else "YOUR STATIONS",
                            color = palette.secondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (clean) 0.sp else 1.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (stationSearchQuery.isBlank()) data.stations.size.toString().padStart(2, '0') else "${filteredStations.size}/${data.stations.size}",
                            color = Muted,
                            fontSize = 10.sp,
                            fontFamily = ThemeMonoFont
                        )
                        IconButton(onClick = onAddStation) {
                            Icon(Icons.Filled.Add, contentDescription = "방송국 추가", tint = palette.accent)
                        }
                    }
                    OutlinedTextField(
                        value = stationSearchQuery,
                        onValueChange = { stationSearchQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        singleLine = true,
                        placeholder = { Text("방송국 이름 검색", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Muted) },
                        trailingIcon = {
                            if (stationSearchQuery.isNotBlank()) {
                                IconButton(onClick = { stationSearchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "검색어 지우기")
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent.copy(alpha = 0.55f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                            focusedContainerColor = Color.White.copy(alpha = 0.05f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                            cursorColor = palette.accent,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedPlaceholderColor = Muted,
                            unfocusedPlaceholderColor = Muted
                        )
                    )
                    if (data.stations.isEmpty()) {
                        Text(
                            "등록된 방송국이 없습니다. 사용 허가를 확인한 주소를 추가하세요.",
                            color = Muted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(vertical = 14.dp)
                        )
                    } else if (filteredStations.isEmpty()) {
                        Text("검색 결과가 없습니다.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 14.dp))
                    } else filteredStations.forEach { station ->
                        val isActive = activeStation?.id == station.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .glass(
                                    shape = RoundedCornerShape(16.dp),
                                    tint = if (isActive) palette.accent else Color.White,
                                    tintAlpha = if (isActive) 0.10f else 0.03f,
                                    strokeAlpha = if (isActive) 0.26f else 0.12f
                                )
                                .clickable { onPlayStation(station) }
                                .padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(palette.accent.copy(alpha = 0.30f), palette.secondary.copy(alpha = 0.20f))
                                        ),
                                        RoundedCornerShape(13.dp)
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Radio,
                                    contentDescription = null,
                                    tint = if (isActive && isPlaying) palette.accent else Color.White.copy(alpha = 0.82f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    station.name,
                                    color = TextPrimary,
                                    fontWeight = if (clean) FontWeight.SemiBold else FontWeight.Black,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (clean) {
                                        if (station.permissionConfirmed) "사용 허가 확인됨" else "사용 허가 확인 필요"
                                    } else {
                                        if (station.permissionConfirmed) "PERMISSION CONFIRMED" else "CHECK PERMISSION"
                                    },
                                    color = Muted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = if (clean) FontFamily.SansSerif else ThemeMonoFont,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onEditStation(station) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "방송국 수정", tint = Muted, modifier = Modifier.size(18.dp))
                            }
                            Icon(Icons.Filled.PlayArrow, contentDescription = "재생", tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Divider(color = Color.White.copy(alpha = 0.07f))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (clean) "라디오 녹음" else "RECORDING",
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (clean) 0.sp else 1.sp
                            )
                            Text(
                                if (clean) {
                                    if (isRecording) "녹음 중 · MP3" else "인터넷 라디오를 MP3로 녹음"
                                } else {
                                    if (isRecording) "RECORDING · MP3 STREAM" else "ICECAST / SHOUTCAST STREAM CAPTURE"
                                },
                                color = Muted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onToggleRecording, enabled = activeStation != null) {
                            Icon(
                                if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                                contentDescription = if (isRecording) "녹음 중지" else "녹음 시작",
                                tint = if (isRecording) Color(0xFFFF6581) else palette.accent
                            )
                        }
                    }
                    recordingFile?.let { file ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                file.name,
                                color = TextPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onExportRecording, enabled = !isRecording) {
                                Text(if (clean) "파일 저장" else "EXPORT", maxLines = 1)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Divider(color = Color.White.copy(alpha = 0.07f))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Text(
                            if (clean) "전환 페이드" else "CROSSFADE",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (clean) 0.sp else 1.sp
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (clean) "${data.fadeSeconds}초" else "${data.fadeSeconds}s",
                            color = palette.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = if (clean) FontFamily.SansSerif else ThemeMonoFont,
                            maxLines = 1
                        )
                    }
                    Slider(
                        value = data.fadeSeconds.toFloat(),
                        onValueChange = { onFadeChanged(it.toInt()) },
                        valueRange = 0f..10f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                        )
                    )
                    Text(
                        if (clean) "방송 전환과 정지 시 음량을 부드럽게 조절합니다." else "Soft transition on station change and stop",
                        color = Muted,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (playerError != null) {
            Text(playerError, color = Color(0xFFFF7185), fontSize = 11.sp, modifier = Modifier.padding(vertical = 2.dp))
        }
        if (notice != null) {
            TextButton(onClick = onNoticeShown, modifier = Modifier.fillMaxWidth()) {
                Text(notice, color = palette.accent, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    if (showSleepTimerOptions) {
        GlassSheet(onDismiss = { showSleepTimerOptions = false }) {
            Text("취침 타이머", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (sleepRemainingSeconds > 0L) {
                Spacer(Modifier.height(4.dp))
                Text("남은 시간 ${formatSleepTimerTime(sleepRemainingSeconds)}", color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            listOf(15, 30, 45, 60, 90).forEach { minutes ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                        .clickable {
                            onSetSleepTimer(minutes)
                            showSleepTimerOptions = false
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(11.dp))
                    Text("${minutes}분 후 재생 중지", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                }
            }
            if (sleepRemainingSeconds > 0L) {
                TextButton(
                    onClick = {
                        onCancelSleepTimer()
                        showSleepTimerOptions = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("타이머 취소", color = palette.tertiary) }
            }
            TextButton(onClick = { showSleepTimerOptions = false }, modifier = Modifier.fillMaxWidth()) {
                Text("닫기", color = Muted)
            }
        }
    }

    if (showEqualizer) {
        GlassSheet(onDismiss = { showEqualizer = false }) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("10밴드 이퀄라이저", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (eqSupported) "재생 세션에 연결됨 · 밴드를 움직이면 커스텀으로 저장됩니다."
                        else "재생을 시작하면 연결됩니다. 기기·출력이 지원하지 않으면 설정만 저장됩니다.",
                        color = Muted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
                Switch(checked = eqEnabled, onCheckedChange = onEqEnabledChanged)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                EqualizerPreset.values().filter { it != EqualizerPreset.CUSTOM }.forEach { option ->
                    val selected = eqPreset == option
                    Box(
                        Modifier
                            .weight(1f)
                            .background(
                                if (selected) palette.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                                RoundedCornerShape(12.dp)
                            )
                            .border(
                                1.dp,
                                if (selected) palette.accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onEqPresetSelected(option) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            option.label,
                            color = if (selected) TextPrimary else Muted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth()) {
                eqGains.forEachIndexed { index, gain ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            equalizerBandLabel(index),
                            color = Muted,
                            fontSize = 9.sp,
                            fontFamily = ThemeMonoFont,
                            modifier = Modifier.width(34.dp)
                        )
                        Slider(
                            value = gain,
                            onValueChange = { value -> onEqGainChanged(index, value) },
                            valueRange = EQUALIZER_MIN_GAIN_DB..EQUALIZER_MAX_GAIN_DB,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                            )
                        )
                        Text(
                            String.format(Locale.US, "%+.1f", gain),
                            color = TextPrimary.copy(alpha = 0.86f),
                            fontSize = 9.sp,
                            fontFamily = ThemeMonoFont,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(36.dp)
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (eqEnabled) "켜짐 · ${eqPreset.label}" else "꺼짐",
                    color = palette.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { onEqPresetSelected(EqualizerPreset.FLAT) }) { Text("초기화", color = Muted) }
            }
        }
    }

    if (showPlaybackTools) {
        GlassSheet(onDismiss = { showPlaybackTools = false }) {
            Text("재생 속도와 구간 반복", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("0.8배에서 1.5배까지 · 방송·외부 기기 재생에는 적용되지 않을 수 있습니다.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                PLAYBACK_SPEED_OPTIONS.forEach { speed ->
                    val selected = normalizedPlaybackSpeed(speed) == normalizedPlaybackSpeed(playbackSpeed)
                    Box(
                        Modifier
                            .weight(1f)
                            .background(
                                if (selected) palette.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                                RoundedCornerShape(12.dp)
                            )
                            .border(
                                1.dp,
                                if (selected) palette.accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onSpeedSelected(speed) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            formatPlaybackSpeed(speed),
                            color = if (selected) TextPrimary else Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Divider(color = Color.White.copy(alpha = 0.10f))
            Spacer(Modifier.height(10.dp))
            Text("A-B 구간 반복", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                when {
                    abRange != null -> "${describeAbRepeat(abRange)} 구간을 반복하고 있습니다."
                    abAnchorMs != null -> "A ${formatAbRepeatTime(abAnchorMs)} 지점 · B 지점에서 한 번 더 누르세요."
                    else -> "재생 중인 곡에서 A 지점, B 지점 순서로 누르면 그 구간만 반복합니다."
                },
                color = Muted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                GlassPill(onClick = onAbPressed, modifier = Modifier.weight(1f), emphasized = abAnchorMs != null) {
                    Text(
                        when {
                            abAnchorMs != null -> "B 지점"
                            abRange != null -> "다시 지정"
                            else -> "A 지점"
                        },
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                GlassPill(onClick = onAbClear, modifier = Modifier.weight(1f)) {
                    Text("해제", color = TextPrimary, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }

    if (showAmbientMixer) {
        GlassSheet(onDismiss = { showAmbientMixer = false }) {
            Text("자연음 믹서", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "음악 위에 빗소리·파도·장작불을 겹쳐 들려줍니다. 볼륨은 음악과 따로 조절됩니다.",
                color = Muted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(10.dp))
            AmbientLayer.values().forEach { layer ->
                val level = ambientLevels.getOrElse(layer.ordinal) { 0f }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.width(66.dp)) {
                        Text(
                            layer.label,
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            layer.hint,
                            color = Muted,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Slider(
                        value = level,
                        onValueChange = { value -> onAmbientLayerChanged(layer.ordinal, value) },
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.secondary,
                            activeTrackColor = palette.secondary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                        )
                    )
                    Text(
                        "${(level * 100).toInt()}%",
                        color = Muted,
                        fontSize = 9.sp,
                        fontFamily = ThemeMonoFont,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }
            Divider(color = Color.White.copy(alpha = 0.10f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            ) {
                Text(
                    "전체 볼륨",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(66.dp)
                )
                Slider(
                    value = ambientMaster,
                    onValueChange = onAmbientMasterChanged,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                    )
                )
                Text(
                    "${(ambientMaster * 100).toInt()}%",
                    color = Muted,
                    fontSize = 9.sp,
                    fontFamily = ThemeMonoFont,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(34.dp)
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onAmbientStop) { Text("모두 끄기", color = palette.tertiary) }
                TextButton(onClick = { showAmbientMixer = false }) { Text("닫기", color = Muted) }
            }
        }
    }
}

@Composable
private fun WaveformVisualizer(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalThemePalette.current
    if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "waveform")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.2831855f,
            animationSpec = infiniteRepeatable(animation = tween(durationMillis = 2800, easing = LinearEasing)),
            label = "wave-phase"
        )
        WaveformBars(palette, phase, isPlaying = true, modifier = modifier)
    } else {
        WaveformBars(palette, phase = 0f, isPlaying = false, modifier = modifier)
    }
}

@Composable
private fun WaveformBars(palette: UiPalette, phase: Float, isPlaying: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val count = 34
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        for (index in 0 until count) {
            val wave = if (isPlaying) abs(sin(index * 0.66f + phase)) else 0.12f + (index % 3) * 0.025f
            val barHeight = size.height * (0.17f + wave * 0.78f)
            val x = index * (barWidth + gap)
            val y = (size.height - barHeight) / 2f
            val barColor = if (palette.theme == VisualTheme.CLEAN) {
                when {
                    index % 13 == 0 -> palette.tertiary.copy(alpha = 0.78f)
                    index % 7 == 0 -> palette.secondary
                    else -> palette.accent
                }
            } else if (index % 5 == 0) palette.tertiary else if (index % 3 == 0) palette.secondary else palette.accent
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        }
    }
}

private fun formatPlaybackTime(milliseconds: Long): String {
    val seconds = (milliseconds.coerceAtLeast(0L) / 1000L).toInt()
    return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
}

private fun formatSleepTimerTime(secondsRemaining: Long): String {
    val totalSeconds = secondsRemaining.coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", totalSeconds / 60L, totalSeconds % 60L)
}

@Composable
private fun BrandMark(size: Dp = 40.dp) {
    val shape = RoundedCornerShape(if (size < 36.dp) 10.dp else 12.dp)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.06f))), shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_art),
            contentDescription = "디따울림",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun Artwork(bytes: ByteArray?, size: androidx.compose.ui.unit.Dp = 180.dp, borderColor: Color = OutlineColor, borderWidth: androidx.compose.ui.unit.Dp = 2.dp) {
    val bitmap = remember(bytes) {
        bytes?.let { runCatching { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
    }
    val shape = MaterialTheme.shapes.small
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = "앨범 아트", modifier = Modifier.size(size).clip(shape).border(borderWidth, borderColor, shape))
    } else {
        Box(Modifier.size(size).background(SurfaceColor, shape).border(borderWidth, borderColor, shape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.LibraryMusic, contentDescription = null, tint = Accent, modifier = Modifier.size(size * 0.38f))
        }
    }
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@Composable
private fun AudioOutputButton() {
    AndroidView(
        factory = { context ->
            MediaRouteButton(context).apply {
                contentDescription = "오디오 출력 선택"
                MediaRouteButtonFactory.setUpMediaRouteButton(context, this)
            }
        },
        modifier = Modifier.size(48.dp)
    )
}

@Composable
private fun LibraryScreen(
    modifier: Modifier,
    data: AppData,
    ftpServers: List<FtpServer>,
    selectedPlaylistId: String,
    onSelectPlaylist: (String) -> Unit,
    onSharePlaylist: (Playlist, List<LocalTrack>) -> Unit,
    onOpenFtp: () -> Unit,
    onOpenTelegram: () -> Unit,
    notice: String?,
    onNoticeShown: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onAddAudio: () -> Unit,
    onPlayTrack: (LocalTrack) -> Unit,
    onPlayPlaylist: (List<LocalTrack>) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    onPersistTracks: (List<LocalTrack>) -> Unit
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val tracks = uris.mapNotNull { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                readTrackMetadata(context, uri)
            }.getOrNull()
        }
        if (tracks.isNotEmpty()) onPersistTracks(tracks)
    }
    var showPlaylistList by remember { mutableStateOf(false) }
    val clean = LocalThemePalette.current.theme == VisualTheme.CLEAN
    val selected = data.playlists.firstOrNull { it.id == selectedPlaylistId } ?: data.playlists.firstOrNull()
    val playlistTracks = selected?.trackIds.orEmpty().mapNotNull { id -> data.tracks.firstOrNull { it.id == id } }
    var trackSearchQuery by rememberSaveable { mutableStateOf("") }
    val displayTracks = if (trackSearchQuery.isBlank()) playlistTracks else filterTracksForSearch(data.tracks, trackSearchQuery)
    val selectedTrackIds = selected?.trackIds?.toSet().orEmpty()

    Column(modifier.fillMaxSize().filmGrain().padding(horizontal = 18.dp)) {
        Text(if (clean) "내 보관함" else "YOUR LIBRARY", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = if (clean) 0.sp else 1.3.sp, modifier = Modifier.padding(top = 14.dp))
        Text("내 음악", color = TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold, fontFamily = ThemeDisplayFont)
        Text("MP3, FLAC 등 기기의 음악 파일", color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GlassPill(onClick = { showPlaylistList = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.QueueMusic, contentDescription = null, tint = Color.White.copy(alpha = 0.82f), modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    selected?.name ?: "플레이리스트 선택",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GlassPill(onClick = { picker.launch(arrayOf("audio/*")) }, emphasized = true) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF06070C), modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("파일 추가", color = Color(0xFF06070C), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        GlassPill(
            onClick = onOpenFtp,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.Start
        ) {
            Icon(Icons.Filled.Cloud, contentDescription = null, tint = SecondaryAccent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (ftpServers.isEmpty()) "FTP/FTPS 서버에서 음악 찾기" else "FTP/FTPS 음악 서버 · ${ftpServers.size}개",
                color = TextPrimary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        GlassPill(
            onClick = onOpenTelegram,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.Start
        ) {
            Icon(Icons.Filled.Cloud, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Telegram Saved Messages에서 음악 가져오기",
                color = TextPrimary,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedTextField(
            value = trackSearchQuery,
            onValueChange = { trackSearchQuery = it },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            singleLine = true,
            placeholder = { Text("제목·아티스트·파일명 검색", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Muted) },
            trailingIcon = {
                if (trackSearchQuery.isNotBlank()) {
                    IconButton(onClick = { trackSearchQuery = "" }) { Icon(Icons.Filled.Close, contentDescription = "검색어 지우기") }
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Accent.copy(alpha = 0.55f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                focusedContainerColor = Color.White.copy(alpha = 0.05f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                cursorColor = Accent,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedPlaceholderColor = Muted,
                unfocusedPlaceholderColor = Muted
            )
        )
        notice?.let { message ->
            TextButton(onClick = onNoticeShown, modifier = Modifier.fillMaxWidth()) {
                Text(message, color = Accent, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (trackSearchQuery.isBlank()) "${playlistTracks.size}곡" else "${displayTracks.size}곡 검색 결과", color = Muted, fontSize = 11.sp, fontFamily = if (clean) FontFamily.SansSerif else FontFamily.Monospace, letterSpacing = if (clean) 0.sp else 0.5.sp, maxLines = 1)
            if (displayTracks.isNotEmpty()) {
                TextButton(onClick = { onPlayPlaylist(displayTracks) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text("전체 재생")
                }
            }
            TextButton(onClick = onCreatePlaylist) { Text("새 플레이리스트") }
        }
        if (displayTracks.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(22.dp)).padding(20.dp)
            ) {
                Text(if (trackSearchQuery.isBlank()) "아직 곡이 없습니다" else "검색 결과가 없습니다", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(if (trackSearchQuery.isBlank()) "파일 추가를 눌러 기기에서 MP3·FLAC 파일을 선택하세요." else "제목, 아티스트 또는 파일명을 확인해 보세요.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(displayTracks, key = { _, track -> track.id }) { index, track ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glass(shape = RoundedCornerShape(18.dp), tintAlpha = 0.04f, strokeAlpha = 0.14f)
                            .clickable { onPlayTrack(track) }
                            .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text((index + 1).toString().padStart(2, '0'), color = Accent, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = TextPrimary, fontWeight = FontWeight.Medium, fontFamily = ThemeDisplayFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOf(track.artist, track.album).filter(String::isNotBlank).joinToString(" · "), color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            formatFlacLabel(track)?.let { label ->
                                Text(label, color = Accent, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = FontFamily.Monospace)
                            }
                        }
                        if (selectedTrackIds.contains(track.id)) {
                            IconButton(onClick = { onRemoveTrack(track.id) }) { Icon(Icons.Filled.Delete, contentDescription = "플레이리스트에서 제거", tint = Muted) }
                        }
                    }
                }
            }
        }
    }
    if (showPlaylistList) {
        GlassSheet(onDismiss = { showPlaylistList = false }) {
            Text("플레이리스트", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            data.playlists.forEach { playlist ->
                val tracks = playlist.trackIds.mapNotNull { id -> data.tracks.firstOrNull { it.id == id } }
                val isCurrent = playlist.id == selectedPlaylistId
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .glass(
                            shape = RoundedCornerShape(16.dp),
                            tint = if (isCurrent) Accent else Color.White,
                            tintAlpha = if (isCurrent) 0.12f else 0.04f,
                            strokeAlpha = if (isCurrent) 0.26f else 0.14f
                        )
                        .clickable {
                            onSelectPlaylist(playlist.id)
                            showPlaylistList = false
                        }
                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${playlist.name}", color = if (isCurrent) Accent else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${tracks.size}곡", color = Muted, fontSize = 10.sp)
                    }
                    IconButton(onClick = { onSharePlaylist(playlist, tracks) }, enabled = tracks.isNotEmpty()) {
                        Icon(Icons.Filled.Share, contentDescription = "${playlist.name} 공유", tint = if (tracks.isNotEmpty()) Accent else Muted, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onDeletePlaylist(playlist) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "플레이리스트 삭제", tint = Muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { showPlaylistList = false }, modifier = Modifier.fillMaxWidth()) {
                Text("닫기", color = Muted)
            }
        }
    }
}

@Composable
private fun ScheduleScreen(
    modifier: Modifier,
    data: AppData,
    onAddSchedule: (Station) -> Unit,
    onDeleteSchedule: (ScheduledPlay) -> Unit,
    onPickStation: () -> Unit
) {
    Column(modifier.fillMaxSize().filmGrain().padding(horizontal = 18.dp)) {
        val clean = LocalThemePalette.current.theme == VisualTheme.CLEAN
        Text(if (clean) "자동 재생" else "SCHEDULE", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = if (clean) 0.sp else 1.3.sp, modifier = Modifier.padding(top = 14.dp))
        Text("예약 재생", color = TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold, fontFamily = ThemeDisplayFont)
        Text("선택한 시각에 방송을 자동 재생합니다. Android 12 이상에서는 알람 권한이 필요합니다.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        GlassPill(
            onClick = { if (data.stations.isNotEmpty()) onPickStation() },
            modifier = Modifier.fillMaxWidth(),
            emphasized = data.stations.isNotEmpty()
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                tint = if (data.stations.isNotEmpty()) Color(0xFF06070C) else Muted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "방송 예약 추가",
                color = if (data.stations.isNotEmpty()) Color(0xFF06070C) else Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (data.stations.isEmpty()) {
            Text("예약할 방송국이 없습니다. 라디오 탭에서 사용 허가를 확인한 방송을 추가하세요.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 14.dp))
        }
        Spacer(Modifier.height(14.dp))
        if (data.schedules.isEmpty()) {
            Column(Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(22.dp)).padding(18.dp)) {
                Text("등록된 예약이 없습니다.", color = Muted)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(data.schedules.sortedBy { it.atMillis }, key = { it.id }) { item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glass(shape = RoundedCornerShape(20.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                            .padding(start = 15.dp, top = 12.dp, bottom = 12.dp, end = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Alarm, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.stationName, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.KOREA).format(Date(item.atMillis)), color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = { onDeleteSchedule(item) }) { Icon(Icons.Filled.Delete, contentDescription = "예약 삭제", tint = Muted) }
                    }
                }
            }
        }
    }
    // The station picker is owned by the app root so the selected station remains available to the alarm creator.
    if (data.schedules.isEmpty() && data.stations.isEmpty()) Unit
}

@Composable
private fun SettingsScreen(
    modifier: Modifier,
    data: AppData,
    selectedTheme: VisualTheme,
    onThemeChanged: (VisualTheme) -> Unit,
    onFadeChanged: (Int) -> Unit,
    onRoutePicker: () -> Unit,
    repairTags: Boolean,
    eqSupported: Boolean,
    onRepairTagsChanged: (Boolean) -> Unit,
    onOpenReceipt: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val context = LocalContext.current
    val appVersion = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull()?.takeIf(String::isNotBlank) ?: "알 수 없음"
    }
    val clean = LocalThemePalette.current.theme == VisualTheme.CLEAN
    Column(modifier.fillMaxSize().filmGrain().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Text(if (clean) "내 환경" else "SETTINGS", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = if (clean) 0.sp else 1.4.sp, modifier = Modifier.padding(top = 14.dp))
        Text("설정", color = TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold, fontFamily = ThemeDisplayFont, modifier = Modifier.padding(bottom = 14.dp))
        Card(
            modifier = Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(28.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (clean) 0.035f else 0f), Color.Transparent)))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text(if (clean) "테마 선택" else "CHOOSE YOUR THEME", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = if (clean) 0.sp else 1.sp)
                VisualTheme.values().forEach { theme ->
                    ThemeOptionRow(theme = theme, selected = theme == selectedTheme, onClick = { onThemeChanged(theme) })
                }
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Text(if (clean) "전환 페이드 · ${data.fadeSeconds}초" else "CROSSFADE · ${data.fadeSeconds}s", color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Slider(
                    value = data.fadeSeconds.toFloat(),
                    onValueChange = { onFadeChanged(it.toInt()) },
                    valueRange = 0f..10f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = Accent,
                        activeTrackColor = Accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                    )
                )
                Text("방송국 전환 시 음량을 부드럽게 연결합니다.", color = Muted, fontSize = 12.sp)
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Text(if (clean) "오디오 출력" else "AUDIO OUTPUT", color = TextPrimary, fontWeight = FontWeight.Bold)
                Text("Bluetooth·USB·Cast 출력은 Android 시스템 미디어 라우팅을 따릅니다.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AudioOutputButton()
                    Spacer(Modifier.width(10.dp))
                    Text("출력 장치 선택", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = onRoutePicker) { Text("도움말", maxLines = 1) }
                }
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Text(if (clean) "지원 형식 및 기능" else "SUPPORTED AUDIO", color = TextPrimary, fontWeight = FontWeight.Bold)
                Text(if (clean) """• 로컬 음악 라이브러리와 플레이리스트
• Telegram Saved Messages 가져오기
• FTP/FTPS 음악 서버
• FLAC 샘플레이트와 비트 깊이 표시
• 인터넷 라디오, MP3 녹음 및 예약 재생""" else """• 로컬 오디오: Android 디코더가 지원하는 MP3·FLAC 등
• Telegram Saved Messages 가져오기
• FTP/FTPS 음악 서버
• FLAC 샘플레이트와 비트 깊이 표시
• Icecast/Shoutcast 및 HLS 라디오
• ICY 메타데이터 표시와 MP3 스트림 녹음""", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Text(if (clean) "앱 정보" else "APP INFO", color = TextPrimary, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("앱 이름", color = Muted)
                    Text("디따울림", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("버전", color = Muted)
                    Text(appVersion, color = TextPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card(
            modifier = Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(28.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    if (clean) "청취와 백업" else "LISTENING & BACKUP",
                    color = Accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (clean) 0.sp else 1.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("청취 영수증", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("이번 달·전체 많이 들은 곡과 방송 TOP 20", color = Muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = onOpenReceipt) { Text("열기", maxLines = 1) }
                }
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("한글 태그 자동 보정", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            "깨진 EUC-KR·CP949 제목과 아티스트를 불러올 때 고칩니다.",
                            color = Muted,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Switch(checked = repairTags, onCheckedChange = onRepairTagsChanged)
                }
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Text("백업", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                    "방송국·플레이리스트·즐겨찾기·예약·EQ 설정을 JSON 파일로 보관합니다. FTP 비밀번호는 포함되지 않습니다.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                        Text("내보내기", maxLines = 1)
                    }
                    OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                        Text("불러오기", maxLines = 1)
                    }
                }
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("이퀄라이저", color = Muted)
                    Text(
                        if (eqSupported) "사용 가능" else "재생 후 연결",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ThemeOptionRow(theme: VisualTheme, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalThemePalette.current
    val option = paletteFor(theme)
    val clean = palette.theme == VisualTheme.CLEAN
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 2.dp)
            .glass(
                shape = shape,
                tint = if (selected) option.accent else Color.White,
                tintAlpha = if (selected) 0.14f else 0.04f,
                strokeAlpha = if (selected) 0.36f else 0.12f
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(option.accent, option.secondary, option.tertiary).forEach { swatch ->
                Box(Modifier.size(if (clean) 9.dp else 12.dp).background(swatch, RoundedCornerShape(3.dp)))
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(theme.title, color = TextPrimary, fontSize = 12.sp, fontWeight = if (clean) FontWeight.SemiBold else FontWeight.Black, fontFamily = if (clean) FontFamily.SansSerif else ThemeMonoFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(theme.subtitle, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = "선택됨", tint = option.accent)
    }
}

@Composable
private fun AddStationDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var permission by remember { mutableStateOf(false) }
    val validUrl = url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = { Text("방송국 등록", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("방송국 이름") }, singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("스트림 URL") }, placeholder = { Text("https://… 또는 http://…") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = permission, onCheckedChange = { permission = it })
                    Text("이 스트림을 앱에서 사용할 권한을 확인했습니다.", color = Muted, fontSize = 12.sp)
                }
                Text("방송 콘텐츠의 앱 내 재생 권한을 직접 확인한 URL만 등록하세요.", color = Muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), url.trim()) }, enabled = name.isNotBlank() && validUrl && permission) { Text("등록") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}

@Composable
private fun NewPlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = { Text("플레이리스트 만들기", color = TextPrimary) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("이름") }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onCreate(name.trim()) }, enabled = name.isNotBlank()) { Text("만들기") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}

@Composable
private fun StationPickerDialog(stations: List<Station>, onDismiss: () -> Unit, onSelect: (Station) -> Unit) {
    GlassSheet(onDismiss = onDismiss) {
        Text("예약할 방송국 선택", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        val selectable = stations.filter { it.permissionConfirmed }
        if (selectable.isEmpty()) {
            Text("사용 허가가 확인된 방송국이 없습니다.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp))
        }
        selectable.forEach { station ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                    .clickable { onSelect(station) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Radio, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(11.dp))
                Text(station.name, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Filled.Alarm, contentDescription = null, tint = Muted, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("닫기", color = Muted) }
    }
}

internal fun readTrackMetadata(context: Context, uri: Uri): LocalTrack {
    val displayName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.takeIf(String::isNotBlank)
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
        ?: "오디오 파일"
    val retriever = MediaMetadataRetriever()
    val (title, artist, album) = try {
        retriever.setDataSource(context, uri)
        Triple(
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf(String::isNotBlank) ?: displayName.substringBeforeLast('.'),
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf(String::isNotBlank) ?: "알 수 없는 아티스트",
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
        )
    } finally {
        runCatching { retriever.release() }
    }
    val flacInfo = readFlacStreamInfo(context, uri)
    val track = LocalTrack(
        uri = uri.toString(),
        title = title,
        artist = artist,
        album = album,
        sampleRateHz = flacInfo?.sampleRateHz,
        bitsPerSample = flacInfo?.bitsPerSample,
        fileName = displayName
    )
    return repairTrackTags(track, koreanTagRepairEnabled(context))
}

private fun readArtwork(context: Context, uri: Uri): ByteArray? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.embeddedPicture
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}


@Composable
private fun EditStationDialog(station: Station, onDismiss: () -> Unit, onSave: (String, String, Boolean) -> Unit) {
    var name by remember(station.id) { mutableStateOf(station.name) }
    var url by remember(station.id) { mutableStateOf(station.url) }
    var permission by remember(station.id) { mutableStateOf(station.permissionConfirmed) }
    val validUrl = url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = { Text("방송국 수정", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("방송국 이름") }, singleLine = true)
                OutlinedTextField(
                    value = url,
                    onValueChange = { value ->
                        url = value
                        permission = value.trim() == station.url && station.permissionConfirmed
                    },
                    label = { Text("스트림 URL") },
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = permission, onCheckedChange = { permission = it })
                    Text("현재 URL을 앱에서 사용할 권한을 확인했습니다.", color = Muted, fontSize = 12.sp)
                }
                if (url.trim() != station.url) {
                    Text("URL 변경 시 새 스트림의 앱 사용 권한을 다시 확인해야 합니다.", color = Muted, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), url.trim(), permission) }, enabled = name.isNotBlank() && validUrl && permission) { Text("저장") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}

private fun formatFlacLabel(track: LocalTrack): String? {
    val extension = Uri.parse(track.uri).lastPathSegment?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)
    if (track.sampleRateHz == null && track.bitsPerSample == null && extension != "flac") return null
    val rate = track.sampleRateHz?.takeIf { it > 0 }?.let { hz ->
        val whole = hz / 1000
        val remainder = hz % 1000
        val formatted = if (remainder == 0) whole.toString() else {
            "$whole.${"%03d".format(Locale.ROOT, remainder).trimEnd('0')}"
        }
        "$formatted kHz"
    }
    val bits = track.bitsPerSample?.takeIf { it > 0 }?.let { "$it-bit" }
    val details = listOfNotNull(rate, bits).joinToString(" · ")
    return if (details.isBlank()) "FLAC" else "$details FLAC"
}
