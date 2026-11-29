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
    val notifications: StateFlow<List<AppNotification>> = mutableNotifications.asStateFlow()

    suspend fun load() = withContext(dispatcher) {
        mutex.withLock {
            mutableNotifications.value = prune(storage.read(), nowMillis())
        }
    }

    suspend fun publish(
        kind: NotificationKind,
        title: String,
        message: String,
        taskId: String? = null,
        sourceKey: String? = null,
        action: NotificationAction? = null,
    ) = withContext(dispatcher) {
        mutex.withLock {
            val now = nowMillis()
            val current = prune(mutableNotifications.value, now)
            if (sourceKey != null && current.any { it.kind == kind && it.sourceKey == sourceKey }) {
                return@withLock
            }
            val notification = AppNotification(
                id = UUID.randomUUID().toString(),
                kind = kind,
                title = title,
                message = message,
                occurredAtMillis = now,
                taskId = taskId,
                sourceKey = sourceKey,
                action = action,
            )
            val updated = (listOf(notification) + current).sortedByDescending { it.occurredAtMillis }
            storage.write(updated)
            mutableNotifications.value = updated
        }
    }

    suspend fun markRead(id: String) = update { items ->
        items.map { if (it.id == id) it.copy(isRead = true) else it }
    }

    suspend fun markAllRead() = update { items ->
        items.map { it.copy(isRead = true) }
    }

    suspend fun pruneExpired() = withContext(dispatcher) {
        mutex.withLock {
            val updated = prune(mutableNotifications.value, nowMillis())
            if (updated != mutableNotifications.value) {
                storage.write(updated)
                mutableNotifications.value = updated
            }
        }
    }

    private suspend fun update(transform: (List<AppNotification>) -> List<AppNotification>) =
        withContext(dispatcher) {
            mutex.withLock {
                val updated = transform(mutableNotifications.value)
                storage.write(updated)
                mutableNotifications.value = updated
            }
        }

    private fun prune(items: List<AppNotification>, now: Long): List<AppNotification> =
        items.filter { it.occurredAtMillis >= now - SEVEN_DAYS_MILLIS }
            .sortedByDescending { it.occurredAtMillis }

    companion object {
        private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
    }
}
