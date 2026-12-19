package com.wavepocket.radio

import android.Manifest
import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material.icons.filled.MoreHoriz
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
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Send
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
    CLEAN("코스믹 에메랄드 글래스", "딥 스페이스 · 에메랄드 · 리퀴드 글래스"),
    DEEP_VINYL("딥 바이닐", "레코드 그루브 · 웜 앰버 · 아날로그"),
    OLED_PURE_DARK("OLED 퓨어 다크", "블랙 · 에메랄드 · 절전형"),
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
    VisualTheme.CLEAN -> UiPalette(theme, Color(0xFF06070C), Color(0xFF101322), Color(0xFF1B1F31), Color(0xFF2FE3B4), Color(0xFFA98BFF), Color(0xFFF777AE), Color(0xFFB8BAD0), Color(0xFFF6F4FF), Color(0xFF2B2F45))
    VisualTheme.DEEP_VINYL -> UiPalette(theme, Color(0xFF100D0A), Color(0xFF1C1712), Color(0xFF292118), Color(0xFFE2A95F), Color(0xFFB96E4B), Color(0xFFF0D7A8), Color(0xFFB9AB98), Color(0xFFFFF6E8), Color(0xFF504337))
    VisualTheme.OLED_PURE_DARK -> UiPalette(theme, Color(0xFF000000), Color(0xFF050807), Color(0xFF0B1110), Color(0xFF35E6B6), Color(0xFF49B8A0), Color(0xFF8EE7CB), Color(0xFF91A7A0), Color(0xFFF2FFF9), Color(0xFF18352D))
    VisualTheme.SOFT_NEO -> UiPalette(theme, Color(0xFF17191F), Color(0xFF252832), Color(0xFF343945), Color(0xFFC9F36A), Color(0xFFAFBCFF), Color(0xFFFFD45C), Color(0xFFAEB3BF), Color(0xFFF7F7F1), Color(0xFF4D5360))
    VisualTheme.MEMPHIS -> UiPalette(theme, Color(0xFF191922), Color(0xFF272738), Color(0xFF39394D), Color(0xFFFF6D72), Color(0xFFA9B4FF), Color(0xFFFFDE59), Color(0xFFB5B6C7), Color(0xFFFFFCF4), Color(0xFFFFDE59))
    VisualTheme.ARCADE -> UiPalette(theme, Color(0xFF071C24), Color(0xFF0D3540), Color(0xFF1A5360), Color(0xFFFF4FA3), Color(0xFF28D8D2), Color(0xFFF5EE58), Color(0xFFA9CDD0), Color(0xFFF4FCF7), Color(0xFF28D8D2))
}

private val LocalThemePalette = staticCompositionLocalOf { paletteFor(VisualTheme.CLEAN) }
private val ThemeMonoFont: FontFamily @Composable get() = FontFamily.Monospace
internal val ThemeDisplayFont: FontFamily @Composable get() = if (LocalThemePalette.current.theme == VisualTheme.ARCADE) FontFamily.Monospace else FontFamily.SansSerif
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
internal val GlassDialogBase = Color(0xEE0C0F1C)
internal val GlassDialogShape = RoundedCornerShape(26.dp)

internal fun glassDialogModifier(): Modifier = Modifier.border(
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
private fun Modifier.cosmicCanvas(reduceVisualWork: Boolean = false): Modifier = drawWithCache {
    val starField = java.util.Random(20261213L).let { random ->
        List(if (reduceVisualWork) 0 else 58) { Triple(random.nextFloat(), random.nextFloat(), 0.5f + random.nextFloat() * 1.2f) }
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
        if (!reduceVisualWork) {
            cosmicGlow(CosmicViolet, Offset(size.width * 0.10f, size.height * 0.02f), size.width * 0.95f, 0.30f)
            cosmicGlow(CosmicRose, Offset(size.width * 0.98f, size.height * 0.14f), size.width * 0.62f, 0.15f)
            cosmicGlow(CosmicEmerald, Offset(size.width * 0.94f, size.height * 0.70f), size.width * 0.80f, 0.16f)
            cosmicGlow(Color(0xFF2563EB), Offset(size.width * 0.02f, size.height * 0.94f), size.width * 0.72f, 0.17f)
        }
        starField.forEach { (x, y, radius) ->
            drawCircle(Color.White.copy(alpha = 0.15f), radius, Offset(size.width * x, size.height * y))
        }
    }
}

/** Translucent liquid-glass layer: dark tint + top-left to bottom-right 1dp light edge. */
internal fun Modifier.glass(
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
internal fun ThinSeekBar(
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
internal fun GlassPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Center,
    content: @Composable RowScope.() -> Unit
) {
    val accent = Accent
    val secondary = SecondaryAccent
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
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
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = horizontalArrangement,
        content = content
    )
}

/** Text input sharing the glass tone of dialogs and sheets instead of the stock Material outline. */
@Composable
internal fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supporting: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    secret: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val accent = Accent
    val warning = Color(0xFFFF8A96)
    val placeholderSlot: (@Composable () -> Unit)? = placeholder?.let { text ->
        { Text(text, color = Muted, fontSize = 12.sp) }
    }
    val supportingSlot: (@Composable () -> Unit)? = supporting?.let { text ->
        { Text(text, color = if (isError) warning else Muted, fontSize = 10.sp, lineHeight = 14.sp) }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        isError = isError,
        textStyle = TextStyle(fontSize = 13.sp, color = TextPrimary),
        label = { Text(label, fontSize = 11.sp) },
        placeholder = placeholderSlot,
        supportingText = supportingSlot,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (secret) KeyboardType.Password else keyboardType
        ),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent.copy(alpha = 0.55f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
            errorBorderColor = warning.copy(alpha = 0.65f),
            focusedContainerColor = Color.White.copy(alpha = 0.05f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
            cursorColor = accent,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = accent,
            unfocusedLabelColor = Muted,
            errorLabelColor = warning,
            focusedPlaceholderColor = Muted,
            unfocusedPlaceholderColor = Muted
        )
    )
}

/** Compact filter input used on list headers, with a one-tap clear button when filled. */
@Composable
private fun GlassFilterField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val accent = Accent
    val clearIcon: (@Composable () -> Unit) = {
        IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "$placeholder 지우기", tint = Muted, modifier = Modifier.size(14.dp))
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        textStyle = TextStyle(fontSize = 12.sp, color = TextPrimary),
        placeholder = { Text(placeholder, color = Muted, fontSize = 11.5.sp) },
        trailingIcon = if (value.isBlank()) null else clearIcon,
        shape = RoundedCornerShape(13.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent.copy(alpha = 0.45f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
            focusedContainerColor = Color.White.copy(alpha = 0.05f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
            cursorColor = accent,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        )
    )
}

