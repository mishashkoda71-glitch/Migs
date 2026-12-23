package com.migs.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class MigsApi(
    private val baseUrl: String = BuildConfig.MIGS_SUPABASE_URL.trimEnd('/'),
    private val publishableKey: String = BuildConfig.MIGS_SUPABASE_PUBLISHABLE_KEY
) {
    data class Session(val userId: String, val username: String, val accessToken: String, val expiresIn: Long)
    data class RemoteConversation(
        val id: String, val peerUsername: String, val lastMessage: String, val lastMessageAt: String?
    )
    data class RemoteMessage(
        val id: String, val conversationId: String, val senderId: String,
        val text: String, val createdAt: String
    )

    suspend fun register(username: String, password: String) = authenticate("auth/register", username, password)
    suspend fun login(username: String, password: String) = authenticate("auth/login", username, password)

    private suspend fun authenticate(path: String, username: String, password: String): Session {
        val result = request("POST", path, JSONObject().put("username", username).put("password", password), null)
        val user = result.getJSONObject("user")
        return Session(user.getString("id"), user.getString("username"),
            result.getString("accessToken"), result.optLong("expiresIn"))
    }

    suspend fun me(token: String) = request("GET", "me", null, token)

    suspend fun listConversations(token: String): List<RemoteConversation> {
        val items = request("GET", "conversations", null, token).optJSONArray("items") ?: JSONArray()
        return (0 until items.length()).map { i ->
            val item = items.getJSONObject(i)
            RemoteConversation(
                item.getString("id"), item.getString("peerUsername"),
                item.optString("lastMessage"), item.optString("lastMessageAt").takeIf { it.isNotBlank() }
            )
        }
    }

    suspend fun createDirectConversation(token: String, username: String): String =
        request("POST", "conversations/direct", JSONObject().put("username", username), token)
            .getString("conversationId")

    suspend fun sendMessage(token: String, conversationId: String, text: String): RemoteMessage {
        val payload = JSONObject().put("text", text).put("clientMessageId", UUID.randomUUID().toString())
        return request("POST", "conversations/$conversationId/messages", payload, token)
            .getJSONObject("message").toRemoteMessage()
    }

    suspend fun getMessages(token: String, conversationId: String, after: String? = null, limit: Int = 50): List<RemoteMessage> {
        val query = buildString {
            append("?limit=").append(limit.coerceIn(1, 100))
            if (!after.isNullOrBlank()) append("&after=").append(URLEncoder.encode(after, "UTF-8"))
        }
        val items = request("GET", "conversations/$conversationId/messages$query", null, token)
            .optJSONArray("items") ?: JSONArray()
        return (0 until items.length()).map { items.getJSONObject(it).toRemoteMessage() }
    }

    private suspend fun request(method: String, path: String, body: JSONObject?, token: String?): JSONObject =
        withContext(Dispatchers.IO) {
            val connection = URL("$baseUrl/functions/v1/migs-api/$path").openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 15_000
                connection.readTimeout = 20_000
                connection.setRequestProperty("apikey", publishableKey)
                connection.setRequestProperty("Accept", "application/json")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                if (!token.isNullOrBlank()) connection.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
                if (status !in 200..299) {
                    throw MigsApiException(status, json.optString("error").ifBlank { "Ошибка сервера Migs." })
                }
                json
            } finally {
                connection.disconnect()
            }
        }

    private fun JSONObject.toRemoteMessage() = RemoteMessage(
        getString("id"), getString("conversation_id"), getString("sender_id"),
        getString("body"), getString("created_at")
    )
}

class MigsApiException(val statusCode: Int, message: String) : Exception(message)
