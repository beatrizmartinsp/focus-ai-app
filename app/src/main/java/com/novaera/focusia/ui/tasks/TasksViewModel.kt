package com.novaera.focusia.ui.tasks

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novaera.focusia.data.tasks.TaskError
import com.novaera.focusia.data.tasks.TaskException
import com.novaera.focusia.data.tasks.TaskItem
import com.novaera.focusia.data.tasks.TaskRepository
import com.novaera.focusia.data.tasks.TaskUpdateRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TaskFilter { All, Pending, Done, Important }

/** The create/edit sheet. [taskId] is null when creating. */
data class TaskEditorState(
    val taskId: Long? = null,
    val title: String = "",
    val description: String = "",
    val important: Boolean = false,
    val done: Boolean = false,
    val saving: Boolean = false,
    val error: TaskError? = null,
)

data class TasksUiState(
    /** Every task, in server (`order_id`) order. Filtering happens locally. */
    val tasks: List<TaskItem> = emptyList(),
    val filter: TaskFilter = TaskFilter.All,
    /** First load (nothing to show yet). */
    val loading: Boolean = true,
    /** Pull-to-refresh in progress. */
    val refreshing: Boolean = false,
    /** Loading the list failed (shown full-screen if the list is empty). */
    val loadError: TaskError? = null,
    /** One-off error for a snackbar. Cleared with [TasksViewModel.errorShown]. */
    val transientError: TaskError? = null,
    /** Non-null while the create/edit sheet is open. */
    val editor: TaskEditorState? = null,
) {
    val visibleTasks: List<TaskItem>
        get() = when (filter) {
            TaskFilter.All -> tasks
            TaskFilter.Pending -> tasks.filterNot { it.done }
            TaskFilter.Done -> tasks.filter { it.done }
            TaskFilter.Important -> tasks.filter { it.important }
        }
}

/**
 * Task CRUD against the API. Toggles and deletes are optimistic: the UI changes at once
 * and is rolled back (with a snackbar) if the request fails.
 */
class TasksViewModel(private val repository: TaskRepository) : ViewModel() {

