package io.github.mobdev

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.mobdev.data.ChatChannel
import io.github.mobdev.data.ChatMessage
import io.github.mobdev.network.ChatApi
import io.github.mobdev.network.UnauthorizedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private const val PREFS = "chat_credentials"
private const val LOGIN = "login"
private const val PASSWORD = "password"
private const val TOKEN = "token"
private const val CACHE_CHANNELS = "cache_channels"
private const val CACHE_MESSAGES_PREFIX = "cache_messages_"

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val api = ChatApi()
    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateOnlineState(true)
            continueLoading()
        }

        override fun onLost(network: Network) {
            updateOnlineState(isNetworkAvailable())
        }

        override fun onUnavailable() {
            updateOnlineState(false)
        }
    }

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state

    init {
        _state.update {
            it.copy(
                isOnline = isNetworkAvailable(),
                channels = loadCachedChannels()
            )
        }
        connectivityManager.registerNetworkCallback(
            NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build(),
            networkCallback
        )
        val login = prefs.getString(LOGIN, null)
        val password = prefs.getString(PASSWORD, null)
        val token = prefs.getString(TOKEN, null)
        if (!login.isNullOrBlank() && !password.isNullOrBlank()) {
            _state.update {
                it.copy(
                    login = login,
                    password = password,
                    token = token.orEmpty(),
                    screen = ChatScreen.Chats
                )
            }
            if (token.isNullOrBlank()) {
                signIn()
            } else {
                loadChannels()
            }
        }
    }

    fun setLogin(value: String) {
        _state.update { it.copy(login = value) }
    }

    fun setPassword(value: String) {
        _state.update { it.copy(password = value) }
    }

    fun signIn() {
        val current = _state.value
        if (current.login.isBlank() || current.password.isBlank()) {
            _state.update { it.copy(error = "Введите логин и пароль") }
            return
        }
        request(
            loading = true,
            block = { api.login(current.credentials) },
            onSuccess = { session ->
                prefs.edit()
                    .putString(LOGIN, current.login)
                    .putString(PASSWORD, current.password)
                    .putString(TOKEN, session.token)
                    .apply()
                _state.update {
                    it.copy(token = session.token, screen = ChatScreen.Chats, isLoading = false)
                }
                loadChannels()
            }
        )
    }

    fun signOut() {
        val session = _state.value.sessionOrNull
        if (session != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { api.logout(session) }
            }
        }
        prefs.edit().clear().apply()
        _state.value = ChatUiState(screen = ChatScreen.Login)
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun openChat(channel: ChatChannel) {
        val cachedMessages = loadCachedMessages(channel.id)
        _state.update {
            it.copy(
                selectedChannelId = channel.id,
                screen = ChatScreen.Messages,
                fullImageUrl = null,
                messages = if (it.messages[channel.id].isNullOrEmpty() && cachedMessages.isNotEmpty()) {
                    it.messages + (channel.id to cachedMessages)
                } else {
                    it.messages
                }
            )
        }
        if (_state.value.messages[channel.id].isNullOrEmpty()) {
            loadMessages(channel.id)
        } else if (_state.value.isOnline) {
            loadMessages(channel.id)
        }
    }

    fun loadMoreMessages() {
        val channelId = _state.value.selectedChannelId ?: return
        loadMessages(channelId, append = true)
    }

    fun setDraft(text: String) {
        _state.update { it.copy(draft = text) }
    }

    fun sendMessage() {
        val current = _state.value
        val channelId = current.selectedChannelId ?: return
        val text = current.draft.trim()
        if (text.isEmpty()) {
            return
        }
        if (!current.isOnline) {
            _state.update { it.copy(error = "Нет сети. Отправка сообщений временно недоступна.") }
            return
        }
        request(
            loading = false,
            block = { api.sendMessage(current.session, channelId, text) },
            onSuccess = {
                _state.update { state ->
                    state.copy(
                        draft = "",
                        messages = state.messages - channelId
                    )
                }
                loadMessages(channelId)
            }
        )
    }

    fun openImage(url: String) {
        _state.update { it.copy(screen = ChatScreen.Image, fullImageUrl = url) }
    }

    fun handleBack(): Boolean {
        val current = _state.value
        return when {
            current.screen == ChatScreen.Image -> {
                _state.update { it.copy(screen = ChatScreen.Messages, fullImageUrl = null) }
                true
            }

            current.screen == ChatScreen.Messages -> {
                _state.update { it.copy(screen = ChatScreen.Chats, selectedChannelId = null) }
                true
            }

            current.selectedChannelId != null -> {
                _state.update { it.copy(selectedChannelId = null, screen = ChatScreen.Chats) }
                true
            }

            else -> false
        }
    }

    private fun loadChannels() {
        request(
            loading = true,
            block = { api.getChannels() },
            onSuccess = { channels ->
                saveCachedChannels(channels)
                _state.update {
                    it.copy(
                        channels = channels,
                        screen = ChatScreen.Chats,
                        isLoading = false
                    )
                }
            }
        )
    }

    private fun loadMessages(channelId: String, append: Boolean = false) {
        val before = if (append) {
            _state.value.messages[channelId]
                ?.mapNotNull { it.id.toLongOrNull() }
                ?.minOrNull()
                ?.toString()
        } else {
            null
        }
        request(
            loading = true,
            block = { api.getMessages(_state.value.session, channelId, before) },
            onSuccess = { page ->
                _state.update { current ->
                    val old = current.messages[channelId].orEmpty()
                    val combined = if (append) old + page else page + old
                    val messages = combined
                        .distinctBy { it.id }
                        .sortedBy { it.id.toLongOrNull() ?: Long.MAX_VALUE }
                    saveCachedMessages(channelId, messages)
                    current.copy(
                        messages = current.messages + (channelId to messages),
                        isLoading = false
                    )
                }
            }
        )
    }

    private fun <T> request(
        loading: Boolean,
        block: suspend () -> T,
        onSuccess: (T) -> Unit
    ) {
        if (!isNetworkAvailable()) {
            _state.update {
                it.copy(
                    isOnline = false,
                    isLoading = false,
                    error = if (it.hasCachedText) null else "Нет сети. Показаны только сохранённые данные."
                )
            }
            return
        }
        if (loading) {
            _state.update { it.copy(isLoading = true, error = null) }
        } else {
            _state.update { it.copy(error = null) }
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                onSuccess(block())
            } catch (_: UnauthorizedException) {
                prefs.edit().clear().apply()
                _state.update {
                    ChatUiState(
                        login = it.login,
                        error = "Неверный логин / пароль или сессия истекла."
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isOnline = isNetworkAvailable(),
                        error = "Не удалось связаться с сервером"
                    )
                }
            }
        }
    }

    override fun onCleared() {
        connectivityManager.unregisterNetworkCallback(networkCallback)
        super.onCleared()
    }

    private fun updateOnlineState(isOnline: Boolean) {
        _state.update { it.copy(isOnline = isOnline) }
    }

    private fun continueLoading() {
        val current = _state.value
        if (current.token.isBlank()) {
            return
        }
        loadChannels()
        current.selectedChannelId?.let { loadMessages(it) }
    }

    private fun isNetworkAvailable(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun saveCachedChannels(channels: List<ChatChannel>) {
        val json = JSONArray()
        channels.forEach { channel ->
            json.put(
                JSONObject()
                    .put("id", channel.id)
                    .put("title", channel.title)
            )
        }
        prefs.edit().putString(CACHE_CHANNELS, json.toString()).apply()
    }

    private fun loadCachedChannels(): List<ChatChannel> {
        val raw = prefs.getString(CACHE_CHANNELS, null) ?: return emptyList()
        return runCatching {
            val json = JSONArray(raw)
            List(json.length()) { index ->
                val item = json.getJSONObject(index)
                ChatChannel(
                    id = item.optString("id"),
                    title = item.optString("title")
                )
            }.filter { it.id.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun saveCachedMessages(channelId: String, messages: List<ChatMessage>) {
        val json = JSONArray()
        messages.forEach { message ->
            json.put(
                JSONObject()
                    .put("id", message.id)
                    .put("author", message.author)
                    .put("text", message.text)
                    .put("thumbUrl", message.thumbUrl)
                    .put("imageUrl", message.imageUrl)
                    .put("createdAt", message.createdAt)
            )
        }
        prefs.edit()
            .putString(CACHE_MESSAGES_PREFIX + channelId, json.toString())
            .apply()
    }

    private fun loadCachedMessages(channelId: String): List<ChatMessage> {
        val raw = prefs.getString(CACHE_MESSAGES_PREFIX + channelId, null) ?: return emptyList()
        return runCatching {
            val json = JSONArray(raw)
            List(json.length()) { index ->
                val item = json.getJSONObject(index)
                ChatMessage(
                    id = item.optString("id"),
                    author = item.optString("author"),
                    text = item.stringOrNull("text"),
                    thumbUrl = item.stringOrNull("thumbUrl"),
                    imageUrl = item.stringOrNull("imageUrl"),
                    createdAt = item.stringOrNull("createdAt")
                )
            }.filter { it.id.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(application) as T
        }
    }
}

enum class ChatScreen {
    Login,
    Chats,
    Messages,
    Image
}

data class ChatUiState(
    val login: String = "",
    val password: String = "",
    val screen: ChatScreen = ChatScreen.Login,
    val channels: List<ChatChannel> = emptyList(),
    val selectedChannelId: String? = null,
    val messages: Map<String, List<ChatMessage>> = emptyMap(),
    val draft: String = "",
    val token: String = "",
    val fullImageUrl: String? = null,
    val isLoading: Boolean = false,
    val isOnline: Boolean = true,
    val error: String? = null
) {
    val selectedChannel: ChatChannel?
        get() = channels.firstOrNull { it.id == selectedChannelId }

    val selectedMessages: List<ChatMessage>
        get() = messages[selectedChannelId].orEmpty()

    val credentials: ChatApi.Credentials
        get() = ChatApi.Credentials(login, password)

    val session: ChatApi.Session
        get() = ChatApi.Session(login, token)

    val sessionOrNull: ChatApi.Session?
        get() = token.takeIf { it.isNotBlank() }?.let { ChatApi.Session(login, it) }

    val hasCachedText: Boolean
        get() = channels.isNotEmpty() || messages.values.any { messages ->
            messages.any { !it.text.isNullOrBlank() }
        }
}

private fun JSONObject.stringOrNull(key: String): String? {
    return if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
}
