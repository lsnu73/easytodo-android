package com.easytodo.wang.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

class NotificationRepository(
    private val storage: NotificationStorage,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val mutableNotifications = MutableStateFlow<List<AppNotification>>(emptyList())
    private var dismissedNotifications = emptyList<AppNotification>()
    private var loaded = false
    val notifications: StateFlow<List<AppNotification>> = mutableNotifications.asStateFlow()

    suspend fun load() = withContext(dispatcher) {
        mutex.withLock {
            val stored = prune(storage.read(), nowMillis())
            dismissedNotifications = stored.filter { it.isDismissed }
            mutableNotifications.value = stored.filterNot { it.isDismissed }
            loaded = true
        }
    }

    suspend fun publish(
        kind: NotificationKind,
        title: String,
        message: String,
        taskId: String? = null,
        dueAtMillis: Long? = null,
        sourceKey: String? = null,
        action: NotificationAction? = null,
    ): AppNotification? = withLoadedLock {
        val now = nowMillis()
        val current = prune(mutableNotifications.value + dismissedNotifications, now)
        if (sourceKey != null && current.any { it.kind == kind && it.sourceKey == sourceKey }) {
            return@withLoadedLock null
        }
        val notification = AppNotification(
            id = UUID.randomUUID().toString(),
            kind = kind,
            title = title,
            message = message,
            occurredAtMillis = now,
            taskId = taskId,
            dueAtMillis = dueAtMillis,
            sourceKey = sourceKey,
            action = action,
            systemNotificationPosted = false,
        )
        val updated = (listOf(notification) + current.filterNot { it.isDismissed })
            .sortedByDescending { it.occurredAtMillis }
        persist(updated, current.filter { it.isDismissed })
        notification
    }

    suspend fun markRead(id: String) = update { items ->
        items.map { if (it.id == id) it.copy(isRead = true) else it }
    }

    suspend fun markAllRead() = update { items ->
        items.map { it.copy(isRead = true) }
    }

    suspend fun markSystemNotificationPosted(id: String) = update { items ->
        items.map { if (it.id == id) it.copy(systemNotificationPosted = true) else it }
    }

    suspend fun markSystemNotificationSuppressed(id: String) = update { items ->
        items.map { if (it.id == id) it.copy(systemNotificationSuppressed = true) else it }
    }

    suspend fun pendingSystemNotifications(): List<AppNotification> = withLoadedLock {
        val oldestPendingMillis = nowMillis() - SYSTEM_DELIVERY_STALE_MILLIS
        mutableNotifications.value.filter {
            !it.systemNotificationSuppressed && it.systemNotificationPosted == false && it.occurredAtMillis >= oldestPendingMillis
        }
    }

    suspend fun deleteAll() = withLoadedLock {
        val updatedDismissed = prune(
            dismissedNotifications + mutableNotifications.value.map { it.copy(isDismissed = true) },
            nowMillis(),
        ).distinctBy { it.id }
        persist(emptyList(), updatedDismissed)
    }

    suspend fun delete(id: String) = withLoadedLock {
        val target = mutableNotifications.value.firstOrNull { it.id == id } ?: return@withLoadedLock
        val visible = mutableNotifications.value.filterNot { it.id == id }
        val updatedDismissed = prune(
            dismissedNotifications + target.copy(isDismissed = true),
            nowMillis(),
        ).distinctBy { it.id }
        persist(visible, updatedDismissed)
    }

    suspend fun pruneExpired() = withLoadedLock {
        val visible = prune(mutableNotifications.value, nowMillis())
        val dismissed = prune(dismissedNotifications, nowMillis())
        if (visible != mutableNotifications.value || dismissed != dismissedNotifications) {
            persist(visible, dismissed)
        }
    }

    private suspend fun update(transform: (List<AppNotification>) -> List<AppNotification>) =
        withLoadedLock {
            val updated = transform(mutableNotifications.value)
            persist(updated)
        }

    private suspend fun persist(
        visible: List<AppNotification>,
        dismissed: List<AppNotification> = dismissedNotifications,
    ) {
        val records = (visible + dismissed).sortedByDescending { it.occurredAtMillis }
        storage.write(records)
        dismissedNotifications = dismissed
        mutableNotifications.value = visible
    }

    private suspend fun <T> withLoadedLock(block: suspend () -> T): T = withContext(dispatcher) {
        mutex.withLock {
            if (!loaded) {
                val stored = prune(storage.read(), nowMillis())
                dismissedNotifications = stored.filter { it.isDismissed }
                mutableNotifications.value = stored.filterNot { it.isDismissed }
                loaded = true
            }
            block()
        }
    }

    private fun prune(items: List<AppNotification>, now: Long): List<AppNotification> =
        items.filter { it.occurredAtMillis >= now - SEVEN_DAYS_MILLIS }
            .sortedByDescending { it.occurredAtMillis }

    companion object {
        private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
        private const val SYSTEM_DELIVERY_STALE_MILLIS = 24L * 60L * 60L * 1000L
    }
}
