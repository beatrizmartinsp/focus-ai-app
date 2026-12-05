package com.novaera.focusia.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaera.focusia.R
import com.novaera.focusia.ui.components.focusCard
import com.novaera.focusia.ui.theme.AppBackground
import com.novaera.focusia.ui.theme.CardDivider
import com.novaera.focusia.ui.theme.CheckboxBorder
import com.novaera.focusia.ui.theme.ChipPurpleBackground
import com.novaera.focusia.ui.theme.ChipPurpleText
import com.novaera.focusia.ui.theme.ChipTealBackground
import com.novaera.focusia.ui.theme.ChipTealText
import com.novaera.focusia.ui.theme.FocusIATheme
import com.novaera.focusia.ui.theme.FocusPurple
import com.novaera.focusia.ui.theme.FocusPurpleLight
import com.novaera.focusia.ui.theme.TextMuted

enum class TimeTone { Purple, Teal }

enum class TaskMarker { Priority, Flag, Calendar }

data class Task(
    val id: Int,
    val title: String,
    val time: String? = null,
    val timeTone: TimeTone = TimeTone.Purple,
    val marker: TaskMarker = TaskMarker.Flag,
    val done: Boolean = false,
)

val sampleTasks = listOf(
    Task(1, "Reunião de alinhamento", "10:00", TimeTone.Purple, TaskMarker.Priority, done = true),
    Task(2, "Relatório de desempenho", "13:30", TimeTone.Teal, TaskMarker.Flag),
    Task(3, "Responder e-mails importantes", marker = TaskMarker.Calendar, done = true),
    Task(4, "Planejamento da próxima semana", "16:00", TimeTone.Purple, TaskMarker.Flag),
)

@Composable
fun TodayTasks(
    tasks: List<Task>,
    onToggle: (Task) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
    /** Shown inside the card when [tasks] is empty (loading, error or nothing to do). */
    placeholder: (@Composable () -> Unit)? = null,
    /** When set, a "Nova tarefa" row is shown at the top of the card. */
    onAddTask: (() -> Unit)? = null,
    /** When set, the flag icon toggles the task's "important" state. */
    onToggleImportant: ((Task) -> Unit)? = null,
    /** When set, rows can be reordered by long-pressing and dragging; gets the task and its new index. */
    onMove: ((Task, Int) -> Unit)? = null,
    /** When set, a long press without dragging shows a delete button on the row. */
    onDelete: ((Task) -> Unit)? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TodayTasksHeader(onSeeAll = onSeeAll)

        Column(
            modifier = Modifier
                .focusCard()
        ) {
            onAddTask?.let {
                AddTaskRow(onClick = it)
            }
            // The task rows draw their own divider above them; the placeholder doesn't.
            if (onAddTask != null && tasks.isEmpty() && placeholder != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 1.dp,
                    color = CardDivider
                )
            }
            if (tasks.isEmpty()) placeholder?.invoke()
            ReorderableTaskRows(
                tasks = tasks,
                dividerBeforeFirst = onAddTask != null,
                onToggle = onToggle,
                onToggleImportant = onToggleImportant,
                onMove = onMove,
                onDelete = onDelete,
            )
        }
    }
}

/**
 * The task rows. With [onMove], a long press picks a row up and dragging moves it; the other
 * rows slide out of the way and the new order is applied on release. With [onDelete], a long
 * press released without dragging shows a delete button on that row instead.
 */
