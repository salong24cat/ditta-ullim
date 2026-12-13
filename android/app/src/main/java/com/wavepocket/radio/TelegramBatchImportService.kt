package com.wavepocket.radio

import android.app.*
import android.content.*
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.File

/** User-initiated long transfer: foreground service survives dialog dismissal; queue and checkpoints survive process recreation. */
internal class TelegramBatchImportService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs by lazy { getSharedPreferences("telegram_batch_import", MODE_PRIVATE) }
    private val notificationId = 43821
    @Volatile private var cancelling = false
    @Volatile private var running = false

    override fun onCreate() { super.onCreate(); createChannel() }
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            cancelling = true
            synchronized(QUEUE_LOCK) { persist(emptyList()); prefs.edit().remove(KEY_COMPLETED).commit() }
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(startId)
            return START_NOT_STICKY
        }
        cancelling = false
        startForeground(notificationId, notification("Telegram 가져오기 준비 중", 0, 0, true))
        val incoming = intent?.getStringExtra(EXTRA_ITEMS)?.let(TelegramBatchImportQueue::decode).orEmpty()
        if (incoming.isNotEmpty()) mergeAndPersist(incoming)
        if (!running) {
            val pending = load()
            if (pending.isEmpty()) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(startId); return START_NOT_STICKY }
            running = true
            scope.launch { try { runQueue(startId) } finally { running = false } }
        }
        return START_REDELIVER_INTENT
    }

    private suspend fun runQueue(startId: Int) {
        val client = (application as WavePocketApplication).telegramSavedMessagesClient
        client.start()
        var items = load()
        val completed = loadCompleted().toMutableSet()
        var done = TelegramBatchImportQueue.completedCount(items, completed)
        update("Telegram 인증/연결 대기 중", done, items.size, true)
        while (!cancelling) {
            items = load() // include requests appended while the service is running
            val item = items.firstOrNull { it.messageId !in completed } ?: break
            val stableTrackId = telegramTrackId(item)
            val alreadyStored = AppStorage(this).load().tracks.firstOrNull { it.id == stableTrackId }
                ?.let { track -> runCatching {
                    contentResolver.openFileDescriptor(android.net.Uri.parse(track.uri), "r")?.use { true } ?: false
                }.getOrDefault(false) } == true
            if (alreadyStored) {
                completed += item.messageId
                synchronized(QUEUE_LOCK) { prefs.edit().putString(KEY_COMPLETED, completed.joinToString(",")).commit() }
                done++
                continue
            }
            var failure: Throwable? = null
            var copied = false
            repeat(60) { attempt ->
                if (cancelling || copied) return@repeat
                try {
                    val source = client.downloadAudio(item, File(filesDir, "telegram-imports"))
                    publish(source, item)
                    // Keep the downloaded source intact: it may be reused by Telegram/cache callers.
                    copied = true
                } catch (e: CancellationException) { throw e }
                catch (e: Throwable) { failure = e; delay((1000L + attempt * 500L).coerceAtMost(8000L)) }
            }
            if (cancelling) break
            if (copied) {
                completed += item.messageId
                synchronized(QUEUE_LOCK) { prefs.edit().putString(KEY_COMPLETED, completed.joinToString(",")).commit() }
                done++
            }
            update(if (copied) "가져옴: ${item.title}" else "실패: ${item.title} — ${failure?.localizedMessage ?: "오류"}", done, items.size, true)
            if (!copied) break // retain unfinished item; explicit retry/restart can resume it
        }
        items = load()
        done = TelegramBatchImportQueue.completedCount(items, completed)
        if (!cancelling && items.isNotEmpty() && done >= items.size) {
            val cleared = synchronized(QUEUE_LOCK) {
                val latest = load()
                if (TelegramBatchImportQueue.completedCount(latest, completed) >= latest.size) {
                    persist(emptyList()); prefs.edit().remove(KEY_COMPLETED).commit(); true
                } else false
            }
            if (!cleared) { update("새 항목 대기 중", done, items.size, true); stopSelf(startId); return }
            update("가져오기 완료 ($done/${items.size}) — 음악 폴더에서 확인하세요", done, items.size, false)
            delay(5000)
        } else if (!cancelling && items.isNotEmpty()) {
            update("가져오기 일시 중단됨 ($done/${items.size}); 앱에서 다시 시작할 수 있습니다", done, items.size, false)
        }
        stopForeground(STOP_FOREGROUND_DETACH)
        stopSelf(startId)
    }

    private fun publish(source: File, item: TelegramAudioItem) {
        val resolver = contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val displayName = TelegramBatchImportQueue.mediaStoreDisplayName(item)

        // Recover a row created before process death rather than inserting another visible copy.
        val existingUri = runCatching { findMediaStoreUri(collection, displayName) }.getOrNull()
        if (existingUri != null) {
            val complete = runCatching {
                resolver.openFileDescriptor(existingUri, "r")?.use { descriptor ->
                    source.length() > 0L && descriptor.statSize == source.length()
                } ?: false
            }.getOrDefault(false)
            if (complete) {
                registerTrack(existingUri, item)
                return
            }
            resolver.delete(existingUri, null, null)
        }

        val values = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType.ifBlank { "audio/*" })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Music/Ditta Ullim/Telegram")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                val musicDirectory = File(
                    android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC),
                    "Ditta Ullim/Telegram"
                )
                if (!musicDirectory.exists() && !musicDirectory.mkdirs()) error("공개 음악 폴더를 만들 수 없습니다")
                put(MediaStore.MediaColumns.DATA, File(musicDirectory, displayName).absolutePath)
            }
        }
        val uri = resolver.insert(collection, values) ?: error("MediaStore에 항목을 만들지 못했습니다")
        try {
            val output = resolver.openOutputStream(uri, "w") ?: error("MediaStore 파일을 열 수 없습니다")
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val published = android.content.ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                check(resolver.update(uri, published, null, null) > 0) { "MediaStore 항목을 게시하지 못했습니다" }
            }
            registerTrack(uri, item)
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    private fun findMediaStoreUri(collection: android.net.Uri, displayName: String): android.net.Uri? =
        contentResolver.query(
            collection,
            arrayOf(MediaStore.Audio.Media._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
            arrayOf(displayName),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) android.content.ContentUris.withAppendedId(collection, cursor.getLong(0)) else null
        }

    private fun registerTrack(uri: android.net.Uri, item: TelegramAudioItem) {
        val metadata = runCatching { readTrackMetadata(this, uri) }.getOrElse {
            LocalTrack(uri = uri.toString(), title = item.title, artist = item.performer.ifBlank { "알 수 없는 아티스트" })
        }
        AppStorage(this).addImportedTrack(metadata.copy(
            id = TelegramBatchImportQueue.trackId(item),
            uri = uri.toString(),
            title = item.title.ifBlank { metadata.title },
            artist = item.performer.ifBlank { metadata.artist },
            mimeType = item.mimeType.takeIf(String::isNotBlank) ?: metadata.mimeType,
            fileName = TelegramBatchImportQueue.sourceFileName(item)
        ))
    }

    private fun telegramTrackId(item: TelegramAudioItem) = TelegramBatchImportQueue.trackId(item)

    private fun update(text: String, done: Int, total: Int, ongoing: Boolean) {
        getSystemService(NotificationManager::class.java).notify(notificationId, notification(text, done, total, ongoing))
    }
    private fun notification(text: String, done: Int, total: Int, ongoing: Boolean) = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(android.R.drawable.stat_sys_download).setColor(0xFF2FE3B4.toInt()).setContentTitle("디따울림 · Telegram 가져오기")
        .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setProgress(total, done.coerceAtMost(total), total == 0).setOngoing(ongoing).setOnlyAlertOnce(true)
        .addAction(0, "취소", PendingIntent.getService(this, 93, Intent(this, TelegramBatchImportService::class.java).setAction(ACTION_CANCEL), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        .build()
    private fun createChannel() { if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "Telegram 가져오기", NotificationManager.IMPORTANCE_LOW)) }
    private fun persist(items: List<TelegramAudioItem>) { prefs.edit().putString(KEY_ITEMS, TelegramBatchImportQueue.encode(items)).commit() }
    private fun load() = TelegramBatchImportQueue.decode(prefs.getString(KEY_ITEMS, null))
    private fun loadCompleted(): Set<Long> = prefs.getString(KEY_COMPLETED, null)?.split(',')?.mapNotNull(String::toLongOrNull)?.toSet().orEmpty()
    private fun mergeAndPersist(items: List<TelegramAudioItem>) = synchronized(QUEUE_LOCK) {
        persist(TelegramBatchImportQueue.merge(load(), items))
    }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    companion object {
        const val ACTION_CANCEL = "com.wavepocket.radio.TELEGRAM_IMPORT_CANCEL"
        private const val CHANNEL = "telegram_import"
        private const val EXTRA_ITEMS = "items"
        private const val KEY_ITEMS = "items"
        private const val KEY_COMPLETED = "completed"
        private val QUEUE_LOCK = Any()
        fun enqueue(context: Context, items: List<TelegramAudioItem>) {
            if (items.isEmpty()) return
            val appContext = context.applicationContext
            val preferences = appContext.getSharedPreferences("telegram_batch_import", Context.MODE_PRIVATE)
            val json = synchronized(QUEUE_LOCK) {
                val merged = TelegramBatchImportQueue.merge(
                    TelegramBatchImportQueue.decode(preferences.getString(KEY_ITEMS, null)), items
                )
                // Synchronous commit ensures queued work exists before the dialog/activity can disappear.
                preferences.edit().putString(KEY_ITEMS, TelegramBatchImportQueue.encode(merged)).commit()
                TelegramBatchImportQueue.encode(merged)
            }
            val intent = Intent(appContext, TelegramBatchImportService::class.java).putExtra(EXTRA_ITEMS, json)
            if (Build.VERSION.SDK_INT >= 26) appContext.startForegroundService(intent) else appContext.startService(intent)
        }
    }
}
