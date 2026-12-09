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
import com.easytodo.wang.data.TaskRelations
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.holiday.HolidayCalendar

private data class PendingTimeEdit(
    val taskId: String,
    val title: String,
    val note: String,
    val dueAtMillis: Long?,
    val reminder: ReminderRule,
    val recurrence: RecurrenceRule,
    val conflicts: List<String>,
)

@Composable
fun EasyTodoApp(
    viewModel: TaskViewModel,
    settingsViewModel: SettingsViewModel,
    aiSettingsViewModel: AiSettingsViewModel,
    notificationViewModel: NotificationViewModel,
    syncViewModel: SyncViewModel,
    holidayCalendar: HolidayCalendar,
    canvasLayoutStore: CanvasLayoutStore,
    notificationTaskId: String? = null,
    onNotificationTaskHandled: () -> Unit = {},
    notificationCenterRequested: Boolean = false,
    onNotificationCenterHandled: () -> Unit = {},
    addTaskRequested: Boolean = false,
    onAddTaskRequestedHandled: () -> Unit = {},
    syncSettingsRequested: Boolean = false,
    onSyncSettingsRequestedHandled: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val settings by settingsViewModel.uiState.collectAsState()
    val unreadCount by notificationViewModel.unreadCount.collectAsState()
    val aiGenerating by viewModel.aiGenerating.collectAsState()
    var editorOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsSection by remember { mutableStateOf(SettingsSection.ABOUT) }
    var aiMessage by remember { mutableStateOf<String?>(null) }
    var syncMessage by remember { mutableStateOf<String?>(null) }
    var notificationsOpen by remember { mutableStateOf(notificationCenterRequested) }
    var editingTask by remember { mutableStateOf<TodoTask?>(null) }
    var timelineTask by remember { mutableStateOf<TodoTask?>(null) }
    var pendingTimeEdit by remember { mutableStateOf<PendingTimeEdit?>(null) }

    fun saveTaskEdit(title: String, note: String, dueAtMillis: Long?, reminder: ReminderRule, recurrence: RecurrenceRule) {
        val task = editingTask
        if (task == null) {
            viewModel.addTask(title, note, dueAtMillis, reminder, recurrence)
        } else {
            val conflicts = TaskRelations.timeUpdateConflicts(task.id, dueAtMillis, state.allTasks)
            if (conflicts.isNotEmpty()) {
                pendingTimeEdit = PendingTimeEdit(task.id, title, note, dueAtMillis, reminder, recurrence, conflicts)
                return
            }
            viewModel.updateTask(task.id, title, note, dueAtMillis, reminder, recurrence)
        }
    }

    fun openEditor(task: TodoTask?) {
        editingTask = task
        editorOpen = true
    }

    LaunchedEffect(addTaskRequested) {
        if (addTaskRequested) {
            notificationsOpen = false
            settingsOpen = false
            openEditor(null)
            onAddTaskRequestedHandled()
        }
    }

    LaunchedEffect(syncSettingsRequested) {
        if (syncSettingsRequested) {
            notificationsOpen = false
            settingsSection = SettingsSection.SYNC
            settingsOpen = true
            onSyncSettingsRequestedHandled()
        }
    }

    fun openTask(task: TodoTask) {
        val related = state.allTasks.any { !it.isDeleted && it.id != task.id &&
            (it.parentId == task.id || task.parentId == it.id || it.id in task.prerequisiteIds || task.id in it.prerequisiteIds) }
        when {
            !related -> openEditor(task)
            timelineTask?.id == task.id -> timelineTask = null
            else -> timelineTask = task
        }
    }

    fun dismissEditor() {
        editorOpen = false
        editingTask = null
    }

    fun dismissTimeline() {
        timelineTask = null
    }

    LaunchedEffect(state.allTasks) {
        val currentById = state.allTasks.associateBy { it.id }
        if (timelineTask?.let { currentById[it.id]?.isDeleted } == true ||
            editingTask?.let { currentById[it.id]?.isDeleted } == true
        ) {
            timelineTask = null
            dismissEditor()
        }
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
            onOpenSettings = {
                notificationsOpen = false
                onNotificationCenterHandled()
                settingsOpen = true
            },
            onOpenSyncSettings = {
                notificationsOpen = false
                onNotificationCenterHandled()
                settingsSection = SettingsSection.SYNC
                settingsOpen = true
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
                onDeleteFollowingSteps = { task -> viewModel.deleteTaskWithFollowingSteps(task.id) },
                onDeleteScoped = { task, scope ->
                    when (scope) {
                        RecurrenceDeleteScope.CURRENT -> viewModel.skipOccurrence(task.id)
                        RecurrenceDeleteScope.FUTURE -> viewModel.stopRecurrence(task.id)
                        RecurrenceDeleteScope.ALL -> viewModel.deleteTask(task.id)
                    }
                },
                onRestore = { task -> viewModel.restoreTask(task.id) },
                onEmptyTrash = viewModel::emptyTrash,
                onEdit = ::openTask,
                onEditDetails = ::openEditor,
                timelineTask = timelineTask,
                onTimelineEdit = ::openEditor,
                onTimelineDismiss = ::dismissTimeline,
                onAdd = { openEditor(null) },
                onEditorSave = { title, note, dueAtMillis, reminder, recurrence ->
                    val wasNew = editingTask == null
                    saveTaskEdit(title, note, dueAtMillis, reminder, recurrence)
                    if (wasNew) editorOpen = false
                },
                onEditorDelete = { task ->
                    viewModel.deleteTask(task.id)
                    dismissEditor()
                },
                onEditorDeleteFollowingSteps = { task ->
                    viewModel.deleteTaskWithFollowingSteps(task.id)
                    dismissEditor()
                },
                onEditorDeleteScoped = { task, scope ->
                    when (scope) {
                        RecurrenceDeleteScope.CURRENT -> viewModel.skipOccurrence(task.id)
                        RecurrenceDeleteScope.FUTURE -> viewModel.stopRecurrence(task.id)
                        RecurrenceDeleteScope.ALL -> viewModel.deleteTask(task.id)
                    }
                    dismissEditor()
                },
                onEditorDismiss = ::dismissEditor,
                onStepTimeChange = { step, dueAtMillis ->
                    viewModel.updateTask(step.id, step.title, step.note, dueAtMillis, step.reminder, step.recurrence)
                },
                onSettings = { settingsOpen = !settingsOpen },
                onSettingsSection = { settingsSection = it },
                settingsContent = {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        aiViewModel = aiSettingsViewModel,
                        syncViewModel = syncViewModel,
                        onDismiss = { settingsOpen = false },
                        section = settingsSection,
                        onSectionChange = { settingsSection = it },
                    )
                },
                onAiGenerate = { title, note ->
                    viewModel.generateWithAi(title, note) { result ->
                        editorOpen = false
                        aiMessage = result.message
                    }
                },
                onNotifications = { notificationsOpen = true },
                onSyncNow = {
                    syncViewModel.syncNow { error ->
                        syncMessage = if (error == null) "同步成功" else "同步失败：$error"
                    }
                },
                syncMessage = syncMessage,
                onSyncMessageConsumed = { syncMessage = null },
                unreadCount = unreadCount,
                holidayCalendar = holidayCalendar,
                canvasLayoutStore = canvasLayoutStore,
                onCanvasAddTask = { raw, onAdded ->
                    val now = java.time.ZonedDateTime.now(java.time.ZoneId.systemDefault())
                    val parsed = com.easytodo.wang.data.time.QuickTaskParser.parse(
                        raw,
                        now,
                        java.time.LocalTime.now().withSecond(0).withNano(0),
                    )
                    viewModel.addTask(
                        parsed.title,
                        "",
                        parsed.dueAtMillis,
                        parsed.reminder,
                        parsed.recurrence,
                        onAdded = onAdded,
                    )
                },
                onCanvasConnect = { targetId: String, prerequisiteId: String -> viewModel.addPrerequisite(targetId, prerequisiteId) },
                onCanvasDisconnect = { taskId, parentId, prerequisiteId ->
                    if (parentId != null) viewModel.setParent(taskId, null)
                    if (prerequisiteId != null) viewModel.removePrerequisite(taskId, prerequisiteId)
                },
                onCanvasRemove = viewModel::removeCanvasRelations,
            )
        }
    }
    pendingTimeEdit?.let { edit ->
        PaperConfirmDialog(
            title = ConfirmDialogCopy.TimeConflictTitle,
            message = ConfirmDialogCopy.timeConflictMessage(edit.conflicts),
            actions = listOf(
                PaperDialogAction(
                    label = ConfirmDialogCopy.SaveAnyway,
                    primary = true,
                    onClick = {
                        viewModel.updateTask(edit.taskId, edit.title, edit.note, edit.dueAtMillis, edit.reminder, edit.recurrence)
                        pendingTimeEdit = null
                    },
                ),
                PaperDialogAction(label = ConfirmDialogCopy.CancelEdit, onClick = { pendingTimeEdit = null }),
            ),
            onDismiss = { pendingTimeEdit = null },
        )
    }
}
