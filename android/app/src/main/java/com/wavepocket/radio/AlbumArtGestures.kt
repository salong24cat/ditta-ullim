package com.wavepocket.radio

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal sealed class AlbumArtSwipe {
    data object Previous : AlbumArtSwipe()
    data object Next : AlbumArtSwipe()
    data class Volume(val delta: Float) : AlbumArtSwipe()
}

internal fun classifyAlbumArtSwipe(dx: Float, dy: Float, threshold: Float, height: Float): AlbumArtSwipe? {
    if (threshold <= 0f || height <= 0f || maxOf(abs(dx), abs(dy)) < threshold) return null
    return if (abs(dx) > abs(dy)) {
        if (dx > 0f) AlbumArtSwipe.Previous else AlbumArtSwipe.Next
    } else {
        AlbumArtSwipe.Volume((-dy / height).coerceIn(-1f, 1f))
    }
}

/** Volume changes on release; single tap retains existing artwork-mode behavior. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.albumArtGestures(
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onVolumeDelta: (Float) -> Unit
): Modifier = composed {
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    val volume by rememberUpdatedState(onVolumeDelta)
    pointerInput(Unit) {
        var dx = 0f
        var dy = 0f
        detectDragGestures(
            onDragStart = { dx = 0f; dy = 0f },
            onDragCancel = { dx = 0f; dy = 0f },
            onDragEnd = {
                when (val swipe = classifyAlbumArtSwipe(dx, dy, 48.dp.toPx(), size.height.toFloat())) {
                    AlbumArtSwipe.Previous -> previous()
                    AlbumArtSwipe.Next -> next()
                    is AlbumArtSwipe.Volume -> volume(swipe.delta)
                    null -> Unit
                }
            },
            onDrag = { change, amount ->
                dx += amount.x
                dy += amount.y
                change.consume()
            }
        )
    }.combinedClickable(onClick = { tap() }, onDoubleClick = { doubleTap() })
}