    private val _state = MutableStateFlow(TasksUiState())
    val state: StateFlow<TasksUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(pullToRefresh = false)
    }

    /** Pull-to-refresh, Retry, or coming back to the screen. */
    fun refresh(pullToRefresh: Boolean = false) = load(pullToRefresh)

    private fun load(pullToRefresh: Boolean) {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _state.update {
                it.copy(loading = it.tasks.isEmpty() && !pullToRefresh, refreshing = pullToRefresh, loadError = null)
            }
            try {
                val tasks = repository.list()
                _state.update { it.copy(tasks = tasks, loading = false, refreshing = false) }
            } catch (e: TaskException) {
                Log.w(TAG, "Loading tasks failed", e)
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        loadError = e.error,
                        transientError = if (it.tasks.isNotEmpty()) e.error else null,
                    )
                }
            }
        }
    }

    fun setFilter(filter: TaskFilter) = _state.update { it.copy(filter = filter) }

    fun toggleDone(task: TaskItem) = optimistic(task, task.copy(done = !task.done)) {
        repository.setDone(task.id, !task.done)
    }

    fun toggleImportant(task: TaskItem) = optimistic(task, task.copy(important = !task.important)) {
        repository.setImportant(task.id, !task.important)
    }

    /** Called after the user confirmed the deletion. */
    fun delete(taskId: Long) {
        val before = _state.value.tasks
        _state.update { s -> s.copy(tasks = s.tasks.filterNot { it.id == taskId }, editor = null) }
        viewModelScope.launch {
            try {
                repository.delete(taskId)
                reloadQuietly() // order_id of the following tasks shifted.
            } catch (e: TaskException) {
                if (e.error != TaskError.NotFound) { // Already gone: same result.
                    Log.w(TAG, "Deleting task $taskId failed", e)
                    _state.update { it.copy(tasks = before, transientError = e.error) }
                }
            }
        }
    }

    /** Moves the task one position up (-1) or down (+1) in the full list. */
    fun move(task: TaskItem, delta: Int) {
        val from = _state.value.tasks.indexOfFirst { it.id == task.id }
        if (from >= 0) moveTo(task, from + delta)
    }

    /** Moves the task to index [to] of the full list (drag and drop). */
    fun moveTo(task: TaskItem, to: Int) {
        val list = _state.value.tasks
        val from = list.indexOfFirst { it.id == task.id }
        if (from < 0 || to !in list.indices || to == from) return
        val target = list[to].orderId
        _state.update { s ->
            s.copy(tasks = s.tasks.toMutableList().apply { add(to, removeAt(from)) })
        }
        viewModelScope.launch {
            try {
                repository.move(task.id, target)
            } catch (e: TaskException) {
                Log.w(TAG, "Moving task ${task.id} failed", e)
                _state.update { it.copy(transientError = e.error) }
            }
            reloadQuietly() // Take the server's order either way.
        }
    }

    fun errorShown() = _state.update { it.copy(transientError = null) }

    // --- Create / edit sheet ---

    fun openNew() = _state.update { it.copy(editor = TaskEditorState()) }

    fun openEdit(task: TaskItem) = _state.update {
        it.copy(
            editor = TaskEditorState(
                taskId = task.id,
                title = task.title,
                description = task.description.orEmpty(),
                important = task.important,
                done = task.done,
            )
        )
    }

    fun updateEditor(transform: (TaskEditorState) -> TaskEditorState) =
        _state.update { s -> s.copy(editor = s.editor?.let { transform(it).copy(error = null) }) }

    fun closeEditor() = _state.update { if (it.editor?.saving == true) it else it.copy(editor = null) }

    fun save() {
        val editor = _state.value.editor ?: return
        if (editor.saving) return
        val title = editor.title.trim()
        if (title.isEmpty()) {
            _state.update { it.copy(editor = editor.copy(error = TaskError.Invalid)) }
            return
        }
        val description = editor.description.trim()
        _state.update { it.copy(editor = editor.copy(saving = true, error = null)) }
        viewModelScope.launch {
            try {
                val saved = if (editor.taskId == null) {
                    repository.create(title, description.ifEmpty { null }, editor.important)
                } else {
                    repository.update(
                        editor.taskId,
                        // Empty string clears the description (null fields aren't sent).
                        TaskUpdateRequest(
                            title = title,
                            description = description,
                            important = editor.important,
                            done = editor.done,
                        ),
                    )
                }
                _state.update { s ->
                    val exists = s.tasks.any { it.id == saved.id }
                    s.copy(
                        tasks = if (exists) s.tasks.map { if (it.id == saved.id) saved else it } else s.tasks + saved,
                        editor = null,
                    )
                }
            } catch (e: TaskException) {
                Log.w(TAG, "Saving task failed", e)
                _state.update { s -> s.copy(editor = s.editor?.copy(saving = false, error = e.error)) }
                if (e.error == TaskError.NotFound) reloadQuietly()
            }
        }
    }

    private fun optimistic(old: TaskItem, new: TaskItem, request: suspend () -> TaskItem) {
        replace(new)
        viewModelScope.launch {
            try {
                replace(request())
            } catch (e: TaskException) {
                Log.w(TAG, "Updating task ${old.id} failed", e)
                if (e.error == TaskError.NotFound) {
                    _state.update { s -> s.copy(tasks = s.tasks.filterNot { it.id == old.id }, transientError = e.error) }
                } else {
                    replace(old)
                    _state.update { it.copy(transientError = e.error) }
                }
            }
        }
    }

    private fun replace(task: TaskItem) =
        _state.update { s -> s.copy(tasks = s.tasks.map { if (it.id == task.id) task else it }) }

    private suspend fun reloadQuietly() {
        try {
            val tasks = repository.list()
            _state.update { it.copy(tasks = tasks) }
        } catch (e: TaskException) {
            Log.w(TAG, "Reloading tasks failed", e)
        }
    }

    companion object {
        private const val TAG = "TasksViewModel"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { TasksViewModel(TaskRepository.default) }
        }
    }
}
