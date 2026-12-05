package com.novaera.focusia

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.novaera.focusia.ui.chat.ChatScreen
import com.novaera.focusia.ui.chat.ChatViewModel
import com.novaera.focusia.ui.theme.FocusIATheme

/**
 * One conversation with the AI assistant. Without a session id it starts in the "new" state:
 * the session is only created on the server when the first message is sent.
 */
class ChatActivity : ComponentActivity() {
    // Intent extras seed the ViewModel's SavedStateHandle (session id / title).
    private val viewModel: ChatViewModel by viewModels { ChatViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        setContent {
            FocusIATheme {
                val state by viewModel.state.collectAsState()
                // Session deleted elsewhere (404): back to the list, which refreshes on return.
                LaunchedEffect(state.sessionGone) { if (state.sessionGone) finish() }
                ChatScreen(
                    state = state,
                    onBack = ::finish,
                    onSend = viewModel::send,
                    onRetry = viewModel::retry,
                    onReload = viewModel::loadHistory,
                )
            }
        }
    }

    companion object {
        /** [sessionId] null = new conversation. */
        fun intent(context: Context, sessionId: Long? = null, title: String? = null): Intent =
            Intent(context, ChatActivity::class.java).apply {
                if (sessionId != null) putExtra(ChatViewModel.KEY_SESSION_ID, sessionId)
                if (title != null) putExtra(ChatViewModel.KEY_TITLE, title)
            }
    }
}
