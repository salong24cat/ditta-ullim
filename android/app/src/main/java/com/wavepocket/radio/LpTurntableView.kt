package com.wavepocket.radio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun mix(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction

/**
 * Turntable view for the "LP mode" of the player screen: a translucent glass record with
 * grooves, a rotating label and a tonearm that lowers onto the disc while music plays.
 */
@Composable
internal fun LpTurntableView(
    artwork: ImageBitmap?,
    isPlaying: Boolean,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            rotation.animateTo(
                targetValue = rotation.value + 360f,
                animationSpec = tween(durationMillis = 3200, easing = LinearEasing)
            )
            rotation.snapTo(0f)
        }
    }
    val armProgress by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 720),
        label = "tonearm-drop"
    )

    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
                .graphicsLayer { rotationZ = rotation.value },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF20222E), Color(0xFF101219), Color(0xFF07080D)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius * 0.99f,
                    center = center
                )
                var groove = 0
                while (groove < 26) {
                    val ratio = 0.38f + groove * 0.0235f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.055f),
                        radius = radius * ratio,
                        center = center,
                        style = Stroke(width = 0.7.dp.toPx())
                    )
                    groove += 1
                }
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    ),
                    startAngle = 200f,
                    sweepAngle = 52f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius * 0.84f, center.y - radius * 0.84f),
                    size = Size(radius * 1.68f, radius * 1.68f),
                    style = Stroke(width = radius * 0.13f)
                )
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                        start = Offset(size.width, 0f),
                        end = Offset(0f, size.height)
                    ),
                    startAngle = 18f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius * 0.9f, center.y - radius * 0.9f),
                    size = Size(radius * 1.8f, radius * 1.8f),
                    style = Stroke(width = radius * 0.055f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.20f),
                    radius = radius * 0.99f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
            if (artwork != null) {
                Image(
                    bitmap = artwork,
                    contentDescription = "레코드 라벨",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(0.34f).clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.34f)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.55f), secondary.copy(alpha = 0.32f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "디따울림",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val centre = Offset(size.width / 2f, size.height / 2f)
                drawCircle(Color(0xFF0B0D13), size.minDimension * 0.014f, centre)
                drawCircle(
                    Color.White.copy(alpha = 0.30f),
                    size.minDimension * 0.014f,
                    centre,
                    style = Stroke(width = 1f)
                )
            }
        }

        Canvas(Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.855f, size.height * 0.135f)
            val restPoint = Offset(size.width * 0.945f, size.height * 0.055f)
            val playPoint = Offset(size.width * 0.655f, size.height * 0.585f)
            val head = Offset(
                mix(restPoint.x, playPoint.x, armProgress),
                mix(restPoint.y, playPoint.y, armProgress)
            )
            drawCircle(Color(0xFF232735), size.minDimension * 0.058f, pivot)
            drawCircle(
                Color.White.copy(alpha = 0.18f),
                size.minDimension * 0.058f,
                pivot,
                style = Stroke(width = 1.dp.toPx())
            )
            drawLine(
                color = Color(0xFFD9DEE8).copy(alpha = 0.86f),
                start = pivot,
                end = head,
                strokeWidth = size.minDimension * 0.021f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.30f),
                start = pivot,
                end = head,
                strokeWidth = size.minDimension * 0.006f,
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = Color(0xFF2C3140),
                topLeft = Offset(head.x - size.minDimension * 0.036f, head.y - size.minDimension * 0.020f),
                size = Size(size.minDimension * 0.072f, size.minDimension * 0.046f),
                cornerRadius = CornerRadius(size.minDimension * 0.012f)
            )
            drawLine(
                color = accent.copy(alpha = 0.75f),
                start = Offset(head.x, head.y + size.minDimension * 0.020f),
                end = Offset(head.x, head.y + size.minDimension * 0.046f),
                strokeWidth = size.minDimension * 0.007f,
                cap = StrokeCap.Round
            )
        }
    }
}
