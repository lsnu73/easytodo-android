package com.easytodo.wang.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationAction
import com.easytodo.wang.data.NotificationActionKind
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.NotificationRepository
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.data.TodoTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class NotificationUiState(
    val notifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val onlyUnread: Boolean = false,
)

class NotificationViewModel(
    private val taskRepository: TaskRepository,
    private val notificationRepository: NotificationRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    private val onlyUnread = MutableStateFlow(false)

    val unreadCount: StateFlow<Int> = notificationRepository.notifications
        .map { items -> items.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val uiState: StateFlow<NotificationUiState> = combine(
        notificationRepository.notifications,
        onlyUnread,
    ) { items, unreadOnly ->
        NotificationUiState(
            notifications = if (unreadOnly) items.filterNot { it.isRead } else items,
            unreadCount = items.count { !it.isRead },
            onlyUnread = unreadOnly,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationUiState(),
    )

    init {
        viewModelScope.launch {
            notificationRepository.load()
            taskRepository.tasks.collect { tasks -> scanTasks(tasks) }
        }
        viewModelScope.launch {
            while (true) {
                scanTasks(taskRepository.tasks.value)
                delay(60_000L)
            }
        }
    }

    fun setOnlyUnread(value: Boolean) {
        onlyUnread.value = value
    }

    fun markRead(id: String) {
        viewModelScope.launch { notificationRepository.markRead(id) }
    }

    fun markAllRead() {
        viewModelScope.launch { notificationRepository.markAllRead() }
    }

    fun completeTask(id: String) {
        viewModelScope.launch { taskRepository.setCompleted(id, true) }
    }

    fun rescan() {
        viewModelScope.launch { scanTasks(taskRepository.tasks.value) }
    }

    private suspend fun scanTasks(tasks: List<TodoTask>) {
        scanTaskNotifications(tasks, nowMillis(), notificationRepository, zoneId)
    }

    companion object {
        fun factory(
            taskRepository: TaskRepository,
            notificationRepository: NotificationRepository,
            nowMillis: () -> Long = System::currentTimeMillis,
            zoneId: ZoneId = ZoneId.systemDefault(),
        ) = viewModelFactory {
            initializer { NotificationViewModel(taskRepository, notificationRepository, nowMillis, zoneId) }
        }
    }
}

internal suspend fun scanTaskNotifications(
    tasks: List<TodoTask>,
    now: Long,
    notificationRepository: NotificationRepository,
    zoneId: ZoneId,
) {
    val today = Instant.ofEpochMilli(now).atZone(zoneId).toLocalDate()
    tasks.filter { !it.isDeleted && !it.isCompleted && it.dueAtMillis != null }
        .forEach { task ->
            val dueAt = requireNotNull(task.dueAtMillis)
            val dueDate = Instant.ofEpochMilli(dueAt).atZone(zoneId).toLocalDate()
            when {
                dueDate.isBefore(today) -> notificationRepository.publish(
                    kind = NotificationKind.OVERDUE,
                    title = task.title,
                    message = "任务已逾期，请尽快处理。",
                    taskId = task.id,
                    sourceKey = "overdue:${task.id}:$dueDate",
                    action = NotificationAction("完成任务", NotificationActionKind.COMPLETE_TASK, task.id),
                )
                dueDate == today -> notificationRepository.publish(
                    kind = NotificationKind.TODO_DUE,
                    title = task.title,
                    message = "任务今天到期。",
                    taskId = task.id,
                    sourceKey = "due:${task.id}:$dueDate",
                    action = NotificationAction("完成任务", NotificationActionKind.COMPLETE_TASK, task.id),
                )
            }

            val reminderAt = task.reminder.reminderAtMillis(dueAt) ?: return@forEach
            if (reminderAt > now || reminderAt < now - REMINDER_STALE_MILLIS) return@forEach
            val reminderTime = Instant.ofEpochMilli(reminderAt).atZone(zoneId)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
            notificationRepository.publish(
                kind = NotificationKind.REMINDER,
                title = task.title,
                message = "任务提醒，计划时间 $reminderTime。",
                taskId = task.id,
                sourceKey = "reminder:${task.id}:$reminderAt",
                action = NotificationAction("查看任务", NotificationActionKind.OPEN_TASK, task.id),
            )
        }
}

private const val REMINDER_STALE_MILLIS = 24L * 60L * 60L * 1000L
