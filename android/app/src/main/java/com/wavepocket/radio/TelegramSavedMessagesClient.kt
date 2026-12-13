package com.wavepocket.radio

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.ensureActive
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal enum class TelegramAuthStep {
    API_CREDENTIALS,
    PHONE,
    EMAIL,
    CODE,
    EMAIL_CODE,
    PASSWORD,
    NONE,
    UNSUPPORTED
}

internal data class TelegramAudioItem(
    val messageId: Long,
    val fileId: Int,
    val fileName: String,
    val title: String,
    val performer: String,
    val dateSeconds: Int,
    val mimeType: String
)

internal data class TelegramSavedMessagesState(
    val step: TelegramAuthStep = TelegramAuthStep.API_CREDENTIALS,
    val status: String = "Telegram 연결 준비",
    val items: List<TelegramAudioItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val passwordHint: String = "",
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false
)

internal class TelegramSavedMessagesClient(context: Context) {
    private val appContext = context.applicationContext
    private val credentials = TelegramCredentialStore(appContext)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val stateLock = Any()
    private val mutableState = kotlinx.coroutines.flow.MutableStateFlow(TelegramSavedMessagesState())
    internal val state: kotlinx.coroutines.flow.StateFlow<TelegramSavedMessagesState> = mutableState

    @Volatile
    private var client: Client? = null

    private var selfChatId: Long? = null

    fun start(apiId: Int? = credentials.readApiId(), apiHash: String? = credentials.readApiHash()) {
        val savedId = apiId ?: credentials.readApiId()
        val savedHash = apiHash?.takeIf(String::isNotBlank) ?: credentials.readApiHash()
        if (savedId == null || savedHash.isNullOrBlank()) {
            mutableState.value = TelegramSavedMessagesState(
                step = TelegramAuthStep.API_CREDENTIALS,
                status = "Telegram API 설정이 필요합니다."
            )
            return
        }
        credentials.saveApiCredentials(savedId, savedHash)
        synchronized(stateLock) {
            if (client != null) {
                if (mutableState.value.step == TelegramAuthStep.NONE && selfChatId != null) refreshSavedMessages()
                return
            }
            mutableState.value = TelegramSavedMessagesState(
                step = TelegramAuthStep.NONE,
                status = "Telegram에 연결하는 중입니다.",
                isLoading = true
            )
            runCatching {
                client = Client.create(
                    Client.ResultHandler { update ->
                        mainHandler.post { handleUpdate(update) }
                    },
                    null,
                    null
                )
            }.onFailure { error ->
                mutableState.value = TelegramSavedMessagesState(
                    step = TelegramAuthStep.API_CREDENTIALS,
                    status = "Telegram 연결을 시작하지 못했습니다.",
                    error = error.localizedMessage ?: "TDLib를 초기화하지 못했습니다."
                )
            }
        }
    }

    fun submitPhone(phoneNumber: String) {
        if (phoneNumber.isBlank()) return
        sendAuthRequest(TdApi.SetAuthenticationPhoneNumber(phoneNumber.trim(), null), "인증 코드를 요청했습니다.")
    }

    fun submitEmail(email: String) {
        if (email.isBlank()) return
        sendAuthRequest(TdApi.SetAuthenticationEmailAddress(email.trim()), "이메일 인증을 요청했습니다.")
    }

    fun submitCode(code: String) {
        if (code.isBlank()) return
        sendAuthRequest(TdApi.CheckAuthenticationCode(code.trim()), "인증 코드를 확인하고 있습니다.")
    }

    fun submitEmailCode(code: String) {
        if (code.isBlank()) return
        sendAuthRequest(
            TdApi.CheckAuthenticationEmailCode(TdApi.EmailAddressAuthenticationCode(code.trim())),
            "이메일 인증 코드를 확인하고 있습니다."
        )
    }

    fun submitPassword(password: String) {
        if (password.isBlank()) return
        sendAuthRequest(TdApi.CheckAuthenticationPassword(password), "2단계 인증을 확인하고 있습니다.")
    }

