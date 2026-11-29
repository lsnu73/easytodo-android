package com.easytodo.wang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.TaskFilter
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.PaperSheet
import com.easytodo.wang.ui.theme.deskTextFieldColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaperPileScreen(
    state: TaskUiState,
    onView: (PaperView) -> Unit,
    onQuery: (String) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEmptyTrash: () -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onNotifications: () -> Unit,
    unreadCount: Int,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showEmptyTrashDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQuery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        singleLine = true,
                        colors = deskTextFieldColors(),
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = EasyTodoColors.BrassLight,
                            )
                        },
                        placeholder = { Text("搜索代办或设置…") },
                    )
                },
                actions = {
                    Box {
                        IconButton(onClick = onNotifications) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = "通知",
                                tint = EasyTodoColors.BrassLight,
                            )
                        }
                        if (unreadCount > 0) {
                            Text(
                                text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .background(EasyTodoColors.Red, CircleShape)
                                    .padding(horizontal = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                    IconButton(onClick = onSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "设置",
                            tint = EasyTodoColors.BrassLight,
                        )
                    }
                    if (state.view == PaperView.TRASH && state.tasks.isNotEmpty()) {
                        TextButton(onClick = { showEmptyTrashDialog = true }) {
                            Text("清空")
                        }
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xE0301F0D),
                    titleContentColor = EasyTodoColors.PaperText,
                    actionIconContentColor = EasyTodoColors.BrassLight,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        PaperPileStage(
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            onView = onView,
            onToggle = onToggle,
            onDelete = onDelete,
            onRestore = onRestore,
            onEdit = onEdit,
            onAdd = onAdd,
            onUndoDelete = { task ->
                coroutineScope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "已移到回收站",
                        actionLabel = "撤销",
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onRestore(task)
                    }
                }
            },
        )
    }

    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            title = { Text("清空回收站") },
            text = { Text("回收站中的任务将永久删除，此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    onEmptyTrash()
                    showEmptyTrashDialog = false
                }) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun PaperPileStage(
    state: TaskUiState,
    modifier: Modifier = Modifier,
    onView: (PaperView) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onUndoDelete: (TodoTask) -> Unit,
) {
    val previews = PaperView.entries.filter { it != state.view }

    BoxWithConstraints(modifier = modifier) {
        if (maxWidth < 760.dp) {
            Column(modifier = Modifier.fillMaxSize()) {
                PreviewRow(
                    views = previews.take(3),
                    counts = state.counts,
                    onView = onView,
                    modifier = Modifier.fillMaxWidth(),
                )
                PaperSheet(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    pitch = 56.dp,
                ) {
                    TaskPaperContent(
                        state = state,
                        onToggle = onToggle,
                        onDelete = onDelete,
                        onRestore = onRestore,
                        onEdit = onEdit,
                        onAdd = onAdd,
                        onUndoDelete = onUndoDelete,
                    )
                }
                PreviewRow(
                    views = previews.drop(3),
                    counts = state.counts,
                    onView = onView,
                    modifier = Modifier.fillMaxWidth(),
                )
                PileHint(modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        } else {
            val centralWidth = minOf(maxWidth * 0.92f, 620.dp)
            val centralHeight = minOf(maxHeight * 0.84f, 640.dp)
            val previewWidth = minOf(maxWidth * 0.25f, 220.dp)
            val previewHeight = minOf(maxHeight * 0.2f, 150.dp)
            val placements = listOf(
                PreviewPlacement(Alignment.TopStart, 12.dp, 8.dp, -10f),
                PreviewPlacement(Alignment.TopStart, maxWidth * 0.18f, maxHeight * 0.12f, 8f),
                PreviewPlacement(Alignment.TopEnd, -12.dp, 12.dp, 10f),
                PreviewPlacement(Alignment.TopEnd, -maxWidth * 0.18f, maxHeight * 0.13f, -12f),
                PreviewPlacement(Alignment.BottomStart, 16.dp, -24.dp, 7f),
                PreviewPlacement(Alignment.BottomEnd, -16.dp, -20.dp, -8f),
            )

            PaperSheet(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(centralWidth)
                    .height(centralHeight),
                pitch = 56.dp,
            ) {
                TaskPaperContent(
                    state = state,
                    onToggle = onToggle,
                    onDelete = onDelete,
                    onRestore = onRestore,
                    onEdit = onEdit,
                    onAdd = onAdd,
                    onUndoDelete = onUndoDelete,
                )
            }
            previews.forEachIndexed { index, view ->
                val placement = placements[index]
                PaperPreview(
                    view = view,
                    number = PaperView.entries.indexOf(view) + 1,
                    count = state.counts[view] ?: 0,
                    rotation = placement.rotation,
                    onClick = { onView(view) },
                    modifier = Modifier
                        .align(placement.alignment)
                        .offset(x = placement.x, y = placement.y)
                        .width(previewWidth)
                        .height(previewHeight),
                )
            }
            PileHint(modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun PreviewRow(
    views: List<PaperView>,
    counts: Map<PaperView, Int>,
    onView: (PaperView) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotations = listOf(-6f, 4f, -5f)
    Row(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        views.forEachIndexed { index, view ->
            PaperPreview(
                view = view,
                number = PaperView.entries.indexOf(view) + 1,
                count = counts[view] ?: 0,
                rotation = rotations[index],
                onClick = { onView(view) },
                modifier = Modifier
                    .weight(1f)
                    .height(82.dp)
                    .padding(2.dp),
            )
        }
    }
}

@Composable
private fun PaperPreview(
    view: PaperView,
    number: Int,
    count: Int,
    rotation: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PaperSheet(
        modifier = modifier
            .rotate(rotation)
            .clickable(onClick = onClick),
        pitch = 42.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 34.dp, top = 6.dp, end = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "EASYTODO · 纸页 ${number.toString().padStart(2, '0')}",
                style = MaterialTheme.typography.labelSmall,
                color = EasyTodoColors.Ink3,
            )
            Text(
                text = view.title,
                style = MaterialTheme.typography.titleSmall,
                color = EasyTodoColors.Ink,
            )
            Text(
                text = "$count 项",
                style = MaterialTheme.typography.labelSmall,
                color = EasyTodoColors.Red,
            )
            repeat(3) { index ->
                Box(
                    Modifier
                        .padding(top = 2.dp)
                        .fillMaxWidth(if (index == 1) 0.68f else 0.86f)
                        .height(3.dp)
                        .background(EasyTodoColors.Ink3.copy(alpha = 0.28f)),
                )
            }
        }
    }
}

@Composable
private fun TaskPaperContent(
    state: TaskUiState,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onUndoDelete: (TodoTask) -> Unit,
) {
    TaskPaperHeader(
        view = state.view,
        count = state.tasks.size,
        canAdd = state.view != PaperView.TRASH,
        onAdd = onAdd,
    )
    when (state.view) {
        PaperView.CALENDAR -> CalendarPaper(tasks = state.tasks, onEdit = onEdit)
        PaperView.CANVAS -> CanvasPaper(tasks = state.tasks, onEdit = onEdit, onAdd = onAdd)
        else -> TaskListPaper(
            state = state,
            onToggle = onToggle,
            onDelete = onDelete,
            onRestore = onRestore,
            onEdit = onEdit,
            onAdd = onAdd,
            onUndoDelete = onUndoDelete,
        )
    }
}

@Composable
private fun TaskPaperHeader(
    view: PaperView,
    count: Int,
    canAdd: Boolean,
    onAdd: () -> Unit,
) {
    val today = LocalDate.now()
    val number = if (view == PaperView.TODAY) today.dayOfMonth else PaperView.entries.indexOf(view) + 1
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 82.dp)
                .padding(start = 64.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = number.toString().padStart(2, '0'),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.displayMedium,
                color = EasyTodoColors.Red,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    text = view.title,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = EasyTodoColors.Ink,
                )
                if (view == PaperView.TODAY) {
                    Text(
                        text = today.format(DateTimeFormatter.ofPattern("MM月·EEEE·yyyy", Locale.CHINA)),
                        style = MaterialTheme.typography.labelMedium,
                        color = EasyTodoColors.Ink2,
                    )
                }
            }
            Text(
                text = "$count 项",
                style = MaterialTheme.typography.labelMedium,
                color = EasyTodoColors.Ink3,
            )
            if (canAdd) {
                IconButton(onClick = onAdd) {
                    Icon(Icons.Default.Add, contentDescription = "添加任务", tint = EasyTodoColors.Red)
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(EasyTodoColors.Red.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun TaskListPaper(
    state: TaskUiState,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onUndoDelete: (TodoTask) -> Unit,
) {
    if (state.tasks.isEmpty()) {
        EmptyPaperState(
            message = when (state.view) {
                PaperView.TRASH -> "回收站为空"
                else -> if (state.query.isBlank()) "今天暂无安排，写下第一件事" else "没有匹配的任务"
            },
            hint = if (state.view == PaperView.TRASH) "删除的任务会保留在这里" else "点击添加待办",
            canAdd = state.view != PaperView.TRASH,
            onAdd = onAdd,
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(state.tasks.size, key = { state.tasks[it].id }) { index ->
                val task = state.tasks[index]
                TaskRow(
                    task = task,
                    showRestore = state.view == PaperView.TRASH,
                    onToggle = { onToggle(task) },
                    onDelete = {
                        onDelete(task)
                        onUndoDelete(task)
                    },
                    onRestore = { onRestore(task) },
                    onEdit = { onEdit(task) },
                )
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: TodoTask,
    showRestore: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    onEdit: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onEdit)
            .padding(start = 64.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showRestore) {
            TextButton(onClick = onRestore) { Text("恢复") }
        } else {
            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = EasyTodoColors.Green,
                    checkmarkColor = Color.White,
                    uncheckedColor = EasyTodoColors.Ink2,
                ),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (task.isCompleted) EasyTodoColors.Ink3 else EasyTodoColors.Ink,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (task.note.isNotBlank()) {
                Text(
                    text = task.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = EasyTodoColors.Ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            task.dueAtMillis?.let { dueAt ->
                Text(
                    text = java.time.Instant.ofEpochMilli(dueAt)
                        .atZone(java.time.ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                    style = MaterialTheme.typography.labelSmall,
                    color = EasyTodoColors.Red,
                )
            }
        }
        if (!showRestore) {
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "删除任务",
                    tint = EasyTodoColors.Ink3,
                )
            }
        }
    }
}

@Composable
private fun EmptyPaperState(
    message: String,
    hint: String,
    canAdd: Boolean,
    onAdd: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 64.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CoffeeCup()
        Text(
            text = message,
            modifier = Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = EasyTodoColors.Ink2,
        )
        if (canAdd) {
            Text(
                text = hint,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clickable(onClick = onAdd),
                style = MaterialTheme.typography.labelLarge,
                color = EasyTodoColors.Red,
            )
        }
    }
}

@Composable
private fun CoffeeCup() {
    Canvas(modifier = Modifier.size(56.dp)) {
        drawRoundRect(
            color = EasyTodoColors.Ink2,
            topLeft = Offset(10.dp.toPx(), 18.dp.toPx()),
            size = Size(32.dp.toPx(), 25.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawArc(
            color = EasyTodoColors.Ink2,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(36.dp.toPx(), 22.dp.toPx()),
            size = Size(14.dp.toPx(), 16.dp.toPx()),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawLine(
            color = EasyTodoColors.Ink2,
            start = Offset(6.dp.toPx(), 48.dp.toPx()),
            end = Offset(48.dp.toPx(), 48.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
        )
    }
}

@Composable
private fun CalendarPaper(
    tasks: List<TodoTask>,
    onEdit: (TodoTask) -> Unit,
) {
    val month = remember { YearMonth.now() }
    val firstOffset = month.atDay(1).dayOfWeek.value % 7
    val daysInMonth = month.lengthOfMonth()
    val tasksByDay = tasks.groupBy { task ->
        task.dueAtMillis?.let {
            java.time.Instant.ofEpochMilli(it)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 64.dp, end = 8.dp, bottom = 24.dp),
    ) {
        repeat(6) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val index = row * 7 + column
                    val day = index - firstOffset + 1
                    val date = if (day in 1..daysInMonth) month.atDay(day) else null
                    val dayTasks = date?.let { tasksByDay[it].orEmpty() }.orEmpty()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .border(0.5.dp, EasyTodoColors.PaperBorder)
                            .clickable(enabled = dayTasks.isNotEmpty()) {
                                dayTasks.firstOrNull()?.let(onEdit)
                            }
                            .padding(4.dp),
                    ) {
                        Text(
                            text = date?.dayOfMonth?.toString().orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (date == LocalDate.now()) EasyTodoColors.Red else EasyTodoColors.Ink2,
                        )
                        dayTasks.take(2).forEach { task ->
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = EasyTodoColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasPaper(
    tasks: List<TodoTask>,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
) {
    if (tasks.isEmpty()) {
        EmptyPaperState("画布暂无任务", "点击添加待办", true, onAdd)
        return
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(
                color = EasyTodoColors.Ink3.copy(alpha = 0.35f),
                start = Offset(84.dp.toPx(), 24.dp.toPx()),
                end = Offset(84.dp.toPx(), size.height - 24.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 64.dp, end = 12.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(tasks.size, key = { tasks[it].id }) { index ->
                val task = tasks[index]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .background(EasyTodoColors.Brass, CircleShape),
                    )
                    Card(
                        onClick = { onEdit(task) },
                        modifier = Modifier.padding(start = 12.dp),
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = EasyTodoColors.Paper,
                        ),
                    ) {
                        Text(
                            text = task.title,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = EasyTodoColors.Ink,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PileHint(modifier: Modifier = Modifier) {
    Text(
        text = "点击纸张切换 · 点击任务编辑 · 返回键关闭详情",
        modifier = modifier
            .background(Color(0x80000000))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = EasyTodoColors.PaperText,
    )
}

private data class PreviewPlacement(
    val alignment: Alignment,
    val x: Dp,
    val y: Dp,
    val rotation: Float,
)
