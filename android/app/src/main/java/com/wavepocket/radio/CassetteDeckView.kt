package com.wavepocket.radio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun CassetteDeckView(
    isPlaying: Boolean,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            rotation.animateTo(rotation.value + 360f, tween(2_200, easing = LinearEasing))
            rotation.snapTo(0f)
        }
    }

    Box(
        modifier.clip(RoundedCornerShape(23.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFD7D2C6), Color(0xFF8D8A84), Color(0xFF3E424C))))
            .border(1.dp, Color.White.copy(alpha = 0.48f), RoundedCornerShape(23.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize().padding(12.dp)) {
            val w = size.width
            val h = size.height
            val shell = Color(0xFFAAA69D)
            drawRoundRect(shell, topLeft = Offset(w * 0.04f, h * 0.04f), size = Size(w * 0.92f, h * 0.92f), cornerRadius = CornerRadius(w * 0.07f))
            drawRoundRect(Color(0xFF252A33), topLeft = Offset(w * 0.10f, h * 0.16f), size = Size(w * 0.80f, h * 0.62f), cornerRadius = CornerRadius(w * 0.045f))
            drawRoundRect(Color(0xFF11151B), topLeft = Offset(w * 0.17f, h * 0.28f), size = Size(w * 0.66f, h * 0.40f), cornerRadius = CornerRadius(w * 0.035f))
            drawRoundRect(accent.copy(alpha = 0.72f), topLeft = Offset(w * 0.24f, h * 0.32f), size = Size(w * 0.52f, h * 0.06f), cornerRadius = CornerRadius(w * 0.02f))

            val reelY = h * 0.52f
            val reelRadius = w * 0.13f
            val centers = listOf(Offset(w * 0.34f, reelY), Offset(w * 0.66f, reelY))
            centers.forEachIndexed { index, center ->
                drawCircle(Color(0xFF101318), reelRadius * 1.14f, center)
                drawCircle(Color(0xFFBCC0C3), reelRadius * 0.88f, center, style = Stroke(width = w * 0.012f))
                drawCircle(Color(0xFF777E85), reelRadius * 0.67f, center, style = Stroke(width = w * 0.018f))
                rotate(if (index == 0) rotation.value else -rotation.value * 0.82f, center) {
                    repeat(6) { spoke ->
                        val angle = spoke * 60f
                        rotate(angle, center) {
                            drawRoundRect(
                                color = Color(0xFFD9DADD),
                                topLeft = Offset(center.x - w * 0.012f, center.y - reelRadius * 0.67f),
                                size = Size(w * 0.024f, reelRadius * 0.54f),
                                cornerRadius = CornerRadius(w * 0.012f)
                            )
                        }
                    }
                    drawCircle(Color(0xFF373B43), reelRadius * 0.20f, center)
                }
            }
            drawRoundRect(
                color = Color(0xFF15191F),
                topLeft = Offset(w * 0.26f, h * 0.72f),
                size = Size(w * 0.48f, h * 0.07f),
                cornerRadius = CornerRadius(w * 0.025f)
            )
            centers.forEach { center -> drawCircle(Color(0xFFCAC6BC), w * 0.018f, Offset(center.x, h * 0.76f)) }
            val screwCenters = listOf(Offset(w * 0.12f, h * 0.11f), Offset(w * 0.88f, h * 0.11f), Offset(w * 0.12f, h * 0.89f), Offset(w * 0.88f, h * 0.89f))
            screwCenters.forEach { point ->
                drawCircle(Color(0xFF4B5059), w * 0.018f, point)
                drawLine(Color.White.copy(alpha = 0.40f), Offset(point.x - w * 0.009f, point.y), Offset(point.x + w * 0.009f, point.y), w * 0.005f)
            }
            drawRoundRect(Color.White.copy(alpha = 0.20f), topLeft = Offset(w * 0.04f, h * 0.04f), size = Size(w * 0.92f, h * 0.92f), cornerRadius = CornerRadius(w * 0.07f), style = Stroke(width = w * 0.008f))
        }
        Text(
            "SIDE A  ·  DITTA MIX",
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
            color = Color(0xFF151923),
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.1.sp
        )
        Text(
            if (isPlaying) "PLAYING" else "PAUSED",
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 15.dp),
            color = secondary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp
        )
    }
}
