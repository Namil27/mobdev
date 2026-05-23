package io.github.mobdev.data

data class ChatChannel(
    val id: String,
    val title: String
)

data class ChatMessage(
    val id: String,
    val author: String,
    val text: String?,
    val thumbUrl: String?,
    val imageUrl: String?,
    val createdAt: String?
)
