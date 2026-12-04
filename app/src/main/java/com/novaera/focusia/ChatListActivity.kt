package com.novaera.focusia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.novaera.focusia.ui.chat.ChatListScreen
import com.novaera.focusia.ui.chat.ChatListViewModel
import com.novaera.focusia.ui.theme.FocusIATheme

/** List of the user's conversations with the AI assistant. */
class ChatListActivity : ComponentActivity() {
    private val viewModel: ChatListViewModel by viewModels { ChatListViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        setContent {
            FocusIATheme {
                val state by viewModel.state.collectAsState()
                ChatListScreen(
                    state = state,
                    onBack = ::finish,
                    onRefresh = { viewModel.refresh(pullToRefresh = true) },
                    onOpen = { startActivity(ChatActivity.intent(this, it.id, it.title)) },
                    onNewChat = { startActivity(ChatActivity.intent(this)) },
                    onDelete = viewModel::delete,
                    onErrorShown = viewModel::errorShown,
                )
            }
        }
    }

    /** Back from a chat: pick up new sessions, new titles and deleted (404) sessions. */
    override fun onRestart() {
        super.onRestart()
        viewModel.refresh()
    }
}
