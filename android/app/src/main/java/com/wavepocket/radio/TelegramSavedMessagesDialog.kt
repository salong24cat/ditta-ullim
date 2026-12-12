package com.wavepocket.radio

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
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

    LaunchedEffect(client) { client.start() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Telegram Saved Messages") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("내 Saved Messages에 저장된 오디오만 읽어 디따울림에 가져옵니다.", fontSize = 13.sp)
                Text(state.status, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                if (state.isLoading) CircularProgressIndicator()
                state.error?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                localError?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                localMessage?.let { Text(it, color = Accent, fontSize = 12.sp) }

                when (state.step) {
                    TelegramAuthStep.API_CREDENTIALS -> {
                        Text("Telegram API ID와 API Hash를 입력해 주세요. 앱 안에서 암호화해 저장합니다.", fontSize = 12.sp)
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://my.telegram.org/apps")))
                            }.onFailure { localError = "발급 페이지를 열지 못했습니다." }
                        }) { Text("API ID/Hash 발급 페이지 열기") }
                        OutlinedTextField(
                            value = apiId,
                            onValueChange = { apiId = it.filter(Char::isDigit); localError = null },
                            label = { Text("API ID") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = apiHash,
                            onValueChange = { apiHash = it.trim(); localError = null },
                            label = { Text("API Hash") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val id = apiId.toIntOrNull()
                                if (id == null || apiHash.isBlank()) localError = "API ID와 API Hash를 모두 입력해 주세요."
                                else {
                                    localError = null
                                    client.start(id, apiHash)
                                    apiHash = ""
                                }
                            },
                            enabled = !state.isLoading
                        ) { Text("Telegram 연결") }
                    }
                    TelegramAuthStep.PHONE -> {
                        OutlinedTextField(
                            value = authValue,
                            onValueChange = { authValue = it; localError = null },
                            label = { Text("전화번호(국가번호 포함)") },
                            placeholder = { Text("+82…") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { client.submitPhone(authValue); authValue = "" }, enabled = authValue.isNotBlank() && !state.isLoading) { Text("인증 코드 요청") }
                    }
                    TelegramAuthStep.EMAIL -> {
                        OutlinedTextField(
                            value = authValue,
                            onValueChange = { authValue = it; localError = null },
                            label = { Text("Telegram 계정 이메일") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { client.submitEmail(authValue); authValue = "" }, enabled = authValue.isNotBlank() && !state.isLoading) { Text("이메일 확인") }
                    }
                    TelegramAuthStep.CODE -> {
                        OutlinedTextField(
                            value = authValue,
                            onValueChange = { authValue = it; localError = null },
                            label = { Text("Telegram 인증 코드") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { client.submitCode(authValue); authValue = "" }, enabled = authValue.isNotBlank() && !state.isLoading) { Text("코드 확인") }
                    }
                    TelegramAuthStep.EMAIL_CODE -> {
                        OutlinedTextField(
                            value = authValue,
                            onValueChange = { authValue = it; localError = null },
                            label = { Text("이메일 인증 코드") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { client.submitEmailCode(authValue); authValue = "" }, enabled = authValue.isNotBlank() && !state.isLoading) { Text("이메일 코드 확인") }
                    }
                    TelegramAuthStep.PASSWORD -> {
                        if (state.passwordHint.isNotBlank()) Text(state.passwordHint, fontSize = 12.sp)
                        OutlinedTextField(
                            value = authValue,
                            onValueChange = { authValue = it; localError = null },
                            label = { Text("2단계 인증 비밀번호") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { client.submitPassword(authValue); authValue = "" }, enabled = authValue.isNotBlank() && !state.isLoading) { Text("비밀번호 확인") }
                    }
                    TelegramAuthStep.UNSUPPORTED -> Text("새 Telegram 계정은 만들지 않습니다. 기존 계정으로 다시 진행해 주세요.", fontSize = 12.sp)
                    TelegramAuthStep.NONE -> {
                        if (state.items.isEmpty() && !state.isLoading) {
                            Text("오디오가 없으면 Saved Messages에 음악 파일을 저장한 뒤 새로고침하세요.", fontSize = 12.sp)
                        }
                        if (state.items.isNotEmpty()) {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(state.items, key = TelegramAudioItem::messageId) { item ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = SurfaceColor),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(item.title, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Medium, maxLines = 1)
                                                Text(
                                                    listOf(item.performer, item.fileName).filter(String::isNotBlank).distinct().joinToString(" · "),
                                                    color = Muted,
                                                    fontSize = 11.sp,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    DateFormat.getDateInstance(DateFormat.SHORT, Locale.KOREA).format(Date(item.dateSeconds * 1000L)),
                                                    color = Muted,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            OutlinedButton(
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
                                                enabled = importingMessageId == null
                                            ) { Text(if (importingMessageId == item.messageId) "받는 중" else "가져오기") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
        dismissButton = {
            if (state.step == TelegramAuthStep.NONE) {
                TextButton(onClick = client::refreshSavedMessages, enabled = !state.isLoading) { Text("새로고침") }
            }
        }
    )
}
