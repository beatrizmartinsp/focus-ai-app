package com.novaera.focusia.ui.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaera.focusia.R
import com.novaera.focusia.data.tasks.TaskApi
import com.novaera.focusia.data.tasks.TaskError
import com.novaera.focusia.data.tasks.TaskItem
import com.novaera.focusia.ui.components.focusCard
import com.novaera.focusia.ui.home.TaskCheckbox
import com.novaera.focusia.ui.theme.FocusIATheme
import com.novaera.focusia.ui.theme.FocusPurpleLight
import com.novaera.focusia.ui.theme.TextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    state: TasksUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onFilter: (TaskFilter) -> Unit,
    onToggleDone: (TaskItem) -> Unit,
    onToggleImportant: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onNew: () -> Unit,
    onEditorChange: ((TaskEditorState) -> TaskEditorState) -> Unit,
    onSave: () -> Unit,
    onCloseEditor: () -> Unit,
    onMove: (TaskItem, Int) -> Unit,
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
                title = { Text(stringResource(R.string.tasks_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.tasks_back))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNew,
                icon = { Icon(painterResource(R.drawable.ic_add), null) },
                text = { Text(stringResource(R.string.tasks_new)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            FilterRow(selected = state.filter, onSelect = onFilter)
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                val visible = state.visibleTasks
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
                        state.tasks.isEmpty() && state.loadError != null -> item {
                            TaskErrorView(state.loadError, onRetry = onRefresh, modifier = Modifier.fillParentMaxSize())
                        }
                        state.tasks.isEmpty() -> item {
                            EmptyMessage(
                                title = stringResource(R.string.tasks_empty_title),
                                body = stringResource(R.string.tasks_empty_body),
                                modifier = Modifier.fillParentMaxSize(),
                            )
                        }
                        visible.isEmpty() -> item {
                            EmptyMessage(
                                title = null,
                                body = stringResource(R.string.tasks_empty_filtered),
                                modifier = Modifier.fillParentMaxSize(),
                            )
                        }
                        else -> items(visible, key = { it.id }) { task ->
                            TaskCard(
                                task = task,
                                onToggleDone = { onToggleDone(task) },
                                onToggleImportant = { onToggleImportant(task) },
                                onClick = { onOpen(task) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    state.editor?.let { editor ->
        val index = state.tasks.indexOfFirst { it.id == editor.taskId }
        TaskEditorSheet(
            editor = editor,
            canMoveUp = index > 0,
            canMoveDown = index in 0 until state.tasks.lastIndex,
            onChange = onEditorChange,
            onSave = onSave,
            onDismiss = onCloseEditor,
            onMove = { delta -> state.tasks.getOrNull(index)?.let { onMove(it, delta) } },
            onDelete = { pendingDeleteId = editor.taskId },
        )
    }

    val toDelete = state.tasks.find { it.id == pendingDeleteId }
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.tasks_delete_title)) },
            text = { Text(stringResource(R.string.tasks_delete_body, toDelete.title)) },
            confirmButton = {
                TextButton(onClick = { onDelete(toDelete.id); pendingDeleteId = null }) {
                    Text(stringResource(R.string.tasks_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.tasks_cancel)) }
            },
        )
    }
}

@Composable
private fun FilterRow(selected: TaskFilter, onSelect: (TaskFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TaskFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = {
                    Text(
                        stringResource(
                            when (filter) {
                                TaskFilter.All -> R.string.tasks_filter_all
                                TaskFilter.Pending -> R.string.tasks_filter_pending
                                TaskFilter.Done -> R.string.tasks_filter_done
                                TaskFilter.Important -> R.string.tasks_filter_important
                            }
                        )
                    )
                },
            )
        }
    }
}

