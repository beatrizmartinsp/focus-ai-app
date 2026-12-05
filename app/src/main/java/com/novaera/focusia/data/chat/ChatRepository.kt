package com.novaera.focusia.data.chat

import com.novaera.focusia.BuildConfig
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

data class ChatSession(val id: Long, val title: String?, val createdAt: Instant?)

enum class ChatRole { User, Assistant }

data class ChatMessage(val role: ChatRole, val text: String, val createdAt: Instant?)

data class ChatReply(val reply: String, val messages: List<ChatMessage>)

/** Every way a chat request can fail, mapped from the HTTP status / exception. */
enum class ChatError {
    /** 404: the session no longer exists (e.g. deleted). */
    NotFound,
    /** 422: validation failed. The UI validates first, so this shouldn't happen. */
    Invalid,
    /** 429: the assistant is busy. */
    Busy,
    /** 500/502 and other server errors: AI service problem. */
    Server,
    /** No connection, connection refused or timeout. */
    Network,
}

class ChatException(val error: ChatError, val detail: String?, cause: Throwable?) :
    Exception(detail ?: error.name, cause)

/** The backend is the source of truth: no local cache. All methods throw [ChatException]. */
class ChatRepository(private val api: ChatApi) {

    suspend fun listSessions(): List<ChatSession> = call { api.listSessions().map { it.toModel() } }

    suspend fun createSession(): ChatSession = call { api.createSession().toModel() }

    suspend fun messages(sessionId: Long): List<ChatMessage> =
        call { api.listMessages(sessionId).map { it.toModel() } }

    suspend fun send(sessionId: Long, content: String): ChatReply = call {
        val dto = api.sendMessage(sessionId, SendMessageRequest(content))
        ChatReply(dto.reply, dto.messages.map { it.toModel() })
    }

    suspend fun deleteSession(sessionId: Long) = call {
        val response = api.deleteSession(sessionId)
        if (!response.isSuccessful) throw HttpException(response)
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        val detail = runCatching {
            e.response()?.errorBody()?.string()?.let { ChatApi.json.decodeFromString<ErrorDto>(it).detail }
        }.getOrNull()
        val error = when (e.code()) {
            404 -> ChatError.NotFound
            422 -> ChatError.Invalid
            429 -> ChatError.Busy
            else -> ChatError.Server
        }
        throw ChatException(error, detail, e)
    } catch (e: IOException) {
        throw ChatException(ChatError.Network, e.message, e)
    } catch (e: Exception) {
        // Malformed JSON etc.: treat as a server problem.
        throw ChatException(ChatError.Server, e.message, e)
    }

    companion object {
        /** App-wide instance (the app has no DI framework yet). */
        val default: ChatRepository by lazy { ChatRepository(ChatApi.create(BuildConfig.API_BASE_URL)) }
    }
}

private fun ChatSessionDto.toModel() = ChatSession(id, title?.takeIf { it.isNotBlank() }, parseUtc(createdAt))

private fun ChatMessageDto.toModel() = ChatMessage(
    role = if (role == "user") ChatRole.User else ChatRole.Assistant,
    text = text,
    createdAt = parseUtc(createdAt),
)

/** ISO-8601; timestamps without an offset are treated as UTC. */
internal fun parseUtc(value: String): Instant? =
    runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
        ?: runCatching { LocalDateTime.parse(value).toInstant(ZoneOffset.UTC) }.getOrNull()
