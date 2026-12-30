package com.example.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class PendingMessageStatus {
    QUEUED,
    SENDING,
    FAILED
}

data class PendingOutgoingMessage(
    val localId: String,
    val chatId: String,
    val text: String,
    val type: String = "text",
    val replyToId: String? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val disappearingTimerSeconds: Long = 0L,
    val status: PendingMessageStatus = PendingMessageStatus.QUEUED,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

class OfflineMessageQueue(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun loadAll(): List<PendingOutgoingMessage> {
        val raw = prefs.getString(KEY_QUEUE, null)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return decodePendingMessagesJson(raw)
    }

    @Synchronized
    fun saveAll(items: List<PendingOutgoingMessage>) {
        prefs.edit().putString(KEY_QUEUE, encodePendingMessagesJson(items)).apply()
    }

    @Synchronized
    fun enqueue(item: PendingOutgoingMessage): List<PendingOutgoingMessage> {
        val current = loadAll().filterNot { it.localId == item.localId } + item
        saveAll(current)
        return current
    }

    @Synchronized
    fun updateStatus(
        localId: String,
        status: PendingMessageStatus,
        errorMessage: String? = null
    ): List<PendingOutgoingMessage> {
        val updated = loadAll().map { msg ->
            if (msg.localId == localId) {
                msg.copy(status = status, errorMessage = errorMessage)
            } else {
                msg
            }
        }
        saveAll(updated)
        return updated
    }

    @Synchronized
    fun remove(localId: String): List<PendingOutgoingMessage> {
        val updated = loadAll().filterNot { it.localId == localId }
        saveAll(updated)
        return updated
    }

    companion object {
        private const val PREFS_NAME = "sat_offline_message_queue"
        private const val KEY_QUEUE = "pending_messages_json"

        fun encodePendingMessagesJson(items: List<PendingOutgoingMessage>): String {
            val arr = JSONArray()
            items.forEach { msg ->
                val obj = JSONObject()
                    .put("localId", msg.localId)
                    .put("chatId", msg.chatId)
                    .put("text", msg.text)
                    .put("type", msg.type)
                    .put("disappearingTimerSeconds", msg.disappearingTimerSeconds)
                    .put("status", msg.status.name)
                    .put("createdAtMs", msg.createdAtMs)
                msg.replyToId?.let { obj.put("replyToId", it) }
                msg.replyToText?.let { obj.put("replyToText", it) }
                msg.replyToSender?.let { obj.put("replyToSender", it) }
                msg.errorMessage?.let { obj.put("errorMessage", it) }
                arr.put(obj)
            }
            return arr.toString()
        }

        fun decodePendingMessagesJson(raw: String): List<PendingOutgoingMessage> {
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val localId = obj.optString("localId", "")
                        val chatId = obj.optString("chatId", "")
                        val text = obj.optString("text", "")
                        if (localId.isBlank() || chatId.isBlank()) continue
                        val statusName = obj.optString("status", PendingMessageStatus.QUEUED.name)
                        val status = runCatching { PendingMessageStatus.valueOf(statusName) }
                            .getOrDefault(PendingMessageStatus.QUEUED)
                        add(
                            PendingOutgoingMessage(
                                localId = localId,
                                chatId = chatId,
                                text = text,
                                type = obj.optString("type", "text").ifBlank { "text" },
                                replyToId = obj.optString("replyToId").takeIf { it.isNotBlank() },
                                replyToText = obj.optString("replyToText").takeIf { it.isNotBlank() },
                                replyToSender = obj.optString("replyToSender").takeIf { it.isNotBlank() },
                                disappearingTimerSeconds = obj.optLong("disappearingTimerSeconds", 0L),
                                status = status,
                                errorMessage = obj.optString("errorMessage").takeIf { it.isNotBlank() },
                                createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
