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
    private val outbox: TaskOutboxStore? = null,
) {
    private val mutex = Mutex()
    private val mutableTasks = MutableStateFlow<List<TodoTask>>(emptyList())
    val tasks: StateFlow<List<TodoTask>> = mutableTasks.asStateFlow()

    private val mutableOutboxSignal = MutableStateFlow(0L)
    val outboxSignal: StateFlow<Long> = mutableOutboxSignal.asStateFlow()

    private var loaded = false
    private var outboxLoaded = false
    private val pendingOps = mutableListOf<TaskOutboxOperation>()

    suspend fun load() = withContext(dispatcher) {
        mutex.withLock {
            val merged = loadOutboxLocked(storage.read())
            mutableTasks.value = merged.sortedWith(activeTaskOrder())
            loaded = true
        }
    }

    /** 保证首次访问前已完成发件箱恢复与旧数据登记。 */
    suspend fun ensureLoaded() = withContext(dispatcher) {
        mutex.withLock {
            if (loaded) return@withLock
            val merged = loadOutboxLocked(storage.read())
            mutableTasks.value = merged.sortedWith(activeTaskOrder())
            loaded = true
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

    /** 仅跳过当前实例：推进到下一次发生；推导不出下一次时退化为整条删除。 */
    suspend fun skipOccurrence(id: String) = mutate { tasks ->
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id && !task.isDeleted && !task.isCompleted && task.recurrence != RecurrenceRule.NONE) {
                val next = RecurrenceCalculator.nextOccurrence(
                    baseTimeMillis = task.dueAtMillis ?: now,
                    rule = task.recurrence,
                    zoneId = zoneId,
                    holidayCalendar = holidayCalendar,
                )
                if (next != null) {
                    task.copy(
                        dueAtMillis = next,
                        snoozedReminderAtMillis = null,
                        updatedAtMillis = now,
                    )
                } else {
                    task.copy(deletedAtMillis = now, updatedAtMillis = now)
                }
            } else {
                task
            }
        }
    }

    /** 终止重复：保留当前待办并清除重复规则。 */
    suspend fun stopRecurrence(id: String) = mutate { tasks ->
        val now = nowMillis()
        tasks.map { task ->
            if (task.id == id && !task.isDeleted) {
                task.copy(recurrence = RecurrenceRule.NONE, updatedAtMillis = now)
            } else {
                task
            }
        }
    }

    suspend fun deleteTask(id: String) = mutate { tasks ->
        softDeleteTasks(tasks, setOf(id), nowMillis())
    }

    /** 删除当前步骤以及同一父任务下排在它之后的步骤。 */
    suspend fun deleteTaskWithFollowingSteps(id: String) = mutate { tasks ->
        val step = tasks.firstOrNull { it.id == id }
        val seed = if (step != null) setOf(id) + TaskRelations.followingSteps(step, tasks) else setOf(id)
        softDeleteTasks(tasks, seed, nowMillis())
    }

    private fun softDeleteTasks(tasks: List<TodoTask>, seeds: Set<String>, now: Long): List<TodoTask> {
        val ids = seeds.toMutableSet()
        var changed = true
        while (changed) {
            changed = false
            tasks.forEach { task -> if (task.parentId in ids && ids.add(task.id)) changed = true }
        }
        return tasks.map { task ->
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
     * 应用同步响应：reset 时用主机集合替换本地并叠回尚未确认的发件箱操作；否则按 updatedAt 做记录级 LWW。
     * 远端写入不产生发件箱操作，界面刷新不会触发下一轮上传。
     */
    suspend fun applySyncResponse(
        changes: List<TodoTask>,
        reset: Boolean,
        excludeOperationIds: Set<String> = emptySet(),
    ) = withContext(dispatcher) {
        mutex.withLock {
            if (!loaded) {
                val merged = loadOutboxLocked(storage.read())
                mutableTasks.value = merged.sortedWith(activeTaskOrder())
                loaded = true
            }
            val next = if (reset) {
                val byId = LinkedHashMap<String, TodoTask>()
                changes.forEach { byId[it.id] = it }
                pendingOps.forEach { operation ->
                    if (operation.operationId in excludeOperationIds) return@forEach
                    val existing = byId[operation.task.id]
                    if (existing == null || operation.task.updatedAtMillis > existing.updatedAtMillis) {
                        byId[operation.task.id] = operation.task
                    }
                }
                byId.values.toList()
            } else {
                val byId = LinkedHashMap<String, TodoTask>()
                mutableTasks.value.forEach { byId[it.id] = it }
                val unsentMax = mutableMapOf<String, Long>()
                pendingOps.forEach { operation ->
                    if (operation.operationId in excludeOperationIds) return@forEach
                    val current = unsentMax[operation.task.id]
                    if (current == null || operation.task.updatedAtMillis > current) {
                        unsentMax[operation.task.id] = operation.task.updatedAtMillis
                    }
                }
                changes.forEach { incoming ->
                    val existing = byId[incoming.id]
                    // 时间戳相同：有尚未发送的本地编辑时保留本地，否则采用主机权威版本。
                    val localEditPending = existing != null && unsentMax[incoming.id] == existing.updatedAtMillis
                    if (existing == null ||
                        incoming.updatedAtMillis > existing.updatedAtMillis ||
                        (incoming.updatedAtMillis == existing.updatedAtMillis && !localEditPending)
                    ) {
                        byId[incoming.id] = incoming
                    }
                }
                byId.values.toList()
            }
            val sorted = next.sortedWith(activeTaskOrder())
            storage.write(sorted)
            mutableTasks.value = sorted
        }
    }

    suspend fun pendingOperations(): List<TaskOutboxOperation> = withContext(dispatcher) {
        mutex.withLock {
            if (!loaded) {
                val merged = loadOutboxLocked(storage.read())
                mutableTasks.value = merged.sortedWith(activeTaskOrder())
                loaded = true
            }
            pendingOps.toList()
        }
    }

    /** 只删除本次主机已确认的操作；请求期间新增的操作继续留在发件箱。 */
    suspend fun acknowledgeOperations(operationIds: Collection<String>) = withContext(dispatcher) {
        if (operationIds.isEmpty()) return@withContext
        mutex.withLock {
            if (!loaded) {
                val merged = loadOutboxLocked(storage.read())
                mutableTasks.value = merged.sortedWith(activeTaskOrder())
                loaded = true
            }
            val remaining = pendingOps.filterNot { it.operationId in operationIds }
            if (remaining.size == pendingOps.size) return@withLock
            outbox?.write(remaining)
            pendingOps.clear()
            pendingOps.addAll(remaining)
            signalOutbox()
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
                    prerequisiteIds = draft.prerequisiteClientIds.mapNotNull { ids[it] }
                        .filter { it != ids[draft.clientId] },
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
                if (!loaded) {
                    val merged = loadOutboxLocked(storage.read())
                    mutableTasks.value = merged.sortedWith(activeTaskOrder())
                    loaded = true
                }
                val current = mutableTasks.value
                val updated = transform(current).sortedWith(activeTaskOrder())
                enqueueLocalChanges(current, updated)
                storage.write(updated)
                mutableTasks.value = updated
                updated
            }
        }

    /** 本地写入先落发件箱，再写任务表；发件箱写失败时任务表保持不变。 */
    private suspend fun enqueueLocalChanges(previous: List<TodoTask>, next: List<TodoTask>) {
        val store = outbox ?: return
        val previousById = previous.associateBy { it.id }
        val now = nowMillis()
        val operations = next.mapNotNull { task ->
            val old = previousById[task.id]
            if (old == null || old.updatedAtMillis != task.updatedAtMillis || old.deletedAtMillis != task.deletedAtMillis) {
                TaskOutboxOperation(UUID.randomUUID().toString(), now, task)
            } else {
                null
            }
        }
        if (operations.isEmpty()) return
        val updated = pendingOps + operations
        store.write(updated)
        pendingOps.clear()
        pendingOps.addAll(updated)
        signalOutbox()
    }

    /** 加载发件箱；文件不存在或损坏时把现有任务登记为待发一次，并补写任务表缺失的操作。 */
    private suspend fun loadOutboxLocked(stored: List<TodoTask>): List<TodoTask> {
        val store = outbox ?: return stored
        if (!outboxLoaded) {
            val saved = store.read()
            pendingOps.clear()
            if (saved == null) {
                if (stored.isNotEmpty()) {
                    val now = nowMillis()
                    stored.forEach { pendingOps += TaskOutboxOperation(UUID.randomUUID().toString(), now, it) }
                    store.write(pendingOps.toList())
                }
            } else {
                pendingOps += saved
            }
            outboxLoaded = true
        }
        val merged = applyPendingToTasks(stored)
        if (stored.associateBy { it.id } != merged.associateBy { it.id }) {
            storage.write(merged)
        }
        return merged
    }

    private fun applyPendingToTasks(
        tasks: List<TodoTask>,
        excludeOperationIds: Set<String> = emptySet(),
    ): List<TodoTask> {
        if (pendingOps.isEmpty()) return tasks
        val byId = LinkedHashMap<String, TodoTask>()
        tasks.forEach { byId[it.id] = it }
        pendingOps.forEach { operation ->
            if (operation.operationId in excludeOperationIds) return@forEach
            val existing = byId[operation.task.id]
            if (existing == null || operation.task.updatedAtMillis > existing.updatedAtMillis) {
                byId[operation.task.id] = operation.task
            }
        }
        return byId.values.toList()
    }

    private fun signalOutbox() {
        mutableOutboxSignal.value = mutableOutboxSignal.value + 1
    }
}

fun activeTaskOrder(): Comparator<TodoTask> = compareBy<TodoTask> { if (it.kind == TaskKind.TASK) 0 else 1 }
    .thenBy { it.dueAtMillis == null }
    .thenBy { it.dueAtMillis ?: Long.MAX_VALUE }
    .thenByDescending { it.updatedAtMillis }
