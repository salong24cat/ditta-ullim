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