    fun refreshSavedMessages() {
        val chatId = selfChatId
        val activeClient = client
        if (chatId == null || activeClient == null) return
        mutableState.value = mutableState.value.copy(status = "저장 메시지를 불러오는 중입니다.", isLoading = true, error = null)
        activeClient.send(TdApi.GetChatHistory(chatId, 0, 0, HISTORY_PAGE_SIZE, false), Client.ResultHandler { response ->
            mainHandler.post {
                when (response) {
                    is TdApi.Messages -> {
                        val items = response.messages.mapNotNull(::toAudioItem).distinctBy(TelegramAudioItem::messageId)
                        mutableState.value = mutableState.value.copy(
                            step = TelegramAuthStep.NONE,
                            status = if (items.isEmpty()) "최근 저장 메시지에서 음악 파일을 찾지 못했습니다." else "저장 메시지의 오디오 ${items.size}개를 찾았습니다.",
                            items = items,
                            isLoading = false,
                            error = null,
                            hasMore = response.messages.size >= HISTORY_PAGE_SIZE,
                            isLoadingMore = false
                        )
                    }
                    is TdApi.Error -> showError(response, "저장 메시지를 불러오지 못했습니다.")
                    else -> mutableState.value = mutableState.value.copy(
                        status = "저장 메시지 응답을 읽지 못했습니다.",
                        isLoading = false
                    )
                }
            }
        })
    }

    /** Fetches the next older Saved Messages page, anchored to the oldest returned audio message. */
    fun loadMoreSavedMessages() {
        val current = mutableState.value
        val chatId = selfChatId ?: return
        val activeClient = client ?: return
        if (!current.hasMore || current.isLoadingMore || current.isLoading) return
        val before = current.items.minOfOrNull(TelegramAudioItem::messageId) ?: return
        mutableState.value = current.copy(isLoadingMore = true, error = null)
        activeClient.send(TdApi.GetChatHistory(chatId, before, 0, HISTORY_PAGE_SIZE, false), Client.ResultHandler { response ->
            mainHandler.post {
                when (response) {
                    is TdApi.Messages -> {
                        val latest = mutableState.value
                        val combined = (latest.items + response.messages.mapNotNull(::toAudioItem)).distinctBy(TelegramAudioItem::messageId)
                        mutableState.value = latest.copy(items = combined, hasMore = response.messages.size >= HISTORY_PAGE_SIZE, isLoadingMore = false, status = "저장 메시지 오디오 ${combined.size}개를 불러왔습니다.")
                    }
                    is TdApi.Error -> mutableState.value = mutableState.value.copy(isLoadingMore = false, error = "이전 메시지를 불러오지 못했습니다: ${response.message}")
                    else -> mutableState.value = mutableState.value.copy(isLoadingMore = false, error = "이전 메시지 응답을 읽지 못했습니다.")
                }
            }
        })
    }

