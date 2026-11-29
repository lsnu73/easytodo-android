package com.easytodo.wang.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.TaskFilter
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.ui.theme.DeskTopBar
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.PaperHeader
import com.easytodo.wang.ui.theme.PaperSheet
import com.easytodo.wang.ui.theme.deskFilterChipColors
import com.easytodo.wang.ui.theme.deskTextFieldColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun EasyTodoApp(viewModel: TaskViewModel) {
    val state by viewModel.uiState.collectAsState()
    var editorOpen by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TodoTask?>(null) }

    fun openEditor(task: TodoTask?) {
        editingTask = task
        editorOpen = true
    }

    if (editorOpen) {
        BackHandler { editorOpen = false }
        TaskEditorScreen(
            task = editingTask,
            onSave = { title, note, dueAtMillis ->
                val task = editingTask
                if (task == null) {
                    viewModel.addTask(title, note, dueAtMillis)
                } else {
                    viewModel.updateTask(task.id, title, note, dueAtMillis)
                }
                editorOpen = false
            },
            onDelete = { task ->
                viewModel.deleteTask(task.id)
                editorOpen = false
            },
            onDismiss = { editorOpen = false },
        )
    } else {
        TaskListScreen(
            state = state,
            onFilter = viewModel::setFilter,
            onQuery = viewModel::setQuery,
            onToggle = { task -> viewModel.setCompleted(task.id, !task.isCompleted) },
            onDelete = { task -> viewModel.deleteTask(task.id) },
            onRestore = { task -> viewModel.restoreTask(task.id) },
            onEmptyTrash = viewModel::emptyTrash,
            onEdit = ::openEditor,
            onAdd = { openEditor(null) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskListScreen(
    state: TaskUiState,
    onFilter: (TaskFilter) -> Unit,
    onQuery: (String) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEmptyTrash: () -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showEmptyTrashDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            DeskTopBar(
                title = "easyTodo",
                actions = {
                    if (state.filter == TaskFilter.TRASH && state.tasks.isNotEmpty()) {
                        TextButton(onClick = { showEmptyTrashDialog = true }) {
                            Text("清空")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (state.filter != TaskFilter.TRASH) {
                FloatingActionButton(
                    onClick = onAdd,
                    containerColor = EasyTodoColors.Brass,
                    contentColor = EasyTodoColors.Ink,
                ) {
                    Icon(Icons.Default.Add, contentDescription = "添加任务")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = deskTextFieldColors(),
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = EasyTodoColors.BrassLight,
                    )
                },
                label = { Text("搜索标题或备注") },
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(TaskFilter.entries.toList()) { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { onFilter(filter) },
                        colors = deskFilterChipColors(state.filter == filter),
                        label = { Text(filter.label()) },
                    )
                }
            }

            PaperSheet(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                pitch = 56.dp,
            ) {
                PaperHeader(
                    title = state.filter.label(),
                    count = "${state.tasks.size} 项",
                )
                if (state.tasks.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when (state.filter) {
                                TaskFilter.TRASH -> "回收站为空"
                                else -> if (state.query.isBlank()) "暂无任务" else "没有匹配的任务"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = EasyTodoColors.Ink2,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp),
                    ) {
                        items(state.tasks, key = { it.id }) { task ->
                            TaskRow(
                                task = task,
                                showRestore = state.filter == TaskFilter.TRASH,
                                onToggle = { onToggle(task) },
                                onDelete = {
                                    onDelete(task)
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
                                onRestore = { onRestore(task) },
                                onEdit = { onEdit(task) },
                            )
                        }
                    }
                }
            }
        }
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
                    text = dueAt.formatForTask(),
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

private fun TaskFilter.label(): String = when (this) {
    TaskFilter.ALL -> "全部任务"
    TaskFilter.TODAY -> "今天"
    TaskFilter.TOMORROW -> "明天"
    TaskFilter.NEXT_7_DAYS -> "近 7 天"
    TaskFilter.UNSCHEDULED -> "未定时"
    TaskFilter.COMPLETED -> "已完成"
    TaskFilter.TRASH -> "回收站"
}

private fun Long.formatForTask(): String =
    Instant.ofEpochMilli(this)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
