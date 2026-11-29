package com.easytodo.wang.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.easytodo.wang.data.TodoTask

@Composable
fun EasyTodoApp(
    viewModel: TaskViewModel,
    settingsViewModel: SettingsViewModel,
    notificationViewModel: NotificationViewModel,
) {
    val state by viewModel.uiState.collectAsState()
    val settings by settingsViewModel.uiState.collectAsState()
    val unreadCount by notificationViewModel.unreadCount.collectAsState()
    var editorOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var notificationsOpen by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TodoTask?>(null) }

    fun openEditor(task: TodoTask?) {
        editingTask = task
        editorOpen = true
    }

    if (notificationsOpen) {
        BackHandler { notificationsOpen = false }
        NotificationCenterScreen(
            viewModel = notificationViewModel,
            onDismiss = { notificationsOpen = false },
            onOpenTask = { id ->
                viewModel.findTask(id)?.let { task ->
                    notificationsOpen = false
                    openEditor(task)
                }
            },
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            PaperPileScreen(
                state = state,
                animationMode = settings.animationMode,
                editorOpen = editorOpen,
                editorTask = editingTask,
                onView = viewModel::setView,
                onQuery = viewModel::setQuery,
                onToggle = { task -> viewModel.setCompleted(task.id, !task.isCompleted) },
                onDelete = { task -> viewModel.deleteTask(task.id) },
                onRestore = { task -> viewModel.restoreTask(task.id) },
                onEmptyTrash = viewModel::emptyTrash,
                onEdit = ::openEditor,
                onAdd = { openEditor(null) },
                onEditorSave = { title, note, dueAtMillis ->
                    val task = editingTask
                    if (task == null) {
                        viewModel.addTask(title, note, dueAtMillis)
                    } else {
                        viewModel.updateTask(task.id, title, note, dueAtMillis)
                    }
                    editorOpen = false
                },
                onEditorDelete = { task ->
                    viewModel.deleteTask(task.id)
                    editorOpen = false
                },
                onEditorDismiss = { editorOpen = false },
                onSettings = { settingsOpen = true },
                onNotifications = { notificationsOpen = true },
                unreadCount = unreadCount,
            )
            if (settingsOpen) {
                SettingsScreen(viewModel = settingsViewModel, onDismiss = { settingsOpen = false })
            }
        }
    }
}
