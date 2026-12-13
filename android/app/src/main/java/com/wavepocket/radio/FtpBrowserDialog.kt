package com.wavepocket.radio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.Locale

private val FtpAccent = Color(0xFF2FE3B4)
private val FtpMuted = Color(0xFFB8BAD0)
private val FtpEncodings = listOf("UTF-8", "CP949", "EUC-KR")

@Composable
fun FtpBrowserDialog(
    servers: List<FtpServer>,
    credentialStore: FtpCredentialStore,
    ftpClient: FtpMediaClient,
    onSaveServer: (FtpServer, String?) -> Boolean,
    onDeleteServer: (FtpServer) -> Unit,
    onPlayFile: (FtpServer, FtpEntry) -> Unit,
    onDismiss: () -> Unit,
    onPrefetchComplete: (List<java.io.File>) -> Unit = {}
) {
    var selectedServer by remember { mutableStateOf<FtpServer?>(null) }
    var currentPath by remember(selectedServer?.id) { mutableStateOf("/") }
    var entries by remember { mutableStateOf<List<FtpEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showServerForm by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<FtpServer?>(null) }
    var deleteTarget by remember { mutableStateOf<FtpServer?>(null) }
    var refreshToken by remember { mutableStateOf(0) }
    var prefetchProgress by remember { mutableStateOf<FtpPrefetchProgress?>(null) }
    var prefetchMessage by remember { mutableStateOf<String?>(null) }
    var prefetchJob by remember { mutableStateOf<Job?>(null) }
    var prefetchCancellation by remember { mutableStateOf<AtomicBoolean?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) {
        onDispose { prefetchCancellation?.set(true) }
    }

    LaunchedEffect(selectedServer?.id, currentPath, refreshToken) {
        val server = selectedServer ?: return@LaunchedEffect
        loading = true
        errorText = null
        try {
            val password = withContext(Dispatchers.IO) { credentialStore.read(server.id) }
                ?: throw IOException("저장된 비밀번호를 찾지 못했습니다. 서버를 수정해 다시 저장해 주세요.")
            entries = withContext(Dispatchers.IO) { ftpClient.listDirectory(server, password, currentPath) }
        } catch (error: Exception) {
            entries = emptyList()
            errorText = error.localizedMessage ?: "FTP 폴더를 불러오지 못했습니다."
        } finally {
            loading = false
        }
    }

    when {
        showServerForm -> {
            val original = editingServer
            FtpServerFormDialog(
                server = original,
                onDismiss = {
                    showServerForm = false
                    editingServer = null
                },
                onSave = { updatedServer, passwordUpdate ->
                    if (onSaveServer(updatedServer, passwordUpdate)) {
                        showServerForm = false
                        editingServer = null
                        if (original == null) {
                            selectedServer = updatedServer
                            currentPath = "/"
                            entries = emptyList()
                        }
                        true
                    } else false
                }
            )
        }
        deleteTarget != null -> {
            val target = deleteTarget
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                containerColor = GlassDialogBase,
                shape = GlassDialogShape,
                modifier = glassDialogModifier(),
                title = { Text("FTP 서버 삭제", color = TextPrimary) },
                text = { Text("${target?.name.orEmpty()} 연결 정보와 저장된 비밀번호를 삭제할까요?", color = FtpMuted, fontSize = 13.sp, lineHeight = 19.sp) },
                confirmButton = {
                    TextButton(onClick = {
                        target?.let { server ->
                            onDeleteServer(server)
                            if (selectedServer?.id == server.id) selectedServer = null
                        }
                        deleteTarget = null
                    }) { Text("삭제", color = Color(0xFFFF8A96)) }
                },
                dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("취소", color = FtpMuted) } }
            )
        }
        else -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = GlassDialogBase,
                shape = GlassDialogShape,
                modifier = glassDialogModifier(),
                title = {
                    if (selectedServer == null) {
                        Text("FTP 음악 서버", color = TextPrimary, fontWeight = FontWeight.Bold)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedServer = null }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "서버 목록", tint = TextPrimary)
                            }
                            Column {
                                Text(selectedServer?.name.orEmpty(), color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${selectedServer?.host}:${selectedServer?.port} · ${if (selectedServer?.useFtps == true) "FTPS" else "FTP"} · ${selectedServer?.filenameEncoding}",
                                    color = FtpMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                },
                text = {
                    if (selectedServer == null) {
                        Column(
                            Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (servers.isEmpty()) {
                                Text("FTP 또는 FTPS 서버를 등록하면 서버 폴더의 음악을 탐색해 재생할 수 있습니다.", color = FtpMuted, fontSize = 13.sp)
                            } else {
                                servers.forEach { server ->
                                    Card(
                                        onClick = { selectedServer = server; currentPath = "/" },
                                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
                                    ) {
                                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Cloud, contentDescription = null, tint = FtpAccent)
                                            Spacer(Modifier.width(8.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(server.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${server.username}@${server.host}:${server.port} · ${server.filenameEncoding}",
                                                    color = FtpMuted,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            TextButton(onClick = { selectedServer = server; currentPath = "/" }) { Text("탐색") }
                                            IconButton(onClick = { editingServer = server; showServerForm = true }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "${server.name} 수정", tint = FtpAccent)
                                            }
                                            IconButton(onClick = { deleteTarget = server }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "${server.name} 삭제", tint = FtpMuted)
                                            }
                                        }
                                    }
                                }
                            }
                            GlassPill(onClick = { editingServer = null; showServerForm = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = FtpAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("서버 추가", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    } else {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(currentPath, color = FtpMuted, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (currentPath != "/") {
                                    TextButton(onClick = { currentPath = parentPath(currentPath) }) { Text("상위 폴더") }
                                }
                                IconButton(onClick = { refreshToken++ }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "새로고침", tint = FtpAccent)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                GlassPill(
                                    onClick = {
                                        if (loading || prefetchJob?.isActive == true) return@GlassPill
                                        val server = selectedServer ?: return@GlassPill
                                        val folderPath = currentPath
                                        prefetchMessage = null
                                        prefetchProgress = FtpPrefetchProgress(0, 0, 0, 0, "폴더 목록 확인 중")
                                        val cancellation = AtomicBoolean(false)
                                        prefetchCancellation = cancellation
                                        val job = scope.launch {
                                            try {
                                                val password = withContext(Dispatchers.IO) { credentialStore.read(server.id) }
                                                    ?: throw IOException("저장된 비밀번호를 찾지 못했습니다. 서버 설정을 확인해 주세요.")
                                                val result = withContext(Dispatchers.IO) {
                                                    var lastUpdate = 0L
                                                    ftpClient.prefetchFolder(server, password, folderPath,
                                                        isCancelled = { cancellation.get() },
                                                        onProgress = { progress ->
                                                            val now = android.os.SystemClock.elapsedRealtime()
                                                            if (now - lastUpdate >= 200L) {
                                                                lastUpdate = now
                                                                scope.launch(Dispatchers.Main) {
                                                                    if (prefetchCancellation === cancellation && !cancellation.get()) prefetchProgress = progress
                                                                }
                                                            }
                                                        }
                                                    )
                                                }
                                                onPrefetchComplete(result.files)
                                                prefetchMessage = "완료: ${result.files.size}개 오디오 파일을 앱 비공개 음악 폴더에 저장했습니다 (${formatFileSize(result.totalBytes)})."
                                            } catch (error: CancellationException) {
                                                prefetchMessage = "다운로드를 취소했습니다. 완료된 파일은 정리되었습니다."
                                            } catch (error: IOException) {
                                                prefetchMessage = if (cancellation.get()) "다운로드를 취소했습니다. 완료된 파일은 정리되었습니다." else "다운로드 실패: ${error.localizedMessage ?: "오류가 발생했습니다."}"
                                            } catch (error: Exception) {
                                                prefetchMessage = "다운로드 실패: ${error.localizedMessage ?: "오류가 발생했습니다."}"
                                            } finally { prefetchProgress = null; prefetchJob = null; prefetchCancellation = null }
                                        }
                                        prefetchJob = job
                                    },
                                    emphasized = prefetchJob?.isActive == true
                                ) {
                                    Icon(
                                        Icons.Filled.Download,
                                        contentDescription = null,
                                        tint = if (prefetchJob?.isActive == true) FtpMuted else FtpAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("현재 폴더 오프라인 저장", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                                if (prefetchJob?.isActive == true) TextButton(onClick = {
                                    prefetchCancellation?.set(true)
                                    prefetchMessage = "다운로드를 취소하고 정리 중입니다."
                                }) { Text("취소", color = Color(0xFFFF8A96)) }
                            }
                            prefetchProgress?.let { progress ->
                                Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                                    if (progress.totalBytes > 0L) {
                                        ThinSeekBar(
                                            fraction = (progress.completedBytes.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f),
                                            enabled = false,
                                            accentStart = FtpAccent,
                                            accentEnd = Color(0xFFA98BFF),
                                            onScrub = {},
                                            trackHeight = 3.dp,
                                            thumbRadius = 3.dp
                                        )
                                    }
                                    Text(
                                        if (progress.totalFiles > 0) "다운로드 ${progress.completedFiles}/${progress.totalFiles} · ${formatFileSize(progress.completedBytes)} / ${formatFileSize(progress.totalBytes)} · ${progress.currentName}"
                                        else "폴더 오디오 파일을 확인하고 있습니다…",
                                        color = FtpMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            prefetchMessage?.let { Text(it, color = if (it.startsWith("다운로드 실패")) Color(0xFFFF8A96) else FtpMuted, fontSize = 11.sp, lineHeight = 16.sp) }
                            when {
                                loading -> Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp), color = FtpAccent)
                                }
                                errorText != null -> Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                    Text(errorText.orEmpty(), color = Color(0xFFFF8A96), fontSize = 12.sp, lineHeight = 17.sp)
                                    TextButton(onClick = { refreshToken++ }) { Text("다시 시도", color = FtpAccent) }
                                }
                                entries.isEmpty() -> Text("이 폴더에는 표시할 오디오 파일이나 폴더가 없습니다.", color = FtpMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 14.dp))
                                else -> LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    items(entries, key = { it.path }) { entry ->
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .glass(shape = RoundedCornerShape(12.dp), tintAlpha = 0.03f, strokeAlpha = 0.10f)
                                                .clickable {
                                                    if (entry.isDirectory) currentPath = entry.path
                                                    else {
                                                        val server = selectedServer ?: return@clickable
                                                        onPlayFile(server, entry)
                                                        onDismiss()
                                                    }
                                                }
                                                .padding(vertical = 9.dp, horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                if (entry.isDirectory) Icons.Filled.Folder else Icons.Filled.AudioFile,
                                                contentDescription = if (entry.isDirectory) "폴더" else "오디오 파일",
                                                tint = if (entry.isDirectory) FtpAccent else FtpMuted,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(11.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(entry.name, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(if (entry.isDirectory) "폴더" else formatFileSize(entry.sizeBytes), color = FtpMuted, fontSize = 10.5.sp)
                                            }
                                            if (!entry.isDirectory) Text("재생", color = FtpAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", color = FtpMuted) } },
                dismissButton = {
                    if (selectedServer != null) {
                        TextButton(onClick = { selectedServer = null }) { Text("서버 목록", color = FtpAccent) }
                    }
                }
            )
        }
    }
}

@Composable
private fun FtpServerFormDialog(
    server: FtpServer?,
    onDismiss: () -> Unit,
    onSave: (FtpServer, String?) -> Boolean
) {
    var name by remember(server?.id) { mutableStateOf(server?.name.orEmpty()) }
    var host by remember(server?.id) { mutableStateOf(server?.host.orEmpty()) }
    var port by remember(server?.id) { mutableStateOf(server?.port?.toString() ?: "21") }
    var username by remember(server?.id) { mutableStateOf(server?.username.orEmpty()) }
    var password by remember(server?.id) { mutableStateOf("") }
    var useFtps by remember(server?.id) { mutableStateOf(server?.useFtps ?: false) }
    var filenameEncoding by remember(server?.id) { mutableStateOf(server?.filenameEncoding ?: "UTF-8") }
    var saveError by remember(server?.id) { mutableStateOf<String?>(null) }
    val parsedPort = port.toIntOrNull()
    val validHost = host.isNotBlank() && !host.contains("://") && !host.contains('/') && host.none(Char::isWhitespace)
    val canSave = validHost && parsedPort != null && parsedPort in 1..65535 && username.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = { Text(if (server == null) "FTP/FTPS 서버 추가" else "FTP 서버 수정", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("표시 이름") }, singleLine = true)
                OutlinedTextField(value = host, onValueChange = { host = it.trim() }, label = { Text("호스트") }, singleLine = true)
                OutlinedTextField(value = port, onValueChange = { port = it.filter(Char::isDigit).take(5) }, label = { Text("포트") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("사용자 이름") }, singleLine = true)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (server == null) "비밀번호" else "새 비밀번호 (비우면 기존 유지)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = useFtps, onCheckedChange = { useFtps = it })
                    Column {
                        Text("FTPS/TLS 암호화 사용", color = TextPrimary, fontSize = 12.sp)
                        Text("FTPS 서버만 켜세요 (21=명시적, 990=암시적).", color = FtpMuted, fontSize = 10.sp)
                    }
                }
                if (!useFtps) Text("일반 FTP는 로그인 정보가 네트워크에서 암호화되지 않습니다.", color = FtpMuted, fontSize = 10.sp)
                Text("파일명 인코딩", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                FtpEncodings.forEach { encoding ->
                    Row(
                        Modifier.fillMaxWidth().clickable { filenameEncoding = encoding }.padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = filenameEncoding == encoding, onClick = { filenameEncoding = encoding })
                        Text(
                            when (encoding) {
                                "CP949" -> "CP949 / MS949 (한국 Windows FTP)"
                                "EUC-KR" -> "EUC-KR"
                                else -> "UTF-8 (자동 협상)"
                            },
                            color = FtpMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                Text("한글 이름이 깨지면 CP949를 선택해 저장한 뒤 다시 탐색하세요. 목록과 경로·다운로드에 같은 인코딩을 적용합니다.", color = FtpMuted, fontSize = 10.sp)
                saveError?.let { Text(it, color = Color(0xFFFF8A96), fontSize = 11.sp) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val updated = (server ?: FtpServer(name = "", host = "", username = "")).copy(
                        name = name.trim().ifBlank { host.trim() },
                        host = host.trim(),
                        port = parsedPort ?: 21,
                        username = username.trim(),
                        useFtps = useFtps,
                        filenameEncoding = filenameEncoding
                    )
                    val passwordUpdate = if (server == null) password else password.takeIf(String::isNotEmpty)
                    if (!onSave(updated, passwordUpdate)) saveError = "비밀번호를 저장하거나 기존 인증 정보를 읽지 못했습니다. 다시 시도해 주세요."
                },
                enabled = canSave
            ) { Text(if (server == null) "저장 및 연결" else "저장", color = if (canSave) FtpAccent else FtpMuted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", color = FtpMuted) } }
    )
}

private fun parentPath(path: String): String {
    val normalized = path.trimEnd('/')
    val parent = normalized.substringBeforeLast('/', "")
    return if (parent.isBlank()) "/" else parent
}

private fun formatFileSize(sizeBytes: Long): String = when {
    sizeBytes < 1_000 -> "$sizeBytes B"
    sizeBytes < 1_000_000 -> String.format(Locale.ROOT, "%.0f KB", sizeBytes / 1_000.0)
    else -> String.format(Locale.ROOT, "%.1f MB", sizeBytes / 1_000_000.0)
}
