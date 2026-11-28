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

class TaskRepository(
    private val storage: TaskStorage,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val mutableTasks = MutableStateFlow<List<TodoTask>>(emptyList())
    val tasks: StateFlow<List<TodoTask>> = mutableTasks.asStateFlow()

    suspend fun load() = withContext(dispatcher) {
        mutex.withLock {
            mutableTasks.value = storage.read().sortedWith(activeTaskOrder())
        }
    }

    suspend fun addTask(
        title: String,
        note: String = "",
        dueAtMillis: Long? = null,
    ): TodoTask {
        require(title.isNotBlank()) { "Task title cannot be blank" }
        val now = nowMillis()
        val task = TodoTask(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            note = note.trim(),
            dueAtMillis = dueAtMillis,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        mutate { tasks -> tasks + task }
        return task
    }

    suspend fun updateTask(
        id: String,
        title: String,
        note: String,
        dueAtMillis: Long?,
    ) {
        require(title.isNotBlank()) { "Task title cannot be blank" }
        mutate { tasks ->
            val now = nowMillis()
            tasks.map { task ->
                if (task.id == id && !task.isDeleted) {
                    task.copy(
                        title = title.trim(),
                        note = note.trim(),
                        dueAtMillis = dueAtMillis,
                        updatedAtMillis = now,
                    )
                } else {
                    task
                }
            }
        }
    }

    suspend fun setCompleted(id: String, completed: Boolean) = mutate { tasks ->
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id && !task.isDeleted) {
                task.copy(
                    completedAtMillis = if (completed) now else null,
                    updatedAtMillis = now,
                )
            } else {
                task
            }
        }
    }

    suspend fun deleteTask(id: String) = mutate { tasks ->
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id) {
                task.copy(deletedAtMillis = now, updatedAtMillis = now)
            } else {
                task
            }
        }
    }

    suspend fun restoreTask(id: String) = mutate { tasks ->
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id && task.isDeleted) {
                task.copy(deletedAtMillis = null, updatedAtMillis = now)
            } else {
                task
            }
        }
    }

    suspend fun emptyTrash() = mutate { tasks -> tasks.filterNot { it.isDeleted } }

    private suspend fun mutate(transform: (List<TodoTask>) -> List<TodoTask>): List<TodoTask> =
        withContext(dispatcher) {
            mutex.withLock {
                val updated = transform(mutableTasks.value).sortedWith(activeTaskOrder())
                storage.write(updated)
                mutableTasks.value = updated
                updated
            }
        }
}

fun activeTaskOrder(): Comparator<TodoTask> = compareBy<TodoTask> { it.dueAtMillis == null }
    .thenBy { it.dueAtMillis ?: Long.MAX_VALUE }
    .thenByDescending { it.updatedAtMillis }
