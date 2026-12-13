package com.wavepocket.radio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Integration contract: persist [SmbTrack] in the app library and resolve it to smbClient.dataSourceFactory at playback. */
@Composable
fun SmbBrowserDialog(
    store: SmbCredentialStore,
    client: SmbMediaClient,
    referencedServerTrackCounts: Map<String, Int> = emptyMap(),
    onAddToLibrary: (SmbTrack) -> Unit,
    onDismiss: () -> Unit
) {
    var servers by remember { mutableStateOf(store.allServers()) }
    var selected by remember { mutableStateOf<SmbServer?>(null) }
    var path by remember(selected?.id) { mutableStateOf("") }
    var entries by remember { mutableStateOf(emptyList<SmbEntry>()) }
    var loading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var form by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SmbServer?>(null) }
    var reauthServer by remember { mutableStateOf<SmbServer?>(null) }

    LaunchedEffect(selected?.id, path, refresh) {
        val server = selected ?: return@LaunchedEffect
        loading = true
        errorText = null
        try {
            val password = withContext(Dispatchers.IO) { store.password(server.id) }
                ?: error("저장된 인증 정보가 없습니다.")
            entries = withContext(Dispatchers.IO) { client.list(server, password, path) }
        } catch (failure: Exception) {
            entries = emptyList()
            errorText = failure.message ?: "SMB 폴더를 불러오지 못했습니다."
        } finally {
            loading = false
        }
    }

    when {
        form -> SmbServerFormDialog(
            onDismiss = { form = false },
            onSave = { server, password ->
                runCatching {
                    store.savePassword(server.id, password)
                    store.saveServer(server)
                }.onSuccess {
                    servers = store.allServers()
                    selected = server
                    path = ""
                    form = false
                    true
                }.onFailure {
                    store.remove(server.id)
                    false
                }.getOrDefault(false)
            }
        )
        pendingDelete != null -> {
            val server = pendingDelete
            val referencedTracks = server?.let { referencedServerTrackCounts[it.id] ?: 0 } ?: 0
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                containerColor = GlassDialogBase,
                shape = GlassDialogShape,
                modifier = glassDialogModifier(),
                title = { Text("SMB 서버 삭제", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        if (referencedTracks > 0) {
                            "${server?.name.orEmpty()} 서버는 라이브러리의 ${referencedTracks}곡에서 사용 중입니다. 먼저 해당 SMB 곡을 라이브러리에서 제거해야 서버를 삭제할 수 있습니다."
                        } else {
                            "${server?.name.orEmpty()} 서버의 등록과 비밀번호를 삭제할까요?"
                        },
                        color = Muted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                },
                confirmButton = {
                    if (referencedTracks > 0) {
                        TextButton(onClick = { pendingDelete = null }) { Text("확인", color = Muted) }
                    } else {
                        TextButton(onClick = {
                            server?.let { store.remove(it.id) }
                            servers = store.allServers()
                            pendingDelete = null
                        }) { Text("삭제", color = Color(0xFFFF8A96)) }
                    }
                },
                dismissButton = {
                    if (referencedTracks == 0) {
                        TextButton(onClick = { pendingDelete = null }) { Text("취소", color = Muted) }
                    }
                }
            )
        }
        reauthServer != null -> SmbReauthDialog(
            server = reauthServer,
            onDismiss = { reauthServer = null },
            onSubmit = { password -> runCatching { store.savePassword(reauthServer!!.id, password) } },
            onSaved = {
                reauthServer = null
                refresh++
            }
        )
        else -> {
            val accent = Accent
            val current = selected
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = GlassDialogBase,
                shape = GlassDialogShape,
                modifier = glassDialogModifier(),
                title = {
                    if (current == null) {
                        Column {
                            Text("SMB/NAS 음악", color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text("공유 폴더의 원본 음악을 탐색해 바로 재생합니다", color = Muted, fontSize = 11.sp)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selected = null }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "서버 목록", tint = TextPrimary)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(current.name, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${current.username}@${current.host}:${current.port} · ${current.share}",
                                    color = Muted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                text = {
                    if (current == null) {
                        Column(
                            Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (servers.isEmpty()) {
                                Text(
                                    "SMB/NAS 공유를 추가하면 네트워크 폴더를 탐색하고 원본 음악을 바로 스트리밍할 수 있습니다. SMB2/3 인증을 사용합니다.",
                                    color = Muted,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            } else {
                                servers.forEach { server ->
                                    Card(
                                        onClick = { selected = server; path = "" },
                                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.Cloud, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(server.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${server.username}@${server.host}:${server.port} · ${server.share}",
                                                    color = Muted,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(onClick = { pendingDelete = server }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "${server.name} 삭제", tint = Muted, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            GlassPill(onClick = { form = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("서버 추가", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    } else {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (path.isBlank()) "\\${current.share}" else "\\${current.share}\\$path",
                                    color = Muted,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (path.isNotBlank()) {
                                    TextButton(onClick = { path = path.substringBeforeLast('/', "") }) { Text("상위 폴더", color = accent, fontSize = 11.sp) }
                                }
                                IconButton(onClick = { refresh++ }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "새로고침", tint = accent, modifier = Modifier.size(19.dp))
                                }
                            }
                            when {
                                loading -> Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp), color = accent)
                                }
                                errorText != null -> Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                    Text(errorText.orEmpty(), color = Color(0xFFFF8A96), fontSize = 12.sp, lineHeight = 17.sp)
                                    TextButton(onClick = { reauthServer = current }) { Text("비밀번호 다시 입력", color = accent) }
                                }
                                entries.isEmpty() -> Text(
                                    "이 폴더에는 표시할 폴더나 음악 파일이 없습니다.",
                                    color = Muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(vertical = 14.dp)
                                )
                                else -> LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    items(entries, key = { it.path }) { entry ->
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .glass(shape = RoundedCornerShape(12.dp), tintAlpha = 0.03f, strokeAlpha = 0.10f)
                                                .clickable {
                                                    if (entry.isDirectory) {
                                                        path = entry.path
                                                    } else {
                                                        onAddToLibrary(SmbTrack(current, entry.path, entry.name, entry.sizeBytes))
                                                        selected = null
                                                    }
                                                }
                                                .padding(vertical = 9.dp, horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                if (entry.isDirectory) Icons.Filled.Folder else Icons.Filled.AudioFile,
                                                contentDescription = if (entry.isDirectory) "폴더" else "오디오 파일",
                                                tint = if (entry.isDirectory) accent else Muted,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(11.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(entry.name, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(if (entry.isDirectory) "폴더" else readableSmbBytes(entry.sizeBytes), color = Muted, fontSize = 10.5.sp)
                                            }
                                            if (!entry.isDirectory) Text("재생", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", color = Muted) } },
                dismissButton = {
                    if (current != null) {
                        TextButton(onClick = { selected = null }) { Text("서버 목록", color = accent) }
                    }
                }
            )
        }
    }
}

@Composable
private fun SmbServerFormDialog(
    onDismiss: () -> Unit,
    onSave: (SmbServer, String) -> Boolean
) {
    val accent = Accent
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var share by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("445") }
    var formError by remember { mutableStateOf<String?>(null) }
    val parsedPort = port.toIntOrNull() ?: 445
    val canSave = host.isNotBlank() && share.isNotBlank() && user.isNotBlank() && password.isNotEmpty() && parsedPort in 1..65535

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = {
            Column {
                Text("SMB 공유 추가", color = TextPrimary, fontWeight = FontWeight.Bold)
                Text("SMB2/3 인증 · 비밀번호는 Android Keystore AES-GCM으로 암호화됩니다", color = Muted, fontSize = 10.5.sp, lineHeight = 15.sp)
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("표시 이름") }, singleLine = true)
                OutlinedTextField(value = host, onValueChange = { host = it.trim() }, label = { Text("호스트 / IP") }, singleLine = true)
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit).take(5) },
                    label = { Text("포트 (기본 445)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = share, onValueChange = { share = it }, label = { Text("공유 이름 (share)") }, singleLine = true)
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("사용자") }, singleLine = true)
                OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("도메인 (선택)") }, singleLine = true)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("비밀번호") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Text("같은 공유를 쓰는 NAS 계정을 입력하세요. 인증 정보는 기기에만 저장되고 백업 파일에는 포함되지 않습니다.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                formError?.let { Text(it, color = Color(0xFFFF8A96), fontSize = 11.sp, lineHeight = 16.sp) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val server = SmbServer(
                        name = name.ifBlank { host },
                        host = host,
                        share = share.trim('/'),
                        username = user,
                        domain = domain,
                        port = parsedPort
                    )
                    formError = if (onSave(server, password)) null else "서버 인증정보를 저장하지 못했습니다: 기기 보안 설정 확인 필요"
                },
                enabled = canSave
            ) { Text("저장", color = if (canSave) accent else Muted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", color = Muted) } }
    )
}

@Composable
private fun SmbReauthDialog(
    server: SmbServer?,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Result<Unit>,
    onSaved: () -> Unit
) {
    val accent = Accent
    var password by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = { Text("${server?.name.orEmpty()} 비밀번호 다시 입력", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "기기 백업에는 SMB 비밀번호가 포함되지 않습니다. 이 서버 ID는 유지되어 기존 보관함 곡을 다시 연결합니다.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("비밀번호") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                errorText?.let { Text(it, color = Color(0xFFFF8A96), fontSize = 11.sp, lineHeight = 16.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (password.isBlank()) {
                    errorText = "비밀번호를 입력해 주세요."
                } else {
                    onSubmit(password).onSuccess {
                        password = ""
                        errorText = null
                        onSaved()
                    }.onFailure {
                        errorText = "비밀번호를 저장하지 못했습니다: ${it.localizedMessage ?: "기기 보안 설정 확인 필요"}"
                    }
                }
            }) { Text("저장", color = accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", color = Muted) } }
    )
}

private fun readableSmbBytes(bytes: Long): String =
    if (bytes < 1_000_000) "${bytes / 1000} KB" else String.format(Locale.ROOT, "%.1f MB", bytes / 1_000_000.0)
