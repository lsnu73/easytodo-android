package com.easytodo.wang.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.easytodo.wang.data.CanvasLayoutStore
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.data.holiday.HolidayCalendar

@Composable
fun EasyTodoApp(
    viewModel: TaskViewModel,
    settingsViewModel: SettingsViewModel,
    aiSettingsViewModel: AiSettingsViewModel,
    notificationViewModel: NotificationViewModel,
    holidayCalendar: HolidayCalendar,
    canvasLayoutStore: CanvasLayoutStore,
    notificationTaskId: String? = null,
    onNotificationTaskHandled: () -> Unit = {},
    notificationCenterRequested: Boolean = false,
    onNotificationCenterHandled: () -> Unit = {},
    onTestNotification: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val settings by settingsViewModel.uiState.collectAsState()
    val unreadCount by notificationViewModel.unreadCount.collectAsState()
    val aiGenerating by viewModel.aiGenerating.collectAsState()
    var editorOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsSection by remember { mutableStateOf(SettingsSection.ABOUT) }
    var aiMessage by remember { mutableStateOf<String?>(null) }
    var notificationsOpen by remember { mutableStateOf(notificationCenterRequested) }
    var editingTask by remember { mutableStateOf<TodoTask?>(null) }

    fun openEditor(task: TodoTask?) {
        editingTask = task
        editorOpen = true
    }

    LaunchedEffect(notificationTaskId, state.allTasks) {
        val id = notificationTaskId ?: return@LaunchedEffect
        val task = viewModel.findTask(id) ?: return@LaunchedEffect
        notificationsOpen = false
        openEditor(task)
        onNotificationTaskHandled()
    }

    LaunchedEffect(notificationCenterRequested) {
        if (notificationCenterRequested) notificationsOpen = true
    }

    if (notificationsOpen) {
        BackHandler {
            notificationsOpen = false
            onNotificationCenterHandled()
        }
        NotificationCenterScreen(
            viewModel = notificationViewModel,
            onDismiss = {
                notificationsOpen = false
                onNotificationCenterHandled()
            },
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
                backgroundObscured = settingsOpen,
                aiGenerating = aiGenerating,
                aiPrivacyConfirmed = settings.aiPrivacyConfirmed,
                onConfirmAiPrivacy = settingsViewModel::confirmAiPrivacy,
                aiMessage = aiMessage,
                onAiMessageConsumed = { aiMessage = null },
                onOpenAiSettings = {
                    settingsSection = SettingsSection.AI
                    settingsOpen = true
                },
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
                onEditorSave = { title, note, dueAtMillis, reminder, recurrence ->
                    val task = editingTask
                    if (task == null) {
                        viewModel.addTask(title, note, dueAtMillis, reminder, recurrence)
                    } else {
                        viewModel.updateTask(task.id, title, note, dueAtMillis, reminder, recurrence)
                    }
                    if (task == null) editorOpen = false
                },
                onEditorDelete = { task ->
                    viewModel.deleteTask(task.id)
                    editorOpen = false
                },
                onEditorDismiss = { editorOpen = false },
                onSettings = { settingsOpen = !settingsOpen },
                onSettingsSection = { settingsSection = it },
                settingsContent = {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        aiViewModel = aiSettingsViewModel,
                        onDismiss = { settingsOpen = false },
                        section = settingsSection,
                        onSectionChange = { settingsSection = it },
                        onTestNotification = onTestNotification,
                    )
                },
                onAiGenerate = { title, note ->
                    viewModel.generateWithAi(title, note) { result ->
                        editorOpen = false
                        aiMessage = result.message
                    }
                },
                onNotifications = { notificationsOpen = true },
                unreadCount = unreadCount,
                holidayCalendar = holidayCalendar,
                canvasLayoutStore = canvasLayoutStore,
                onCanvasAddTask = { title, onAdded -> viewModel.addTask(title, "", null, onAdded = onAdded) },
                onCanvasConnect = { targetId, prerequisiteIds -> viewModel.setPrerequisites(targetId, prerequisiteIds) },
                onCanvasDisconnect = { taskId, parentId, prerequisiteId ->
                    if (parentId != null) viewModel.setParent(taskId, null)
                    if (prerequisiteId != null) {
                        viewModel.findTask(taskId)?.let { target ->
                            viewModel.setPrerequisites(target.id, target.prerequisiteIds - prerequisiteId)
                        }
                    }
                },
                onCanvasRemove = viewModel::removeCanvasRelations,
            )
        }
    }
}