@Composable
private fun ReorderableTaskRows(
    tasks: List<Task>,
    dividerBeforeFirst: Boolean,
    onToggle: (Task) -> Unit,
    onToggleImportant: ((Task) -> Unit)?,
    onMove: ((Task, Int) -> Unit)?,
    onDelete: ((Task) -> Unit)?,
) {
    // Local copy so the dropped order shows at once, before the new list comes back from the ViewModel.
    var items by remember(tasks) { mutableStateOf(tasks) }
    var draggingId by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Int, Int>() }
    val haptics = LocalHapticFeedback.current
    val currentOnMove by rememberUpdatedState(onMove)
    /** Row showing its delete button, if any. */
    var revealedId by remember { mutableStateOf<Int?>(null) }
    if (revealedId != null && items.none { it.id == revealedId }) revealedId = null

    val from = items.indexOfFirst { it.id == draggingId }
    val target = if (from < 0) -1 else dropIndex(items, heights, from, dragOffset)
    val draggedHeight = if (from < 0) 0 else heights[items[from].id] ?: 0

    items.forEachIndexed { index, task ->
        val isDragged = task.id == draggingId
        val shift = when {
            from < 0 || isDragged -> 0f
            index in (from + 1)..target -> -draggedHeight.toFloat()
            index in target until from -> draggedHeight.toFloat()
            else -> 0f
        }
        // Spring while dragging; snap on drop, when the rows take their new places.
        val animatedShift by animateFloatAsState(
            targetValue = shift,
            animationSpec = if (draggingId != null) spring() else snap(),
            label = "rowShift",
        )
        // While the delete button shows, a tap on the row just hides it.
        val rowTap = { if (revealedId != null) revealedId = null else onToggle(task) }
        val gestures = onMove != null || onDelete != null
        val dragModifier = if (!gestures) Modifier else Modifier.pointerInput(task.id) {
            // onLongPress is a no-op so that releasing a long press isn't also a tap.
            detectTapGestures(onTap = { rowTap() }, onLongPress = {})
        }.pointerInput(task.id, items) {
            var moved = 0f
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    draggingId = task.id
                    dragOffset = 0f
                    moved = 0f
                    revealedId = null
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDrag = { change, amount ->
                    change.consume()
                    moved += kotlin.math.abs(amount.y)
                    if (onMove == null) return@detectDragGesturesAfterLongPress
                    val i = items.indexOfFirst { it.id == task.id }
                    val above = items.take(i).sumOf { heights[it.id] ?: 0 }.toFloat()
                    val below = items.drop(i + 1).sumOf { heights[it.id] ?: 0 }.toFloat()
                    dragOffset = (dragOffset + amount.y).coerceIn(-above, below)
                },
                onDragEnd = {
                    if (moved < viewConfiguration.touchSlop && onDelete != null) {
                        // Long press without dragging: offer to delete.
                        revealedId = task.id
                    }
                    val start = items.indexOfFirst { it.id == task.id }
                    val end = dropIndex(items, heights, start, dragOffset)
                    if (start >= 0 && end != start) {
                        items = items.toMutableList().apply { add(end, removeAt(start)) }
                        currentOnMove?.invoke(task, end)
                    }
                    draggingId = null
                    dragOffset = 0f
                },
                onDragCancel = {
                    draggingId = null
                    dragOffset = 0f
                },
            )
        }
        Column(
            modifier = Modifier
                .zIndex(if (isDragged) 1f else 0f)
                .graphicsLayer {
                    translationY = if (isDragged) dragOffset else animatedShift
                    if (isDragged) {
                        scaleX = 1.02f
                        scaleY = 1.02f
                        shadowElevation = 8.dp.toPx()
                    }
                }
                .background(if (isDragged) CardDivider else Color.Transparent)
                .onSizeChanged { heights[task.id] = it.height }
                .then(dragModifier)
        ) {
            if (index > 0 || dividerBeforeFirst) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 1.dp,
                    color = if (isDragged) Color.Transparent else CardDivider
                )
            }
            val revealed = revealedId == task.id
            TaskRow(
                task = task,
                onToggle = rowTap,
                // The wrapper's gesture handler does the tap, so long presses don't toggle the task.
                handleTap = !gestures,
                onToggleImportant = onToggleImportant?.let { { revealedId = null; it(task) } },
                onDelete = if (revealed && onDelete != null) {
                    { revealedId = null; onDelete(task) }
                } else null,
            )
        }
    }
}

/** Where the row at [from] lands after being dragged by [offset] px: past half of a neighbour swaps with it. */
private fun dropIndex(items: List<Task>, heights: Map<Int, Int>, from: Int, offset: Float): Int {
    var target = from
    var remaining = offset
    if (remaining > 0) {
        for (i in from + 1 until items.size) {
            val h = heights[items[i].id] ?: break
            if (remaining > h / 2f) { target = i; remaining -= h } else break
        }
    } else {
        for (i in from - 1 downTo 0) {
            val h = heights[items[i].id] ?: break
            if (-remaining > h / 2f) { target = i; remaining += h } else break
        }
    }
    return target
}

