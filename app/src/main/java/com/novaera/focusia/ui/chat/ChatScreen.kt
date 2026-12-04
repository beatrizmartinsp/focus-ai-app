package com.novaera.focusia.ui.chat

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.novaera.focusia.data.chat.ChatError
import com.novaera.focusia.data.chat.ChatRole
import com.novaera.focusia.ui.theme.CardBackground
import com.novaera.focusia.ui.theme.CardBorder
import com.novaera.focusia.ui.theme.ChipPurpleBackground
import com.novaera.focusia.ui.theme.FocusIATheme
import com.novaera.focusia.ui.theme.TextMuted
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val TYPING_KEY = "typing"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    state: ChatUiState,
    onBack: () -> Unit,
    onSend: (String) -> Boolean,
    onRetry: (Long) -> Unit,
    onReload: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        // safeDrawing includes the IME, so the input bar stays above the keyboard.
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.title ?: stringResource(R.string.chat_new_conversation),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.chat_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.loadError != null -> ChatErrorView(
                        state.loadError, onRetry = onReload, modifier = Modifier.align(Alignment.Center),
                    )
                    state.items.isEmpty() && !state.sending -> Suggestions(
                        onPick = { onSend(it) },
                        modifier = Modifier.align(Alignment.Center),
                    )
                    else -> Messages(state, onRetry)
                }
            }
            InputBar(
                text = input,
                onTextChange = { input = it },
                canSend = ChatViewModel.canSend(input.trim(), state),
                onSend = { if (onSend(input)) input = "" },
            )
        }
    }
}

@Composable
private fun Messages(state: ChatUiState, onRetry: (Long) -> Unit) {
    val listState = rememberLazyListState()
    val count = state.items.size + if (state.sending) 1 else 0
    // Follow the conversation: scroll to the newest message / the typing indicator.
    LaunchedEffect(count, state.items.lastOrNull()?.status) {
        if (count > 0) listState.animateScrollToItem(count - 1)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(state.items, key = { it.key }) { item ->
            MessageBubble(item, onRetry = { onRetry(item.key) }, retryEnabled = !state.sending)
        }
        if (state.sending) item(key = TYPING_KEY) { TypingBubble() }
    }
}

private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

private fun Instant.localTime(): String = timeFormatter.format(atZone(ZoneId.systemDefault()))

private val UserBubbleShape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
private val AssistantBubbleShape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)

@Composable
private fun MessageBubble(item: ChatItem, onRetry: () -> Unit, retryEnabled: Boolean) {
    val isUser = item.role == ChatRole.User
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        val bubble = Modifier
            .widthIn(max = 320.dp)
            .then(
                if (isUser) Modifier.background(ChipPurpleBackground, UserBubbleShape)
                else Modifier.background(CardBackground, AssistantBubbleShape).border(1.dp, CardBorder, AssistantBubbleShape)
            )
            .alpha(if (item.status == SendStatus.Sending) 0.7f else 1f)
            .padding(horizontal = 14.dp, vertical = 10.dp)
        Box(bubble) {
            // Markdown isn't rendered (no renderer in the app yet): show the text as-is, selectable.
            SelectionContainer { Text(item.text, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp) }
        }
        when (val status = item.status) {
            is SendStatus.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.chat_not_sent) + " · " + status.error.message(),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TextButton(onClick = onRetry, enabled = retryEnabled) { Text(stringResource(R.string.chat_retry)) }
            }
            else -> item.createdAt?.let {
                Text(it.localTime(), color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
private fun TypingBubble() {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        modifier = Modifier
            .background(CardBackground, AssistantBubbleShape)
            .border(1.dp, CardBorder, AssistantBubbleShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.chat_typing), color = TextMuted, fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        repeat(3) { i ->
            val alpha by transition.animateFloat(
                initialValue = 0.2f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(600, delayMillis = i * 200), RepeatMode.Reverse),
                label = "dot$i",
            )
            Box(
                Modifier
                    .padding(horizontal = 2.dp)
                    .size(6.dp)
                    .alpha(alpha)
                    .background(TextMuted, CircleShape)
            )
        }
    }
}

@Composable
private fun Suggestions(onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val suggestions = listOf(
        stringResource(R.string.chat_suggestion_first),
        stringResource(R.string.chat_suggestion_pending),
        stringResource(R.string.chat_suggestion_weather),
    )
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_chat), null, tint = TextMuted)
        Text(stringResource(R.string.chat_empty_title), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.chat_empty_body), color = TextMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.size(8.dp))
        suggestions.forEach { text ->
            SuggestionChip(onClick = { onPick(text) }, label = { Text(text) })
        }
    }
}

@Composable
private fun InputBar(text: String, onTextChange: (String) -> Unit, canSend: Boolean, onSend: () -> Unit) {
    val length = text.trim().length
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.chat_input_hint)) },
            maxLines = 5,
            shape = RoundedCornerShape(24.dp),
            isError = length > MAX_MESSAGE_LENGTH,
            supportingText = if (length > MAX_MESSAGE_LENGTH - 200) {
                { Text(stringResource(R.string.chat_char_count, length, MAX_MESSAGE_LENGTH)) }
            } else null,
        )
        Spacer(Modifier.width(8.dp))
        FilledIconButton(onClick = onSend, enabled = canSend) {
            Icon(painterResource(R.drawable.ic_send), stringResource(R.string.chat_send))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E15)
@Composable
private fun ChatScreenPreview() {
    val now = Instant.now()
    FocusIATheme {
        ChatScreen(
            state = ChatUiState(
                sessionId = 1,
                title = "What should I do first today?",
                items = listOf(
                    ChatItem(0, ChatRole.User, "What should I do first today?", now),
                    ChatItem(1, ChatRole.Assistant, "You have 3 pending tasks. Start with the report due at 11:00.", now),
                    ChatItem(2, ChatRole.User, "And the weather?", now, SendStatus.Failed(ChatError.Network)),
                ),
            ),
            onBack = {}, onSend = { true }, onRetry = {}, onReload = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E15)
@Composable
private fun ChatScreenEmptyPreview() {
    FocusIATheme {
        ChatScreen(ChatUiState(), onBack = {}, onSend = { true }, onRetry = {}, onReload = {})
    }
}
