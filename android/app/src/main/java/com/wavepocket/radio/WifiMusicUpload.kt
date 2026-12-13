package com.wavepocket.radio

import android.content.Context
import android.os.Environment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WifiMusicUploadServer(
    context: Context,
    private val onSaved: (File) -> Unit,
    private val onFailure: (String) -> Unit = {}
) : Closeable {
    private val appContext = context.applicationContext
    private val closed = AtomicBoolean(false)
    private val worker = ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(4),
        { r -> Thread(r, "wifi-music-upload").apply { isDaemon = true } }, ThreadPoolExecutor.AbortPolicy())
    private val clients: MutableSet<Socket> = Collections.synchronizedSet(mutableSetOf())
    private val storageLock = Any()
    private var reservedUploadBytes = 0L
    private val tokenBytes = ByteArray(24).also(SecureRandom()::nextBytes)
    val token: String = tokenBytes.joinToString("") { "%02x".format(it) }
    @Volatile private var server: ServerSocket? = null
    @Volatile private var acceptThread: Thread? = null
    @Volatile var address: String? = null
        private set
    @Volatile var port: Int = 0
        private set
    val url: String? get() = address?.let { "http://$it:$port/?t=$token" }

    private fun receiveUpload(input: BufferedInputStream, output: BufferedOutputStream, headers: Map<String, String>) {
        if (!headers["transfer-encoding"].isNullOrBlank()) { respond(output, 411, "Content-Length 헤더가 필요합니다."); return }
        val length = headers["content-length"]?.toLongOrNull()
        if (length == null || length <= 0L) { respond(output, 411, "파일 크기를 지정해야 합니다."); return }
        if (length > MAX_FILE_BYTES) { respond(output, 413, "파일 크기가 ${MAX_FILE_BYTES / (1024 * 1024)} MiB 제한을 초과했습니다."); return }
        val rawName = headers["x-file-name"]?.let { try { URLDecoder.decode(it, "UTF-8") } catch (_: Exception) { it } }
            ?: run { respond(output, 400, "파일 이름이 필요합니다."); return }
        val name = safeAudioFilename(rawName) ?: run { respond(output, 415, "지원하지 않는 오디오 파일 이름입니다."); return }
        val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
            ?: appContext.filesDir.resolve("Music")
        if (!dir.exists() && !dir.mkdirs()) { respond(output, 500, "비공개 음악 폴더를 만들 수 없습니다."); return }
        val reserved = synchronized(storageLock) {
            val available = dir.usableSpace
            if (!hasStorageCapacity(available, reservedUploadBytes, length)) false
            else { reservedUploadBytes += length; true }
        }
        if (!reserved) { respond(output, 507, "저장 공간이 부족합니다. 여유 공간을 확보한 뒤 다시 시도하세요."); return }
        var destination: File? = null
        var remaining = length
        var fullyReceived = false
        try {
            val target = uniqueDestination(dir, name)
            destination = target
            target.outputStream().buffered().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (remaining > 0) {
                    val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (n < 0) throw IOException("Content-Length에 지정된 크기보다 업로드 데이터가 짧습니다.")
                    out.write(buffer, 0, n)
                    remaining -= n
                }
            }
            fullyReceived = true
            // Do not report success until the host has completed persistence/registration.
            onSaved(target)
            respond(output, 201, "저장됨: ${target.name}", "text/plain; charset=utf-8")
        } catch (e: Exception) {
            // Keep a fully received file if host registration fails; it can be recovered later.
            if (!fullyReceived) destination?.delete()
            val message = if (fullyReceived) "파일은 기기에 남아 있지만 앱 등록에 실패했습니다. ${e.message ?: "다시 시도해 주세요."}"
                else "업로드가 완료되지 않아 부분 파일을 정리했습니다. ${e.message ?: "다시 시도해 주세요."}"
            try { respond(output, 503, message) } catch (_: Exception) { }
        } finally {
            synchronized(storageLock) { reservedUploadBytes = (reservedUploadBytes - length).coerceAtLeast(0L) }
        }
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = 30_000
        val input = BufferedInputStream(socket.getInputStream())
        val output = BufferedOutputStream(socket.getOutputStream())
        try {
            val requestLine = readLine(input, 4096) ?: return
            val parts = requestLine.split(' ', limit = 3)
            if (parts.size != 3 || !parts[2].startsWith("HTTP/1.")) { respond(output, 400, "잘못된 요청입니다."); return }
            val headers = linkedMapOf<String, String>()
            var totalHeaderBytes = 0
            while (true) {
                val line = readLine(input, 8192) ?: run { respond(output, 400, "요청 헤더가 올바르지 않습니다."); return }
                totalHeaderBytes += line.length
                if (totalHeaderBytes > 24_576) { respond(output, 431, "요청 헤더가 너무 큽니다."); return }
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon <= 0) { respond(output, 400, "요청 헤더가 올바르지 않습니다."); return }
                headers[line.substring(0, colon).trim().lowercase(Locale.ROOT)] = line.substring(colon + 1).trim()
            }
            val target = parts[1]
            val path = target.substringBefore('?')
            val queryToken = target.substringAfter("?t=", "").substringBefore('&')
            val supplied = headers["x-upload-token"] ?: queryToken
            if (!constantTimeEquals(token, supplied)) { respond(output, 401, "세션 토큰이 필요합니다."); return }
            when {
                parts[0] == "GET" && path == "/" -> respond(output, 200, uploadPage(), "text/html; charset=utf-8")
                parts[0] == "POST" && path == "/upload" -> receiveUpload(input, output, headers)
                else -> respond(output, 404, "요청한 경로를 찾을 수 없습니다.")
            }
        } catch (e: Exception) {
            try { respond(output, 400, "요청 처리 실패: ${e.message ?: "잘못된 요청입니다."}") } catch (_: Exception) { }
        }
    }

    private fun acceptLoop(listener: ServerSocket) {
        while (!closed.get()) {
            try {
                val client = listener.accept()
                synchronized(clients) {
                    if (closed.get()) {
                        client.close()
                        break
                    }
                    clients.add(client)
                    try {
                        worker.execute { try { client.use { handle(it) } } finally { clients.remove(client) } }
                    } catch (_: RejectedExecutionException) {
                        clients.remove(client)
                        try { client.close() } catch (_: Exception) { }
                    }
                }
            } catch (_: SocketException) {
                if (!closed.get()) onFailure("Wi-Fi 업로드 서버가 예기치 않게 중지되었습니다.")
                break
            } catch (e: IOException) {
                if (!closed.get()) onFailure("업로드 연결 실패: ${e.message}")
            }
        }
    }

    @Synchronized
    @Throws(IOException::class)
    fun start(): String {
        check(!closed.get()) { "업로드 세션이 종료되었습니다. 새 세션을 시작하세요." }
        url?.let { return it }
        val ip = findWifiIpv4(appContext) ?: throw IOException("사용 가능한 Wi-Fi IPv4 주소가 없습니다. 휴대전화를 Wi-Fi에 연결한 뒤 다시 시도하세요.")
        val socket = ServerSocket()
        try {
            socket.reuseAddress = false
            socket.bind(java.net.InetSocketAddress(ip, 0), 4)
            server = socket
            address = ip.hostAddress
            port = socket.localPort
            acceptThread = Thread({ acceptLoop(socket) }, "wifi-music-upload-accept").apply { isDaemon = true; start() }
            return requireNotNull(url)
        } catch (e: Exception) {
            socket.close()
            address = null
            port = 0
            throw IOException("Wi-Fi 업로드 서버를 시작할 수 없습니다: ${e.message ?: e.javaClass.simpleName}", e)
        }
    }

    @Synchronized
    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try { server?.close() } catch (_: Exception) { }
        synchronized(clients) { clients.toList().forEach { try { it.close() } catch (_: Exception) { } }; clients.clear() }
        worker.shutdownNow()
        server = null
        address = null
        port = 0
    }

    companion object {
        const val MAX_FILE_BYTES: Long = 512L * 1024L * 1024L
        const val MIN_FREE_SPACE_BYTES: Long = 32L * 1024L * 1024L
        private val EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "aiff", "aif")

        /** Returns an IPv4 on a live Wi-Fi-named interface; avoids requiring location/network permissions. */
        fun findWifiIpv4(context: Context): Inet4Address? {
            return try {
                NetworkInterface.getNetworkInterfaces()?.toList()?.asSequence()
                    ?.filter { it.isUp && !it.isLoopback && (it.name.startsWith("wlan", true) || it.name.startsWith("wifi", true)) }
                    ?.flatMap { it.inetAddresses.toList().asSequence() }
                    ?.filterIsInstance<Inet4Address>()?.firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            } catch (_: Exception) { null }
        }

        fun safeAudioFilename(input: String): String? {
            val leaf = input.replace('\\', '/').substringAfterLast('/').trim()
                .replace(Regex("[\\p{Cntrl}]"), "_")
                .replace(Regex("[<>:\"|?*]"), "_")
                .trim('.', ' ')
                .take(160)
            if (leaf.isBlank() || leaf == "." || leaf == "..") return null
            val dot = leaf.lastIndexOf('.')
            if (dot <= 0 || dot == leaf.lastIndex) return null
            return leaf.takeIf { it.substring(dot + 1).lowercase(Locale.ROOT) in EXTENSIONS }
        }

        fun contentTypeFor(filename: String): String = when (filename.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "ogg", "opus" -> "audio/ogg"
            "wma" -> "audio/x-ms-wma"
            "aif", "aiff" -> "audio/aiff"
            else -> "application/octet-stream"
        }

        internal fun hasStorageCapacity(usableBytes: Long, reservedBytes: Long, incomingBytes: Long): Boolean =
            usableBytes >= 0L && reservedBytes >= 0L && incomingBytes > 0L &&
                incomingBytes <= usableBytes && reservedBytes <= usableBytes - incomingBytes &&
                usableBytes - incomingBytes - reservedBytes >= MIN_FREE_SPACE_BYTES

        private fun uniqueDestination(dir: File, name: String): File {
            val dot = name.lastIndexOf('.')
            var candidate = File(dir, name)
            var i = 1
            while (!candidate.createNewFile()) {
                candidate = File(dir, "${name.substring(0, dot)} ($i)${name.substring(dot)}")
                i++
            }
            return candidate
        }

        private fun constantTimeEquals(expected: String, actual: String): Boolean = MessageDigest.isEqual(
            expected.toByteArray(StandardCharsets.UTF_8), actual.toByteArray(StandardCharsets.UTF_8)
        )

        private fun readLine(input: BufferedInputStream, limit: Int): String? {
            val bytes = ByteArrayOutputStream()
            while (bytes.size() <= limit) {
                val b = input.read()
                if (b < 0) return if (bytes.size() == 0) null else throw IOException("Truncated line")
                if (b == '\n'.code) break
                if (b != '\r'.code) bytes.write(b)
            }
            if (bytes.size() > limit) throw IOException("Line too long")
            return bytes.toString("UTF-8")
        }

        private fun respond(output: BufferedOutputStream, status: Int, body: String, type: String = "text/plain; charset=utf-8") {
            val bytes = body.toByteArray(StandardCharsets.UTF_8)
            val reason = when (status) { 200 -> "OK"; 201 -> "Created"; 400 -> "Bad Request"; 401 -> "Unauthorized"; 404 -> "Not Found"; 411 -> "Length Required"; 413 -> "Payload Too Large"; 415 -> "Unsupported Media Type"; 431 -> "Request Header Fields Too Large"; 503 -> "Service Unavailable"; 507 -> "Insufficient Storage"; else -> "Internal Server Error" }
            output.write("HTTP/1.1 $status $reason\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.write(bytes); output.flush()
        }

        private fun uploadPage(): String = """<!doctype html><meta name="viewport" content="width=device-width"><title>음악 업로드</title>
<style>body{font:16px system-ui;max-width:680px;margin:8vh auto;padding:0 18px;color:#18202b}#drop{border:2px dashed #668;padding:40px;text-align:center;border-radius:18px;background:#f4f7fb}button{padding:12px 18px}li{margin:8px}</style>
<h1>휴대전화로 음악 업로드</h1><p>오디오 파일을 선택하거나 여기로 끌어오세요. 업로드가 끝날 때까지 휴대전화 앱을 열어 두세요.</p>
<div id="drop">오디오 파일을 여기에 놓으세요<br><br><input id="files" type="file" multiple accept="audio/*,.flac,.opus"></div><ul id="status"></ul>
<script>const token=new URLSearchParams(location.search).get('t');const box=document.querySelector('#drop'),list=document.querySelector('#status'),pick=document.querySelector('#files');
async function send(files){for(const f of files){const li=document.createElement('li');li.textContent='업로드 중: '+f.name;list.prepend(li);try{const r=await fetch('/upload',{method:'POST',headers:{'X-Upload-Token':token,'X-File-Name':encodeURIComponent(f.name),'Content-Type':'application/octet-stream'},body:f});if(!r.ok)throw Error(await r.text());li.textContent='저장 완료: '+f.name}catch(e){li.textContent='실패: '+f.name+' — '+e.message}}}
pick.onchange=()=>send(pick.files);for(const ev of ['dragenter','dragover'])box.addEventListener(ev,e=>{e.preventDefault();box.style.background='#e0ebff'});for(const ev of ['dragleave','drop'])box.addEventListener(ev,e=>{e.preventDefault();box.style.background='#f4f7fb'});box.addEventListener('drop',e=>send(e.dataTransfer.files));</script>"""
    }
}