@Composable
private fun TodayTasksHeader(onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.tasks_title),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onSeeAll)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ver todas",
                color = FocusPurpleLight,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = FocusPurpleLight,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun AddTaskRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(ChipPurpleBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                tint = FocusPurpleLight,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = stringResource(R.string.tasks_new),
            color = FocusPurpleLight,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TaskRow(
    task: Task,
    onToggle: () -> Unit,
    onToggleImportant: (() -> Unit)? = null,
    /** False when a parent handles taps; the row then only exposes the checkbox to accessibility. */
    handleTap: Boolean = true,
    /** Non-null shows the delete button. */
    onDelete: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (handleTap) {
                    Modifier.toggleable(value = task.done, role = Role.Checkbox, onValueChange = { onToggle() })
                } else {
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.Checkbox
                        toggleableState = ToggleableState(task.done)
                        onClick { onToggle(); true }
                    }
                }
            )
            // A clickable flag is 40dp tall instead of 28dp: trim the padding so the row stays 56dp.
            .padding(
                start = 16.dp,
                end = if (onToggleImportant != null) 8.dp else 16.dp,
                top = if (onToggleImportant != null) 8.dp else 14.dp,
                bottom = if (onToggleImportant != null) 8.dp else 14.dp,
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TaskCheckbox(checked = task.done)
        Spacer(Modifier.width(16.dp))

        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = task.title,
                color = if (task.done) Color.White.copy(alpha = 0.85f) else Color.White,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (task.done) TextDecoration.LineThrough else null,
                modifier = Modifier.weight(1f, fill = false)
            )
            task.time?.let {
                Spacer(Modifier.width(10.dp))
                TimeChip(time = it, tone = task.timeTone)
            }
        }

        Spacer(Modifier.width(12.dp))
        AnimatedVisibility(
            visible = onDelete != null,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            // Keep the last click action while the button animates out.
            val lastOnDelete = remember { mutableStateOf(onDelete) }
            if (onDelete != null) lastOnDelete.value = onDelete
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .clickable(role = Role.Button) { lastOnDelete.value?.invoke() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.tasks_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (onDelete != null) Spacer(Modifier.width(4.dp))
        TaskMarkerIcon(marker = task.marker, onClick = onToggleImportant)
    }
}

@Composable
internal fun TaskCheckbox(checked: Boolean) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(shape)
            .then(
                if (checked) Modifier.background(FocusPurple)
                else Modifier.border(2.dp, CheckboxBorder, shape)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = AppBackground,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TimeChip(time: String, tone: TimeTone) {
    val (bg, fg) = when (tone) {
        TimeTone.Purple -> ChipPurpleBackground to ChipPurpleText
        TimeTone.Teal -> ChipTealBackground to ChipTealText
    }
    Text(
        text = time,
        color = fg,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun TaskMarkerIcon(marker: TaskMarker, onClick: (() -> Unit)? = null) {
    val (icon, tint, description) = when (marker) {
        TaskMarker.Priority -> Triple(R.drawable.ic_flag_filled, FocusPurpleLight, "Prioritária")
        TaskMarker.Flag -> Triple(R.drawable.ic_flag_outlined, TextMuted, null)
        TaskMarker.Calendar -> Triple(R.drawable.ic_calendar, TextMuted, null)
    }
    if (onClick == null) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        return
    }
    val important = marker == TaskMarker.Priority
    // 40dp touch target around the 24dp icon (TaskRow trims its padding to keep the same height).
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .toggleable(value = important, role = Role.Checkbox, onValueChange = { onClick() }),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(if (important) R.drawable.ic_flag_filled else R.drawable.ic_flag_outlined),
            contentDescription = stringResource(R.string.tasks_field_important),
            tint = if (important) FocusPurpleLight else TextMuted,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E15, widthDp = 400)
@Composable
private fun TodayTasksPreview() {
    FocusIATheme {
        val tasks = remember { mutableStateListOf(*sampleTasks.toTypedArray()) }
        TodayTasks(
            tasks = tasks,
            onToggle = { t ->
                val i = tasks.indexOfFirst { it.id == t.id }
                tasks[i] = t.copy(done = !t.done)
            },
            onSeeAll = {},
            modifier = Modifier.padding(16.dp),
            onAddTask = {},
            onToggleImportant = { t ->
                val i = tasks.indexOfFirst { it.id == t.id }
                val marker = if (t.marker == TaskMarker.Priority) TaskMarker.Flag else TaskMarker.Priority
                tasks[i] = t.copy(marker = marker)
            },
            onMove = { t, to ->
                tasks.remove(t)
                tasks.add(to, t)
            },
            onDelete = { t -> tasks.remove(t) }
        )
    }
}
