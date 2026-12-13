package com.wavepocket.radio

import org.json.JSONArray
import org.json.JSONObject

/** Stable persisted representation for Telegram queue items; message/file IDs are Telegram-owned identifiers. */
internal object TelegramBatchImportQueue {
    /** Keep the first copy of each Telegram message when retries or multiple batches overlap. */
    fun merge(existing: List<TelegramAudioItem>, incoming: List<TelegramAudioItem>): List<TelegramAudioItem> =
        (existing + incoming).distinctBy(TelegramAudioItem::messageId)

    fun completedCount(items: List<TelegramAudioItem>, completedMessageIds: Set<Long>): Int =
        items.count { it.messageId in completedMessageIds }

    fun trackId(item: TelegramAudioItem): String = "telegram-message-${item.messageId}"

    /** A deterministic, namespaced MediaStore name lets a retry recover a row created before a crash. */
    fun mediaStoreDisplayName(item: TelegramAudioItem): String {
        val basename = item.fileName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001f]"), "_")
            .ifBlank { "audio-${item.messageId}.audio" }
        val prefix = "ditta-telegram-${item.messageId}-"
        val maxBaseLength = (120 - prefix.length).coerceAtLeast(1)
        val extension = basename.substringAfterLast('.', "")
            .takeIf { it.isNotBlank() && it.length <= 12 }?.let { ".$it" }.orEmpty()
        val trimmed = if (basename.length <= maxBaseLength) basename else
            basename.take((maxBaseLength - extension.length).coerceAtLeast(1)) + extension
        return prefix + trimmed
    }

    fun sourceFileName(item: TelegramAudioItem): String = item.fileName.substringAfterLast('/').substringAfterLast('\\')
        .replace(Regex("[\\u0000-\\u001f]"), "_")
        .take(120)
        .ifBlank { "telegram-audio-${item.messageId}.audio" }

    fun encode(items: List<TelegramAudioItem>): String = JSONArray().apply {
        items.forEach { put(JSONObject().put("m", it.messageId).put("f", it.fileId).put("n", it.fileName).put("t", it.title).put("p", it.performer).put("d", it.dateSeconds).put("y", it.mimeType)) }
    }.toString()

    fun decode(json: String?): List<TelegramAudioItem> = runCatching {
        val array = JSONArray(json)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            TelegramAudioItem(item.getLong("m"), item.getInt("f"), item.getString("n"), item.getString("t"), item.getString("p"), item.getInt("d"), item.getString("y"))
        }
    }.getOrDefault(emptyList())
}
