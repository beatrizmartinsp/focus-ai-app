package com.novaera.focusia.data.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** DTOs mirroring the backend JSON exactly (see `/openapi.json` on the API). */

@Serializable
data class ChatSessionDto(
    val id: Long,
    val title: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class ChatMessageDto(
    /** "user" or "assistant". */
    val role: String,
    val text: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class ChatReplyDto(
    val reply: String,
    val messages: List<ChatMessageDto> = emptyList(),
)

@Serializable
data class CreateSessionRequest(
    val title: String? = null,
)

@Serializable
data class SendMessageRequest(
    val content: String,
)

@Serializable
data class ErrorDto(
    val detail: String? = null,
)