/** Call from a host screen's ModalBottomSheet/overlay; onUploaded receives each private saved File. */
@Composable
fun WifiMusicUploadSheet(onDismiss: () -> Unit, onUploaded: (File) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val uploaded = remember { mutableStateListOf<File>() }
    var server by remember { mutableStateOf<WifiMusicUploadServer?>(null) }
    var url by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var starting by remember { mutableStateOf(false) }
    val disposed = remember { AtomicBoolean(false) }
    val ownedServer = remember { AtomicReference<WifiMusicUploadServer?>(null) }
    DisposableEffect(Unit) { onDispose { disposed.set(true); ownedServer.getAndSet(null)?.close() } }
    val clipboard = LocalClipboardManager.current
    GlassSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("컴퓨터에서 업로드", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "신뢰하는 동일 Wi-Fi에서만 사용하세요. HTTP라 주소 토큰과 전송 파일이 암호화되지 않아 같은 네트워크 이용자에게 노출될 수 있습니다.",
                        color = Muted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Icon(Icons.Filled.Cloud, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
            }
            if (url != null) {
                SheetSectionLabel("접속 주소")
                Column(
                    Modifier.fillMaxWidth()
                        .glass(shape = RoundedCornerShape(16.dp), tint = Accent, tintAlpha = 0.06f, strokeAlpha = 0.22f)
                        .padding(horizontal = 13.dp, vertical = 11.dp)
                ) {
                    Text(
                        url!!,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill(onClick = { clipboard.setText(AnnotatedString(url!!)) }, modifier = Modifier.weight(1f)) {
                            Text("주소 복사", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        GlassPill(onClick = { ownedServer.getAndSet(null)?.close(); server = null; url = null }, modifier = Modifier.weight(1f)) {
                            Text("서버 중지", color = Muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                Text(
                    "HTTP 연결은 암호화되지 않습니다. 토큰과 파일이 네트워크에서 노출될 수 있으므로 본인이 신뢰하는 동일 Wi-Fi에서만 사용하고 주소를 믿을 수 있는 기기에만 공유하세요. 완료 후 서버를 중지하세요.",
                    color = Muted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            } else {
                Text(
                    "컴퓨터와 휴대전화를 같은 Wi-Fi에 연결한 뒤 세션을 시작하세요. 인터넷 없이 로컬에서만 동작합니다.",
                    color = Muted,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp
                )
                GlassPill(
                    onClick = {
                    if (starting) return@GlassPill
                    starting = true; error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val created = WifiMusicUploadServer(context, onSaved = { file ->
                                val done = CountDownLatch(1)
                                val failure = AtomicReference<Throwable?>(null)
                                scope.launch(Dispatchers.Main) {
                                    try { onUploaded(file); uploaded.add(file) } catch (t: Throwable) { failure.set(t) } finally { done.countDown() }
                                }
                                if (!done.await(60, TimeUnit.SECONDS)) throw IOException("앱 라이브러리 등록 시간이 초과되었습니다.")
                                failure.get()?.let { throw IOException("앱 라이브러리에 등록하지 못했습니다.", it) }
                            }, onFailure = { message -> scope.launch(Dispatchers.Main) { if (!disposed.get()) error = message } })
                            ownedServer.set(created)
                            if (disposed.get()) {
                                ownedServer.getAndSet(null)?.close()
                                return@launch
                            }
                            val started = created.start()
                            // Check outside the cancellable Compose scope: its continuation may never run after dismissal.
                            if (disposed.get()) {
                                created.close()
                            } else {
                                scope.launch(Dispatchers.Main) {
                                    if (disposed.get()) created.close() else { server = created; url = started }
                                    starting = false
                                }
                            }
                        } catch (e: Exception) {
                            ownedServer.getAndSet(null)?.close()
                            scope.launch(Dispatchers.Main) { error = e.message ?: "업로드 서버를 시작할 수 없습니다."; starting = false }
                        }
                    }
                },
                    modifier = Modifier.fillMaxWidth(),
                    emphasized = !starting,
                    enabled = !starting
                ) {
                    Text(
                        if (starting) "시작 중…" else "업로드 세션 시작",
                        color = if (!starting) Color(0xFF06070C) else Muted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            error?.let { message -> Text(message, color = Color(0xFFFF8A96), fontSize = 11.5.sp, lineHeight = 16.sp) }
            if (uploaded.isNotEmpty()) {
                SheetSectionLabel("수신한 파일 · ${uploaded.size}")
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 140.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    uploaded.forEach { file ->
                        Row(
                            Modifier.fillMaxWidth()
                                .glass(shape = RoundedCornerShape(12.dp), tintAlpha = 0.04f, strokeAlpha = 0.12f)
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.LibraryMusic, contentDescription = null, tint = Accent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(file.name, color = TextPrimary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (server == null) {
                TextButton(onClick = { ownedServer.getAndSet(null)?.close(); server = null; onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("닫기", color = Muted)
                }
            } else {
                TextButton(onClick = { ownedServer.getAndSet(null)?.close(); server = null; onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("업로드 마치고 닫기", color = Muted)
                }
            }
            Text("오디오 파일만 받으며 파일당 최대 512MiB입니다. 파일은 앱의 비공개 음악 폴더에 저장됩니다.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
        }
    }
}
