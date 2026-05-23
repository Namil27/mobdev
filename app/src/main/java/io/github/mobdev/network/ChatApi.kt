package io.github.mobdev.network

import io.github.mobdev.data.ChatChannel
import io.github.mobdev.data.ChatMessage
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal const val CHAT_BASE_URL = "https://faerytea.name/"
private const val PAGE_SIZE = 20
private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

class ChatApi(
    private val baseUrl: String = CHAT_BASE_URL,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    data class Credentials(val login: String, val password: String)
    data class Session(val username: String, val token: String)

    suspend fun login(credentials: Credentials): Session {
        val body = JSONObject()
            .put("name", credentials.login)
            .put("pwd", credentials.password)
            .toString()
            .toRequestBody(jsonMediaType)
        val token = request("login", method = "POST", body = body).text().trim().trim('"')
        if (token.isBlank()) {
            throw IllegalStateException("Empty auth token")
        }
        return Session(credentials.login, token)
    }

    suspend fun logout(session: Session) {
        request("logout", method = "POST", token = session.token)
    }

    suspend fun getChannels(): List<ChatChannel> {
        return request("channels").array().mapStrings { name ->
            ChatChannel(id = name, title = name)
        }
    }

    suspend fun getMessages(
        session: Session,
        channelId: String,
        beforeMessageId: String?
    ): List<ChatMessage> {
        val url = urlBuilder()
            .addPathSegment("channel")
            .addPathSegment(channelId)
            .addQueryParameter("limit", PAGE_SIZE.toString())
            .apply {
                if (!beforeMessageId.isNullOrBlank()) {
                    addQueryParameter("lastKnownId", beforeMessageId)
                    addQueryParameter("reverse", "true")
                }
            }
            .build()
            .toString()
        return request(url, token = session.token, absoluteUrl = true).array().mapJsonObjects { item ->
            item.toChatMessage()
        }
    }

    suspend fun sendMessage(session: Session, channelId: String, text: String) {
        val body = JSONObject()
            .put("from", session.username)
            .put("to", channelId)
            .put("data", JSONObject().put("Text", JSONObject().put("text", text)))
            .toString()
            .toRequestBody(jsonMediaType)
        request("messages", method = "POST", body = body, token = session.token)
    }

    private fun request(
        path: String,
        method: String = "GET",
        body: RequestBody? = null,
        token: String? = null,
        absoluteUrl: Boolean = false
    ): JsonRoot {
        val url = if (absoluteUrl) path else resourceUrl(path)
        val requestBody = body ?: if (method == "POST") {
            ByteArray(0).toRequestBody()
        } else {
            null
        }
        val builder = Request.Builder()
            .url(url)
            .method(method, requestBody)
            .header("Accept", "application/json")
        if (!token.isNullOrBlank()) {
            builder.header("X-Auth-Token", token)
        }

        client.newCall(builder.build()).execute().use { response ->
            if (response.code == 401) {
                throw UnauthorizedException()
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val text = response.body?.string().orEmpty()
            return JsonRoot(text)
        }
    }

    private fun resourceUrl(path: String): String {
        return urlBuilder()
            .addPathSegments(path.trimStart('/'))
            .build()
            .toString()
    }

    private fun imageUrl(type: String, path: String): String {
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path
        }
        return urlBuilder()
            .addPathSegment(type)
            .addPathSegments(path)
            .build()
            .toString()
    }

    private fun urlBuilder(): HttpUrl.Builder {
        return baseUrl.toHttpUrl().newBuilder()
    }

    private fun JSONObject.toChatMessage(): ChatMessage {
        val data = optJSONObject("data")
        val text = data?.optJSONObject("Text")?.stringOrNull("text")
        val image = data?.optJSONObject("Image")?.stringOrNull("link")
        return ChatMessage(
            id = stringAny("id"),
            author = stringAny("from"),
            text = text,
            thumbUrl = image?.let { imageUrl("thumb", it) },
            imageUrl = image?.let { imageUrl("img", it) },
            createdAt = stringOrNull("time")
        )
    }
}

class UnauthorizedException : RuntimeException()

private class JsonRoot(raw: String) {
    private val value = raw.trim()

    fun text(): String = value

    fun array(): JSONArray {
        if (value.startsWith("[")) {
            return JSONArray(value)
        }
        val objectValue = JSONObject(value)
        return objectValue.optJSONArray("items")
            ?: objectValue.optJSONArray("channels")
            ?: objectValue.optJSONArray("messages")
            ?: JSONArray()
    }
}

private fun JSONArray.mapStrings(transform: (String) -> ChatChannel): List<ChatChannel> {
    return List(length()) { index -> transform(getString(index)) }
}

private fun <T> JSONArray.mapJsonObjects(transform: (JSONObject) -> T): List<T> {
    return List(length()) { index -> transform(getJSONObject(index)) }
}

private fun JSONObject.stringAny(vararg keys: String): String {
    return stringOrNull(*keys).orEmpty()
}

private fun JSONObject.stringOrNull(vararg keys: String): String? {
    for (key in keys) {
        if (!isNull(key)) {
            return optString(key).takeIf { it.isNotBlank() }
        }
    }
    return null
}
