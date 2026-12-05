package com.novaera.focusia.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaera.focusia.R
import com.novaera.focusia.data.chat.ChatSession
import com.novaera.focusia.ui.components.focusCard
import com.novaera.focusia.ui.theme.FocusIATheme
import com.novaera.focusia.ui.theme.TextMuted
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    state: ChatListUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (ChatSession) -> Unit,
    onNewChat: () -> Unit,
    onDelete: (Long) -> Unit,
    onErrorShown: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val transientMessage = state.transientError?.message()
    LaunchedEffect(state.transientError) {
        if (transientMessage != null) {
            snackbar.showSnackbar(transientMessage)
            onErrorShown()
        }
    }
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.chat_assistant)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.chat_back))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewChat,
                icon = { Icon(painterResource(R.drawable.ic_add), null) },
                text = { Text(stringResource(R.string.chat_new)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            // Every state is a LazyColumn so pull-to-refresh works on all of them.
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    state.loading -> item {
                        Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.sessions.isEmpty() && state.loadError != null -> item {
                        ChatErrorView(state.loadError, onRetry = onRefresh, modifier = Modifier.fillParentMaxSize())
                    }
                    state.sessions.isEmpty() -> item {
                        EmptyIntro(Modifier.fillParentMaxSize())
                    }
                    else -> items(state.sessions, key = { it.id }) { session ->
                        SessionRow(
                            session = session,
                            onClick = { onOpen(session) },
                            onDelete = { pendingDeleteId = session.id },
                        )
                    }
                }
            }
        }
    }

    val toDelete = state.sessions.find { it.id == pendingDeleteId }
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.chat_delete_title)) },
            text = { Text(stringResource(R.string.chat_delete_body, toDelete.displayTitle())) },
            confirmButton = {
                TextButton(onClick = { onDelete(toDelete.id); pendingDeleteId = null }) {
                    Text(stringResource(R.string.chat_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.chat_cancel)) }
            },
        )
    }
}

@Composable
private fun ChatSession.displayTitle() = title ?: stringResource(R.string.chat_new_conversation)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionRow(session: ChatSession, onClick: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .focusCard()
            .combinedClickable(onClick = onClick, onLongClick = onDelete)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = session.displayTitle(),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            session.createdAt?.let {
                Text(relativeDate(it), color = TextMuted, fontSize = 13.sp)
            }
        }
        IconButton(onClick = onDelete) {
            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.chat_delete), tint = TextMuted)
        }
    }
}

/** Portuguese relative date ("agora", "há 5 min", "ontem", "12/03/2026"), whatever the device language. */
private fun relativeDate(instant: Instant): String {
    val now = Instant.now()
    val minutes = Duration.between(instant, now).toMinutes()
    val zone = ZoneId.systemDefault()
    val days = ChronoUnit.DAYS.between(instant.atZone(zone).toLocalDate(), now.atZone(zone).toLocalDate())
    return when {
        minutes < 1 -> "agora"
        minutes < 60 -> "há $minutes min"
        days == 0L -> "há ${minutes / 60} h"
        days == 1L -> "ontem"
        days < 7 -> "há $days dias"
        else -> instant.atZone(zone).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    }
}

@Composable
private fun EmptyIntro(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(R.drawable.ic_chat), null, tint = TextMuted)
        Text(
            stringResource(R.string.chat_list_empty_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.chat_list_empty_body),
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E15)
@Composable
private fun ChatListPreview() {
    FocusIATheme {
        ChatListScreen(
            state = ChatListUiState(
                loading = false,
                sessions = listOf(
                    ChatSession(2, "What should I do first today?", Instant.now().minusSeconds(600)),
                    ChatSession(1, null, Instant.now().minusSeconds(90_000)),
                ),
            ),
            onBack = {}, onRefresh = {}, onOpen = {}, onNewChat = {}, onDelete = {}, onErrorShown = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E15)
@Composable
private fun ChatListEmptyPreview() {
    FocusIATheme {
        ChatListScreen(
            state = ChatListUiState(loading = false),
            onBack = {}, onRefresh = {}, onOpen = {}, onNewChat = {}, onDelete = {}, onErrorShown = {},
        )
    }
}
