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
import com.novaera.focusia.ui.tasks.TasksScreen
import com.novaera.focusia.ui.tasks.TasksViewModel
import com.novaera.focusia.ui.theme.FocusIATheme

/** Full task list: create, edit, complete, reorder and delete tasks. */
class TasksActivity : ComponentActivity() {
    private val viewModel: TasksViewModel by viewModels { TasksViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        setContent {
            FocusIATheme {
                val state by viewModel.state.collectAsState()
                TasksScreen(
                    state = state,
                    onBack = ::finish,
                    onRefresh = { viewModel.refresh(pullToRefresh = true) },
                    onFilter = viewModel::setFilter,
                    onToggleDone = viewModel::toggleDone,
                    onToggleImportant = viewModel::toggleImportant,
                    onOpen = viewModel::openEdit,
                    onNew = viewModel::openNew,
                    onEditorChange = viewModel::updateEditor,
                    onSave = viewModel::save,
                    onCloseEditor = viewModel::closeEditor,
                    onMove = viewModel::move,
                    onDelete = viewModel::delete,
                    onErrorShown = viewModel::errorShown,
                )
            }
        }
    }

    /** Coming back to the app: the assistant or another device may have changed tasks. */
    override fun onRestart() {
        super.onRestart()
        viewModel.refresh()
    }
}
