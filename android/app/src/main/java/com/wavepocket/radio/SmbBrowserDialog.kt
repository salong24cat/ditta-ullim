package com.wavepocket.radio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var form by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var share by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("445") }
    var formError by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<SmbServer?>(null) }
    var reauthServer by remember { mutableStateOf<SmbServer?>(null) }
    var reauthPassword by remember { mutableStateOf("") }
    var reauthError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selected?.id, path, refresh) {
        val server = selected ?: return@LaunchedEffect
        loading = true
        error = null
        try {
            val savedPassword = withContext(Dispatchers.IO) { store.password(server.id) }
                ?: error("저장된 인증 정보가 없습니다.")
            entries = withContext(Dispatchers.IO) { client.list(server, savedPassword, path) }
        } catch (failure: Exception) {
            entries = emptyList()
            error = failure.message ?: "SMB 폴더를 불러오지 못했습니다."
        } finally {
            loading = false
        }
    }

    if (form) {
        AlertDialog(
            onDismissRequest = { form = false },
            containerColor = GlassDialogBase,
            shape = GlassDialogShape,
            modifier = glassDialogModifier(),
            title = { Text("SMB 공유 추가", color = TextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            text = {
                Column(
                    Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SmbTextField(name, { name = it }, "표시 이름")
                    SmbTextField(host, { host = it.trim() }, "호스트/IP")
                    SmbTextField(port, { port = it.filter(Char::isDigit).take(5) }, "포트 (기본 445)")
                    SmbTextField(share, { share = it }, "공유 이름 (share)")
                    SmbTextField(user, { user = it }, "사용자")
                    SmbTextField(domain, { domain = it }, "도메인 (선택)")
                    SmbTextField(password, { password = it }, "비밀번호", secret = true)
                    Text(
                        "SMB2/3 인증 사용. 비밀번호는 Android Keystore AES-GCM으로 암호화됩니다.",
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall
                    )
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsedPort = port.toIntOrNull() ?: 445
                    if (host.isNotBlank() && share.isNotBlank() && user.isNotBlank() && password.isNotEmpty() && parsedPort in 1..65535) {
                        val server = SmbServer(
                            name = name.ifBlank { host },
                            host = host,
                            share = share.trim('/'),
                            username = user,
                            domain = domain,
                            port = parsedPort
                        )
                        runCatching {
                            store.savePassword(server.id, password)
                            store.saveServer(server)
                        }.onSuccess {
                            servers = store.allServers()
                            selected = server
                            path = ""
                            password = ""
                            form = false
                            formError = null
                        }.onFailure { failure ->
                            store.remove(server.id)
                            formError = "서버 인증정보를 저장하지 못했습니다: ${failure.localizedMessage ?: "기기 보안 설정 확인 필요"}"
                        }
                    } else {
                        formError = "호스트, 공유 이름, 사용자, 비밀번호와 포트(1~65535)를 확인해 주세요."
                    }
                }) { Text("저장", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { form = false; formError = null }) { Text("취소", color = Muted) }
            }
        )
    }

    pendingDelete?.let { server ->
        val referencedTracks = referencedServerTrackCounts[server.id] ?: 0
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = GlassDialogBase,
            shape = GlassDialogShape,
            modifier = glassDialogModifier(),
            title = { Text("서버 등록 삭제", color = TextPrimary) },
            text = {
                Text(
                    if (referencedTracks > 0) {
                        "${server.name} 서버는 라이브러리의 ${referencedTracks}곡에서 사용 중입니다. 먼저 해당 SMB 곡을 라이브러리에서 제거해야 서버를 삭제할 수 있습니다."
                    } else {
                        "${server.name} 서버의 등록과 비밀번호를 삭제할까요?"
                    },
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                if (referencedTracks > 0) {
                    TextButton(onClick = { pendingDelete = null }) { Text("확인", color = Accent) }
                } else {
                    TextButton(onClick = {
                        store.remove(server.id)
                        servers = store.allServers()
                        pendingDelete = null
                    }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = {
                if (referencedTracks == 0) TextButton(onClick = { pendingDelete = null }) { Text("취소", color = Muted) }
            }
        )
    }

    reauthServer?.let { server ->
        AlertDialog(
            onDismissRequest = { reauthServer = null; reauthPassword = ""; reauthError = null },
            containerColor = GlassDialogBase,
            shape = GlassDialogShape,
            modifier = glassDialogModifier(),
            title = { Text("${server.name} 비밀번호 다시 입력", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "기기 백업에는 SMB 비밀번호가 포함되지 않습니다. 이 서버 ID는 유지되어 기존 보관함 곡을 다시 연결합니다.",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    SmbTextField(reauthPassword, { reauthPassword = it }, "비밀번호", secret = true)
                    reauthError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (reauthPassword.isBlank()) {
                        reauthError = "비밀번호를 입력해 주세요."
                    } else {
                        runCatching { store.savePassword(server.id, reauthPassword) }
                            .onSuccess {
                                reauthServer = null
                                reauthPassword = ""
                                reauthError = null
                                refresh++
                            }
                            .onFailure { failure ->
                                reauthError = "비밀번호를 저장하지 못했습니다: ${failure.localizedMessage ?: "기기 보안 설정 확인 필요"}"
                            }
                    }
                }) { Text("저장", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { reauthServer = null; reauthPassword = ""; reauthError = null }) {
                    Text("취소", color = Muted)
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected != null) {
                    IconButton(onClick = { selected = null }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "서버 목록", tint = Accent)
                    }
                }
                Icon(Icons.Default.Cloud, contentDescription = null, tint = SecondaryAccent)
                Spacer(Modifier.width(8.dp))
                Text(selected?.name ?: "SMB/NAS 음악", color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 480.dp)) {
                if (selected == null) {
                    if (servers.isEmpty()) {
                        Text(
                            "SMB/NAS 공유를 추가해 네트워크에서 바로 탐색하고 재생하세요.",
                            color = Muted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    } else {
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            servers.forEach { server ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .glass(shape = RoundedCornerShape(16.dp), tint = SecondaryAccent, tintAlpha = 0.055f, strokeAlpha = 0.16f)
                                        .clickable { selected = server; path = "" }
                                        .padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Cloud, contentDescription = null, tint = SecondaryAccent, modifier = Modifier.size(20.dp))
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text(server.name, color = TextPrimary, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${server.username}@${server.host}:${server.port} · ${server.share}", color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { pendingDelete = server }) {
                                        Icon(Icons.Default.Delete, contentDescription = "삭제", tint = Muted)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    GlassPill(onClick = { form = true }, modifier = Modifier.fillMaxWidth(), emphasized = true) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = androidx.compose.ui.graphics.Color(0xFF06070C), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("서버 추가", color = androidx.compose.ui.graphics.Color(0xFF06070C), fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth()
                            .glass(shape = RoundedCornerShape(15.dp), tint = Accent, tintAlpha = 0.07f, strokeAlpha = 0.18f)
                            .padding(start = 12.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (path.isBlank()) "\\${selected!!.share}" else "\\${selected!!.share}\\$path",
                            Modifier.weight(1f),
                            color = TextPrimary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(onClick = { if (path.isNotBlank()) path = path.substringBeforeLast('/', "") }) {
                            Text("상위", color = Accent, fontSize = 11.sp)
                        }
                        TextButton(onClick = { refresh++ }) { Text("새로고침", color = Accent, fontSize = 11.sp) }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (loading) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(Modifier.size(28.dp), color = Accent)
                            Text("공유 폴더를 불러오는 중", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    } else if (error != null) {
                        Column(
                            Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(16.dp), tint = MaterialTheme.colorScheme.error, tintAlpha = 0.08f, strokeAlpha = 0.16f).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                            GlassPill(onClick = { reauthServer = selected; reauthPassword = ""; reauthError = null }) {
                                Text("비밀번호 다시 입력", color = TextPrimary, fontSize = 11.sp)
                            }
                        }
                    } else if (entries.isEmpty()) {
                        Text("이 폴더에 표시할 항목이 없습니다.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 18.dp))
                    } else {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(entries, key = { it.path }) { entry ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .glass(
                                            shape = RoundedCornerShape(14.dp),
                                            tint = if (entry.isDirectory) Accent else SecondaryAccent,
                                            tintAlpha = 0.045f,
                                            strokeAlpha = 0.13f
                                        )
                                        .clickable {
                                            if (entry.isDirectory) {
                                                path = entry.path
                                            } else {
                                                val server = selected!!
                                                onAddToLibrary(SmbTrack(server, entry.path, entry.name, entry.sizeBytes))
                                                selected = null
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (entry.isDirectory) Icons.Default.Folder else Icons.Default.AudioFile,
                                        contentDescription = null,
                                        tint = if (entry.isDirectory) Accent else SecondaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(entry.name, Modifier.weight(1f), color = TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (!entry.isDirectory) {
                                        Text(readableBytes(entry.sizeBytes), color = Muted, fontSize = 10.sp, modifier = Modifier.padding(start = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", color = Accent) } },
        dismissButton = {
            if (selected != null) TextButton(onClick = { selected = null }) { Text("서버 목록", color = Muted) }
        }
    )
}

@Composable
private fun SmbTextField(value: String, onValueChange: (String) -> Unit, label: String, secret: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent.copy(alpha = 0.62f),
            unfocusedBorderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f),
            focusedContainerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f),
            unfocusedContainerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.025f),
            cursorColor = Accent,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = Accent,
            unfocusedLabelColor = Muted
        )
    )
}

private fun readableBytes(bytes: Long) = if (bytes < 1_000_000) {
    "${bytes / 1000} KB"
} else {
    String.format(Locale.ROOT, "%.1f MB", bytes / 1_000_000.0)
}