    internal suspend fun downloadAudio(item: TelegramAudioItem, destinationDirectory: File): File {
        val response = suspendCancellableCoroutine<TdApi.Object> { continuation ->
            val activeClient = client
            if (activeClient == null) {
                continuation.resumeWithException(IOException("Telegram 연결이 끊어졌습니다."))
                return@suspendCancellableCoroutine
            }
            activeClient.send(TdApi.DownloadFile(item.fileId, DOWNLOAD_PRIORITY, 0, 0, true), Client.ResultHandler { response ->
                if (!continuation.isActive) return@ResultHandler
                when (response) {
                    is TdApi.Error -> continuation.resumeWithException(IOException(response.message))
                    is TdApi.File -> {
                        if (!response.local.isDownloadingCompleted || response.local.path.isBlank()) {
                            continuation.resumeWithException(IOException("Telegram 파일 다운로드가 완료되지 않았습니다."))
                        } else {
                            continuation.resume(response)
                        }
                    }
                    else -> continuation.resumeWithException(IOException("Telegram 파일 다운로드 응답이 올바르지 않습니다."))
                }
            })
        }
        val downloaded = response as? TdApi.File ?: throw IOException("Telegram 파일 응답이 올바르지 않습니다.")
        return withContext(Dispatchers.IO) {
            destinationDirectory.mkdirs()
            val originalName = item.fileName.ifBlank { "telegram-audio-${item.messageId}.audio" }
            val originalExtension = originalName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val mimeExtension = when (item.mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)) {
                "audio/mpeg" -> "mp3"
                "audio/flac", "audio/x-flac", "application/flac", "application/x-flac" -> "flac"
                "audio/mp4" -> "m4a"
                "audio/aac" -> "aac"
                "audio/wav", "audio/x-wav" -> "wav"
                "audio/ogg", "application/ogg" -> "ogg"
                "audio/opus" -> "opus"
                "audio/x-ms-wma" -> "wma"
                "audio/aiff", "audio/x-aiff" -> "aiff"
                else -> null
            }
            val fileName = if (originalExtension in AUDIO_EXTENSIONS) originalName else {
                val extension = mimeExtension ?: originalExtension.ifBlank { "audio" }
                val baseName = originalName.substringBeforeLast('.', originalName).ifBlank { "telegram-audio-${item.messageId}" }
                "$baseName.$extension"
            }
            val safeName = fileName
                .replace('/', '_')
                .replace('\\', '_')
                .take(120)
                .ifBlank { "telegram-audio" }
            val target = File(destinationDirectory, "${UUID.randomUUID()}-$safeName")
            val temporary = File(destinationDirectory, ".${target.name}.part")
            try {
                File(downloaded.local.path).inputStream().use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                        }
                        output.fd.sync()
                    }
                }
                coroutineContext.ensureActive()
                if (!temporary.renameTo(target)) throw IOException("다운로드 파일을 완료 처리하지 못했습니다.")
                target
            } catch (error: Throwable) {
                temporary.delete()
                target.delete()
                throw error
            }
        }
    }

    private fun sendAuthRequest(function: TdApi.Function<*>, status: String) {
        val activeClient = client ?: run {
            mutableState.value = mutableState.value.copy(error = "먼저 Telegram API ID와 Hash를 설정해 주세요.")
            return
        }
        mutableState.value = mutableState.value.copy(status = status, isLoading = true, error = null)
        activeClient.send(function, Client.ResultHandler { response ->
            mainHandler.post {
                if (response is TdApi.Error) showError(response, "Telegram 인증을 처리하지 못했습니다.")
                else mutableState.value = mutableState.value.copy(isLoading = false, error = null)
            }
        })
    }

    private fun handleUpdate(update: TdApi.Object) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> handleAuthorizationState(update.authorizationState)
            is TdApi.UpdateFile -> Unit
        }
    }

    private fun handleAuthorizationState(auth: TdApi.AuthorizationState) {
        when (auth) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> configureTdLib()
            is TdApi.AuthorizationStateWaitPhoneNumber -> mutableState.value = mutableState.value.copy(
                step = TelegramAuthStep.PHONE,
                status = "Telegram 전화번호를 입력해 주세요.",
                isLoading = false,
                error = null
            )
            is TdApi.AuthorizationStateWaitEmailAddress -> mutableState.value = mutableState.value.copy(
                step = TelegramAuthStep.EMAIL,
                status = "Telegram 계정 이메일을 입력해 주세요.",
                isLoading = false,
                error = null
            )
            is TdApi.AuthorizationStateWaitCode -> mutableState.value = mutableState.value.copy(
                step = TelegramAuthStep.CODE,
                status = "Telegram에서 받은 인증 코드를 입력해 주세요.",
                isLoading = false,
                error = null
            )
            is TdApi.AuthorizationStateWaitEmailCode -> mutableState.value = mutableState.value.copy(
                step = TelegramAuthStep.EMAIL_CODE,
                status = "이메일로 받은 인증 코드를 입력해 주세요.",
                isLoading = false,
                error = null
            )
            is TdApi.AuthorizationStateWaitPassword -> mutableState.value = mutableState.value.copy(
                step = TelegramAuthStep.PASSWORD,
                status = "Telegram 2단계 인증 비밀번호를 입력해 주세요.",
                isLoading = false,
                error = null,
                passwordHint = auth.passwordHint
            )
            is TdApi.AuthorizationStateReady -> loadSelfChat()
            is TdApi.AuthorizationStateWaitRegistration -> mutableState.value = mutableState.value.copy(
                step = TelegramAuthStep.UNSUPPORTED,
                status = "이 번호에는 Telegram 계정이 없습니다. 새 계정은 만들지 않았습니다.",
                isLoading = false,
                error = null
            )
            else -> mutableState.value = mutableState.value.copy(
                status = "Telegram 인증 상태: ${auth.javaClass.simpleName}",
                isLoading = false
            )
        }
    }

    private fun configureTdLib() {
        val apiId = credentials.readApiId()
        val apiHash = credentials.readApiHash()
        if (apiId == null || apiHash.isNullOrBlank()) {
            mutableState.value = mutableState.value.copy(
                step = TelegramAuthStep.API_CREDENTIALS,
                status = "Telegram API ID/Hash가 필요합니다.",
                isLoading = false
            )
            return
        }
        val databaseDirectory = File(appContext.filesDir, "telegram-tdlib").apply { mkdirs() }
        val filesDirectory = File(appContext.filesDir, "telegram-files").apply { mkdirs() }
        val parameters = TdApi.SetTdlibParameters().apply {
            useTestDc = false
            this.databaseDirectory = databaseDirectory.absolutePath
            this.filesDirectory = filesDirectory.absolutePath
            databaseEncryptionKey = credentials.readDatabaseEncryptionKey()
            useFileDatabase = true
            useChatInfoDatabase = true
            useMessageDatabase = true
            useSecretChats = false
            this.apiId = apiId
            this.apiHash = apiHash
            systemLanguageCode = Locale.getDefault().toLanguageTag().ifBlank { "ko" }
            deviceModel = Build.MODEL ?: "Android"
            systemVersion = Build.VERSION.RELEASE ?: "Android"
            val installedVersion = runCatching {
                appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
            }.getOrNull().orEmpty()
            applicationVersion = "디따울림 ${installedVersion.ifBlank { "unknown" }}"
        }
        client?.send(parameters, Client.ResultHandler { response ->
            mainHandler.post {
                if (response is TdApi.Error) showError(response, "Telegram 설정을 적용하지 못했습니다.")
                else {
                    val current = mutableState.value
                    if (current.step == TelegramAuthStep.NONE) {
                        mutableState.value = current.copy(status = "Telegram 계정 인증을 기다리는 중입니다.", error = null)
                    }
                }
            }
        })
    }

    private fun loadSelfChat() {
        val activeClient = client ?: return
        mutableState.value = mutableState.value.copy(status = "Saved Messages를 여는 중입니다.", isLoading = true, error = null)
        activeClient.send(TdApi.GetMe(), Client.ResultHandler { response ->
            when (response) {
                is TdApi.User -> activeClient.send(TdApi.CreatePrivateChat(response.id, true), Client.ResultHandler { chatResult ->
                    mainHandler.post {
                        when (chatResult) {
                            is TdApi.Chat -> {
                                selfChatId = chatResult.id
                                refreshSavedMessages()
                            }
                            is TdApi.Error -> showError(chatResult, "Saved Messages에 접근하지 못했습니다.")
                            else -> mutableState.value = mutableState.value.copy(status = "Saved Messages 응답이 올바르지 않습니다.", isLoading = false)
                        }
                    }
                })
                is TdApi.Error -> mainHandler.post { showError(response, "Telegram 계정 확인에 실패했습니다.") }
                else -> mainHandler.post { mutableState.value = mutableState.value.copy(status = "Telegram 계정 정보를 읽지 못했습니다.", isLoading = false) }
            }
        })
    }

    private fun toAudioItem(message: TdApi.Message): TelegramAudioItem? {
        val details = when (val content = message.content) {
            is TdApi.MessageAudio -> {
                val audio = content.audio
                Triple(audio.audio, audio.fileName.ifBlank { "${audio.title}.audio" }, audio.title to audio.performer)
            }
            is TdApi.MessageDocument -> {
                val document = content.document
                Triple(document.document, document.fileName, document.fileName.substringBeforeLast('.').ifBlank { document.fileName } to "")
            }
            else -> return null
        }
        val file = details.first
        val fileName = details.second.ifBlank { "telegram-audio-${message.id}.audio" }
        val mimeType = when (val content = message.content) {
            is TdApi.MessageAudio -> content.audio.mimeType
            is TdApi.MessageDocument -> content.document.mimeType
            else -> ""
        }
        if (file.id <= 0 || !isAudioFile(fileName, mimeType)) return null
        val (title, performer) = details.third
        return TelegramAudioItem(
            messageId = message.id,
            fileId = file.id,
            fileName = fileName,
            title = title.ifBlank { fileName.substringBeforeLast('.') },
            performer = performer,
            dateSeconds = message.date,
            mimeType = mimeType
        )
    }

    private fun isAudioFile(name: String, mimeType: String): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return mimeType.startsWith("audio/", ignoreCase = true) || extension in AUDIO_EXTENSIONS
    }

    private fun showError(error: TdApi.Error, prefix: String) {
        mutableState.value = mutableState.value.copy(
            status = prefix,
            isLoading = false,
            error = "${error.message} (${error.code})"
        )
    }

    private companion object {
        const val HISTORY_PAGE_SIZE = 100
        const val DOWNLOAD_PRIORITY = 32
        val AUDIO_EXTENSIONS = setOf("mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "wma", "aiff", "aif", "oga")
    }
}
