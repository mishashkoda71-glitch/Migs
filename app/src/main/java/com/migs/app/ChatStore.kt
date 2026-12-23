package com.migs.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class LocalChat(val id: String, val title: String, val messages: List<LocalMessage>)
data class LocalMessage(val id: String, val text: String, val mine: Boolean, val createdAt: Long)

class ChatStore(context: Context) {
    private val prefs = context.getSharedPreferences("migs_local_chats", Context.MODE_PRIVATE)

    fun load(): List<LocalChat> {
        val raw = prefs.getString("chats", "[]") ?: "[]"
        val array = JSONArray(raw)
        return (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            val messagesJson = item.optJSONArray("messages") ?: JSONArray()
            val messages = (0 until messagesJson.length()).map { j ->
                val m = messagesJson.getJSONObject(j)
                LocalMessage(m.getString("id"), m.getString("text"), m.getBoolean("mine"), m.getLong("createdAt"))
            }
            LocalChat(item.getString("id"), item.getString("title"), messages)
        }
    }

    fun createChat(title: String): List<LocalChat> {
        val current = load().toMutableList()
        val normalized = title.trim()
        require(normalized.isNotEmpty()) { "Введите имя собеседника." }
        require(current.none { it.title.equals(normalized, ignoreCase = true) }) { "Такой чат уже существует." }
        current.add(0, LocalChat(java.util.UUID.randomUUID().toString(), normalized, emptyList()))
        save(current)
        return current
    }

    fun send(chatId: String, text: String): List<LocalChat> {
        val body = text.trim()
        require(body.isNotEmpty()) { "Сообщение пустое." }
        val updated = load().map { chat ->
            if (chat.id == chatId) chat.copy(
                messages = chat.messages + LocalMessage(
                    java.util.UUID.randomUUID().toString(), body, true, System.currentTimeMillis()
                )
            ) else chat
        }.sortedByDescending { it.messages.lastOrNull()?.createdAt ?: 0L }
        save(updated)
        return updated
    }

    private fun save(chats: List<LocalChat>) {
        val array = JSONArray()
        chats.forEach { chat ->
            val messages = JSONArray()
            chat.messages.forEach { message ->
                messages.put(JSONObject()
                    .put("id", message.id)
                    .put("text", message.text)
                    .put("mine", message.mine)
                    .put("createdAt", message.createdAt))
            }
            array.put(JSONObject()
                .put("id", chat.id)
                .put("title", chat.title)
                .put("messages", messages))
        }
        check(prefs.edit().putString("chats", array.toString()).commit()) {
            "Не удалось сохранить переписки на устройстве."
        }
    }
}
