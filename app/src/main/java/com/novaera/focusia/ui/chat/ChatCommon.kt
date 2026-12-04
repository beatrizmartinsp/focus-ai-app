package com.novaera.focusia.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.novaera.focusia.R
import com.novaera.focusia.data.chat.ChatError
import com.novaera.focusia.ui.theme.TextMuted

@Composable
fun ChatError.message(): String = stringResource(
    when (this) {
        ChatError.NotFound -> R.string.chat_error_not_found
        ChatError.Invalid -> R.string.chat_error_invalid
        ChatError.Busy -> R.string.chat_error_busy
        ChatError.Server -> R.string.chat_error_server
        ChatError.Network -> R.string.chat_error_network
    }
)

/** Centered error message with a Retry button. */
@Composable
fun ChatErrorView(error: ChatError, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(error.message(), color = TextMuted, textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text(stringResource(R.string.chat_retry)) }
    }
}
