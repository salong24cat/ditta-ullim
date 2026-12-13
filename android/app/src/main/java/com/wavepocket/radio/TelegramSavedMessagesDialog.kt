package com.wavepocket.radio

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TelegramSavedMessagesDialog(
    client: TelegramSavedMessagesClient,
    onImport: (LocalTrack) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val state by client.state.collectAsState()
    val scope = rememberCoroutineScope()
    var apiId by remember { mutableStateOf("") }
    var apiHash by remember { mutableStateOf("") }
    var authValue by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var localMessage by remember { mutableStateOf<String?>(null) }
    var importingMessageId by remember { mutableStateOf<Long?>(null) }
    var batchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var batchProgress by remember { mutableStateOf(0) }
    var batchTotal by remember { mutableStateOf(0) }
    var batchResults by remember { mutableStateOf<List<String>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val accent = Accent
    val danger = Color(0xFFFF8A96)
    val locked = batchJob != null || importingMessageId != null

    LaunchedEffect(client) { client.start() }

    GlassSheet(onDismiss = { if (!locked) onDismiss() }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Telegram Saved Messages", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "내 Saved Messages에 저장된 오디오만 읽어 디따울림에 가져옵니다",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(Icons.Filled.Send, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
        }

        SheetSectionLabel("연결 상태")
        Row(
            Modifier
                .fillMaxWidth()
                .glass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(if (state.isLoading) Muted else accent, RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.width(9.dp))
            Text(state.status, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        if (state.isLoading) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(3.dp)
                    .background(accent.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
            )
        }
        state.error?.let { Text(it, color = danger, fontSize = 11.5.sp, lineHeight = 16.sp) }
        localError?.let { Text(it, color = danger, fontSize = 11.5.sp, lineHeight = 16.sp) }
        localMessage?.takeIf { it.isNotBlank() }?.let { Text(it, color = accent, fontSize = 11.5.sp, lineHeight = 16.sp) }

        when (state.step) {
            TelegramAuthStep.API_CREDENTIALS -> {
                SheetSectionLabel("Telegram API")
                Text("Telegram API ID와 API Hash를 입력해 주세요. 앱 안에서 암호화해 저장합니다.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                GlassField(
                    value = apiId,
                    onValueChange = { apiId = it.filter(Char::isDigit); localError = null },
                    label = "API ID",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Spacer(Modifier.height(8.dp))
                GlassField(
                    value = apiHash,
                    onValueChange = { apiHash = it.trim(); localError = null },
                    label = "API Hash",
                    secret = true
                )
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPill(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://my.telegram.org/apps")))
                            }.onFailure { localError = "발급 페이지를 열지 못했습니다." }
                        },
                        enabled = !state.isLoading
                    ) {
                        Text("발급 페이지", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    GlassPill(
                        onClick = {
                            val id = apiId.toIntOrNull()
                            if (id == null || apiHash.isBlank()) localError = "API ID와 API Hash를 모두 입력해 주세요."
                            else {
                                localError = null
                                client.start(id, apiHash)
                                apiHash = ""
                            }
                        },
                        modifier = Modifier.weight(1f),
                        emphasized = !state.isLoading,
                        enabled = !state.isLoading
                    ) {
                        Text("Telegram 연결", color = if (!state.isLoading) Color(0xFF06070C) else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            TelegramAuthStep.PHONE -> {
                SheetSectionLabel("전화번호")
                GlassField(
                    value = authValue,
                    onValueChange = { authValue = it; localError = null },
                    label = "전화번호(국가번호 포함)",
                    placeholder = "+82…",
                    keyboardType = KeyboardType.Phone
                )
                GlassPill(
                    onClick = { client.submitPhone(authValue); authValue = "" },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    emphasized = authValue.isNotBlank() && !state.isLoading,
                    enabled = authValue.isNotBlank() && !state.isLoading
                ) {
                    Text("인증 코드 요청", color = if (authValue.isNotBlank() && !state.isLoading) Color(0xFF06070C) else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            TelegramAuthStep.EMAIL -> {
                SheetSectionLabel("이메일")
                GlassField(
                    value = authValue,
                    onValueChange = { authValue = it; localError = null },
                    label = "Telegram 계정 이메일",
                    keyboardType = KeyboardType.Email
                )
                GlassPill(
                    onClick = { client.submitEmail(authValue); authValue = "" },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    emphasized = authValue.isNotBlank() && !state.isLoading,
                    enabled = authValue.isNotBlank() && !state.isLoading
                ) {
                    Text("이메일 확인", color = if (authValue.isNotBlank() && !state.isLoading) Color(0xFF06070C) else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            TelegramAuthStep.CODE -> {
                SheetSectionLabel("인증 코드")
                GlassField(
                    value = authValue,
                    onValueChange = { authValue = it; localError = null },
                    label = "Telegram 인증 코드",
                    keyboardType = KeyboardType.Number
                )
                GlassPill(
                    onClick = { client.submitCode(authValue); authValue = "" },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    emphasized = authValue.isNotBlank() && !state.isLoading,
                    enabled = authValue.isNotBlank() && !state.isLoading
                ) {
                    Text("코드 확인", color = if (authValue.isNotBlank() && !state.isLoading) Color(0xFF06070C) else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            TelegramAuthStep.EMAIL_CODE -> {
                SheetSectionLabel("이메일 코드")
                GlassField(
                    value = authValue,
                    onValueChange = { authValue = it; localError = null },
                    label = "이메일 인증 코드",
                    keyboardType = KeyboardType.Number
                )
                GlassPill(
                    onClick = { client.submitEmailCode(authValue); authValue = "" },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    emphasized = authValue.isNotBlank() && !state.isLoading,
                    enabled = authValue.isNotBlank() && !state.isLoading
                ) {
                    Text("이메일 코드 확인", color = if (authValue.isNotBlank() && !state.isLoading) Color(0xFF06070C) else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            TelegramAuthStep.PASSWORD -> {
                SheetSectionLabel("2단계 인증")
                if (state.passwordHint.isNotBlank()) Text(state.passwordHint, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                GlassField(
                    value = authValue,
                    onValueChange = { authValue = it; localError = null },
                    label = "2단계 인증 비밀번호",
                    secret = true
                )
                GlassPill(
                    onClick = { client.submitPassword(authValue); authValue = "" },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    emphasized = authValue.isNotBlank() && !state.isLoading,
                    enabled = authValue.isNotBlank() && !state.isLoading
                ) {
                    Text("비밀번호 확인", color = if (authValue.isNotBlank() && !state.isLoading) Color(0xFF06070C) else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            TelegramAuthStep.UNSUPPORTED -> Text("새 Telegram 계정은 만들지 않습니다. 기존 계정으로 다시 진행해 주세요.", color = Muted, fontSize = 11.5.sp, lineHeight = 17.sp)
            TelegramAuthStep.NONE -> {
                if (state.items.isEmpty() && !state.isLoading) {
                    Text("오디오가 없으면 Saved Messages에 음악 파일을 저장한 뒤 새로고침하세요.", color = Muted, fontSize = 11.5.sp, lineHeight = 17.sp)
                }
                if (state.items.isNotEmpty()) {
                    SheetSectionLabel("가져올 오디오")
                    GlassField(value = query, onValueChange = { query = it }, label = "제목·아티스트·파일명 검색", modifier = Modifier.fillMaxWidth())
                    val visibleItems = state.items.filter { item ->
                        query.isBlank() || listOf(item.title, item.performer, item.fileName).any { it.contains(query.trim(), ignoreCase = true) }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${selectedIds.size}개 선택", color = TextPrimary, modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        TextButton(enabled = batchJob == null && importingMessageId == null, onClick = { selectedIds = if (visibleItems.isNotEmpty() && visibleItems.all { it.messageId in selectedIds }) selectedIds - visibleItems.map(TelegramAudioItem::messageId).toSet() else selectedIds + visibleItems.map(TelegramAudioItem::messageId) }) {
                            Text("표시 항목 전체 선택", color = if (batchJob == null && importingMessageId == null) Accent else Muted, fontSize = 11.sp)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill(
                            onClick = {
                                val batchItems = state.items.filter { it.messageId in selectedIds }
                                if (batchItems.isNotEmpty()) {
                                    selectedIds = emptySet()
                                    batchProgress = 0
                                    batchTotal = batchItems.size
                                    batchResults = emptyList()
                                    localError = null
                                    localMessage = ""
                                    batchJob = scope.launch {
                                        val outcomes = mutableListOf<String>()
                                        batchItems.forEachIndexed { index, item ->
                                            try {
                                                val audioFile = client.downloadAudio(item, File(context.filesDir, "telegram-imports"))
                                                val track = withContext(Dispatchers.IO) {
                                                    readTrackMetadata(context, Uri.fromFile(audioFile)).copy(mimeType = item.mimeType.takeIf(String::isNotBlank))
                                                }
                                                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                                onImport(track)
                                                outcomes += "✓ ${track.title}"
                                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                throw cancelled
                                            } catch (error: Exception) {
                                                outcomes += "✗ ${item.title}: ${error.localizedMessage ?: "가져오기 실패"}"
                                            }
                                            batchProgress = index + 1
                                            batchResults = outcomes.toList()
                                        }
                                        val succeeded = outcomes.count { it.startsWith("✓") }
                                        localMessage = "일괄 가져오기 완료: $succeeded/${batchItems.size}개 성공"
                                        batchJob = null
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            emphasized = selectedIds.isNotEmpty() && batchJob == null && importingMessageId == null,
                            enabled = selectedIds.isNotEmpty() && batchJob == null && importingMessageId == null
                        ) {
                            Text(
                                "선택 항목 가져오기",
                                color = if (selectedIds.isNotEmpty() && batchJob == null && importingMessageId == null) Color(0xFF06070C) else Muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        if (batchJob != null) {
                            TextButton(onClick = { batchJob?.cancel(); batchJob = null; localMessage = "취소됨 ($batchProgress/$batchTotal 처리, 완료 항목은 보관함에 유지됨)" }) {
                                Text("취소", color = danger, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (batchJob != null) {
                        val fraction = if (batchTotal == 0) 0f else batchProgress.toFloat() / batchTotal.toFloat()
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                        .height(3.dp)
                                        .background(accent, RoundedCornerShape(2.dp))
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("$batchProgress/$batchTotal", color = accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Text("이 화면이 열려 있는 동안 처리 중: $batchProgress/$batchTotal (백그라운드 지속 작업 아님)", color = Muted, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    batchResults.takeLast(8).forEach {
                        Text(it, fontSize = 10.5.sp, lineHeight = 15.sp, color = if (it.startsWith("✓")) accent else danger)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp).padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(visibleItems, key = TelegramAudioItem::messageId) { item ->
                            val checked = item.messageId in selectedIds
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .glass(
                                        shape = RoundedCornerShape(15.dp),
                                        tint = if (checked) accent else Color.White,
                                        tintAlpha = if (checked) 0.10f else 0.04f,
                                        strokeAlpha = if (checked) 0.28f else 0.13f
                                    )
                                    .clickable(enabled = batchJob == null && importingMessageId == null) {
                                        selectedIds = if (checked) selectedIds - item.messageId else selectedIds + item.messageId
                                    }
                                    .padding(start = 11.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(19.dp)
                                        .background(if (checked) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f), RoundedCornerShape(6.dp))
                                        .border(
                                            1.dp,
                                            if (checked) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.18f),
                                            RoundedCornerShape(6.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (checked) Icon(Icons.Filled.Check, contentDescription = "선택됨", tint = accent, modifier = Modifier.size(13.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOf(item.performer, item.fileName).filter(String::isNotBlank).distinct().joinToString(" · "),
                                        color = Muted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        DateFormat.getDateInstance(DateFormat.SHORT, Locale.KOREA).format(Date(item.dateSeconds * 1000L)),
                                        color = Muted,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                GlassPill(
                                    onClick = {
                                        localError = null
                                        localMessage = null
                                        importingMessageId = item.messageId
                                        scope.launch {
                                            try {
                                                val audioFile = client.downloadAudio(item, File(context.filesDir, "telegram-imports"))
                                                val track = withContext(Dispatchers.IO) {
                                                    readTrackMetadata(context, Uri.fromFile(audioFile))
                                                        .copy(mimeType = item.mimeType.takeIf(String::isNotBlank))
                                                }
                                                onImport(track)
                                                localMessage = "‘${track.title}’을(를) 디따울림에 추가했습니다."
                                            } catch (error: Exception) {
                                                localError = error.localizedMessage ?: "음악을 내려받지 못했습니다."
                                            } finally {
                                                importingMessageId = null
                                            }
                                        }
                                    },
                                    enabled = importingMessageId == null,
                                    emphasized = importingMessageId == null
                                ) {
                                    Text(
                                        if (importingMessageId == item.messageId) "받는 중" else "가져오기",
                                        color = if (importingMessageId == null) Color(0xFF06070C) else Muted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (state.hasMore) {
                            item(key = "load-more") {
                                GlassPill(
                                    onClick = client::loadMoreSavedMessages,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !state.isLoadingMore
                                ) {
                                    Text(
                                        if (state.isLoadingMore) "이전 메시지 불러오는 중…" else "이전 메시지 더 불러오기",
                                        color = TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.step == TelegramAuthStep.NONE) {
                GlassPill(onClick = client::refreshSavedMessages, modifier = Modifier.weight(1f), enabled = !state.isLoading) {
                    Text("새로고침", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            TextButton(onClick = onDismiss, enabled = !locked, modifier = Modifier.weight(1f)) {
                Text("닫기", color = if (!locked) Muted else Muted.copy(alpha = 0.5f))
            }
        }
    }
}
