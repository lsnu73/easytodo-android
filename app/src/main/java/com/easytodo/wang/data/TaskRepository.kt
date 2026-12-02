package com.easytodo.wang.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.UUID

class TaskRepository(
    private val storage: TaskStorage,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    val holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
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
        reminder: ReminderRule = ReminderRule(),
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
        parentId: String? = null,
        kind: TaskKind = TaskKind.TASK,
        prerequisiteIds: List<String> = emptyList(),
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
            reminder = reminder,
            recurrence = recurrence,
            parentId = parentId,
            kind = kind,
            prerequisiteIds = prerequisiteIds,
        )
        mutate { tasks -> tasks + task }
        return task
    }

    suspend fun updateTask(
        id: String,
        title: String,
        note: String,
        dueAtMillis: Long?,
        reminder: ReminderRule = ReminderRule(),
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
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
                        reminder = reminder,
                        snoozedReminderAtMillis = null,
                        recurrence = recurrence,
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
                if (completed) completeTask(task, now) else task.copy(
                    completedAtMillis = null,
                    updatedAtMillis = now,
                )
            } else {
                task
            }
        }
    }

    suspend fun completeTaskIfDueAt(id: String, expectedDueAtMillis: Long): Boolean {
        var applied = false
        val now = nowMillis()
        mutate { tasks ->
            tasks.map { task ->
                if (task.id == id && !task.isDeleted && !task.isCompleted &&
                    task.dueAtMillis == expectedDueAtMillis
                ) {
                    applied = true
                    completeTask(task, now)
                } else {
                    task
                }
            }
        }
        return applied
    }

    suspend fun snoozeReminder(id: String, minutes: Int) = mutate { tasks ->
        require(minutes > 0) { "延期时长必须大于 0" }
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id && !task.isDeleted && !task.isCompleted) {
                val currentReminderAt = task.nextReminderAtMillis()
                    ?: error("任务没有可延期的提醒")
                task.copy(
                    snoozedReminderAtMillis = maxOf(currentReminderAt, now) + minutes * 60_000L,
                    updatedAtMillis = now,
                )
            } else {
                task
            }
        }
    }

    suspend fun snoozeReminderIfCurrent(
        id: String,
        expectedReminderAtMillis: Long,
        minutes: Int,
    ): Boolean {
        require(minutes > 0) { "延期时长必须大于 0" }
        var applied = false
        val now = nowMillis()
        mutate { tasks ->
            tasks.map { task ->
                if (task.id == id && !task.isDeleted && !task.isCompleted &&
                    task.nextReminderAtMillis() == expectedReminderAtMillis
                ) {
                    applied = true
                    task.copy(
                        snoozedReminderAtMillis = maxOf(expectedReminderAtMillis, now) + minutes * 60_000L,
                        updatedAtMillis = now,
                    )
                } else {
                    task
                }
            }
        }
        return applied
    }

    suspend fun addPrerequisite(id: String, prerequisiteId: String) = mutate { tasks ->
        val current = tasks.firstOrNull { it.id == id } ?: error("任务不存在")
        val prerequisiteIds = (current.prerequisiteIds + prerequisiteId).distinct()
        val errors = TaskRelations.validatePrerequisites(id, prerequisiteIds, tasks)
        require(errors.isEmpty()) { errors.first() }
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id && !task.isDeleted) {
                task.copy(prerequisiteIds = prerequisiteIds, updatedAtMillis = now)
            } else {
                task
            }
        }
    }

    suspend fun removePrerequisite(id: String, prerequisiteId: String) = mutate { tasks ->
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id && !task.isDeleted) {
                task.copy(prerequisiteIds = task.prerequisiteIds - prerequisiteId, updatedAtMillis = now)
            } else {
                task
            }
        }
    }

    suspend fun setPrerequisites(id: String, prerequisiteIds: List<String>) = mutate { tasks ->
        val errors = TaskRelations.validatePrerequisites(id, prerequisiteIds, tasks)
        require(errors.isEmpty()) { errors.first() }
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id && !task.isDeleted) {
                task.copy(prerequisiteIds = prerequisiteIds.distinct(), updatedAtMillis = now)
            } else {
                task
            }
        }
    }

    suspend fun setParent(id: String, parentId: String?) = mutate { tasks ->
        require(parentId == null || parentId != id) { "不能把自己设为父任务" }
        val candidate = (tasks.firstOrNull { it.id == id } ?: error("任务不存在")).copy(parentId = parentId)
        val updated = tasks.map { if (it.id == id) candidate else it }
        if (parentId != null) {
            require(updated.any { it.id == parentId && !it.isDeleted }) { "父任务不存在或已删除" }
            var cursor: String? = parentId
            val visited = mutableSetOf<String>()
            while (cursor != null && visited.add(cursor)) {
                require(cursor != id) { "父子关系会形成循环" }
                cursor = updated.firstOrNull { it.id == cursor }?.parentId
            }
        }
        val now = nowMillis()
        updated.map { if (it.id == id) it.copy(updatedAtMillis = now) else it }
    }

    suspend fun removeCanvasRelations(id: String, remainingCardIds: Set<String>) = mutate { tasks ->
        tasks.map { task ->
            when {
                task.id == id -> task.copy(parentId = null, prerequisiteIds = emptyList())
                task.id in remainingCardIds -> task.copy(
                    parentId = task.parentId?.takeUnless { it == id },
                    prerequisiteIds = task.prerequisiteIds - id,
                )
                else -> task
            }
        }
    }

    suspend fun deleteTask(id: String) = mutate { tasks ->
        val now = nowMillis()
        val ids = mutableSetOf(id)
        var changed = true
        while (changed) {
            changed = false
            tasks.forEach { task -> if (task.parentId in ids && ids.add(task.id)) changed = true }
        }
        tasks.map { task ->
            if (task.id in ids) {
                task.copy(deletedAtMillis = now, updatedAtMillis = now)
            } else {
                task
            }
        }
    }

    suspend fun restoreTask(id: String) = mutate { tasks ->
        val now = nowMillis()
        val ids = mutableSetOf(id)
        var changed = true
        while (changed) {
            changed = false
            tasks.forEach { task -> if (task.parentId in ids && ids.add(task.id)) changed = true }
        }
        tasks.map { task ->
            if (task.id in ids && task.isDeleted) {
                task.copy(deletedAtMillis = null, updatedAtMillis = now)
            } else {
                task
            }
        }
    }

    suspend fun emptyTrash() = mutate { tasks -> tasks.filterNot { it.isDeleted } }

    /**
     * 应用同步结果：resetTo 非空时整体替换为权威集合；否则按 id 覆盖或追加。
     * 保留传入记录的 updatedAtMillis 与删除标记，不回写本地时间。
     */
    suspend fun applySyncChanges(changes: List<TodoTask>, resetTo: List<TodoTask>?) {
        mutate { tasks ->
            when {
                resetTo != null -> resetTo
                changes.isEmpty() -> tasks
                else -> {
                    val byId = tasks.associateBy { it.id }.toMutableMap()
                    changes.forEach { byId[it.id] = it }
                    byId.values.toList()
                }
            }
        }
    }

    suspend fun addGeneratedTasks(tasks: List<AiTaskDraft>): List<TodoTask> {
        require(tasks.isNotEmpty())
        return mutate { current ->
            val now = nowMillis()
            val ids = tasks.associate { draft -> draft.clientId to UUID.randomUUID().toString() }
            val created = tasks.map { draft ->
                TodoTask(
                    id = requireNotNull(ids[draft.clientId]),
                    title = draft.title.trim(),
                    note = draft.note.trim(),
                    dueAtMillis = draft.dueAtMillis,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    reminder = draft.reminder,
                    recurrence = draft.recurrence,
                    parentId = draft.parentClientId?.let { ids[it] },
                    kind = draft.kind,
                )
            }
            current + created
        }
    }

    private fun completeTask(task: TodoTask, now: Long): TodoTask {
        val nextOccurrence = if (task.recurrence != RecurrenceRule.NONE) {
            RecurrenceCalculator.nextOccurrence(
                baseTimeMillis = task.dueAtMillis ?: now,
                rule = task.recurrence,
                zoneId = zoneId,
                holidayCalendar = holidayCalendar,
            )
        } else {
            null
        }
        return if (nextOccurrence != null) {
            task.copy(
                dueAtMillis = nextOccurrence,
                completedAtMillis = null,
                snoozedReminderAtMillis = null,
                updatedAtMillis = now,
            )
        } else {
            task.copy(
                completedAtMillis = now,
                updatedAtMillis = now,
            )
        }
    }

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

fun activeTaskOrder(): Comparator<TodoTask> = compareBy<TodoTask> { if (it.kind == TaskKind.TASK) 0 else 1 }
    .thenBy { it.dueAtMillis == null }
    .thenBy { it.dueAtMillis ?: Long.MAX_VALUE }
    .thenByDescending { it.updatedAtMillis }
