package com.wavepocket.radio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

internal data class StandbyOffset(val xDp: Int, val yDp: Int)

/** Four subtle positions keep static clock glyphs from remaining in one place. */
internal fun standbyOffset(step: Int): StandbyOffset = when (Math.floorMod(step, 4)) {
    0 -> StandbyOffset(-7, -5)
    1 -> StandbyOffset(7, -5)
    2 -> StandbyOffset(7, 5)
    else -> StandbyOffset(-7, 5)
}

@Composable
internal fun OledStandbyView(
    title: String,
    artist: String,
    isPlaying: Boolean,
    isLive: Boolean,
    isCasting: Boolean,
    onExit: () -> Unit
) {
    val view = LocalView.current
    DisposableEffect(view) {
        val wasKeepingScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = wasKeepingScreenOn }
    }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var offsetStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
            offsetStep = (offsetStep + 1) % 4
        }
    }
    BackHandler(onBack = onExit)
    val config = LocalConfiguration.current
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    // 좁은 화면·가로 화면에서도 잘리지 않도록 화면 폭·높이에 맞춰 시계 크기를 줄입니다.
    val clockSp = minOf(config.screenWidthDp * 0.165f, config.screenHeightDp * 0.17f).coerceIn(34f, 72f) / fontScale
    val clockSize = clockSp.sp
    val offset = standbyOffset(offsetStep)
    val x by animateDpAsState(offset.xDp.dp, animationSpec = tween(1_400, easing = FastOutSlowInEasing), label = "standby-x")
    val y by animateDpAsState(offset.yDp.dp, animationSpec = tween(1_400, easing = FastOutSlowInEasing), label = "standby-y")
    val timeText = remember(nowMillis) { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(nowMillis)) }
    val dateText = remember(nowMillis) { DateFormat.getDateInstance(DateFormat.FULL).format(Date(nowMillis)) }
    val stateText = buildList {
        if (isLive) add("LIVE")
        if (isCasting) add("CAST")
        add(if (isPlaying) "재생 중" else "일시정지")
    }.joinToString(" · ")

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "대기 화면 종료",
                role = Role.Button,
                onClick = onExit
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp)
                .padding(top = 16.dp, bottom = 86.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier.offset(x, y),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    timeText,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = clockSize,
                    lineHeight = (clockSp * 1.12f).sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    dateText,
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(40.dp))
                Text(
                    title.ifBlank { "재생 중인 음악 없음" },
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 19.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (artist.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        artist,
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    stateText,
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 10.5.sp,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "화면을 탭하거나 뒤로 가기로 종료",
                color = Color.White.copy(alpha = 0.46f),
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "대기 화면 종료",
                color = Color.White.copy(alpha = 0.84f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(min = 132.dp)
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.06f))
                    .clickable(role = Role.Button, onClick = onExit)
                    .padding(horizontal = 20.dp, vertical = 13.dp)
            )
        }
    }
}
