package com.novaera.focusia.ui.chat

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novaera.focusia.data.chat.ChatError
import com.novaera.focusia.data.chat.ChatException
import com.novaera.focusia.data.chat.ChatRepository
import com.novaera.focusia.data.chat.ChatSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatListUiState(
    val sessions: List<ChatSession> = emptyList(),
    /** First load (nothing to show yet). */
    val loading: Boolean = true,
    /** Pull-to-refresh in progress. */
    val refreshing: Boolean = false,
    /** Loading the list failed (shown full-screen if the list is empty). */
    val loadError: ChatError? = null,
    /** One-off error to show in a snackbar (e.g. a failed delete). Cleared with [ChatListViewModel.errorShown]. */
    val transientError: ChatError? = null,
)

class ChatListViewModel(private val repository: ChatRepository) : ViewModel() {

    private val _state = MutableStateFlow(ChatListUiState())
    val state: StateFlow<ChatListUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(pullToRefresh = false)
    }

    /** Pull-to-refresh, Retry, or coming back from a chat. */
    fun refresh(pullToRefresh: Boolean = false) = load(pullToRefresh)

    private fun load(pullToRefresh: Boolean) {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _state.update {
                it.copy(loading = it.sessions.isEmpty() && !pullToRefresh, refreshing = pullToRefresh, loadError = null)
            }
            try {
                val sessions = repository.listSessions()
                _state.update { it.copy(sessions = sessions, loading = false, refreshing = false) }
            } catch (e: ChatException) {
                Log.w(TAG, "Loading sessions failed", e)
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        loadError = e.error,
                        // Keep showing stale rows; tell the user via snackbar.
                        transientError = if (it.sessions.isNotEmpty()) e.error else null,
                    )
                }
            }
        }
    }

    /** Called after the user confirmed the deletion. */
    fun delete(sessionId: Long) {
        viewModelScope.launch {
            try {
                repository.deleteSession(sessionId)
                removeLocally(sessionId)
            } catch (e: ChatException) {
                if (e.error == ChatError.NotFound) {
                    removeLocally(sessionId) // Already gone: same result.
                } else {
                    Log.w(TAG, "Deleting session $sessionId failed", e)
                    _state.update { it.copy(transientError = e.error) }
                }
            }
        }
    }

    fun errorShown() = _state.update { it.copy(transientError = null) }

    private fun removeLocally(sessionId: Long) =
        _state.update { s -> s.copy(sessions = s.sessions.filterNot { it.id == sessionId }) }

    companion object {
        private const val TAG = "ChatListViewModel"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatListViewModel(ChatRepository.default) }
        }
    }
}