/** Check row drawn with glass instead of the stock Material checkbox. */
@Composable
internal fun GlassCheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    description: String? = null,
    modifier: Modifier = Modifier
) {
    val accent = Accent
    Row(
        modifier
            .fillMaxWidth()
            .glass(
                shape = RoundedCornerShape(14.dp),
                tint = if (checked) accent else Color.White,
                tintAlpha = if (checked) 0.10f else 0.04f,
                strokeAlpha = if (checked) 0.28f else 0.14f
            )
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(19.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                .border(1.dp, if (checked) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.18f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (description != null) {
                Text(description, color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
            }
        }
    }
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
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Small section label used inside the more/option sheets to keep groups scannable. */
@Composable
internal fun SheetSectionLabel(text: String) {
    Text(
        text,
        color = SecondaryAccent,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
    )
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

/** Slim glass mini player that sits above the navigation bar on every tab. */
@Composable
private fun GlassMiniPlayer(
    title: String,
    artist: String,
    artworkBytes: ByteArray?,
    isPlaying: Boolean,
    progress: Float,
    onTogglePlayback: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val accent = Accent
    val secondary = SecondaryAccent
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .glass(shape = RoundedCornerShape(18.dp), tintAlpha = 0.10f, strokeAlpha = 0.28f)
            .clickable(onClick = onOpenPlayer)
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(start = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Artwork(bytes = artworkBytes, size = 38.dp, borderColor = Color.White.copy(alpha = 0.16f), borderWidth = 1.dp)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(artist.ifBlank { "디따울림" }, color = Muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TapIcon(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = "이전 곡",
                onClick = onSkipPrevious,
                tint = Color.White.copy(alpha = 0.86f),
                iconSize = 19.dp,
                modifier = Modifier.size(36.dp)
            )
            TapIcon(
                icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "일시정지" else "재생",
                onClick = onTogglePlayback,
                tint = TextPrimary,
                iconSize = 26.dp,
                modifier = Modifier.size(42.dp)
            )
            TapIcon(
                icon = Icons.Filled.SkipNext,
                contentDescription = "다음 곡",
                onClick = onSkipNext,
                tint = Color.White.copy(alpha = 0.86f),
                iconSize = 19.dp,
                modifier = Modifier.size(36.dp)
            )
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .clickable(onClick = onOpenPlayer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "재생 화면 열기", tint = accent, modifier = Modifier.size(18.dp))
            }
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

/** Red glass banner so playback failures never hide behind the navigation bar. */
@Composable
private fun PlaybackErrorBanner(
    message: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .glass(shape = RoundedCornerShape(14.dp), tint = Color(0xFFFF5C6C), tintAlpha = 0.16f, strokeAlpha = 0.42f)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("재생 오류", color = Color(0xFFFF8A96), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
            Text(message, color = TextPrimary, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel, color = Color(0xFFFFB3BB), fontSize = 11.sp, maxLines = 1) }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "오류 닫기", tint = Muted, modifier = Modifier.size(16.dp))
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
        volumeControlStream = AudioManager.STREAM_MUSIC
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
        if (castPlayer != null || controllerFuture != null) return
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
                    controllerFuture = null
                    castPlayer = null
                    controllerError = "재생 서비스에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요."
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun retryController() {
        if (!isFinishing && !isDestroyed) connectController()
    }

    override fun onDestroy() {
        controllerFuture = null
        castPlayer?.release()
        castPlayer = null
        super.onDestroy()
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
    var appIsForeground by remember {
        mutableStateOf(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> appIsForeground = true
                Lifecycle.Event.ON_STOP -> appIsForeground = false
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    val themePrefs = remember { context.getSharedPreferences("ui_theme", Context.MODE_PRIVATE) }
    var selectedTheme by remember {
        val stored = themePrefs.getString("selected", VisualTheme.CLEAN.name) ?: VisualTheme.CLEAN.name
        mutableStateOf(runCatching { VisualTheme.valueOf(stored) }.getOrDefault(VisualTheme.CLEAN))
    }
    val performancePrefs = remember { context.getSharedPreferences("visual_performance", Context.MODE_PRIVATE) }
    var batterySaverEnabled by remember {
        mutableStateOf(performancePrefs.getBoolean("battery_saver_enabled", false))
    }
    val visualPolicy = BatterySaverPolicy.evaluate(
        settings = BatterySaverSettings(enabled = batterySaverEnabled),
        isAppForeground = appIsForeground,
        requestedWaveformRefreshHz = 10
    )
    fun setBatterySaverEnabled(enabled: Boolean) {
        batterySaverEnabled = enabled
        performancePrefs.edit().putBoolean("battery_saver_enabled", enabled).apply()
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
    val smbClient = remember { SmbMediaClient() }
    val smbStore = remember { SmbCredentialStore(context) }
    val telegramClient = remember { (context.applicationContext as WavePocketApplication).telegramSavedMessagesClient }
    val dataState = remember { mutableStateOf(storage.load()) }
    var data by dataState
    fun commit(next: AppData) {
        data = storage.drainCompletedRecordings(next, persistState = true)
    }

    DisposableEffect(context, storage) {
        val prefs = context.getSharedPreferences("wavepocket", Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "state") {
                dataState.value = storage.drainCompletedRecordings(storage.load())
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    LaunchedEffect(appIsForeground) {
        if (appIsForeground) dataState.value = storage.drainCompletedRecordings(dataState.value)
    }
    DisposableEffect(context, storage) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                dataState.value = storage.drainCompletedRecordings(dataState.value)
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(RecurringRecordingService.ACTION_RECORDING_REGISTERED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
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
    var isCasting by remember(player) {
        mutableStateOf(runCatching { player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE }.getOrDefault(false))
    }
    var nowTitle by remember { mutableStateOf("재생할 방송이나 음악을 선택하세요") }
    var nowArtist by remember { mutableStateOf("") }
    var artworkBytes by remember { mutableStateOf<ByteArray?>(null) }
    var activeStation by remember { mutableStateOf<Station?>(null) }
    val radioPrefs = remember { context.getSharedPreferences("radio_recent", Context.MODE_PRIVATE) }
    var recentStationId by remember { mutableStateOf(radioPrefs.getString("station_id", null)) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var lastPlaybackRequest by remember { mutableStateOf<PlaybackRequest?>(null) }
    var lastPlaylistTracks by remember { mutableStateOf<List<LocalTrack>>(emptyList()) }
    var failedTrackId by remember { mutableStateOf<String?>(null) }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }
    var selectedPlaylistId by remember { mutableStateOf(data.playlists.firstOrNull()?.id.orEmpty()) }
    var showAddStation by remember { mutableStateOf(false) }
    var editingStation by remember { mutableStateOf<Station?>(null) }
    var showFtpBrowser by remember { mutableStateOf(false) }
    var showSmbBrowser by remember { mutableStateOf(false) }
    var showTelegramDialog by remember { mutableStateOf(false) }
    var showNewPlaylist by remember { mutableStateOf(false) }
    var showStationPicker by remember { mutableStateOf(false) }
    var stationFadePrompt by remember { mutableStateOf<Pair<Station, Pair<Int, Int>>?>(null) }
    var showRecurringStationPicker by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(storage.recoveryWarning) {
        storage.recoveryWarning?.let { notice = it }
    }
    var pendingSchedulePermissionRequest by remember { mutableStateOf<ScheduledPlay?>(null) }
    var pendingMorningAlarmPermissionRequest by remember { mutableStateOf<MorningAlarm?>(null) }
    var showMorningAlarmEditor by remember { mutableStateOf(false) }
    var morningAlarmStations by remember { mutableStateOf(emptyList<Station>()) }
    var morningAlarmPlaylists by remember { mutableStateOf(emptyList<Playlist>()) }
    var pendingMorningAlarmWarning by remember { mutableStateOf<MorningAlarm?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingFile by remember { mutableStateOf<java.io.File?>(null) }
    val recorder = remember { StreamRecorder(context) }
    val scope = rememberCoroutineScope()
    var playPositionMs by remember { mutableStateOf(0L) }
    var playDurationMs by remember { mutableStateOf(0L) }
    var queuePosition by remember { mutableStateOf(0) }
    var queueCount by remember { mutableStateOf(0) }
    var currentTrackId by remember { mutableStateOf<String?>(null) }
    var audioPipelineSnapshot by remember(player) {
        mutableStateOf(AudioPipelineDiagnostics.emptySnapshot())
    }
    var isShuffleEnabled by remember { mutableStateOf(player.shuffleModeEnabled) }
    var repeatMode by remember { mutableStateOf(player.repeatMode) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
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
    val audioRoutePrefs = remember { context.getSharedPreferences(AudioRouteChangeReceiver.PREFS_NAME, Context.MODE_PRIVATE) }
    var autoResumeOnAudioRoute by remember {
        mutableStateOf(audioRoutePrefs.getBoolean(AudioRouteChangeReceiver.PREF_AUTO_RESUME_KEY, false))
    }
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
    val lyricsRepository = remember { LyricsRepository(context) }
    var lyricsResult by remember { mutableStateOf<LyricsResult?>(null) }
    var lyricsForTrackId by remember { mutableStateOf<String?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }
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
    var listeningHistory by remember { mutableStateOf(receiptStore.entries()) }
    var receiptWriteJob by remember { mutableStateOf<Job?>(null) }
    val receiptTracker = remember {
        ListeningSessionTracker(
            record = { entry ->
                val generation = receiptStore.generationToken()
                val previousWrite = receiptWriteJob
                receiptWriteJob = scope.launch(Dispatchers.IO) {
                    previousWrite?.join()
                    receiptStore.record(entry, generation)
                    withContext(Dispatchers.Main.immediate) { listeningHistory = receiptStore.entries() }
                }
            },
            clock = System::currentTimeMillis
        )
    }
    var showReceipt by remember { mutableStateOf(false) }
    val receiptEntries = remember(showReceipt) { if (showReceipt) receiptStore.entries() else emptyList() }
    var pendingReceiptToSave by remember { mutableStateOf<ListeningReceiptImageData?>(null) }
    var repairTags by remember { mutableStateOf(koreanTagRepairEnabled(context)) }

    fun repairedTag(value: String): String =
        if (repairTags) repairBrokenKoreanTag(value) ?: value else value

    fun readSystemMusicVolume(): Float = runCatching {
        normalizedSystemMusicVolume(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC),
            audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        ) ?: DEFAULT_PLAYBACK_VOLUME
    }.getOrDefault(DEFAULT_PLAYBACK_VOLUME)

    fun readOutputVolume(): Float = runCatching {
        val info = player.deviceInfo
        if (info.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
            normalizedVolumeFromDevice(player.deviceVolume, info.minVolume, info.maxVolume) ?: outputVolume
        } else readSystemMusicVolume()
    }.getOrDefault(outputVolume)

    fun applyOutputVolume(value: Float, showSystemUi: Boolean = false): Boolean {
        val normalized = normalizedPlaybackVolume(value)
        val result = runCatching {
            val info = player.deviceInfo
            if (info.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
                val deviceVolume = deviceVolumeFromNormalized(normalized, info.minVolume, info.maxVolume)
                    ?: error("Cast 수신기가 조절 가능한 볼륨 범위를 제공하지 않습니다.")
                check(player.isCommandAvailable(Player.COMMAND_SET_DEVICE_VOLUME)) {
                    "현재 Cast 수신기가 앱의 볼륨 조절 명령을 받지 않습니다. 수신기 볼륨을 확인해 주세요."
                }
                if (normalized > 0f && player.isDeviceMuted()) player.setDeviceMuted(false)
                player.setDeviceVolume(deviceVolume)
                normalizedVolumeFromDevice(deviceVolume, info.minVolume, info.maxVolume) ?: normalized
            } else {
                check(player.isCommandAvailable(Player.COMMAND_SET_VOLUME)) {
                    "재생 서비스가 앱 볼륨 조절을 허용하지 않습니다. 재생을 다시 시작해 주세요."
                }
                val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val streamVolume = systemMusicVolumeFromNormalized(normalized, maxVolume)
                    ?: error("Android 시스템 미디어 볼륨 범위를 읽을 수 없습니다.")
                audioManager.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    streamVolume,
                    if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
                )
                player.volume = 1f
                normalizedSystemMusicVolume(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC), maxVolume) ?: normalized
            }
        }
        return result.fold(
            onSuccess = { actualVolume ->
                outputVolume = actualVolume
                true
            },
            onFailure = { failure ->
                notice = failure.localizedMessage ?: "볼륨을 변경하지 못했습니다."
                false
            }
        )
    }

    fun setOutputVolume(value: Float) {
        val normalized = normalizedPlaybackVolume(value)
        if (applyOutputVolume(normalized, showSystemUi = true)) {
            preferredVolume = outputVolume
            volumePreferences.edit().putFloat(PLAYBACK_VOLUME_KEY, outputVolume).apply()
        }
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

    fun requestStationSchedule(station: Station, hour: Int, minute: Int) {
        stationFadePrompt = station to (hour to minute)
    }

    fun persistMorningAlarm(item: MorningAlarm) {
        try {
            require(validMorningAlarm(item, System.currentTimeMillis()))
            MorningAlarmScheduler.schedule(context, item)
            val current = dataState.value
            commit(current.copy(morningAlarms = (current.morningAlarms + item).sortedBy { it.atMillis }))
            notice = "일회성 기상 알람을 저장했습니다."
        } catch (failure: SecurityException) {
            notice = failure.localizedMessage ?: "정확한 알람 권한이 없어 기상 알람을 저장하지 못했습니다."
        } catch (failure: IllegalArgumentException) {
            notice = failure.localizedMessage ?: "알람 시각과 재생 항목을 확인해 주세요."
        }
    }

    val exactMorningAlarmPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val item = pendingMorningAlarmPermissionRequest
        pendingMorningAlarmPermissionRequest = null
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (item != null && (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms())) {
            persistMorningAlarm(item)
        } else if (item != null) {
            notice = "알람 및 리마인더 권한이 없어 기상 알람을 저장하지 않았습니다."
        }
    }

    /** True when audio is routed to a Cast receiver that can only open http URLs. */
    fun castingNow(): Boolean =
        isCasting || runCatching { player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE }.getOrDefault(false)

    fun requestMorningAlarm(item: MorningAlarm) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            pendingMorningAlarmPermissionRequest = item
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .setData(Uri.parse("package:${context.packageName}"))
            runCatching { exactMorningAlarmPermissionLauncher.launch(intent) }
                .onFailure {
                    pendingMorningAlarmPermissionRequest = null
                    notice = "Android 설정에서 디따울림의 알람 및 리마인더 권한을 허용한 뒤 다시 시도해 주세요."
                }
        } else persistMorningAlarm(item)
    }

    fun showCreateMorningAlarm() {
        val current = dataState.value
        val selectableStations = current.stations.filter {
            it.permissionConfirmed && (it.url.startsWith("http://", true) || it.url.startsWith("https://", true))
        }
        val supportedSchemes = if (castingNow()) setOf("http", "https") else setOf("content", "file", "http", "https", "smb")
        val selectablePlaylists = current.playlists.filter { playlist ->
            playlist.trackIds.any { id -> current.tracks.any { track ->
                track.id == id && Uri.parse(track.uri).scheme?.lowercase(Locale.ROOT) in supportedSchemes
            } }
        }
        if (selectableStations.isEmpty() && selectablePlaylists.isEmpty()) {
            notice = "기상 알람에는 권리 확인된 HTTP(S) 라디오 또는 현재 출력에서 재생 가능한 곡이 있는 플레이리스트가 필요합니다."
            return
        }
        morningAlarmStations = selectableStations
        morningAlarmPlaylists = selectablePlaylists
        showMorningAlarmEditor = true
    }

    fun handleMorningAlarmCreation(item: MorningAlarm) {
        showMorningAlarmEditor = false
        val remoteQuiet = runCatching {
            player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE && player.deviceVolume <= player.deviceInfo.minVolume
        }.getOrDefault(false)
        val muted = if (runCatching { player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE }.getOrDefault(false)) {
            remoteQuiet
        } else runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 }.getOrDefault(false)
        if ((castingNow() && item.fadeInSeconds > 0) || muted) {
            pendingMorningAlarmWarning = item
        } else requestMorningAlarm(item)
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

    /**
     * Fades back to the listener volume once playback starts. The finally block restores the volume
     * if the screen is closed mid-fade, so a cancelled fade can never leave a speaker silent.
     */
    suspend fun fadeInAfterBuffering(seconds: Int) {
        if (seconds <= 0) return
        try {
            var waited = 0
            while (player.playbackState == Player.STATE_BUFFERING && waited < 8_000) {
                delay(100)
                waited += 100
            }
            fadeTo(1f, seconds)
        } finally {
            val info = runCatching { player.deviceInfo }.getOrNull()
            val localVolume = if (info?.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
                1f
            } else {
                readSystemMusicVolume()
            }
            val remoteQuiet = info != null &&
                info.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE &&
                info.maxVolume > info.minVolume &&
                runCatching { player.deviceVolume <= info.minVolume }.getOrDefault(false)
            if (localVolume < 0.05f || remoteQuiet) {
                runCatching { applyOutputVolume(preferredVolume) }
            }
        }
    }

    /** Verifies a local file can be opened before playback and refreshes SAF read permission. */
    suspend fun ensureLocalFileReadable(uri: Uri, label: String) {
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        if (scheme == "file") {
            val file = uri.path?.takeIf(String::isNotBlank)?.let(::File)
            if (file == null || !file.isFile || file.length() <= 0L) {
                throw PlaybackFailure("'$label' 파일을 열 수 없습니다. 파일이 이동되었거나 삭제되었습니다.")
            }
            return
        }
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val readable = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length >= 0L } ?: false
            }.getOrDefault(false) || runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream -> stream.read(); true } ?: false
            }.getOrDefault(false)
            if (!readable) {
                throw PlaybackFailure(
                    "'$label' 파일에 접근할 수 없습니다. 파일이 이동·삭제되었거나 저장 권한이 만료되었습니다. '음악' 탭에서 파일을 다시 추가해 주세요."
                )
            }
        }
    }

    /**
     * Builds the player item for every source type.
     *
     * Local files (content://, file://) are always handed to ExoPlayer directly so playback never
     * depends on the LAN media server. That server is only used when a Cast receiver is the output.
     */
    suspend fun buildPlaybackItem(request: PlaybackRequest): MediaItem {
        val uri = Uri.parse(request.uri)
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        return when {
            scheme == "http" || scheme == "https" -> {
                val streamUrl = resolveRadioPlaylistUrl(request.uri)
                val mediaId = request.station?.let { "station:${it.id}" } ?: request.trackId.orEmpty()
                createMediaItem(streamUrl, request.title, request.artist, request.artwork, mediaId, request.mimeType)
            }
            scheme == "smb" -> {
                if (castingNow()) throw PlaybackFailure("SMB 음악은 휴대폰·Bluetooth·유선 출력에서 재생할 수 있습니다. Cast 기기는 SMB에 직접 접근할 수 없습니다.")
                val serverId = uri.host ?: throw PlaybackFailure("SMB 서버 정보를 찾지 못했습니다.")
                if (smbStore.allServers().none { it.id == serverId }) throw PlaybackFailure("등록된 SMB 서버를 찾지 못했습니다. SMB/NAS 설정을 확인하세요.")
                createMediaItem(request.uri, request.title, request.artist, request.artwork, request.trackId.orEmpty(), request.mimeType ?: audioMimeTypeForFileName(request.fileName.orEmpty()))
            }
            scheme == "ftp" -> {
                val serverId = uri.host ?: throw PlaybackFailure("FTP 서버 정보를 찾지 못했습니다.")
                val server = dataState.value.ftpServers.firstOrNull { it.id == serverId }
                    ?: throw PlaybackFailure("등록된 FTP 서버를 찾지 못했습니다. FTP 설정에서 서버를 다시 확인해 주세요.")
                val password = ftpCredentialStore.read(server.id)
                    ?: throw PlaybackFailure("FTP 비밀번호가 저장되어 있지 않습니다. FTP 설정에서 비밀번호를 다시 입력해 주세요.")
                val remotePath = uri.path?.takeIf(String::isNotBlank)
                    ?: throw PlaybackFailure("FTP 파일 경로가 비어 있습니다.")
                val file = withContext(Dispatchers.IO) {
                    runCatching { ftpMediaClient.downloadToCache(server, password, remotePath) }
                        .getOrElse {
                            throw PlaybackFailure("FTP 파일을 내려받지 못했습니다. (${it.localizedMessage ?: "서버 연결 확인"})")
                        }
                }
                withContext(Dispatchers.IO) { runCatching { file.inputStream().use(::parseFlacStreamInfo) }.getOrNull() }
                    ?.let { info -> updateFlacInfo(request.uri, info) }
                val published = if (castingNow()) {
                    withContext(Dispatchers.IO) {
                        runCatching { mediaServer.publishFile(file, ftpMediaClient.mimeTypeForFile(file)) }.getOrNull()
                    }
                } else null
                val mime = request.mimeType ?: ftpMediaClient.mimeTypeForFile(file)
                if (castingNow() && published == null) {
                    throw PlaybackFailure("스피커가 FTP 파일을 열 수 없습니다. 휴대폰과 Cast 기기가 같은 Wi-Fi에 연결되어 있는지 확인해 주세요.")
                }
                published?.let { createMediaItem(it, request.title, request.artist, request.artwork, request.trackId.orEmpty()) }
                    ?: createMediaItem(Uri.fromFile(file).toString(), request.title, request.artist, request.artwork, request.trackId.orEmpty(), mime)
            }
            else -> {
                ensureLocalFileReadable(uri, request.title)
                val mime = request.mimeType ?: audioMimeTypeForFileName(request.fileName ?: uri.lastPathSegment.orEmpty())
                val published = if (castingNow()) {
                    withContext(Dispatchers.IO) { runCatching { mediaServer.publish(uri, mime) }.getOrNull() }
                } else null
                if (castingNow() && published == null) {
                    throw PlaybackFailure("스피커가 이 음악 파일에 접근할 수 없습니다. 휴대폰과 Cast 기기를 같은 Wi-Fi에 연결한 뒤 다시 선택해 주세요.")
                }
                published?.let { createMediaItem(it, request.title, request.artist, request.artwork, request.trackId.orEmpty()) }
                    ?: createMediaItem(uri.toString(), request.title, request.artist, request.artwork, request.trackId.orEmpty(), mime)
            }
        }
    }

    fun playMedia(
        uri: String,
        title: String,
        artist: String,
        station: Station? = null,
        artwork: ByteArray? = null,
        mimeType: String? = null,
        trackId: String? = null,
        fileName: String? = null
    ) {
        val request = PlaybackRequest(uri, title, artist, station, artwork, mimeType, trackId, fileName)
        lastPlaybackRequest = request
        lastPlaylistTracks = emptyList()
        failedTrackId = null
        scope.launch {
            playerError = null
            val mediaItem = try {
                buildPlaybackItem(request)
            } catch (failure: PlaybackFailure) {
                playerError = failure.localizedMessage ?: "재생할 파일을 준비하지 못했습니다."
                failedTrackId = trackId
                isPlaying = false
                return@launch
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                playerError = "재생 준비 실패: ${failure.localizedMessage ?: "파일 또는 네트워크를 확인해 주세요."}"
                failedTrackId = trackId
                isPlaying = false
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
                player.play()
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                playerError = "재생을 시작하지 못했습니다: ${failure.localizedMessage ?: "잠시 후 다시 시도해 주세요."}"
                failedTrackId = trackId
                isPlaying = false
                return@launch
            }
            if (fadeSeconds > 0) {
                scope.launch { fadeInAfterBuffering(fadeSeconds) }
            }
            activeStation = station
            currentTrackId = trackId
            nowTitle = title
            nowArtist = artist
            artworkBytes = artwork
            if (Uri.parse(uri).scheme.equals("ftp", ignoreCase = true)) notice = "FTP 파일 재생을 시작했습니다."
        }
    }

    fun playPlaylist(tracks: List<LocalTrack>, startTrackId: String? = null) {
        if (tracks.isEmpty()) return
        lastPlaybackRequest = null
        lastPlaylistTracks = tracks
        failedTrackId = null
        scope.launch {
            playerError = null
            val items = mutableListOf<MediaItem>()
            val playedTracks = mutableListOf<LocalTrack>()
            var skipped = 0
            var firstFailure: String? = null
            tracks.forEach { track ->
                // Artwork is loaded per item transition instead of up front, so a long playlist starts instantly.
                val request = PlaybackRequest(track.uri, track.title, track.artist, null, null, track.mimeType, track.id, track.fileName)
                try {
                    items += buildPlaybackItem(request)
                    playedTracks += track
                } catch (failure: PlaybackFailure) {
                    skipped++
                    if (firstFailure == null) firstFailure = failure.localizedMessage
                } catch (failure: Exception) {
                    if (failure is kotlinx.coroutines.CancellationException) throw failure
                    skipped++
                    if (firstFailure == null) firstFailure = failure.localizedMessage
                }
            }
            if (items.isEmpty()) {
                playerError = firstFailure ?: "재생할 수 있는 곡이 없습니다."
                isPlaying = false
                return@launch
            }
            val fadeSeconds = data.fadeSeconds
            try {
                if (player.isPlaying && fadeSeconds > 0) fadeTo(0f, fadeSeconds)
                val targetVolume = preferredVolume
                val startIndex = playlistStartIndex(playedTracks, startTrackId)
                player.setMediaItems(items, startIndex, 0L)
                applyOutputVolume(if (fadeSeconds > 0) 0f else targetVolume)
                player.prepare()
                player.playWhenReady = true
                player.play()
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                playerError = "플레이리스트 재생을 시작하지 못했습니다: ${failure.localizedMessage ?: "잠시 후 다시 시도해 주세요."}"
                isPlaying = false
                return@launch
            }
            if (fadeSeconds > 0) {
                scope.launch { fadeInAfterBuffering(fadeSeconds) }
            }
            val firstPlayed = playedTracks[playlistStartIndex(playedTracks, startTrackId)]
            lastPlaylistTracks = playedTracks
            activeStation = null
            currentTrackId = firstPlayed.id
            nowTitle = firstPlayed.title
            nowArtist = firstPlayed.artist
            artworkBytes = withContext(Dispatchers.IO) {
                runCatching { readArtwork(context, Uri.parse(firstPlayed.uri)) }.getOrNull()
            }
            if (skipped > 0) {
                notice = "${skipped}개 파일을 건너뛰었습니다. ${firstFailure.orEmpty()}".trim()
            }
        }
    }

    fun addTracksNext(tracks: List<LocalTrack>) {
        if (tracks.isEmpty()) return
        if (player.mediaItemCount == 0) {
            playPlaylist(tracks)
            return
        }
        scope.launch {
            val currentItems = (0 until player.mediaItemCount).map(player::getMediaItemAt)
            val currentIndex = player.currentMediaItemIndex
            val currentId = currentItems.getOrNull(currentIndex)?.mediaId
            val requestedTracks = tracks.distinctBy(LocalTrack::id).filterNot { it.id == currentId }
            if (requestedTracks.isEmpty()) {
                notice = "현재 재생 곡 외에 다음에 추가할 곡이 없습니다."
                return@launch
            }
            val addedItems = linkedMapOf<String, MediaItem>()
            var skipped = 0
            requestedTracks.forEach { track ->
                try {
                    addedItems[track.id] = buildPlaybackItem(
                        PlaybackRequest(track.uri, track.title, track.artist, mimeType = track.mimeType, trackId = track.id, fileName = track.fileName)
                    )
                } catch (failure: Exception) {
                    if (failure is kotlinx.coroutines.CancellationException) throw failure
                    skipped++
                }
            }
            if (addedItems.isEmpty()) {
                notice = "선택한 파일을 재생 대기열에 추가하지 못했습니다. 파일 접근 권한을 확인해 주세요."
                return@launch
            }
            val initialItems = (0 until player.mediaItemCount).map(player::getMediaItemAt)
            val initialIds = initialItems.map(MediaItem::mediaId)
            val currentIndexNow = player.currentMediaItemIndex
            val requestedIds = requestedTracks.map(LocalTrack::id).filter { it in addedItems }
            val desiredIds = PlaybackQueueTransforms.addNext(initialIds, currentIndexNow, requestedIds)
            val knownItems = linkedMapOf<String, MediaItem>()
            initialItems.forEach { knownItems.putIfAbsent(it.mediaId, it) }
            addedItems.forEach { (id, item) -> knownItems.putIfAbsent(id, item) }
            desiredIds.forEachIndexed { targetIndex, id ->
                val liveItems = (0 until player.mediaItemCount).map(player::getMediaItemAt)
                val liveSourceIndex = (targetIndex until liveItems.size).firstOrNull { liveItems[it].mediaId == id }
                if (liveSourceIndex != null) {
                    if (liveSourceIndex != targetIndex) player.moveMediaItem(liveSourceIndex, targetIndex)
                } else {
                    knownItems[id]?.let { player.addMediaItem(targetIndex.coerceAtMost(player.mediaItemCount), it) }
                }
            }
            if (activeStation == null) {
                lastPlaylistTracks = desiredIds.mapNotNull { id -> dataState.value.tracks.firstOrNull { it.id == id } }
            }
            notice = "선택한 곡 ${requestedIds.size}개를 다음 재생 순서에 추가했습니다." + if (skipped > 0) " ${skipped}개는 파일에 접근할 수 없어 건너뛰었습니다." else ""
        }
    }

    fun requestLyrics() {
        val id = currentTrackId
        val track = id?.let { trackId -> dataState.value.tracks.firstOrNull { it.id == trackId } }
        if (track == null) {
            notice = "가사는 라이브러리에 추가된 음악에서 확인할 수 있습니다."
            return
        }
        if (lyricsLoading && lyricsForTrackId == track.id) return
        lyricsLoading = true
        lyricsForTrackId = track.id
        lyricsResult = null
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { OfflineLyricsSources(context).find(track) }
                    ?: lyricsRepository.find(track.title, track.artist, track.album, playDurationMs)
            }.getOrNull()
            if (currentTrackId == track.id && lyricsForTrackId == track.id) {
                lyricsResult = result
                if (result == null) notice = "'${track.title}'의 가사를 찾지 못했습니다."
            }
            lyricsLoading = false
        }
    }

    fun playStation(station: Station) {
        if (station.url.isBlank()) {
            notice = "'${station.name}' 방송 주소가 비어 있습니다. 방송국 수정에서 스트림 주소를 확인해 주세요."
            return
        }
        if (!station.permissionConfirmed) {
            notice = "'${station.name}'은(는) 앱 사용 허가가 확인되지 않았습니다. 방송국 수정에서 사용 허가를 체크해 주세요."
            return
        }
        recentStationId = station.id
        radioPrefs.edit().putString("station_id", station.id).apply()
        playMedia(station.url, station.name, "인터넷 라디오", station)
    }

    /** Play / pause that never leaves a dead button: it replays or explains instead. */
    fun togglePlayback() {
        val broken = playerError != null && player.playbackState != Player.STATE_READY
        if (player.mediaItemCount == 0 || broken) {
            val request = lastPlaybackRequest
            if (request != null) {
                playMedia(request.uri, request.title, request.artist, request.station, request.artwork, request.mimeType, request.trackId, request.fileName)
            } else {
                notice = "재생할 곡이나 방송을 먼저 선택해 주세요."
            }
            return
        }
        when {
            player.isPlaying -> player.pause()
            player.playbackState == Player.STATE_ENDED -> {
                runCatching { player.seekToDefaultPosition() }
                runCatching { player.prepare() }
                player.play()
            }
            player.playbackState == Player.STATE_IDLE -> {
                runCatching { player.prepare() }
                player.play()
            }
            else -> player.play()
        }
    }

    fun refreshCurrentMedia() {
        val item = runCatching { player.currentMediaItem }.getOrNull() ?: return
        val id = item.mediaId.takeIf { mediaId -> dataState.value.tracks.any { it.id == mediaId } }
        val track = id?.let { trackId -> dataState.value.tracks.firstOrNull { it.id == trackId } }
        val metadata = item.mediaMetadata
        val title = metadata.title?.toString()?.takeIf(String::isNotBlank) ?: track?.title
        val artist = metadata.artist?.toString()?.takeIf(String::isNotBlank) ?: track?.artist
        title?.let { nowTitle = repairedTag(it) }
        artist?.let { nowArtist = repairedTag(it) }
        currentTrackId = id
        activeStation = dataState.value.stations.firstOrNull { station ->
            station.name.equals(nowTitle, ignoreCase = true) || station.url == item.localConfiguration?.uri?.toString()
        }
        metadata.artworkData?.let { artworkBytes = it }
        if (metadata.artworkData == null && track != null) {
            scope.launch {
                artworkBytes = withContext(Dispatchers.IO) {
                    runCatching { ArtworkLoader.load(context, Uri.parse(track.uri)) }.getOrNull()
                }
            }
        }
        isPlaying = player.isPlaying
        playPositionMs = runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
        playDurationMs = runCatching { player.duration.takeIf { it > 0L } ?: 0L }.getOrDefault(0L)
        queueCount = runCatching { player.mediaItemCount.coerceAtLeast(0) }.getOrDefault(0)
        queuePosition = runCatching { (player.currentMediaItemIndex + 1).coerceAtLeast(1) }.getOrDefault(1)
        isCasting = runCatching { player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE }.getOrDefault(false)
        isShuffleEnabled = player.shuffleModeEnabled
        repeatMode = player.repeatMode
    }

    val activePlayer = player
    DisposableEffect(activePlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                playDurationMs = runCatching { player.duration.takeIf { it > 0L } ?: 0L }.getOrDefault(0L)
            }

            override fun onVolumeChanged(volume: Float) {
                if (runCatching { player.deviceInfo.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE }.getOrDefault(true)) {
                    outputVolume = readSystemMusicVolume()
                }
            }

            override fun onDeviceVolumeChanged(deviceVolume: Int, muted: Boolean) {
                val info = runCatching { player.deviceInfo }.getOrNull() ?: return
                if (info.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
                    outputVolume = normalizedVolumeFromDevice(deviceVolume, info.minVolume, info.maxVolume, muted)
                        ?: preferredVolume
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                playPositionMs = runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
                playDurationMs = runCatching { player.duration.takeIf { it > 0L } ?: 0L }.getOrDefault(0L)
                if (playbackState == Player.STATE_READY) {
                    playerError = null
                }
            }

            override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
                val remote = deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE
                val wasCasting = isCasting
                isCasting = remote
                outputVolume = if (remote) {
                    val deviceVolume = runCatching { player.deviceVolume }.getOrNull()
                    deviceVolume?.let { normalizedVolumeFromDevice(it, deviceInfo.minVolume, deviceInfo.maxVolume) } ?: preferredVolume
                } else {
                    readSystemMusicVolume()
                }
                if (remote == wasCasting) return
                val currentItem = player.currentMediaItem
                val request = lastPlaybackRequest
                val playlist = lastPlaylistTracks
                val currentId = currentItem?.mediaId ?: currentTrackId
                if (currentId == null && playlist.isEmpty() && request == null) return
                val positionMs = if (currentItem != null) {
                    runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(playPositionMs)
                } else {
                    playPositionMs
                }
                val shouldPlay = player.playWhenReady
                AudioPipelineDiagnostics.reset()
                if (remote) {
                    ambientEngine.stop()
                    if (ambientLevels.any { it > 0.001f }) {
                        notice = "Cast 출력은 자연음 믹서를 함께 재생하지 않습니다. Bluetooth·유선 스피커는 음악과 같은 시스템 오디오 경로를 사용합니다."
                    }
                } else if (ambientLevels.any { it > 0.001f }) {
                    ambientLevels.forEachIndexed { index, value -> AmbientLayer.values().getOrNull(index)?.let { ambientEngine.setLayerVolume(it, value) } }
                }
                // Radio stations already use receiver-readable HTTP(S) streams. Let CastPlayer
                // transfer them directly; rebuilding a stream during the route handoff is unnecessary.
                if (request?.station != null) {
                    val scheme = Uri.parse(request.uri).scheme?.lowercase(Locale.ROOT)
                    if (scheme == "http" || scheme == "https") return
                }
                // The new output needs its own item: local files must be republished as LAN URLs for a
                // Cast receiver, and a Cast item must go back to a direct content Uri on the phone.
                // Rebuild the same queue at the active item and restore its position and play state.
                scope.launch {
                    delay(450)
                    if (isCasting != remote) return@launch
                    try {
                        when {
                            playlist.isNotEmpty() -> {
                                val items = mutableListOf<MediaItem>()
                                val playable = mutableListOf<LocalTrack>()
                                playlist.forEach { track ->
                                    try {
                                        items += buildPlaybackItem(
                                            PlaybackRequest(track.uri, track.title, track.artist, mimeType = track.mimeType, trackId = track.id, fileName = track.fileName)
                                        )
                                        playable += track
                                    } catch (failure: Exception) {
                                        if (failure is kotlinx.coroutines.CancellationException) throw failure
                                    }
                                }
                                if (items.isEmpty()) throw PlaybackFailure("현재 출력에서 재생할 수 있는 파일이 없습니다.")
                                val index = playlistStartIndex(playable, currentId)
                                if (remote && items.size > CAST_QUEUE_BATCH_SIZE) {
                                    val initialEnd = index + minOf(CAST_QUEUE_BATCH_SIZE, items.size - index)
                                    player.setMediaItems(items.subList(index, initialEnd), 0, positionMs)
                                    // Media3 1.11.1 can drop queue additions issued immediately after a Cast load.
                                    delay(CAST_QUEUE_SETTLE_DELAY_MS)
                                    if (isCasting != remote) return@launch
                                    castQueueInsertionPlan(
                                        itemCount = items.size,
                                        currentIndex = index,
                                        initialCount = initialEnd - index
                                    ).forEach { batch ->
                                        player.addMediaItems(
                                            batch.insertIndex,
                                            batch.itemIndices.map { itemIndex -> items[itemIndex] }
                                        )
                                    }
                                } else {
                                    player.setMediaItems(items, index, positionMs)
                                }
                                lastPlaylistTracks = playable
                                val track = playable[index]
                                currentTrackId = track.id
                                activeStation = null
                                nowTitle = track.title
                                nowArtist = track.artist
                                artworkBytes = withContext(Dispatchers.IO) {
                                    runCatching { ArtworkLoader.load(context, Uri.parse(track.uri)) }.getOrNull()
                                }
                            }
                            request != null -> {
                                player.setMediaItem(buildPlaybackItem(request), positionMs)
                            }
                            else -> return@launch
                        }
                        applyOutputVolume(preferredVolume)
                        if (!remote) {
                            player.prepare()
                            player.playWhenReady = shouldPlay
                            if (shouldPlay) player.play() else player.pause()
                        }
                    } catch (failure: Exception) {
                        if (failure is kotlinx.coroutines.CancellationException) throw failure
                        playerError = failure.localizedMessage ?: "출력 장치를 전환하지 못했습니다."
                        isPlaying = false
                    }
                }
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() }?.let { nowTitle = repairedTag(it) }
                mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() }?.let { nowArtist = repairedTag(it) }
                mediaMetadata.artworkData?.let { artworkBytes = it }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val id = mediaItem?.mediaId?.takeIf { mediaId -> dataState.value.tracks.any { it.id == mediaId } }
                if (id != currentTrackId) {
                    lyricsResult = null
                    lyricsForTrackId = null
                    lyricsLoading = false
                }
                currentTrackId = id
                val track = id?.let { trackId -> dataState.value.tracks.firstOrNull { it.id == trackId } }
                val metadata = mediaItem?.mediaMetadata
                val title = metadata?.title?.toString()?.takeIf(String::isNotBlank) ?: track?.title
                val artist = metadata?.artist?.toString()?.takeIf(String::isNotBlank) ?: track?.artist
                title?.let { nowTitle = repairedTag(it) }
                artist?.let { nowArtist = repairedTag(it) }
                if (track != null) {
                    activeStation = null
                    artworkBytes = metadata?.artworkData
                    if (artworkBytes == null) {
                        scope.launch {
                            artworkBytes = withContext(Dispatchers.IO) {
                                runCatching { ArtworkLoader.load(context, Uri.parse(track.uri)) }.getOrNull()
                            }
                        }
                    }
                } else if (mediaItem != null) {
                    activeStation = dataState.value.stations.firstOrNull { station ->
                        station.name.equals(title, ignoreCase = true) || station.url == mediaItem.localConfiguration?.uri?.toString()
                    }
                    artworkBytes = metadata?.artworkData
                }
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
                val mediaItem = player.currentMediaItem
                android.util.Log.e(
                    "DittaPlayback",
                    "Playback failed: code=${error.errorCodeName}, mediaId=${mediaItem?.mediaId}, uriScheme=${mediaItem?.localConfiguration?.uri?.scheme}",
                    error
                )
                playerError = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                    PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED ->
                        "파일을 열 수 없습니다. 저장 권한이 만료되거나 파일이 옮겨졌을 수 있어요. '파일 다시 찾기'를 눌러 주세요."
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                    PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ->
                        "방송에 연결하지 못했습니다. 네트워크와 스트림 주소를 확인해 주세요."
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                        "이 파일 형식을 재생할 수 없습니다. MP3·FLAC·AAC 파일인지 확인해 주세요."
                    else -> error.cause?.localizedMessage?.takeIf { it.isNotBlank() }
                        ?.let { "재생 엔진 오류: $it" }
                        ?: "재생 중 오류가 발생했습니다. (${error.errorCodeName})"
                }
                failedTrackId = lastPlaybackRequest?.trackId
                isPlaying = false
            }
        }
        activePlayer.addListener(listener)
        outputVolume = readOutputVolume()
        refreshCurrentMedia()
        onDispose {
            activePlayer.removeListener(listener)
        }
    }

    LaunchedEffect(player, isCasting) {
        if (isCasting) {
            applyOutputVolume(preferredVolume)
        } else if (!volumePreferences.contains(PLAYBACK_VOLUME_KEY)) {
            applyOutputVolume(DEFAULT_PLAYBACK_VOLUME)
            preferredVolume = outputVolume
            volumePreferences.edit().putFloat(PLAYBACK_VOLUME_KEY, outputVolume).apply()
        } else {
            val systemVolume = readSystemMusicVolume()
            outputVolume = systemVolume
            preferredVolume = systemVolume
            volumePreferences.edit().putFloat(PLAYBACK_VOLUME_KEY, systemVolume).apply()
        }
        while (true) {
            if (isCasting) {
                val receiverVolume = readOutputVolume()
                if (abs(receiverVolume - outputVolume) >= 0.005f) outputVolume = receiverVolume
            } else {
                val systemVolume = readSystemMusicVolume()
                if (abs(systemVolume - outputVolume) >= 0.005f) outputVolume = systemVolume
                if (abs(systemVolume - preferredVolume) >= 0.005f) {
                    preferredVolume = systemVolume
                    volumePreferences.edit().putFloat(PLAYBACK_VOLUME_KEY, systemVolume).apply()
                }
            }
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
            delay(300)
        }
    }

    LaunchedEffect(player, data.tracks, showFullPlayer) {
        if (!showFullPlayer) return@LaunchedEffect
        while (true) {
            val mediaId = runCatching { player.currentMediaItem?.mediaId }.getOrNull()
            val track = mediaId?.let { id -> data.tracks.firstOrNull { it.id == id } }
            audioPipelineSnapshot = AudioPipelineDiagnostics.snapshot(context, player, track)
            delay(1_000)
        }
    }

    LaunchedEffect(activity.pendingStationId, data.stations) {
        val id = activity.pendingStationId ?: return@LaunchedEffect
        data.stations.firstOrNull { it.id == id }?.let(::playStation)
        activity.consumePendingStation()
    }

    val exportRecording = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/*")) { destination ->
        if (destination == null) return@rememberLauncherForActivityResult
        scope.launch {
            recorder.copyTo(destination, context)
                .onSuccess { notice = "녹음 파일을 내보냈습니다." }
                .onFailure { notice = "파일 저장 실패: ${it.localizedMessage}" }
        }
    }

    val saveReceiptDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { destination ->
        val receipt = pendingReceiptToSave
        pendingReceiptToSave = null
        if (destination == null || receipt == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imageUri = withContext(Dispatchers.IO) { createListeningReceiptPng(context, receipt) }
            if (imageUri == null) {
                notice = "청취 영수증 PNG를 만들지 못했습니다. 저장 공간을 확인해 주세요."
                return@launch
            }
            val saved = runCatching {
                withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val source = requireNotNull(resolver.openInputStream(imageUri)) { "영수증 PNG를 열지 못했습니다." }
                    val target = requireNotNull(resolver.openOutputStream(destination, "wt")) { "선택한 파일에 쓸 수 없습니다." }
                    source.use { input -> target.use { output -> input.copyTo(output) } }
                }
            }
            notice = saved.fold(
                onSuccess = { "청취 영수증 PNG를 선택한 위치에 저장했습니다." },
                onFailure = { "PNG 저장 실패: ${it.localizedMessage ?: "파일을 쓸 수 없습니다."}" }
            )
        }
    }

    /** Adds picked files, and re-links a stored track instead of duplicating it when its file was moved. */
    fun persistPickedTracks(added: List<LocalTrack>) {
        if (added.isEmpty()) return
        val current = dataState.value
        var resolvedTracks = current.tracks
        val fresh = mutableListOf<LocalTrack>()
        added.forEach { track ->
            if (resolvedTracks.any { it.uri == track.uri }) return@forEach
            val match = resolvedTracks.firstOrNull { existing ->
                (track.fileName.isNotBlank() && existing.fileName == track.fileName) ||
                    (existing.title == track.title && existing.artist == track.artist)
            }
            if (match != null) {
                resolvedTracks = resolvedTracks.map { existing ->
                    if (existing.id == match.id) track.copy(id = existing.id, isFavorite = existing.isFavorite) else existing
                }
            } else {
                fresh += track
            }
        }
        commit(current.copy(tracks = resolvedTracks + fresh))
        notice = when {
            fresh.isNotEmpty() -> "${fresh.size}개 음악을 보관함에 추가했습니다. 곡을 길게 눌러 플레이리스트에 담으세요."
            resolvedTracks.size == current.tracks.size -> "선택한 파일은 이미 라이브러리에 있습니다."
            else -> "옮겨진 파일을 다시 연결했습니다."
        }
    }

    var relinkTrackId by remember { mutableStateOf<String?>(null) }
    val relinkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        val targetId = relinkTrackId
        relinkTrackId = null
        if (picked == null) return@rememberLauncherForActivityResult
        scope.launch {
            val metadata = withContext(Dispatchers.IO) { runCatching { readTrackMetadata(context, picked) }.getOrNull() }
            if (metadata == null) {
                notice = "선택한 파일을 읽지 못했습니다. 다른 파일을 골라 주세요."
                return@launch
            }
            val artwork = withContext(Dispatchers.IO) { runCatching { readArtwork(context, picked) }.getOrNull() }
            val current = dataState.value
            val matchedId = targetId?.takeIf { id -> current.tracks.any { it.id == id } }
                ?: current.tracks.firstOrNull { track -> metadata.fileName.isNotBlank() && track.fileName == metadata.fileName }?.id
                ?: current.tracks.firstOrNull { track -> track.title == metadata.title && track.artist == metadata.artist }?.id
            if (matchedId == null) {
                commit(current.copy(tracks = current.tracks + metadata))
                notice = "'${metadata.title}'을(를) 새 곡으로 추가했습니다."
                playMedia(metadata.uri, metadata.title, metadata.artist, artwork = artwork, mimeType = metadata.mimeType, trackId = metadata.id)
            } else {
                val updated = current.tracks.map { track ->
                    if (track.id == matchedId) metadata.copy(id = track.id, isFavorite = track.isFavorite) else track
                }
                commit(current.copy(tracks = updated))
                failedTrackId = null
                notice = "'${metadata.title}' 파일을 다시 연결했습니다."
                playMedia(metadata.uri, metadata.title, metadata.artist, artwork = artwork, mimeType = metadata.mimeType, trackId = matchedId)
            }
        }
    }

    var pendingBackup by remember { mutableStateOf<AppBackup?>(null) }

    fun applyBackup(backup: AppBackup) {
        dataState.value.schedules.forEach { item -> runCatching { AlarmScheduler.cancel(context, item) } }
        dataState.value.morningAlarms.forEach { item -> runCatching { MorningAlarmScheduler.cancel(context, item) } }
        val now = System.currentTimeMillis()
        val restoredSchedules = backup.data.schedules.filter { it.atMillis > now }
        val restoredMorningAlarms = restorableMorningAlarms(backup.data.morningAlarms, now)
        val restoredData = backup.data.copy(schedules = restoredSchedules, morningAlarms = restoredMorningAlarms)
        commit(restoredData)
        selectedPlaylistId = restoredData.playlists.firstOrNull()?.id.orEmpty()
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
        // Older backups omit these keys; do not clear newly created data when restoring one.
        listOf(
            Triple("segmentBookmarks", "track_segment_bookmarks", "bookmarks_v1"),
            Triple("moodTags", "track_mood_tags_v1", "assignments")
        ).forEach { (backupKey, preferencesName, preferencesKey) ->
            backup.settings[backupKey]?.let { raw ->
                if (runCatching { org.json.JSONArray(raw) }.isSuccess) {
                    context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE).edit().putString(preferencesKey, raw).apply()
                }
            }
        }
        backup.equalizer?.let { restored -> AudioEqualizerManager.restore(context, restored) }
        eqEnabled = AudioEqualizerManager.isEnabled
        eqPreset = AudioEqualizerManager.currentPreset
        eqGains = AudioEqualizerManager.currentGains
        var scheduledCount = 0
        restoredSchedules.forEach { item ->
            if (runCatching { AlarmScheduler.schedule(context, item) }.isSuccess) scheduledCount++
        }
        var morningAlarmCount = 0
        val failedMorningAlarmIds = mutableSetOf<String>()
        restoredMorningAlarms.forEach { item ->
            if (runCatching { MorningAlarmScheduler.schedule(context, item) }.isSuccess) morningAlarmCount++ else failedMorningAlarmIds += item.id
        }
        if (failedMorningAlarmIds.isNotEmpty()) storage.disableMorningAlarms(failedMorningAlarmIds)
        notice = if (scheduledCount == restoredSchedules.size && morningAlarmCount == restoredMorningAlarms.size) {
            "백업을 불러왔습니다. 예약 ${scheduledCount}개, 기상 알람 ${morningAlarmCount}개를 복원했습니다. FTP 비밀번호는 다시 입력해야 합니다."
        } else {
            "백업은 불러왔지만 예약 ${restoredSchedules.size - scheduledCount}개와 기상 알람 ${restoredMorningAlarms.size - morningAlarmCount}개 중 일부를 등록하지 못했습니다. 알람 및 리마인더 권한을 확인하세요."
        }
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
                        "ambientMaster" to ambientMaster.toString(),
                        "segmentBookmarks" to (context.getSharedPreferences("track_segment_bookmarks", Context.MODE_PRIVATE).getString("bookmarks_v1", "[]") ?: "[]"),
                        "moodTags" to (context.getSharedPreferences("track_mood_tags_v1", Context.MODE_PRIVATE).getString("assignments", "[]") ?: "[]")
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
                VisualTheme.DEEP_VINYL -> Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(26.dp))
                VisualTheme.OLED_PURE_DARK -> Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(26.dp))
                VisualTheme.SOFT_NEO -> Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp))
                VisualTheme.MEMPHIS -> Shapes(small = RoundedCornerShape(4.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(18.dp))
                VisualTheme.ARCADE -> Shapes(small = RoundedCornerShape(0.dp), medium = RoundedCornerShape(3.dp), large = RoundedCornerShape(3.dp))
            }
        ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().then(
                if (palette.theme == VisualTheme.CLEAN) Modifier.cosmicCanvas(reduceVisualWork = visualPolicy.reduceBlur || visualPolicy.reduceFilmGrain) else Modifier.background(palette.background)
            ),
            containerColor = Color.Transparent,
            bottomBar = {
                Column(Modifier.fillMaxWidth()) {
                    val hasMedia = activeStation != null || currentTrackId != null || isPlaying || queueCount > 0
                    playerError?.let { message ->
                        PlaybackErrorBanner(
                            message = message,
                            actionLabel = if (failedTrackId != null) "파일 다시 찾기" else null,
                            onAction = if (failedTrackId != null) {
                                { relinkTrackId = failedTrackId; relinkPicker.launch(arrayOf("*/*")) }
                            } else null,
                            onDismiss = { playerError = null; failedTrackId = null }
                        )
                    }
                    if (hasMedia) {
                        GlassMiniPlayer(
                            title = nowTitle,
                            artist = nowArtist,
                            artworkBytes = artworkBytes,
                            isPlaying = isPlaying,
                            progress = if (playDurationMs > 0L) playPositionMs.toFloat() / playDurationMs else 0f,
                            onTogglePlayback = ::togglePlayback,
                            onSkipPrevious = { runCatching { player.seekToPreviousMediaItem() } },
                            onSkipNext = { runCatching { player.seekToNextMediaItem() } },
                            onOpenPlayer = { showFullPlayer = true }
                        )
                        Spacer(Modifier.height(2.dp))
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
                    activeStation = activeStation,
                    isPlaying = isPlaying,
                    isRecording = isRecording,
                    recordingFile = recordingFile,
                    notice = notice,
                    recentStationId = recentStationId,
                    onNoticeShown = { notice = null },
                    onAddStation = { showAddStation = true },
                    onEditStation = { editingStation = it },
                    onPlayStation = ::playStation,
                    onToggleStationFavorite = { station ->
                        val current = dataState.value
                        commit(current.copy(stations = current.stations.map {
                            if (it.id == station.id) it.copy(isFavorite = !it.isFavorite) else it
                        }))
                    },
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
                                            val current = dataState.value
                                            val uri = Uri.fromFile(file).toString()
                                            if (current.tracks.none { it.uri == uri }) {
                                                val recordedTrack = LocalTrack(uri = uri, title = file.nameWithoutExtension, artist = station.name, mimeType = recordingFileMime(file.name), fileName = file.name)
                                                commit(current.copy(tracks = current.tracks + recordedTrack))
                                            }
                                            notice = "녹음을 마쳐 내 음악에 추가했습니다. 저장 버튼으로 파일을 내보낼 수도 있습니다."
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
                    }
                )
                Screen.LIBRARY -> LibraryExperienceScreen(
                    modifier = Modifier.padding(insets),
                    data = data,
                    listeningHistory = listeningHistory,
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
                    onOpenSmb = { showSmbBrowser = true },
                    onOpenTelegram = { showTelegramDialog = true },
                    notice = notice,
                    onNoticeShown = { notice = null },
                    onCreatePlaylist = { showNewPlaylist = true },
                    nowPlayingTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    onOpenPlayer = { showFullPlayer = true },
                    onPlayTrack = { track, queue -> playPlaylist(queue, track.id) },
                    onPlayPlaylist = ::playPlaylist,
                    onShufflePlaylist = { tracks ->
                        player.shuffleModeEnabled = true
                        isShuffleEnabled = true
                        playPlaylist(tracks)
                        notice = "앨범 또는 플레이리스트를 셔플 재생합니다."
                    },
                    onAddToPlaylists = { trackIds, playlistIds ->
                        val current = dataState.value
                        commit(current.copy(playlists = addTracksToPlaylists(current.playlists, trackIds, playlistIds)))
                        notice = "${trackIds.distinct().size}곡을 ${playlistIds.size}개 플레이리스트에 담았습니다."
                    },
                    onRemoveTrack = { trackId ->
                        val updated = data.playlists.map { playlist ->
                            if (playlist.id == selectedPlaylistId) playlist.copy(trackIds = playlist.trackIds - trackId) else playlist
                        }
                        commit(data.copy(playlists = updated))
                    },
                    onReorderPlaylist = { playlistId, expectedIds, fromIndex, toIndex ->
                        val current = dataState.value
                        val reordered = reorderPlaylistSafely(current.playlists, playlistId, expectedIds, fromIndex, toIndex)
                        if (reordered == null) {
                            notice = "목록이 변경되어 순서를 저장하지 못했습니다. 다시 시도해 주세요."
                        } else {
                            commit(current.copy(playlists = reordered))
                        }
                    },
                    onDeletePlaylist = { playlist ->
                        if (data.playlists.size <= 1) {
                            notice = "마지막 플레이리스트는 삭제할 수 없습니다."
                        } else {
                            commit(data.copy(playlists = data.playlists - playlist))
                            selectedPlaylistId = data.playlists.first { it.id != playlist.id }.id
                        }
                    },
                    onPersistTracks = { added -> persistPickedTracks(added) },
                    onAddTracksNext = ::addTracksNext,
                    onImportM3u = { result ->
                        val current = dataState.value
                        val tracks = current.tracks.toMutableList()
                        val ids = result.tracks.map { incoming ->
                            val existing = tracks.firstOrNull { it.uri == incoming.uri }
                            if (existing != null) existing.id else incoming.id.also { tracks.add(incoming) }
                        }.distinct()
                        if (ids.isNotEmpty()) {
                            val imported = Playlist(name = "가져온 M3U", trackIds = ids)
                            commit(current.copy(tracks = tracks, playlists = current.playlists + imported))
                            selectedPlaylistId = imported.id
                            notice = "M3U ${ids.size}곡을 가져왔습니다." + if (result.warnings.isNotEmpty()) " ${result.warnings.size}개 항목은 건너뛰었습니다." else ""
                        } else notice = "가져올 수 있는 항목이 없습니다. 파일 경로와 접근 권한을 확인하세요."
                    },
                    onM3uError = { error -> notice = "M3U 파일 오류: ${error.localizedMessage ?: "읽거나 저장할 수 없습니다."}" },
                    onRemoveLibraryEntries = { ids ->
                        commit(LibraryMaintenance.removeLibraryEntries(dataState.value, ids))
                        notice = "선택한 ${ids.size}개 항목을 보관함에서 제거했습니다. 원본 파일은 유지됩니다."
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
                                requestStationSchedule(station, hour, minute)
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
                    onPickStation = { showStationPicker = true },
                    onPickRecurringStation = { showRecurringStationPicker = true },
                    onDeleteRecurringRecording = { item ->
                        RecurringRecordingAlarm.cancel(context, item)
                        commit(data.copy(recurringRecordings = data.recurringRecordings - item))
                    }
                )
                Screen.SETTINGS -> SettingsScreen(
                    modifier = Modifier.padding(insets),
                    data = data,
                    selectedTheme = selectedTheme,
                    onThemeChanged = ::selectTheme,
                    batterySaverEnabled = batterySaverEnabled,
                    onBatterySaverChanged = ::setBatterySaverEnabled,
                    onFadeChanged = { seconds -> commit(data.copy(fadeSeconds = seconds)) },
                    onCreateMorningAlarm = ::showCreateMorningAlarm,
                    onDeleteMorningAlarm = { item ->
                        MorningAlarmScheduler.cancel(context, item)
                        commit(dataState.value.copy(morningAlarms = dataState.value.morningAlarms - item))
                        notice = "기상 알람을 삭제했습니다."
                    },
                    onRoutePicker = { notice = "기기별 출력은 Android의 미디어 출력 메뉴 또는 아래 출력 선택 버튼에서 고르세요." },
                    repairTags = repairTags,
                    eqSupported = eqSupported,
                    isRecording = isRecording,
                    onRepairTagsChanged = { enabled ->
                        repairTags = enabled
                        setKoreanTagRepairEnabled(context, enabled)
                        notice = if (enabled) "한글 태그 자동 보정을 켰습니다." else "한글 태그 자동 보정을 껐습니다."
                    },
                    onOpenReceipt = { showReceipt = true },
                    autoResumeOnAudioRoute = autoResumeOnAudioRoute,
                    onAutoResumeOnAudioRouteChanged = { enabled ->
                        autoResumeOnAudioRoute = enabled
                        audioRoutePrefs.edit().putBoolean(AudioRouteChangeReceiver.PREF_AUTO_RESUME_KEY, enabled).apply()
                    },
                    onExportBackup = { exportBackup.launch(backupFileName(System.currentTimeMillis())) },
                    onImportBackup = { importBackup.launch(arrayOf("application/json", "text/plain")) },
                    onExitApp = {
                        scope.launch {
                            receiptTracker.flush()
                            receiptWriteJob?.join()
                            if (isRecording) recorder.stop()
                            runCatching { ambientEngine.stopAllLayers() }
                            runCatching {
                                player.stop()
                                player.clearMediaItems()
                            }
                            volumePreferences.edit().remove(SLEEP_TIMER_DEADLINE_KEY).apply()
                            runCatching { activity.stopService(Intent(activity, ScheduledPlaybackService::class.java)) }
                            activity.finishAndRemoveTask()
                        }
                    }
                )
                }
            }
        }
        if (showFullPlayer) {
            FullPlayerView(
                onClose = { showFullPlayer = false },
                data = data,
                nowTitle = nowTitle,
                nowArtist = nowArtist,
                artworkBytes = artworkBytes,
                lyrics = lyricsResult.takeIf { lyricsForTrackId == currentTrackId },
                lyricsLoading = lyricsLoading,
                onFetchLyrics = ::requestLyrics,
                isPlaying = isPlaying,
                isCasting = isCasting,
                visualPolicy = visualPolicy,
                activeStation = activeStation,
                playerError = playerError,
                audioPipeline = audioPipelineSnapshot,
                notice = notice,
                onNoticeShown = { notice = null },
                playPositionMs = playPositionMs,
                playDurationMs = playDurationMs,
                queuePosition = queuePosition,
                queueCount = queueCount,
                queueEntries = (0 until player.mediaItemCount).map { index ->
                    val item = player.getMediaItemAt(index)
                    PlaybackQueueEntry(
                        mediaId = item.mediaId,
                        title = item.mediaMetadata.title?.toString()?.takeIf(String::isNotBlank) ?: item.mediaId,
                        artist = item.mediaMetadata.artist?.toString().orEmpty(),
                        isCurrent = index == player.currentMediaItemIndex
                    )
                },
                queueCurrentIndex = player.currentMediaItemIndex,
                currentTrack = data.tracks.firstOrNull { it.id == currentTrackId },
                isFavorite = data.tracks.firstOrNull { it.id == currentTrackId }?.isFavorite == true,
                isShuffleEnabled = isShuffleEnabled,
                repeatMode = repeatMode,
                outputVolume = outputVolume,
                sleepRemainingSeconds = sleepRemainingSeconds,
                playStreak = playStreak,
                onTogglePlayback = ::togglePlayback,
                onStop = {
                    scope.launch {
                        if (data.fadeSeconds > 0) fadeTo(0f, data.fadeSeconds)
                        runCatching { player.stop() }
                        applyOutputVolume(preferredVolume)
                        isPlaying = false
                        activeStation = null
                        currentTrackId = null
                        nowTitle = "재생할 방송이나 음악을 선택하세요"
                        nowArtist = ""
                        artworkBytes = null
                        showFullPlayer = false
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
                onSkipPrevious = { runCatching { player.seekToPreviousMediaItem() } },
                onSkipNext = { runCatching { player.seekToNextMediaItem() } },
                onSeek = { target -> runCatching { player.seekTo(target.coerceIn(0L, playDurationMs.coerceAtLeast(0L))) } },
                onVolumeChange = ::setOutputVolume,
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
                        if (isCasting && value > 0.001f) {
                            notice = "Cast 출력은 자연음을 음악과 함께 전송할 수 없습니다. Bluetooth·유선 스피커에서는 함께 들을 수 있습니다."
                            return@FullPlayerView
                        }
                        ambientEngine.setLayerVolume(layer, value)
                        ambientLevels = ambientEngine.volumesSnapshot()
                    }
                },
                onAmbientMasterChanged = { value ->
                    if (isCasting) {
                        notice = "Cast 출력 중에는 자연음 볼륨을 조절할 수 없습니다."
                        return@FullPlayerView
                    }
                    ambientEngine.setMasterVolume(value)
                    ambientMaster = ambientEngine.masterVolume()
                },
                onAmbientStop = {
                    ambientEngine.stopAllLayers()
                    ambientLevels = ambientEngine.volumesSnapshot()
                    notice = "자연음을 모두 껐습니다."
                },
                onOpenReceipt = { showReceipt = true },
                onReorderQueue = { fromIndex, toIndex ->
                    val originalOrder = (0 until player.mediaItemCount).map(Int::toString)
                    if (PlaybackQueueTransforms.reorder(originalOrder, fromIndex, toIndex) != originalOrder) {
                        player.moveMediaItem(fromIndex, toIndex)
                        if (activeStation == null) {
                            lastPlaylistTracks = (0 until player.mediaItemCount).map(player::getMediaItemAt)
                                .mapNotNull { item -> dataState.value.tracks.firstOrNull { it.id == item.mediaId } }
                        }
                        notice = "재생 대기열 순서를 변경했습니다."
                    }
                }
            )
        }
    }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val tracks = uris.mapNotNull { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                readTrackMetadata(context, uri)
            }.getOrNull()
        }
        persistPickedTracks(tracks)
    }

    if (showAddStation) {
        AddStationDialog(
            onDismiss = { showAddStation = false },
            onSave = { name, url, genre, country, thumbnailUri ->
                val station = Station(name = name, url = url, permissionConfirmed = true, genre = genre, country = country, thumbnailUri = thumbnailUri)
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
            onSave = { name, url, permissionConfirmed, genre, country, thumbnailUri ->
                val updatedStation = station.copy(name = name, url = url, permissionConfirmed = permissionConfirmed, genre = genre, country = country, thumbnailUri = thumbnailUri)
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
                val existing = dataState.value.tracks.firstOrNull { it.uri == ftpUri }
                val imported = existing ?: LocalTrack(
                    uri = ftpUri,
                    title = title,
                    artist = server.name,
                    mimeType = audioMimeTypeForFileName(entry.name),
                    fileName = entry.name
                )
                persistPickedTracks(listOf(imported))
                val stored = dataState.value.tracks.firstOrNull { it.uri == ftpUri } ?: imported
                playMedia(ftpUri, title, server.name, mimeType = stored.mimeType, trackId = stored.id, fileName = entry.name)
                notice = "FTP 파일을 내려받아 재생하는 중입니다."
            },
            onPrefetchComplete = { files ->
                val current = dataState.value
                val knownUris = current.tracks.mapTo(HashSet()) { it.uri }
                val imported = files.map { file ->
                    LocalTrack(
                        uri = Uri.fromFile(file).toString(),
                        title = file.name.substringBeforeLast('.').ifBlank { file.name },
                        artist = "FTP 오프라인",
                        mimeType = audioMimeTypeForFileName(file.name),
                        fileName = file.name
                    )
                }.filter { knownUris.add(it.uri) }
                if (imported.isNotEmpty()) commit(current.copy(tracks = current.tracks + imported))
                notice = "FTP 오프라인 음악 ${imported.size}개를 보관함에 추가했습니다."
            },
            onDismiss = { showFtpBrowser = false }
        )
    }
    if (showSmbBrowser) {
        SmbBrowserDialog(
            store = smbStore,
            client = smbClient,
            referencedServerTrackCounts = dataState.value.tracks.mapNotNull { track ->
                Uri.parse(track.uri).takeIf { it.scheme.equals("smb", true) }?.host
            }.groupingBy { it }.eachCount(),
            onAddToLibrary = { track ->
                val smbUri = smbClient.mediaItemUri(track.server, track.remotePath).toString()
                val existing = dataState.value.tracks.firstOrNull { it.uri == smbUri }
                val name = track.remotePath.substringAfterLast('/')
                val item = existing ?: LocalTrack(
                    uri = smbUri,
                    title = name.substringBeforeLast('.').ifBlank { name },
                    artist = track.server.name,
                    mimeType = audioMimeTypeForFileName(name),
                    fileName = name
                )
                persistPickedTracks(listOf(item))
                showSmbBrowser = false
                playMedia(smbUri, item.title, item.artist, mimeType = item.mimeType, trackId = item.id, fileName = name)
            },
            onDismiss = { showSmbBrowser = false }
        )
    }
    if (showMorningAlarmEditor) {
        MorningAlarmCreationSheet(
            stations = morningAlarmStations,
            playlists = morningAlarmPlaylists,
            onDismiss = { showMorningAlarmEditor = false },
            onSave = ::handleMorningAlarmCreation
        )
    }
    pendingMorningAlarmWarning?.let { item ->
        val muted = if (runCatching { player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE }.getOrDefault(false)) {
            runCatching { player.deviceVolume <= player.deviceInfo.minVolume }.getOrDefault(false)
        } else runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 }.getOrDefault(false)
        val message = buildString {
            if (castingNow() && item.fadeInSeconds > 0) append("Cast 출력에서는 페이드인이 적용되지 않을 수 있습니다. 수신기 음량을 확인해 주세요.\n\n")
            if (muted) append("현재 출력 음량이 0이라 알람이 무음일 수 있습니다. 음량을 확인해 주세요.\n\n")
            append("이 설정으로 계속할까요?")
        }
        AlertDialog(
            onDismissRequest = { pendingMorningAlarmWarning = null },
            containerColor = GlassDialogBase,
            shape = GlassDialogShape,
            modifier = glassDialogModifier(),
            title = { Text("기상 알람 음량 확인", color = TextPrimary) },
            text = { Text(message, color = Muted, fontSize = 13.sp, lineHeight = 19.sp) },
            confirmButton = {
                TextButton(onClick = {
                    pendingMorningAlarmWarning = null
                    requestMorningAlarm(item)
                }) { Text("계속", color = Accent) }
            },
            dismissButton = { TextButton(onClick = { pendingMorningAlarmWarning = null }) { Text("취소", color = Muted) } }
        )
    }
    if (showTelegramDialog) {
        TelegramSavedMessagesDialog(
            client = telegramClient,
            onDismiss = { showTelegramDialog = false },
            onImport = { track ->
                persistPickedTracks(listOf(track))
                notice = "Telegram 음악을 보관함에 추가했습니다. 곡을 길게 눌러 플레이리스트에 담으세요."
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
    if (showRecurringStationPicker) {
        RecurringRecordingSheet(
            stations = data.stations.filter { it.permissionConfirmed && (it.url.startsWith("http://", true) || it.url.startsWith("https://", true)) },
            onDismiss = { showRecurringStationPicker = false },
            onSchedule = { model ->
                showRecurringStationPicker = false
                val item = ScheduledRecording(recording = model)
                try {
                    RecurringRecordingAlarm.schedule(context, item)
                    commit(dataState.value.copy(recurringRecordings = dataState.value.recurringRecordings + item))
                    notice = "반복 예약 녹음을 저장했습니다. MP3 스트림만 지원합니다."
                } catch (_: SecurityException) {
                    notice = "알람 및 리마인더 권한이 없어 저장하지 않았습니다."
                }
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
                        requestStationSchedule(station, hour, minute)
                    },
                    now.get(Calendar.HOUR_OF_DAY),
                    now.get(Calendar.MINUTE),
                    false
                ).show()
            }
        )
    }
    stationFadePrompt?.let { (station, time) ->
        AlertDialog(
            onDismissRequest = { stationFadePrompt = null },
            containerColor = GlassDialogBase,
            shape = GlassDialogShape,
            modifier = glassDialogModifier(),
            title = { Text("예약 재생 방식", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${station.name} · 정한 시각에 자동으로 재생합니다.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    listOf(
                        Triple("즉시 재생 (기존 방식)", "정한 시각에 바로 켭니다. Cast에서도 동일합니다.", 0),
                        Triple("30초 페이드인 (로컬 출력)", "휴대폰·Bluetooth·유선 출력에서 작게 시작해 올립니다.", 30)
                    ).forEach { (label, description, seconds) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .glass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                                .clickable {
                                    stationFadePrompt = null
                                    requestSchedule(
                                        ScheduledPlay(
                                            stationId = station.id,
                                            stationName = station.name,
                                            atMillis = nextOccurrence(time.first, time.second),
                                            fadeInSeconds = seconds
                                        )
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(label, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(description, color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { stationFadePrompt = null }) { Text("취소", color = Muted) } }
        )
    }

    if (showReceipt) {
        ListeningReceiptDialog(
            entries = receiptEntries,
            nowMillis = System.currentTimeMillis(),
            onDismiss = { showReceipt = false },
            onShare = { receipt ->
                scope.launch {
                    val imageUri = withContext(Dispatchers.IO) { createListeningReceiptPng(context, receipt) }
                    if (imageUri == null) {
                        notice = "청취 영수증 PNG를 만들지 못했습니다. 저장 공간을 확인해 주세요."
                    } else {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, imageUri)
                            clipData = ClipData.newUri(context.contentResolver, "청취 영수증 PNG", imageUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "청취 영수증 PNG 공유")) }
                            .onFailure { notice = "청취 영수증 PNG 공유를 시작하지 못했습니다." }
                    }
                }
            },
            onSave = { receipt ->
                pendingReceiptToSave = receipt
                runCatching {
                    saveReceiptDocument.launch("DittaUllim_청취영수증_${receipt.receiptNumber}.png")
                }.onFailure {
                    pendingReceiptToSave = null
                    notice = "PNG 저장 창을 열지 못했습니다."
                }
            },
            onClear = {
                receiptTracker.flush()
                receiptStore.clear()
                listeningHistory = receiptStore.entries()
                receiptTracker.update(
                    title = if (isPlaying) nowTitle else "",
                    artist = if (isPlaying) nowArtist else "",
                    isStation = isPlaying && activeStation != null
                )
                showReceipt = false
                notice = "청취 기록을 초기화했습니다."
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

private fun createMediaItem(
    uri: String,
    title: String,
    artist: String,
    artwork: ByteArray? = null,
    mediaId: String = "",
    mimeType: String? = null
): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setArtworkData(artwork, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        .build()
    return MediaItem.Builder()
        .setMediaId(mediaId)
        .setUri(uri)
        .setMimeType(mimeType)
        .setMediaMetadata(metadata)
        .build()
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
                VisualTheme.DEEP_VINYL -> {
                    val center = Offset(size.width * 0.92f, size.height * 0.09f)
                    var radius = size.minDimension * 0.22f
                    while (radius > size.minDimension * 0.08f) {
                        drawCircle(palette.secondary.copy(alpha = 0.055f), radius, center, style = Stroke(width = 1.dp.toPx()))
                        radius -= 9.dp.toPx()
                    }
                }
                VisualTheme.OLED_PURE_DARK -> Unit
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

/** Icon with an exact touch area, used where Material IconButton's 48dp minimum would overlap neighbours. */
@Composable
private fun TapIcon(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    iconSize: Dp = 20.dp
) {
    Box(
        modifier.clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun FullPlayerView(
    onClose: () -> Unit,
    data: AppData,
    nowTitle: String,
    nowArtist: String,
    artworkBytes: ByteArray?,
    lyrics: LyricsResult?,
    lyricsLoading: Boolean,
    onFetchLyrics: () -> Unit,
    isPlaying: Boolean,
    isCasting: Boolean,
    visualPolicy: BatterySaverVisualPolicy,
    activeStation: Station?,
    playerError: String?,
    audioPipeline: AudioPipelineSnapshot,
    notice: String?,
    onNoticeShown: () -> Unit,
    playPositionMs: Long,
    playDurationMs: Long,
    queuePosition: Int,
    queueCount: Int,
    queueEntries: List<PlaybackQueueEntry>,
    queueCurrentIndex: Int,
    currentTrack: LocalTrack?,
    isFavorite: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: Int,
    outputVolume: Float,
    sleepRemainingSeconds: Long,
    playStreak: Int,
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
    onOpenReceipt: () -> Unit,
    onReorderQueue: (Int, Int) -> Unit
) {
    val palette = LocalThemePalette.current
    val clean = palette.theme == VisualTheme.CLEAN
    val seekable = playDurationMs > 0L
    val progress = if (seekable) (playPositionMs.toFloat() / playDurationMs).coerceIn(0f, 1f) else 0f
    val stageArtwork = remember(artworkBytes) {
        artworkBytes?.let { bytes ->
            runCatching { android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }
    // PocketCass 3단 케이스 컬렉션: 이전/다음 곡 정보와 앨범 아트
    val prevQueueIndex = if (queueCurrentIndex > 0) queueCurrentIndex - 1 else -1
    val nextQueueIndex = if (queueCurrentIndex >= 0 && queueCurrentIndex < queueEntries.lastIndex) queueCurrentIndex + 1 else -1
    val prevEntry = queueEntries.getOrNull(prevQueueIndex)
    val nextEntry = queueEntries.getOrNull(nextQueueIndex)
    val prevArtworkUri = prevEntry?.let { entry -> data.tracks.firstOrNull { it.id == entry.mediaId }?.uri }
    val nextArtworkUri = nextEntry?.let { entry -> data.tracks.firstOrNull { it.id == entry.mediaId }?.uri }
    val prevArtworkBitmap = rememberTrackArtwork(prevArtworkUri)
    val nextArtworkBitmap = rememberTrackArtwork(nextArtworkUri)
    val prevCaseCard = prevEntry?.let { entry ->
        CassetteCard(
            number = prevQueueIndex + 1,
            title = entry.title,
            artist = entry.artist,
            artwork = prevArtworkBitmap
        )
    }
    val nextCaseCard = nextEntry?.let { entry ->
        CassetteCard(
            number = nextQueueIndex + 1,
            title = entry.title,
            artist = entry.artist,
            artwork = nextArtworkBitmap
        )
    }
    // 기본 전체 플레이어 화면은 PocketCass(XMAS 60)다. 더보기의 모드 칩으로 앨범 아트·LP 모드로 전환할 수 있다.
    var artworkMode by rememberSaveable { mutableStateOf(2) }
    val pocketCassContext = LocalContext.current
    var pocketCassSnowfall by rememberSaveable { mutableStateOf(PocketCassSettings.isSnowfallEnabled(pocketCassContext)) }
    var showMoreActions by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerOptions by rememberSaveable { mutableStateOf(false) }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    var showPlaybackTools by rememberSaveable { mutableStateOf(false) }
    var showAmbientMixer by rememberSaveable { mutableStateOf(false) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showAudioPipeline by rememberSaveable { mutableStateOf(false) }
    var showListeningAudio by rememberSaveable { mutableStateOf(false) }
    var showDrivingMode by rememberSaveable { mutableStateOf(false) }
    var showSegmentBookmarks by rememberSaveable { mutableStateOf(false) }
    var showQueueDialog by rememberSaveable { mutableStateOf(false) }
    var showOledStandby by rememberSaveable { mutableStateOf(false) }
    val ambientIsOn = ambientLevels.any { it > 0.001f }
    val queueText = when {
        queueCount > 0 && clean -> "대기열 $queuePosition / $queueCount"
        queueCount > 0 -> "QUEUE ${queuePosition.toString().padStart(2, '0')} / ${queueCount.toString().padStart(2, '0')}"
        clean -> "대기열 비어 있음"
        else -> "QUEUE --"
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF0A0D16), Color(0xFF06070C), Color(0xFF0A1220))))
                    .cosmicCanvas(reduceVisualWork = visualPolicy.reduceBlur || visualPolicy.reduceFilmGrain)
        ) {
            val artSize = minOf(maxWidth - 44.dp, maxHeight * 0.33f).coerceIn(120.dp, 320.dp)
            if (artworkMode == 2) {
                PocketCassScreen(
                    title = nowTitle,
                    artist = nowArtist.ifBlank { activeStation?.name.orEmpty() },
                    artwork = stageArtwork,
                    previous = prevCaseCard,
                    next = nextCaseCard,
                    queuePosition = queuePosition,
                    queueCount = queueCount,
                    progress = progress,
                    positionMs = playPositionMs,
                    durationMs = playDurationMs,
                    isPlaying = isPlaying,
                    isCasting = isCasting,
                    isLive = activeStation != null,
                    showSnowfall = pocketCassSnowfall,
                    onTogglePlayback = onTogglePlayback,
                    onStop = onStop,
                    onSkipPrevious = onSkipPrevious,
                    onSkipNext = onSkipNext,
                    onMore = { showMoreActions = true },
                    onClose = onClose,
                    onExitCassette = { artworkMode = 0 },
                    modifier = Modifier.fillMaxSize()
                )
            } else Column(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                    TapIcon(
                        icon = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "플레이어 닫기",
                        onClick = onClose,
                        tint = TextPrimary,
                        iconSize = 26.dp,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        if (clean) "지금 재생 중" else "NOW PLAYING",
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        queueText,
                        color = Color.White.copy(alpha = 0.70f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier
                            .glass(shape = RoundedCornerShape(50), tintAlpha = 0.10f, strokeAlpha = 0.20f)
                            .clickable { showQueueDialog = true }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                    TapIcon(
                        icon = Icons.Filled.MoreHoriz,
                        contentDescription = "더보기",
                        onClick = { showMoreActions = true },
                        tint = Color.White.copy(alpha = 0.9f),
                        iconSize = 24.dp,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Box(
                    Modifier
                        .size(artSize)
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF1A1330), Color(0xFF0C1A28), Color(0xFF07201C))))
                        .albumArtGestures(
                            onTap = { artworkMode = 1 },
                            onDoubleTap = { if (currentTrack != null) onToggleFavorite() },
                            onPrevious = onSkipPrevious,
                            onNext = onSkipNext,
                            onVolumeDelta = { delta -> onVolumeChange((outputVolume + delta).coerceIn(0f, 1f)) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when (artworkMode) {
                        1 -> LpTurntableView(
                            artwork = stageArtwork,
                            isPlaying = isPlaying,
                            accent = palette.accent,
                            secondary = palette.secondary,
                            modifier = Modifier.fillMaxSize().padding(10.dp)
                        )
                        else -> if (stageArtwork != null) {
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
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    activeStation?.name ?: "디따울림",
                                    color = Color.White.copy(alpha = 0.84f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (activeStation != null) "LIVE STREAM" else "WAVE POCKET",
                                    color = Color.White.copy(alpha = 0.40f),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.sp
                                )
                            }
                        }
                    }
                    Box(
                        Modifier.matchParentSize().border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.24f),
                                    Color.White.copy(alpha = 0.05f),
                                    palette.secondary.copy(alpha = 0.18f)
                                )
                            ),
                            RoundedCornerShape(24.dp)
                        )
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .glass(shape = RoundedCornerShape(50), tintAlpha = 0.14f, strokeAlpha = 0.26f)
                            .clickable { artworkMode = (artworkMode + 1) % 3 }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            when (artworkMode) { 1 -> "LP · 다음: 테이프"; 2 -> "테이프 · 다음: 앨범"; else -> "앨범 · 다음: LP" },
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                LiveAudioWaveform(
                    isPlaying = isPlaying,
                    isCasting = isCasting,
                    visualPolicy = visualPolicy
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            nowTitle,
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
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
                                        .glass(shape = RoundedCornerShape(50), tint = palette.secondary, tintAlpha = 0.16f, strokeAlpha = 0.24f)
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    TapIcon(
                        icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "즐겨찾기 해제" else "즐겨찾기 추가",
                        onClick = onToggleFavorite,
                        tint = if (isFavorite) palette.tertiary else Muted,
                        iconSize = 21.dp,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(Modifier.height(4.dp))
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
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                            Text("LIVE", color = palette.tertiary, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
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
                    Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TapIcon(
                        icon = Icons.Filled.Shuffle,
                        contentDescription = if (isShuffleEnabled) "셔플 끄기" else "셔플 켜기",
                        onClick = { if (queueCount > 1) onToggleShuffle() },
                        tint = if (isShuffleEnabled && queueCount > 1) palette.accent else Muted.copy(alpha = 0.85f),
                        iconSize = 19.dp,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    TapIcon(
                        icon = Icons.Filled.SkipPrevious,
                        contentDescription = "이전 곡",
                        onClick = { if (queueCount > 1) onSkipPrevious() },
                        tint = if (queueCount > 1) Color.White else Color.White.copy(alpha = 0.28f),
                        iconSize = 32.dp,
                        modifier = Modifier.size(52.dp)
                    )
                    Box(
                        Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(palette.accent, palette.secondary)))
                            .clickable(onClick = onTogglePlayback),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "일시정지" else "재생",
                            tint = Color(0xFF06070C),
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    TapIcon(
                        icon = Icons.Filled.SkipNext,
                        contentDescription = "다음 곡",
                        onClick = { if (queueCount > 1) onSkipNext() },
                        tint = if (queueCount > 1) Color.White else Color.White.copy(alpha = 0.28f),
                        iconSize = 32.dp,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    TapIcon(
                        icon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        contentDescription = when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> "한 곡 반복 중"
                            Player.REPEAT_MODE_ALL -> "전체 반복 중"
                            else -> "반복 재생 켜기"
                        },
                        onClick = { if (queueCount > 0) onToggleRepeat() },
                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) palette.accent else Muted.copy(alpha = 0.85f),
                        iconSize = 19.dp,
                        modifier = Modifier.size(44.dp)
                    )
                }

                // 켜져 있는 도구만 한 줄로 알려 주고, 나머지 조작은 더보기(⋯) 시트에서 연다.
                val activeToolHints = buildList {
                    if (eqEnabled) add("EQ ${eqPreset.label}")
                    if (normalizedPlaybackSpeed(playbackSpeed) != 1f) add(formatPlaybackSpeed(playbackSpeed))
                    if (abRange != null || abAnchorMs != null) add("A-B ${describeAbRepeat(abRange)}")
                    if (ambientIsOn) add("자연음")
                }
                if (activeToolHints.isNotEmpty()) {
                    Text(
                        activeToolHints.joinToString("  ·  "),
                        color = palette.secondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        textAlign = TextAlign.Center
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

                AudioPipelineCard(
                    snapshot = audioPipeline,
                    expanded = showAudioPipeline,
                    onToggleExpanded = { showAudioPipeline = !showAudioPipeline }
                )

                playerError?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(message, color = Color(0xFFFF7185), fontSize = 11.sp, lineHeight = 16.sp)
                }
                notice?.let { message ->
                    TextButton(onClick = onNoticeShown, modifier = Modifier.fillMaxWidth()) {
                        Text(message, color = palette.accent, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (showMoreActions) {
                GlassSheet(onDismiss = { showMoreActions = false }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("더보기", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("재생 화면의 모든 도구를 여기에서 엽니다", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text(
                            if (clean) "${playStreak}일 연속 청취" else "${playStreak} DAYS",
                            color = palette.accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .glass(shape = RoundedCornerShape(50), tint = palette.accent, tintAlpha = 0.10f, strokeAlpha = 0.22f)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    SheetSectionLabel("재생")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StageChip(
                            icon = Icons.Filled.Stop,
                            label = if (clean) "정지" else "STOP",
                            tint = palette.tertiary,
                            onClick = { showMoreActions = false; onStop() },
                            modifier = Modifier.weight(1f)
                        )
                        StageChip(
                            icon = Icons.Filled.Alarm,
                            label = if (sleepRemainingSeconds > 0L) formatSleepTimerTime(sleepRemainingSeconds) else if (clean) "취침 타이머" else "SLEEP",
                            tint = palette.secondary,
                            onClick = { showMoreActions = false; showSleepTimerOptions = true },
                            modifier = Modifier.weight(1f)
                        )
                        StageChip(
                            icon = Icons.Filled.PlayArrow,
                            label = "주행 모드",
                            tint = palette.accent,
                            onClick = { showMoreActions = false; showDrivingMode = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(top = 8.dp)
                            .glass(shape = RoundedCornerShape(18.dp), tint = palette.accent, tintAlpha = 0.08f, strokeAlpha = 0.22f)
                            .clickable { showMoreActions = false; showOledStandby = true }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Bedtime, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("올레드 대기 화면", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("검은 배경에 시계와 현재 곡만 크게 · 탭하거나 뒤로 가기로 종료", color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                    }

                    SheetSectionLabel("화면")
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(
                                value = pocketCassSnowfall,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    pocketCassSnowfall = enabled
                                    PocketCassSettings.setSnowfallEnabled(pocketCassContext, enabled)
                                }
                            )
                            .semantics(mergeDescendants = true) {
                                contentDescription = "눈 내림 효과"
                                stateDescription = if (pocketCassSnowfall) "켜짐" else "꺼짐"
                            }
                            .glass(shape = RoundedCornerShape(18.dp), tint = palette.accent, tintAlpha = 0.08f, strokeAlpha = 0.22f)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .heightIn(min = 52.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AcUnit, contentDescription = null, tint = if (pocketCassSnowfall) palette.accent else Muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("눈 내림 효과", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (pocketCassSnowfall) "PocketCass 화면에 눈이 내립니다 · 켜짐" else "눈 애니메이션을 멈춥니다 · 꺼짐",
                                color = Muted,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = pocketCassSnowfall, onCheckedChange = null)
                    }

                    SheetSectionLabel("음질")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolChip(token = "EQ", label = if (eqEnabled) eqPreset.label else "이퀄라이저", active = eqEnabled, onClick = { showMoreActions = false; showEqualizer = true }, modifier = Modifier.weight(1f))
                        ToolChip(token = formatPlaybackSpeed(playbackSpeed), label = "속도", active = normalizedPlaybackSpeed(playbackSpeed) != 1f, onClick = { showMoreActions = false; showPlaybackTools = true }, modifier = Modifier.weight(1f))
                        ToolChip(token = "A-B", label = describeAbRepeat(abRange), active = abRange != null || abAnchorMs != null, onClick = { showMoreActions = false; showPlaybackTools = true }, modifier = Modifier.weight(1f))
                    }

                    SheetSectionLabel("듣기 도구")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolChip(token = "♪", label = if (lyrics != null) "가사 보기" else "가사", active = lyrics != null, onClick = {
                            showMoreActions = false
                            showLyrics = true
                            if (lyrics == null && !lyricsLoading) onFetchLyrics()
                        }, modifier = Modifier.weight(1f))
                        ToolChip(token = "~", label = if (ambientIsOn) "자연음 켜짐" else "자연음", active = ambientIsOn, onClick = { showMoreActions = false; showAmbientMixer = true }, modifier = Modifier.weight(1f))
                        StageChip(icon = Icons.Filled.VolumeUp, label = "소리 조절", tint = palette.secondary,
                            onClick = { showMoreActions = false; showListeningAudio = true }, modifier = Modifier.weight(1f))
                    }

                    SheetSectionLabel("보관")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StageChip(
                            icon = Icons.Filled.FavoriteBorder,
                            label = "구간 북마크",
                            tint = palette.secondary,
                            enabled = currentTrack != null && seekable,
                            onClick = { showMoreActions = false; showSegmentBookmarks = true },
                            modifier = Modifier.weight(1f)
                        )
                        StageChip(
                            icon = Icons.Filled.Share,
                            label = "청취 영수증",
                            tint = palette.accent,
                            onClick = { showMoreActions = false; onOpenReceipt() },
                            modifier = Modifier.weight(1f)
                        )
                        StageChip(
                            icon = Icons.Filled.LibraryMusic,
                            label = when (artworkMode) { 1 -> "테이프 모드"; 2 -> "앨범 아트"; else -> "LP 모드" },
                            tint = palette.tertiary,
                            onClick = { artworkMode = (artworkMode + 1) % 3; showMoreActions = false },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SheetSectionLabel("출력")
                    Row(
                        Modifier.fillMaxWidth()
                            .glass(shape = RoundedCornerShape(18.dp), tintAlpha = 0.08f, strokeAlpha = 0.20f)
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("출력 선택", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (isCasting) "외부 기기로 재생 중" else "Bluetooth · Cast · 유선",
                                color = Muted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        AudioOutputButton()
                    }

                    TextButton(onClick = { showMoreActions = false }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text("닫기", color = Muted)
                    }
                }
            }

            if (showListeningAudio) ListeningAudioDialog(isCasting) { showListeningAudio = false }
            if (showDrivingMode) DrivingModeDialog(nowTitle, nowArtist, isPlaying, onSkipPrevious, onTogglePlayback, onSkipNext) { showDrivingMode = false }
            if (showSegmentBookmarks && currentTrack != null) {
                TrackSegmentBookmarksDialog(track = currentTrack, currentPositionMs = playPositionMs,
                    onDismiss = { showSegmentBookmarks = false },
                    onSeekToMs = { onSeek(it); showSegmentBookmarks = false })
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
                                Text(layer.label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(layer.hint, color = Muted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text("전체 볼륨", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(66.dp))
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
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onAmbientStop) { Text("모두 끄기", color = palette.tertiary) }
                        TextButton(onClick = { showAmbientMixer = false }) { Text("닫기", color = Muted) }
                    }
                }
            }
            if (showLyrics) {
                LyricsDialog(
                    title = nowTitle,
                    artist = nowArtist,
                    lyrics = lyrics,
                    loading = lyricsLoading,
                    positionMs = playPositionMs,
                    onFetch = onFetchLyrics,
                    onDismiss = { showLyrics = false }
                )
            }
            if (showQueueDialog) {
                PlaybackQueueDialog(
                    entries = queueEntries,
                    currentIndex = queueCurrentIndex,
                    onMove = onReorderQueue,
                    onDismiss = { showQueueDialog = false }
                )
            }
            if (showOledStandby) {
                OledStandbyView(
                    title = nowTitle,
                    artist = nowArtist,
                    isPlaying = isPlaying,
                    isLive = activeStation != null,
                    isCasting = isCasting,
                    onExit = { showOledStandby = false }
                )
            }
        }
    }
}

/** Compact radio tab: station list and recording only. The player lives in the mini player / full screen view. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RadioScreen(
    modifier: Modifier,
    data: AppData,
    activeStation: Station?,
    isPlaying: Boolean,
    isRecording: Boolean,
    recordingFile: java.io.File?,
    notice: String?,
    recentStationId: String?,
    onNoticeShown: () -> Unit,
    onAddStation: () -> Unit,
    onEditStation: (Station) -> Unit,
    onPlayStation: (Station) -> Unit,
    onToggleStationFavorite: (Station) -> Unit,
    onToggleRecording: () -> Unit,
    onExportRecording: () -> Unit
) {
    val palette = LocalThemePalette.current
    val clean = palette.theme == VisualTheme.CLEAN
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var stationSearchQuery by rememberSaveable { mutableStateOf("") }
    var genreFilter by rememberSaveable { mutableStateOf("") }
    var countryFilter by rememberSaveable { mutableStateOf("") }
    val filteredStations = filterStations(data.stations, stationSearchQuery, genreFilter, countryFilter)
        .sortedByDescending { it.isFavorite }
    val recentStation = data.stations.firstOrNull { it.id == recentStationId && it.permissionConfirmed }

    Column(modifier.fillMaxSize().filmGrain().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark(size = 32.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("라디오", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = ThemeDisplayFont)
                Text("인터넷 라디오 · 녹음", color = Muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TapIcon(
                icon = Icons.Filled.Search,
                contentDescription = "방송국 검색",
                onClick = { showSearch = !showSearch; if (!showSearch) stationSearchQuery = "" },
                tint = if (showSearch) palette.accent else Muted,
                iconSize = 20.dp,
                modifier = Modifier.size(40.dp)
            )
            TapIcon(
                icon = Icons.Filled.Add,
                contentDescription = "방송국 추가",
                onClick = onAddStation,
                tint = palette.accent,
                iconSize = 22.dp,
                modifier = Modifier.size(40.dp)
            )
            AudioOutputButton()
        }

        if (showSearch) {
            OutlinedTextField(
                value = stationSearchQuery,
                onValueChange = { stationSearchQuery = it },
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                placeholder = { Text("방송국·초성 (예: ㅅㄹ)", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (stationSearchQuery.isNotBlank()) {
                        IconButton(onClick = { stationSearchQuery = "" }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "검색어 지우기", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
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
        }

        if (data.stations.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassFilterField(value = genreFilter, onValueChange = { genreFilter = it }, placeholder = "장르 필터", modifier = Modifier.weight(1f))
                GlassFilterField(value = countryFilter, onValueChange = { countryFilter = it }, placeholder = "국가 필터", modifier = Modifier.weight(1f))
            }
        }
        if (recentStation != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .glass(shape = RoundedCornerShape(14.dp), tint = palette.accent, tintAlpha = 0.08f, strokeAlpha = 0.22f)
                    .clickable { onPlayStation(recentStation) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (clean) "최근 방송" else "LAST STATION", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    Text(recentStation.name, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(if (clean) "다시 듣기" else "RESUME", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (clean) "내 방송국" else "YOUR STATIONS",
                color = palette.secondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (clean) 0.sp else 1.sp,
                modifier = Modifier.weight(1f)
            )
            val filtering = stationSearchQuery.isNotBlank() || genreFilter.isNotBlank() || countryFilter.isNotBlank()
            Text(
                if (filtering) "${filteredStations.size}/${data.stations.size}" else data.stations.size.toString().padStart(2, '0'),
                color = if (filtering) palette.accent else Muted,
                fontSize = 10.sp,
                fontFamily = ThemeMonoFont
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            contentPadding = PaddingValues(bottom = 6.dp)
        ) {
            if (data.stations.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(18.dp)).padding(16.dp)) {
                        Text("등록된 방송국이 없습니다", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("+ 버튼으로 사용 허가를 확인한 스트림 주소를 추가하세요.", color = Muted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            } else if (filteredStations.isEmpty()) {
                item {
                    Text("검색 결과가 없습니다. 초성은 자음만 입력해 보세요.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 16.dp))
                }
            }
            items(filteredStations, key = { it.id }) { station ->
                val isActive = activeStation?.id == station.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glass(
                            shape = RoundedCornerShape(14.dp),
                            tint = if (isActive) palette.accent else Color.White,
                            tintAlpha = if (isActive) 0.10f else 0.03f,
                            strokeAlpha = if (isActive) 0.26f else 0.12f
                        )
                        .clickable { onPlayStation(station) }
                        .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(
                                Brush.linearGradient(listOf(palette.accent.copy(alpha = 0.30f), palette.secondary.copy(alpha = 0.20f))),
                                RoundedCornerShape(12.dp)
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        StationThumbnail(
                            uri = station.thumbnailUri,
                            modifier = Modifier.fillMaxSize(),
                            fallbackTint = if (isActive && isPlaying) palette.accent else Color.White.copy(alpha = 0.82f)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            station.name,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            when {
                                isActive && isPlaying -> if (clean) "재생 중 · 실시간" else "PLAYING · LIVE"
                                station.permissionConfirmed -> if (clean) "사용 허가 확인됨" else "PERMISSION CONFIRMED"
                                else -> if (clean) "사용 허가 확인 필요" else "CHECK PERMISSION"
                            },
                            color = if (isActive && isPlaying) palette.accent else Muted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TapIcon(
                        icon = if (station.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (station.isFavorite) "방송국 즐겨찾기 해제" else "방송국 즐겨찾기",
                        onClick = { onToggleStationFavorite(station) },
                        tint = if (station.isFavorite) palette.tertiary else Muted,
                        iconSize = 16.dp,
                        modifier = Modifier.size(36.dp)
                    )
                    TapIcon(
                        icon = Icons.Filled.Edit,
                        contentDescription = "방송국 수정",
                        onClick = { onEditStation(station) },
                        tint = Muted,
                        iconSize = 16.dp,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().padding(bottom = 8.dp).glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f).padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Mic, contentDescription = null, tint = palette.accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (clean) "라디오 녹음" else "RECORDING",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        when {
                            isRecording -> if (clean) "녹음 중 · MP3/AAC" else "RECORDING · MP3/AAC"
                            recordingFile != null -> recordingFile.name
                            else -> if (clean) "인터넷 라디오를 MP3/AAC로 녹음" else "ICECAST / SHOUTCAST CAPTURE"
                        },
                        color = Muted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (recordingFile != null) {
                    TextButton(onClick = onExportRecording, enabled = !isRecording) {
                        Text(if (clean) "저장" else "EXPORT", fontSize = 11.sp, maxLines = 1)
                    }
                }
                TapIcon(
                    icon = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                    contentDescription = if (isRecording) "녹음 중지" else "녹음 시작",
                    onClick = { if (activeStation != null) onToggleRecording() },
                    tint = if (isRecording) Color(0xFFFF6581) else if (activeStation != null) palette.accent else Muted.copy(alpha = 0.4f),
                    iconSize = 20.dp,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        notice?.let { message ->
            TextButton(onClick = onNoticeShown, modifier = Modifier.fillMaxWidth()) {
                Text(message, color = palette.accent, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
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
private fun ScheduleScreen(
    modifier: Modifier,
    data: AppData,
    onAddSchedule: (Station) -> Unit,
    onDeleteSchedule: (ScheduledPlay) -> Unit,
    onPickStation: () -> Unit,
    onPickRecurringStation: () -> Unit,
    onDeleteRecurringRecording: (ScheduledRecording) -> Unit
) {
    val palette = LocalThemePalette.current
    val clean = palette.theme == VisualTheme.CLEAN
    val hasStation = data.stations.isNotEmpty()
    val hasRecordableStation = data.stations.any { it.permissionConfirmed }
    Column(modifier.fillMaxSize().filmGrain().padding(horizontal = 18.dp)) {
        Text(if (clean) "자동 재생" else "SCHEDULE", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = if (clean) 0.sp else 1.3.sp, modifier = Modifier.padding(top = 14.dp))
        Text("예약", color = TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold, fontFamily = ThemeDisplayFont)
        Text(
            "정한 시각에 방송을 자동 재생하거나 매주 녹음합니다. 예약마다 즉시 재생 또는 로컬 30초 페이드인을 고를 수 있으며, Android 12 이상은 알람 권한이 필요합니다.",
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPill(onClick = { if (hasStation) onPickStation() }, modifier = Modifier.weight(1f), emphasized = hasStation) {
                Icon(
                    Icons.Filled.Alarm,
                    contentDescription = null,
                    tint = if (hasStation) Color(0xFF06070C) else Muted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("방송 예약", color = if (hasStation) Color(0xFF06070C) else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            GlassPill(onClick = onPickRecurringStation, modifier = Modifier.weight(1f), emphasized = hasRecordableStation) {
                Icon(
                    Icons.Filled.Mic,
                    contentDescription = null,
                    tint = if (hasRecordableStation) Color(0xFF06070C) else Muted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("매주 녹음", color = if (hasRecordableStation) Color(0xFF06070C) else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)
        ) {
            item { SheetSectionLabel("매주 예약 녹음") }
            if (data.stations.isEmpty()) {
                item { ScheduleHintRow("예약할 방송국이 없습니다", "라디오 탭에서 사용 허가를 확인한 방송을 먼저 추가하세요.") }
            } else if (!hasRecordableStation) {
                item { ScheduleHintRow("예약 녹음할 방송국이 없습니다", "사용 허가를 확인한 방송국만 매주 녹음할 수 있어요.") }
            }
            if (data.recurringRecordings.isEmpty()) {
                item { ScheduleHintRow("등록된 반복 녹음이 없습니다", "상단 '매주 녹음'에서 요일·시각·녹음 시간을 한 번에 정할 수 있어요.") }
            } else {
                items(data.recurringRecordings, key = { it.id }) { item ->
                    RecurringRecordingRow(item, onDelete = { onDeleteRecurringRecording(item) })
                }
            }
            item { SheetSectionLabel("예약 재생") }
            if (data.schedules.isEmpty()) {
                item { ScheduleHintRow("등록된 예약이 없습니다", "상단 '방송 예약'으로 원하는 시각에 자동 재생할 수 있어요.") }
            } else {
                items(data.schedules.sortedBy { it.atMillis }, key = { it.id }) { item ->
                    ScheduledPlayRow(item) { onDeleteSchedule(item) }
                }
            }
        }
    }
}

/** 반복 예약 녹음 한 건. 시각·요일·길이를 한 줄 설명으로 보여 주고 삭제만 남긴다. */
@Composable
private fun RecurringRecordingRow(item: ScheduledRecording, onDelete: () -> Unit) {
    val palette = LocalThemePalette.current
    val dayLabels = listOf("일", "월", "화", "수", "목", "금", "토")
    val recording = item.recording
    Row(
        Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(18.dp), tint = palette.accent, tintAlpha = 0.07f, strokeAlpha = 0.20f)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(
                    Brush.linearGradient(listOf(palette.accent.copy(alpha = 0.28f), palette.secondary.copy(alpha = 0.18f))),
                    RoundedCornerShape(11.dp)
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Mic, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                recording.stationName,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "매주 ${recording.daysOfWeek.sorted().joinToString("") { dayLabels[it - 1] }} · " +
                    String.format(Locale.US, "%02d:%02d", recording.startHour, recording.startMinute) +
                    " · ${recording.durationMinutes}분 · MP3" +
                    if (recording.stopAfterCompletion) " · 녹음 후 정지" else "",
                color = Muted,
                fontSize = 10.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Filled.Delete, contentDescription = "반복 녹음 삭제", tint = Muted, modifier = Modifier.size(17.dp))
        }
    }
}

/** 예약 재생 한 건. 반복 녹음 카드와 같은 질감·간격을 쓴다. */
@Composable
private fun ScheduledPlayRow(item: ScheduledPlay, onDelete: () -> Unit) {
    val palette = LocalThemePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(18.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(
                    Brush.linearGradient(listOf(palette.secondary.copy(alpha = 0.24f), palette.accent.copy(alpha = 0.14f))),
                    RoundedCornerShape(11.dp)
                )
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Alarm, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(item.stationName, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.KOREA).format(Date(item.atMillis)),
                color = Muted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Filled.Delete, contentDescription = "예약 삭제", tint = Muted, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun ScheduleHintRow(title: String, body: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.04f, strokeAlpha = 0.12f)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(title, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        Text(body, color = Muted, fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

/**
 * 매주 예약 녹음 설정 시트. 예전에는 요일(시스템 다중 선택)·시각·녹음 시간(시스템 입력) 창을
 * 세 번 거쳐야 했지만, 방송국·요일·시각·길이·슬립을 한 시트에서 정하고 한 번에 저장한다.
 * 저장 동작(RecurringRecordingAlarm.schedule → commit)은 예전과 같다.
 */
@Composable
private fun RecurringRecordingSheet(
    stations: List<Station>,
    onDismiss: () -> Unit,
    onSchedule: (RecurringRecording) -> Unit
) {
    val palette = LocalThemePalette.current
    val context = LocalContext.current
    val dayLabels = listOf("일", "월", "화", "수", "목", "금", "토")
    var stationId by remember(stations) { mutableStateOf(stations.firstOrNull()?.id) }
    var selectedDays by remember {
        mutableStateOf(setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY))
    }
    var startHour by remember { mutableStateOf(7) }
    var startMinute by remember { mutableStateOf(0) }
    var durationMinutes by remember { mutableStateOf(60) }
    var sleepAfter by remember { mutableStateOf(false) }
    val station = stations.firstOrNull { it.id == stationId }
    val canSave = station != null && selectedDays.isNotEmpty()
    GlassSheet(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("매주 예약 녹음", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "정한 요일과 시각에 방송을 MP3로 녹음해 내 음악에 담습니다",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(Icons.Filled.Mic, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
        }

        if (stations.isEmpty()) {
            SheetSectionLabel("방송국")
            Text(
                "사용 허가를 확인한 방송국이 없습니다. 라디오 탭에서 방송을 먼저 추가해 주세요.",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("닫기", color = Muted) }
        } else {
            SheetSectionLabel("방송국 · ${stations.size}")
            Column(Modifier.fillMaxWidth().heightIn(max = 176.dp).verticalScroll(rememberScrollState())) {
                stations.forEach { option ->
                    val selected = option.id == stationId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .glass(
                                shape = RoundedCornerShape(16.dp),
                                tint = if (selected) palette.accent else Color.White,
                                tintAlpha = if (selected) 0.12f else 0.04f,
                                strokeAlpha = if (selected) 0.30f else 0.14f
                            )
                            .clickable { stationId = option.id }
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Radio, contentDescription = null, tint = if (selected) palette.accent else Muted, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            option.name,
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = "선택됨", tint = palette.accent, modifier = Modifier.size(17.dp))
                    }
                }
            }

            SheetSectionLabel("요일")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                dayLabels.forEachIndexed { index, label ->
                    val day = index + 1
                    val selected = day in selectedDays
                    Box(
                        Modifier
                            .weight(1f)
                            .glass(
                                shape = RoundedCornerShape(12.dp),
                                tint = if (selected) palette.accent else Color.White,
                                tintAlpha = if (selected) 0.16f else 0.04f,
                                strokeAlpha = if (selected) 0.34f else 0.12f
                            )
                            .clickable { selectedDays = if (selected) selectedDays - day else selectedDays + day }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (selected) palette.accent else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            SheetSectionLabel("시작 시각")
            Row(
                Modifier
                    .fillMaxWidth()
                    .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                    .clickable {
                        TimePickerDialog(
                            context,
                            { _, hour, minute -> startHour = hour; startMinute = minute },
                            startHour,
                            startMinute,
                            false
                        ).show()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Alarm, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    if (selectedDays.isEmpty()) "요일을 먼저 고르세요"
                    else "매주 " + selectedDays.sorted().joinToString("") { dayLabels[it - 1] },
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    String.format(Locale.US, "%02d:%02d", startHour, startMinute),
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ThemeMonoFont
                )
                Spacer(Modifier.width(8.dp))
                Text("변경", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            SheetSectionLabel("녹음 시간 · ${durationMinutes}분")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(30, 60, 90, 120).forEach { preset ->
                    val selected = durationMinutes == preset
                    Box(
                        Modifier
                            .weight(1f)
                            .glass(
                                shape = RoundedCornerShape(12.dp),
                                tint = if (selected) palette.secondary else Color.White,
                                tintAlpha = if (selected) 0.14f else 0.04f,
                                strokeAlpha = if (selected) 0.30f else 0.12f
                            )
                            .clickable { durationMinutes = preset }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${preset}분",
                            color = if (selected) palette.secondary else Muted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
            Slider(
                value = durationMinutes.toFloat(),
                onValueChange = { durationMinutes = it.roundToInt().coerceIn(1, RecurringRecording.MAX_DURATION_MINUTES) },
                valueRange = 1f..RecurringRecording.MAX_DURATION_MINUTES.toFloat(),
                modifier = Modifier.padding(top = 2.dp),
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                )
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("1분", color = Muted, fontSize = 9.sp)
                Text("6시간 (Android 백그라운드 한도)", color = Muted, fontSize = 9.sp)
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("녹음이 끝나면 재생 정지", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("예약 녹음 뒤 방송을 멈춰 데이터를 아낍니다", color = Muted, fontSize = 10.sp)
                }
                Switch(checked = sleepAfter, onCheckedChange = { sleepAfter = it })
            }

            GlassPill(
                onClick = {
                    val target = station
                    if (target != null && selectedDays.isNotEmpty()) {
                        onSchedule(
                            RecurringRecording(
                                target.id,
                                target.name,
                                selectedDays,
                                startHour,
                                startMinute,
                                durationMinutes,
                                sleepAfter
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                emphasized = canSave
            ) {
                Text(
                    if (canSave) "매주 예약 녹음 저장" else "방송국과 요일을 먼저 고르세요",
                    color = if (canSave) Color(0xFF06070C) else Muted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                "MP3 스트림만 녹음됩니다. Android 15에서는 하루 6시간까지 백그라운드 녹음이 허용됩니다.",
                color = Muted,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("닫기", color = Muted) }
        }
    }
}

@Composable
private fun AudioPipelineDetail(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = SecondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(value, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun AudioPipelineCard(
    snapshot: AudioPipelineSnapshot,
    expanded: Boolean,
    onToggleExpanded: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(20.dp), tint = SecondaryAccent, tintAlpha = 0.09f, strokeAlpha = 0.26f)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggleExpanded),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.FiberManualRecord, contentDescription = null, tint = if (snapshot.hasMedia) SecondaryAccent else Muted, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("오디오 파이프라인", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${snapshot.source} · ${snapshot.format}",
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(if (expanded) "접기" else "자세히", color = SecondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (expanded) {
            Text(snapshot.title, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            AudioPipelineDetail("디코더", snapshot.decoder)
            AudioPipelineDetail("재생 경로", snapshot.transport)
            AudioPipelineDetail("샘플레이트 처리", snapshot.resampling)
            AudioPipelineDetail("출력 장치 후보", snapshot.outputCandidates)
            Text("현재 활성 장치와 실제 PCM 출력 형식은 Android 공개 API에서 확인할 수 없습니다.", color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
            AudioPipelineDetail("시스템 출력", snapshot.systemOutput)
            AudioPipelineDetail("버퍼", snapshot.buffer)
            AudioPipelineDetail("이퀄라이저", snapshot.equalizer)
            Text(snapshot.directOutput, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun SettingsScreen(
    modifier: Modifier,
    data: AppData,
    selectedTheme: VisualTheme,
    onThemeChanged: (VisualTheme) -> Unit,
    batterySaverEnabled: Boolean,
    onBatterySaverChanged: (Boolean) -> Unit,
    onFadeChanged: (Int) -> Unit,
    onCreateMorningAlarm: () -> Unit,
    onDeleteMorningAlarm: (MorningAlarm) -> Unit,
    onRoutePicker: () -> Unit,
    repairTags: Boolean,
    eqSupported: Boolean,
    isRecording: Boolean,
    autoResumeOnAudioRoute: Boolean,
    onRepairTagsChanged: (Boolean) -> Unit,
    onOpenReceipt: () -> Unit,
    onAutoResumeOnAudioRouteChanged: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    var showExitConfirmation by remember { mutableStateOf(false) }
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("저전력 시각 모드", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("배경 글로우·별과 파형 갱신을 줄입니다. 오디오 품질은 바꾸지 않습니다.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                    Switch(checked = batterySaverEnabled, onCheckedChange = onBatterySaverChanged)
                }
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (clean) "전환 페이드" else "FADE TRANSITION",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (data.fadeSeconds == 0) "없음" else "${data.fadeSeconds}초",
                        color = Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ThemeMonoFont
                    )
                }
                ThinSeekBar(
                    fraction = data.fadeSeconds.coerceIn(0, 12) / 12f,
                    enabled = true,
                    accentStart = Accent,
                    accentEnd = SecondaryAccent,
                    onScrub = { value -> onFadeChanged(((value * 12f) + 0.5f).toInt().coerceIn(0, 12)) },
                    trackHeight = 3.dp,
                    thumbRadius = 5.dp
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("0초", color = Muted, fontSize = 9.sp)
                    Text("12초", color = Muted, fontSize = 9.sp)
                }
                Text("로컬·Bluetooth·유선 출력의 일반 순차 재생에서 자동으로 두 곡을 겹칩니다. Cast, 셔플 또는 반복 중에는 일반 전환을 사용합니다. 수동 전환은 차례로 페이드합니다.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "기상 알람",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (data.morningAlarms.isNotEmpty()) {
                        Text("${data.morningAlarms.size}개", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text("권리 확인된 HTTP(S) 라디오 또는 곡이 있는 플레이리스트를 지정합니다. Cast는 HTTP(S)만 재생하며 페이드인이 적용되지 않을 수 있습니다. FTP는 지원하지 않습니다.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                GlassPill(onClick = onCreateMorningAlarm, modifier = Modifier.fillMaxWidth(), emphasized = true) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF06070C), modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("기상 알람 추가", color = Color(0xFF06070C), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (data.morningAlarms.isEmpty()) {
                    Text("등록된 기상 알람이 없습니다.", color = Muted, fontSize = 11.sp)
                }
                data.morningAlarms.sortedBy { it.atMillis }.forEach { alarm ->
                    Row(
                        Modifier.fillMaxWidth()
                            .glass(shape = RoundedCornerShape(16.dp), tint = Accent, tintAlpha = 0.055f, strokeAlpha = 0.16f)
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, LocalLocale.current.platformLocale).format(Date(alarm.atMillis)),
                                color = Accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = ThemeMonoFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (alarm.enabled) "${alarm.sourceName} · 페이드 ${alarm.fadeInSeconds}초" else "${alarm.sourceName} · 예약 실패: 삭제 후 다시 추가",
                                color = Muted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { onDeleteMorningAlarm(alarm) }) { Text("삭제", color = Muted) }
                    }
                }
                Divider(color = if (clean) Color.White.copy(alpha = 0.1f) else OutlineColor)
                Text(if (clean) "오디오 출력" else "AUDIO OUTPUT", color = TextPrimary, fontWeight = FontWeight.Bold)
                Text("Bluetooth·USB·Cast 출력은 Android 시스템 미디어 라우팅을 따릅니다.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AudioOutputButton()
                    Spacer(Modifier.width(10.dp))
                    Text("출력 장치 선택", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = onRoutePicker) { Text("도움말", maxLines = 1) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("이어폰 연결 시 재생 재개", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("연결 해제 시 일시정지 · 기본 꺼짐", color = Muted, fontSize = 11.sp)
                    }
                    Switch(checked = autoResumeOnAudioRoute, onCheckedChange = onAutoResumeOnAudioRouteChanged)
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
                        Text("기기에 기록 저장 · 기간 설정 · PNG 저장/공유", color = Muted, fontSize = 11.sp)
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
                    GlassPill(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                        Text("내보내기", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    GlassPill(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                        Text("불러오기", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
                Text("앱 종료", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    "앱을 닫으면서 재생·자연음·취침 타이머를 중지합니다. 예약 재생 설정은 유지됩니다.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                GlassPill(onClick = { showExitConfirmation = true }, modifier = Modifier.fillMaxWidth(), emphasized = true) {
                    Text("디따울림 종료", color = Color(0xFF06070C), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    if (showExitConfirmation) {
        AlertDialog(
            onDismissRequest = { showExitConfirmation = false },
            containerColor = GlassDialogBase,
            shape = GlassDialogShape,
            modifier = glassDialogModifier(),
            title = { Text("앱을 종료할까요?", color = TextPrimary) },
            text = {
                Text(
                    "재생과 자연음이 중지되고 앱이 닫힙니다.${if (isRecording) " 녹음 중이면 미저장 파일을 먼저 내보내지 않을 경우 보관할 수 없습니다." else ""} 예약 재생 설정은 유지됩니다.",
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirmation = false
                    onExitApp()
                }) { Text("종료", color = Color(0xFFFF8A80)) }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmation = false }) { Text("취소", color = Muted) }
            }
        )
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
private fun AddStationDialog(onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var thumbnailUri by remember { mutableStateOf("") }
    var permission by remember { mutableStateOf(false) }
    val validUrl = url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)
    val validThumbnail = isSafeStationThumbnailReference(thumbnailUri)
    val canSave = name.isNotBlank() && validUrl && permission && validThumbnail
    GlassSheet(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("방송국 등록", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("장르·국가로 목록에서 바로 걸러 볼 수 있습니다", color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Icon(Icons.Filled.Radio, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
        }

        SheetSectionLabel("스트림")
        GlassField(value = name, onValueChange = { name = it }, label = "방송국 이름")
        Spacer(Modifier.height(8.dp))
        GlassField(
            value = url,
            onValueChange = { url = it },
            label = "스트림 URL",
            placeholder = "https://… 또는 http://…",
            supporting = if (url.isBlank() || validUrl) null else "http:// 또는 https:// 주소만 등록할 수 있습니다.",
            isError = url.isNotBlank() && !validUrl
        )

        SheetSectionLabel("분류 · 썸네일")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassField(value = genre, onValueChange = { genre = it }, label = "장르", placeholder = "예: 재즈", modifier = Modifier.weight(1f))
            GlassField(value = country, onValueChange = { country = it }, label = "국가", placeholder = "예: 대한민국", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        GlassField(
            value = thumbnailUri,
            onValueChange = { thumbnailUri = it },
            label = "썸네일 HTTPS 주소 (선택)",
            supporting = "안전한 HTTPS 이미지 주소만 허용합니다.",
            isError = !validThumbnail
        )

        SheetSectionLabel("재생 권한")
        GlassCheckRow(
            checked = permission,
            onCheckedChange = { permission = it },
            title = "이 스트림을 앱에서 사용할 권한을 확인했습니다.",
            description = "방송 콘텐츠의 앱 내 재생 권한을 직접 확인한 URL만 등록하세요."
        )

        GlassPill(
            onClick = { onSave(name.trim(), url.trim(), genre.trim(), country.trim(), thumbnailUri.trim()) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            emphasized = canSave,
            enabled = canSave
        ) {
            Text(
                if (canSave) "방송국 등록" else "이름·주소·권한을 확인하세요",
                color = if (canSave) Color(0xFF06070C) else Muted,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("취소", color = Muted) }
    }
}

@Composable
private fun NewPlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    GlassSheet(onDismiss = onDismiss) {
        Text("플레이리스트 만들기", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("담은 곡은 보관함과 예약 재생에서 함께 보입니다", color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
        SheetSectionLabel("이름")
        GlassField(
            value = name,
            onValueChange = { name = it },
            label = "플레이리스트 이름",
            modifier = Modifier.fillMaxWidth()
        )
        GlassPill(
            onClick = { onCreate(name.trim()) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            emphasized = name.isNotBlank(),
            enabled = name.isNotBlank()
        ) {
            Text(
                if (name.isNotBlank()) "만들기" else "이름을 입력하세요",
                color = if (name.isNotBlank()) Color(0xFF06070C) else Muted,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("취소", color = Muted) }
    }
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
    persistReadPermission(context, uri)
    val displayName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.takeIf(String::isNotBlank)
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
        ?: "오디오 파일"
    val retriever = MediaMetadataRetriever()
    val (title, artist, album) = try {
        runCatching { retriever.setDataSource(context, uri) }
        Triple(
            runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) }.getOrNull()?.takeIf(String::isNotBlank) ?: displayName.substringBeforeLast('.'),
            runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) }.getOrNull()?.takeIf(String::isNotBlank) ?: "알 수 없는 아티스트",
            runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) }.getOrNull().orEmpty()
        )
    } finally {
        runCatching { retriever.release() }
    }
    val flacInfo = readFlacStreamInfo(context, uri)
    val reportedType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        ?.takeIf { it.startsWith("audio/", ignoreCase = true) }
    val track = LocalTrack(
        uri = uri.toString(),
        title = title,
        artist = artist,
        album = album,
        sampleRateHz = flacInfo?.sampleRateHz,
        bitsPerSample = flacInfo?.bitsPerSample,
        mimeType = preferredAudioMimeType(reportedType, displayName),
        fileName = displayName
    )
    return repairTrackTags(track, koreanTagRepairEnabled(context))
}

private fun readArtwork(context: Context, uri: Uri): ByteArray? = ArtworkLoader.load(context, uri)


@Composable
private fun EditStationDialog(station: Station, onDismiss: () -> Unit, onSave: (String, String, Boolean, String, String, String) -> Unit) {
    var name by remember(station.id) { mutableStateOf(station.name) }
    var url by remember(station.id) { mutableStateOf(station.url) }
    var permission by remember(station.id) { mutableStateOf(station.permissionConfirmed) }
    var genre by remember(station.id) { mutableStateOf(station.genre) }
    var country by remember(station.id) { mutableStateOf(station.country) }
    var thumbnailUri by remember(station.id) { mutableStateOf(station.thumbnailUri) }
    val validUrl = url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)
    val validThumbnail = isSafeStationThumbnailReference(thumbnailUri)
    val canSave = name.isNotBlank() && validUrl && permission && validThumbnail
    GlassSheet(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("방송국 수정", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("이름·주소·분류·썸네일을 한 화면에서 바꿉니다", color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
            }
            StationThumbnail(
                uri = if (validThumbnail) thumbnailUri else "",
                modifier = Modifier
                    .size(38.dp)
                    .glass(shape = RoundedCornerShape(12.dp), tintAlpha = 0.06f, strokeAlpha = 0.18f)
                    .padding(7.dp),
                fallbackTint = Accent
            )
        }

        SheetSectionLabel("스트림")
        GlassField(value = name, onValueChange = { name = it }, label = "방송국 이름")
        Spacer(Modifier.height(8.dp))
        GlassField(
            value = url,
            onValueChange = { value ->
                url = value
                permission = value.trim() == station.url && station.permissionConfirmed
            },
            label = "스트림 URL",
            supporting = if (url.trim() != station.url) "URL 변경 시 새 스트림의 앱 사용 권한을 다시 확인해야 합니다." else null,
            isError = url.isNotBlank() && !validUrl
        )

        SheetSectionLabel("분류 · 썸네일")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassField(value = genre, onValueChange = { genre = it }, label = "장르", placeholder = "예: 재즈", modifier = Modifier.weight(1f))
            GlassField(value = country, onValueChange = { country = it }, label = "국가", placeholder = "예: 대한민국", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        GlassField(
            value = thumbnailUri,
            onValueChange = { thumbnailUri = it },
            label = "썸네일 HTTPS 주소 (선택)",
            supporting = "안전한 HTTPS 이미지 주소만 허용합니다.",
            isError = !validThumbnail
        )

        SheetSectionLabel("재생 권한")
        GlassCheckRow(
            checked = permission,
            onCheckedChange = { permission = it },
            title = "현재 URL을 앱에서 사용할 권한을 확인했습니다.",
            description = "주소를 바꾸면 권한 확인도 다시 필요합니다."
        )

        GlassPill(
            onClick = { onSave(name.trim(), url.trim(), permission, genre.trim(), country.trim(), thumbnailUri.trim()) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            emphasized = canSave,
            enabled = canSave
        ) {
            Text(
                if (canSave) "저장" else "이름·주소·권한을 확인하세요",
                color = if (canSave) Color(0xFF06070C) else Muted,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("취소", color = Muted) }
    }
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