@Composable
private fun TaskCard(
    task: TaskItem,
    onToggleDone: () -> Unit,
    onToggleImportant: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .focusCard()
            .clickable(onClick = onClick)
            .padding(start = 4.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .toggleable(value = task.done, role = Role.Checkbox, onValueChange = { onToggleDone() })
                .padding(12.dp),
        ) {
            TaskCheckbox(checked = task.done)
        }
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(
                text = task.title,
                color = if (task.done) Color.White.copy(alpha = 0.6f) else Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (task.done) TextDecoration.LineThrough else null,
            )
            task.description?.let {
                Text(it, color = TextMuted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onToggleImportant) {
            Icon(
                painter = painterResource(if (task.important) R.drawable.ic_flag_filled else R.drawable.ic_flag_outlined),
                contentDescription = stringResource(
                    if (task.important) R.string.tasks_unmark_important else R.string.tasks_mark_important
                ),
                tint = if (task.important) FocusPurpleLight else TextMuted,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskEditorSheet(
    editor: TaskEditorState,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onChange: ((TaskEditorState) -> TaskEditorState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val isNew = editor.taskId == null
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (isNew) R.string.tasks_new else R.string.tasks_edit),
                style = MaterialTheme.typography.titleLarge,
            )
            val titleMissing = editor.error == TaskError.Invalid && editor.title.isBlank()
            OutlinedTextField(
                value = editor.title,
                onValueChange = { v -> onChange { it.copy(title = v.take(TaskApi.TITLE_MAX)) } },
                label = { Text(stringResource(R.string.tasks_field_title)) },
                singleLine = true,
                isError = titleMissing,
                supportingText = if (titleMissing) {
                    { Text(stringResource(R.string.tasks_title_required)) }
                } else null,
                enabled = !editor.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = editor.description,
                onValueChange = { v -> onChange { it.copy(description = v.take(TaskApi.DESCRIPTION_MAX)) } },
                label = { Text(stringResource(R.string.tasks_field_description)) },
                minLines = 2,
                maxLines = 5,
                enabled = !editor.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            SwitchRow(
                label = stringResource(R.string.tasks_field_important),
                checked = editor.important,
                enabled = !editor.saving,
                onChange = { v -> onChange { it.copy(important = v) } },
            )
            if (!isNew) {
                SwitchRow(
                    label = stringResource(R.string.tasks_field_done),
                    checked = editor.done,
                    enabled = !editor.saving,
                    onChange = { v -> onChange { it.copy(done = v) } },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onMove(-1) }, enabled = canMoveUp && !editor.saving) {
                        Icon(painterResource(R.drawable.ic_arrow_up), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.tasks_move_up))
                    }
                    OutlinedButton(onClick = { onMove(1) }, enabled = canMoveDown && !editor.saving) {
                        Icon(painterResource(R.drawable.ic_arrow_down), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.tasks_move_down))
                    }
                }
            }
            if (editor.error != null && !titleMissing) {
                Text(editor.error.message(), color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isNew) {
                    TextButton(onClick = onDelete, enabled = !editor.saving) {
                        Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.tasks_delete))
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss, enabled = !editor.saving) {
                    Text(stringResource(R.string.tasks_cancel))
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onSave, enabled = !editor.saving) {
                    if (editor.saving) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.tasks_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 16.sp)
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun TaskError.message(): String = stringResource(
    when (this) {
        TaskError.NotFound -> R.string.tasks_error_not_found
        TaskError.Invalid -> R.string.tasks_error_invalid
        TaskError.Server -> R.string.tasks_error_server
        TaskError.Network -> R.string.tasks_error_network
    }
)

/** Centered error message with a Retry button. */
@Composable
fun TaskErrorView(error: TaskError, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(error.message(), color = TextMuted, textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text(stringResource(R.string.tasks_retry)) }
    }
}

@Composable
private fun EmptyMessage(title: String?, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        title?.let {
            Text(it, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        Text(body, color = TextMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

private val previewTasks = listOf(
    TaskItem(1, "Reunião de alinhamento", "Sala 3, levar o relatório", done = true, important = true, null, 1),
    TaskItem(2, "Relatório de desempenho", null, done = false, important = false, null, 2),
    TaskItem(3, "Planejamento da próxima semana", null, done = false, important = true, null, 3),
)

@Preview(showBackground = true, backgroundColor = 0xFF0A0E15)
@Composable
private fun TasksScreenPreview() {
    FocusIATheme {
        TasksScreen(
            state = TasksUiState(tasks = previewTasks, loading = false),
            onBack = {}, onRefresh = {}, onFilter = {}, onToggleDone = {}, onToggleImportant = {},
            onOpen = {}, onNew = {}, onEditorChange = {}, onSave = {}, onCloseEditor = {},
            onMove = { _, _ -> }, onDelete = {}, onErrorShown = {},
        )
    }
}
