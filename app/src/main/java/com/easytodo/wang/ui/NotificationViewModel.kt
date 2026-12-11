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
import com.easytodo.wang.notifications.dueNotificationKind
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
    val totalCount: Int = 0,
    val unreadCount: Int = 0,
    val onlyUnread: Boolean = false,
)

class NotificationViewModel(
    private val taskRepository: TaskRepository,
    private val notificationRepository: NotificationRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val onTasksChanged: suspend (List<TodoTask>) -> Unit = {},
    private val onNotificationPublished: suspend (AppNotification) -> Unit = {},
    private val onNotificationsDeleted: () -> Unit = {},
    private val onNotificationHandled: (AppNotification) -> Unit = {},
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
            totalCount = items.size,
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
            taskRepository.tasks.collect { tasks ->
                val published = scanTasks(tasks)
                published.forEach { onNotificationPublished(it) }
                onTasksChanged(tasks)
            }
        }
        viewModelScope.launch {
            while (true) {
                val published = scanTasks(taskRepository.tasks.value)
                published.forEach { onNotificationPublished(it) }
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

    fun deleteAll() {
        viewModelScope.launch {
            notificationRepository.deleteAll()
            onNotificationsDeleted()
        }
    }

    fun deleteWithTask(notification: AppNotification) {
        viewModelScope.launch {
            notification.taskId?.let { taskRepository.deleteTask(it) }
            notificationRepository.delete(notification.id)
            onNotificationHandled(notification)
        }
    }

    fun completeTask(id: String, notification: AppNotification? = null) {
        viewModelScope.launch {
            taskRepository.setCompleted(id, true)
            notification?.let {
                notificationRepository.delete(it.id)
                onNotificationHandled(it)
            }
        }
    }

    fun snoozeTask(id: String, minutes: Int = 15, notification: AppNotification? = null) {
        viewModelScope.launch {
            try {
                taskRepository.snoozeReminder(id, minutes)
                notification?.let(onNotificationHandled)
            } catch (_: IllegalStateException) {
                Unit
            }
        }
    }

    fun rescan() {
        viewModelScope.launch {
            val published = scanTasks(taskRepository.tasks.value)
            published.forEach { onNotificationPublished(it) }
        }
    }

    private suspend fun scanTasks(tasks: List<TodoTask>): List<AppNotification> =
        scanTaskNotifications(tasks, nowMillis(), notificationRepository, zoneId)

    companion object {
        fun factory(
            taskRepository: TaskRepository,
            notificationRepository: NotificationRepository,
            nowMillis: () -> Long = System::currentTimeMillis,
            zoneId: ZoneId = ZoneId.systemDefault(),
            onTasksChanged: suspend (List<TodoTask>) -> Unit = {},
            onNotificationPublished: suspend (AppNotification) -> Unit = {},
            onNotificationsDeleted: () -> Unit = {},
            onNotificationHandled: (AppNotification) -> Unit = {},
        ) = viewModelFactory {
            initializer {
                NotificationViewModel(
                    taskRepository,
                    notificationRepository,
                    nowMillis,
                    zoneId,
                    onTasksChanged,
                    onNotificationPublished,
                    onNotificationsDeleted,
                    onNotificationHandled,
                )
            }
        }
    }
}

internal suspend fun scanTaskNotifications(
    tasks: List<TodoTask>,
    now: Long,
    notificationRepository: NotificationRepository,
    zoneId: ZoneId,
): List<AppNotification> {
    val published = mutableListOf<AppNotification>()
    tasks.filter { !it.isDeleted && !it.isCompleted && it.dueAtMillis != null }
        .forEach { task ->
            val dueAt = requireNotNull(task.dueAtMillis)
            val dueDate = Instant.ofEpochMilli(dueAt).atZone(zoneId).toLocalDate()
            when (dueNotificationKind(task, now, zoneId, requireReached = true)) {
                NotificationKind.OVERDUE -> {
                    // 逾期后移除同一任务的“待办到期”，准时提醒下两者不会同时出现。
                    notificationRepository.notifications.value
                        .filter { it.taskId == task.id && it.kind == NotificationKind.TODO_DUE }
                        .forEach { notificationRepository.delete(it.id) }
                    notificationRepository.publish(
                        kind = NotificationKind.OVERDUE,
                        title = task.title,
                        message = "任务已逾期，请尽快处理。",
                        taskId = task.id,
                        dueAtMillis = dueAt,
                        sourceKey = "overdue:${task.id}:$dueDate",
                        action = NotificationAction("完成任务", NotificationActionKind.COMPLETE_TASK, task.id),
                    )?.let(published::add)
                }
                NotificationKind.TODO_DUE -> notificationRepository.publish(
                    kind = NotificationKind.TODO_DUE,
                    title = task.title,
                    message = "任务今天到期。",
                    taskId = task.id,
                    dueAtMillis = dueAt,
                    sourceKey = "due:${task.id}:$dueDate",
                    action = NotificationAction("完成任务", NotificationActionKind.COMPLETE_TASK, task.id),
                )?.let(published::add)
                else -> Unit
            }

            val reminderAt = task.nextReminderAtMillis() ?: return@forEach
            if (reminderAt > now || reminderAt < now - REMINDER_STALE_MILLIS) return@forEach
            val reminderTime = Instant.ofEpochMilli(reminderAt).atZone(zoneId)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
            notificationRepository.publish(
                kind = NotificationKind.REMINDER,
                title = task.title,
                message = "任务提醒，计划时间 $reminderTime。",
                taskId = task.id,
                dueAtMillis = dueAt,
                sourceKey = "reminder:${task.id}:$reminderAt",
                action = NotificationAction("查看任务", NotificationActionKind.OPEN_TASK, task.id),
            )?.let(published::add)
        }
    return published
}

private const val REMINDER_STALE_MILLIS = 24L * 60L * 60L * 1000L
