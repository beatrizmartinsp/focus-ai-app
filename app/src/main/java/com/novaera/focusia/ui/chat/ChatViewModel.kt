package com.novaera.focusia.ui.chat

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novaera.focusia.data.chat.ChatError
import com.novaera.focusia.data.chat.ChatException
import com.novaera.focusia.data.chat.ChatMessage
import com.novaera.focusia.data.chat.ChatRepository
import com.novaera.focusia.data.chat.ChatRole
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

/** Max message length accepted by the backend. */
const val MAX_MESSAGE_LENGTH = 4000

/** Max title length the server derives from the first message. */
private const val TITLE_LENGTH = 80

sealed interface SendStatus {
    data object Sent : SendStatus
    data object Sending : SendStatus
    data class Failed(val error: ChatError) : SendStatus
}

data class ChatItem(
    /** Stable local key for the LazyColumn. */
    val key: Long,
    val role: ChatRole,
    val text: String,
    val createdAt: Instant?,
    val status: SendStatus = SendStatus.Sent,
)

data class ChatUiState(
    val sessionId: Long? = null,
    val title: String? = null,
    /** Loading the history of an existing session. */
    val loading: Boolean = false,
    /** Loading the history failed (full-screen error + Retry). */
    val loadError: ChatError? = null,
    val items: List<ChatItem> = emptyList(),
    /** A message is waiting for the assistant: show "typing…" and disable Send. */
    val sending: Boolean = false,
    /** The session was deleted on the server (404): go back to the list. */
    val sessionGone: Boolean = false,
)

class ChatViewModel(
    private val savedState: SavedStateHandle,
    private val repository: ChatRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(
        ChatUiState(sessionId = savedState[KEY_SESSION_ID], title = savedState[KEY_TITLE])
    )
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var nextKey = 0L
    private var loadJob: Job? = null

    init {
        if (_state.value.sessionId != null) loadHistory()
    }

    fun loadHistory() {
        val id = _state.value.sessionId ?: return
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, loadError = null) }
            try {
                val messages = repository.messages(id)
                // Keep any local not-yet-sent bubbles after the server history.
                _state.update { s ->
                    s.copy(
                        loading = false,
                        items = messages.map { it.toItem() } + s.items.filter { it.status != SendStatus.Sent },
                    )
                }
            } catch (e: ChatException) {
                Log.w(TAG, "Loading messages of $id failed", e)
                _state.update {
                    if (e.error == ChatError.NotFound) it.copy(loading = false, sessionGone = true)
                    else it.copy(loading = false, loadError = e.error)
                }
            }
        }
    }

    /** Returns true if the message was accepted (so the UI can clear the input). */
    fun send(text: String): Boolean {
        val content = text.trim()
        val s = _state.value
        if (!canSend(content, s)) return false
        // A failed message was never saved on the server: drop it rather than reorder the history.
        val item = ChatItem(nextKey++, ChatRole.User, content, Instant.now(), SendStatus.Sending)
        _state.update { it.copy(items = it.items.filter { i -> i.status !is SendStatus.Failed } + item) }
        submit(item)
        return true
    }

    /** Re-sends the same text of a failed message. */
    fun retry(key: Long) {
        val item = _state.value.items.find { it.key == key } ?: return
        if (item.status !is SendStatus.Failed || _state.value.sending || _state.value.loading) return
        submit(item)
    }

    private fun submit(item: ChatItem) {
        _state.update { it.copy(sending = true, items = it.items.replace(item.key) { i -> i.copy(status = SendStatus.Sending) }) }
        viewModelScope.launch {
            try {
                // Create the session lazily, on the first message, so no empty sessions are left behind.
                val sessionId = _state.value.sessionId ?: repository.createSession().id.also { id ->
                    savedState[KEY_SESSION_ID] = id
                    _state.update { it.copy(sessionId = id) }
                }
                val reply = repository.send(sessionId, item.text)
                val serverItems = reply.messages.map { it.toItem() }.ifEmpty {
                    listOf(
                        item.copy(key = nextKey++, status = SendStatus.Sent),
                        ChatItem(nextKey++, ChatRole.Assistant, reply.reply, Instant.now()),
                    )
                }
                _state.update { s ->
                    val index = s.items.indexOfFirst { it.key == item.key }
                    val items = if (index < 0) s.items + serverItems
                    else s.items.subList(0, index) + serverItems + s.items.subList(index + 1, s.items.size)
                    s.copy(sending = false, items = items, title = s.title ?: item.text.take(TITLE_LENGTH).also {
                        savedState[KEY_TITLE] = it
                    })
                }
            } catch (e: ChatException) {
                Log.w(TAG, "Sending message failed (${e.error})", e)
                _state.update {
                    if (e.error == ChatError.NotFound) it.copy(sending = false, sessionGone = true)
                    else it.copy(
                        sending = false,
                        items = it.items.replace(item.key) { i -> i.copy(status = SendStatus.Failed(e.error)) },
                    )
                }
            }
        }
    }

    private fun ChatMessage.toItem() = ChatItem(nextKey++, role, text, createdAt)

    private fun List<ChatItem>.replace(key: Long, transform: (ChatItem) -> ChatItem) =
        map { if (it.key == key) transform(it) else it }

    companion object {
        private const val TAG = "ChatViewModel"
        /** Also the intent extra names: activity extras seed the SavedStateHandle. */
        const val KEY_SESSION_ID = "session_id"
        const val KEY_TITLE = "title"

        fun canSend(content: String, state: ChatUiState): Boolean =
            content.isNotEmpty() && content.length <= MAX_MESSAGE_LENGTH &&
                !state.sending && !state.loading && state.loadError == null

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(createSavedStateHandle(), ChatRepository.default) }
        }
    }
}
