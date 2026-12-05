package com.novaera.focusia

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.novaera.focusia.ui.components.LocalNetworkPermissionGate
import com.novaera.focusia.ui.home.TodayTasks
import com.novaera.focusia.ui.home.WeatherCard
import com.novaera.focusia.ui.home.WeatherState
import com.novaera.focusia.ui.home.LocationPermissionEffect
import com.novaera.focusia.ui.home.WeatherViewModel
import com.novaera.focusia.ui.home.sampleWeather
import com.novaera.focusia.data.tasks.TaskItem
import com.novaera.focusia.ui.home.Task
import com.novaera.focusia.ui.home.TaskMarker
import com.novaera.focusia.ui.tasks.TasksUiState
import com.novaera.focusia.ui.tasks.TaskEditorSheet
import com.novaera.focusia.ui.tasks.TaskEditorState
import com.novaera.focusia.ui.tasks.TasksViewModel
import com.novaera.focusia.ui.tasks.message
import com.novaera.focusia.ui.theme.TextMuted
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.novaera.focusia.ui.theme.FocusIATheme

class IndexActivity : ComponentActivity() {
    private val weatherViewModel: WeatherViewModel by viewModels()
    private val tasksViewModel: TasksViewModel by viewModels { TasksViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        setContent {
            FocusIATheme {
                // Debug builds: the dev API is on the local network (10.0.2.2); ask before any request.
                LocalNetworkPermissionGate {
                    LocationPermissionEffect(onResult = weatherViewModel::start)
                    val weatherState by weatherViewModel.state.collectAsState()
                    val tasksState by tasksViewModel.state.collectAsState()
                    IndexScreen(
                        weatherState = weatherState,
                        onRetryWeather = weatherViewModel::retry,
                        tasksState = tasksState,
                        onToggleTask = { task ->
                            tasksState.tasks.find { it.id == task.id.toLong() }?.let(tasksViewModel::toggleDone)
                        },
                        onRetryTasks = { tasksViewModel.refresh() },
                        onSeeAllTasks = { startActivity(Intent(this, TasksActivity::class.java)) },
                        onAddTask = tasksViewModel::openNew,
                        onToggleImportant = { task ->
                            tasksState.tasks.find { it.id == task.id.toLong() }?.let(tasksViewModel::toggleImportant)
                        },
                        onDeleteTask = { task -> tasksViewModel.delete(task.id.toLong()) },
                        onTasksErrorShown = tasksViewModel::errorShown,
                        onMoveTask = { task, to ->
                            tasksState.tasks.find { it.id == task.id.toLong() }?.let { tasksViewModel.moveTo(it, to) }
                        },
                        onEditorChange = tasksViewModel::updateEditor,
                        onSaveTask = tasksViewModel::save,
                        onCloseEditor = tasksViewModel::closeEditor,
                        onOpenAssistant = { startActivity(Intent(this, ChatListActivity::class.java)) },
                    )
                }
            }
        }
    }

    /** Back from the task list or the assistant: tasks may have changed. */
    override fun onRestart() {
        super.onRestart()
        tasksViewModel.refresh()
    }
}

/** How many tasks the home card shows; the rest are behind "Ver todas". */
private const val HOME_TASK_COUNT = 4

private fun TaskItem.toHomeTask() = Task(
    id = id.toInt(),
    title = title,
    marker = if (important) TaskMarker.Priority else TaskMarker.Flag,
    done = done,
)

@Composable
fun IndexScreen(
    weatherState: WeatherState,
    onRetryWeather: () -> Unit,
    tasksState: TasksUiState,
    onToggleTask: (Task) -> Unit,
    onRetryTasks: () -> Unit,
    onSeeAllTasks: () -> Unit,
    onAddTask: () -> Unit = {},
    onToggleImportant: (Task) -> Unit = {},
    /** The home card shows the first tasks of the full list, so [Int] is also the full-list index. */
    onMoveTask: (Task, Int) -> Unit = { _, _ -> },
    onDeleteTask: (Task) -> Unit = {},
    onTasksErrorShown: () -> Unit = {},
    onEditorChange: ((TaskEditorState) -> TaskEditorState) -> Unit = {},
    onSaveTask: () -> Unit = {},
    onCloseEditor: () -> Unit = {},
    onOpenAssistant: () -> Unit = {},
) {
    val tasks = tasksState.tasks.take(HOME_TASK_COUNT).map { it.toHomeTask() }
    // Failed toggles/moves/deletes are rolled back by the ViewModel; say so here.
    val snackbar = remember { SnackbarHostState() }
    val transientMessage = tasksState.transientError?.message()
    LaunchedEffect(tasksState.transientError) {
        if (transientMessage != null) {
            snackbar.showSnackbar(transientMessage)
            onTasksErrorShown()
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onOpenAssistant) {
                Icon(painterResource(R.drawable.ic_chat), stringResource(R.string.chat_open_assistant))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Logo()
            Greeting(name = "Android")
            WeatherCard(state = weatherState, onRetry = onRetryWeather)
            TodayTasks(
                tasks = tasks,
                onToggle = onToggleTask,
                onSeeAll = onSeeAllTasks,
                onAddTask = onAddTask,
                onToggleImportant = onToggleImportant,
                onMove = onMoveTask,
                onDelete = onDeleteTask,
                placeholder = {
                    Box(
                        Modifier.fillMaxWidth().padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            tasksState.loading -> CircularProgressIndicator(Modifier.size(28.dp))
                            tasksState.loadError != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    tasksState.loadError.message(),
                                    color = TextMuted,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRetryTasks) { Text(stringResource(R.string.tasks_retry)) }
                            }
                            else -> Text(stringResource(R.string.tasks_home_empty), color = TextMuted)
                        }
                    }
                },
            )
        }
    }

    tasksState.editor?.let { editor ->
        TaskEditorSheet(
            editor = editor,
            canMoveUp = false,
            canMoveDown = false,
            onChange = onEditorChange,
            onSave = onSaveTask,
            onDismiss = onCloseEditor,
            onMove = {},
            onDelete = {},
        )
    }
}

@Composable
fun Logo(modifier: Modifier = Modifier) {
    val iaGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF7B6CF6), Color(0xFFA99CFF))
    )
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White)) { append("Focus") }
            withStyle(SpanStyle(brush = iaGradient)) { append("IA") }
        },
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        modifier = modifier
    )
}
@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        fontSize = 30.sp,
        text = "Bom dia, $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun IndexScreenPreview() {
    FocusIATheme {
        IndexScreen(
            weatherState = WeatherState.Loaded(sampleWeather),
            onRetryWeather = {},
            tasksState = TasksUiState(loading = false),
            onToggleTask = {},
            onRetryTasks = {},
            onSeeAllTasks = {},
        )
    }
}
