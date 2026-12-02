package com.easytodo.wang.data

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskRepositoryOutboxTest {
    private fun task(
        id: String,
        title: String = id,
        updatedAt: Long = 1_000L,
        deletedAt: Long? = null,
    ) = TodoTask(
        id = id,
        title = title,
        createdAtMillis = updatedAt,
        updatedAtMillis = updatedAt,
        deletedAtMillis = deletedAt,
    )

    @Test
    fun localWritesAppendOutboxSnapshots() = runBlocking {
        var now = 1_000L
        val outbox = InMemoryTaskOutboxStore(emptyList())
        val repository = TaskRepository(InMemoryTaskStorage(), { now }, outbox = outbox)

        val created = repository.addTask("写周报")
        assertEquals(1, repository.pendingOperations().size)
        assertEquals(created.id, repository.pendingOperations().single().task.id)

        now = 2_000L
        repository.updateTask(created.id, "写月报", "", 3_000L)
        assertEquals(2, repository.pendingOperations().size)

        now = 3_000L
        repository.deleteTask(created.id)
        val latest = repository.pendingOperations().last()
        assertEquals(3, repository.pendingOperations().size)
        assertTrue(latest.task.isDeleted)
        assertEquals(3_000L, latest.task.deletedAtMillis)
    }

    @Test
    fun remoteApplyDoesNotEnqueueOperations() = runBlocking {
        var now = 1_000L
        val outbox = InMemoryTaskOutboxStore(emptyList())
        val repository = TaskRepository(InMemoryTaskStorage(), { now }, outbox = outbox)
        val created = repository.addTask("本地")

        now = 2_000L
        repository.applySyncResponse(
            changes = listOf(created.copy(title = "主机版本", updatedAtMillis = 5_000L)),
            reset = false,
        )

        assertEquals("主机版本", repository.tasks.value.single().title)
        assertEquals(1, repository.pendingOperations().size)
    }

    @Test
    fun olderIncomingVersionKeepsNewerLocalEdit() = runBlocking {
        var now = 1_000L
        val outbox = InMemoryTaskOutboxStore(emptyList())
        val repository = TaskRepository(InMemoryTaskStorage(), { now }, outbox = outbox)
        val created = repository.addTask("初始")

        now = 2_000L
        repository.updateTask(created.id, "请求期间编辑", "", null)

        repository.applySyncResponse(
            changes = listOf(created.copy(title = "主机旧值", updatedAtMillis = 1_500L)),
            reset = false,
        )

        assertEquals("请求期间编辑", repository.tasks.value.single().title)
        assertEquals(2, repository.pendingOperations().size)
    }

    @Test
    fun resetKeepsUnsentOperationsAndDropsSentOnes() = runBlocking {
        var now = 1_000L
        val outbox = InMemoryTaskOutboxStore(emptyList())
        val repository = TaskRepository(InMemoryTaskStorage(), { now }, outbox = outbox)
        val first = repository.addTask("已发送")
        now = 2_000L
        val second = repository.addTask("未发送")
        val pending = repository.pendingOperations()
        val sentId = pending.first { it.task.id == first.id }.operationId

        val hostTask = task("host-1", "主机任务", updatedAt = 9_000L)
        repository.applySyncResponse(listOf(hostTask), reset = true, excludeOperationIds = setOf(sentId))

        val ids = repository.tasks.value.map { it.id }.toSet()
        assertTrue(ids.contains(hostTask.id))
        assertTrue(ids.contains(second.id))
        assertFalse(ids.contains(first.id))
        assertEquals(2, repository.pendingOperations().size)

        repository.acknowledgeOperations(listOf(sentId))
        assertEquals(1, repository.pendingOperations().size)
        assertEquals(second.id, repository.pendingOperations().single().task.id)
    }

    @Test
    fun loadRecoversTaskThatOnlyExistsInOutbox() = runBlocking {
        val recovered = task("recovered", "发件箱里的任务")
        val outbox = InMemoryTaskOutboxStore(
            listOf(TaskOutboxOperation("op-1", 1_000L, recovered)),
        )
        val storage = InMemoryTaskStorage()
        val repository = TaskRepository(storage, { 1_000L }, outbox = outbox)

        repository.load()

        assertEquals("发件箱里的任务", repository.tasks.value.single().title)
        assertEquals("发件箱里的任务", storage.read().single().title)
    }

    @Test
    fun firstLoadSeedsOutboxFromExistingTasksOnce() = runBlocking {
        val existing = task("existing", "升级前任务")
        val outbox = InMemoryTaskOutboxStore(null)
        val repository = TaskRepository(InMemoryTaskStorage(listOf(existing)), { 1_000L }, outbox = outbox)

        repository.load()
        repository.load()

        assertEquals(1, repository.pendingOperations().size)
        assertEquals(existing.id, outbox.read()?.single()?.task?.id)
    }

    @Test
    fun outboxWriteFailureLeavesTaskTableUntouched() = runBlocking {
        val outbox = InMemoryTaskOutboxStore(emptyList())
        val brokenStorage = object : TaskStorage {
            override suspend fun read(): List<TodoTask> = emptyList()
            override suspend fun write(tasks: List<TodoTask>) = throw IOException("任务表写入失败")
        }
        val repository = TaskRepository(brokenStorage, { 1_000L }, outbox = outbox)

        var failed = false
        try {
            repository.addTask("只写进发件箱")
        } catch (_: IOException) {
            failed = true
        }
        assertTrue(failed)
        assertTrue(repository.tasks.value.isEmpty())

        val restartedStorage = InMemoryTaskStorage()
        val restarted = TaskRepository(restartedStorage, { 1_000L }, outbox = outbox)
        restarted.load()
        assertEquals("只写进发件箱", restarted.tasks.value.single().title)
    }

    @Test
    fun equalVersionWithoutPendingEditTakesAuthoritative() = runBlocking {
        val outbox = InMemoryTaskOutboxStore(emptyList())
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L }, outbox = outbox)
        val local = task("same", "本地", updatedAt = 1_000L)
        repository.applySyncResponse(listOf(local), reset = true)

        repository.applySyncResponse(
            changes = listOf(local.copy(title = "主机同版本", updatedAtMillis = 1_000L)),
            reset = false,
        )

        assertEquals("主机同版本", repository.tasks.value.single().title)
        assertTrue(repository.pendingOperations().isEmpty())
    }

    @Test
    fun equalVersionWithPendingEditKeepsLocal() = runBlocking {
        val outbox = InMemoryTaskOutboxStore(emptyList())
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L }, outbox = outbox)
        val created = repository.addTask("待发送的本地编辑")

        repository.applySyncResponse(
            changes = listOf(created.copy(title = "主机同版本", updatedAtMillis = created.updatedAtMillis)),
            reset = false,
        )

        assertEquals("待发送的本地编辑", repository.tasks.value.single().title)
        assertEquals(1, repository.pendingOperations().size)
    }

    @Test
    fun rejectedVersionAppliesAuthoritativeAndAckRemovesOperation() = runBlocking {
        var now = 1_000L
        val outbox = InMemoryTaskOutboxStore(emptyList())
        val repository = TaskRepository(InMemoryTaskStorage(), { now }, outbox = outbox)
        val created = repository.addTask("旧版本")
        val sentId = repository.pendingOperations().single().operationId

        repository.applySyncResponse(
            changes = listOf(created.copy(title = "主机权威版本", updatedAtMillis = 5_000L)),
            reset = false,
        )
        assertEquals("主机权威版本", repository.tasks.value.single().title)
        assertEquals(1, repository.pendingOperations().size)

        repository.acknowledgeOperations(listOf(sentId))
        assertTrue(repository.pendingOperations().isEmpty())
    }

    @Test
    fun acknowledgeFailureKeepsOperationForRetry() = runBlocking {
        val outbox = FailingOutbox()
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L }, outbox = outbox)
        repository.addTask("待确认")
        val sentId = repository.pendingOperations().single().operationId

        outbox.failWrites = true
        var failed = false
        try {
            repository.acknowledgeOperations(listOf(sentId))
        } catch (_: IOException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals(1, repository.pendingOperations().size)
        assertEquals(1, outbox.read()?.size)
    }

    private class FailingOutbox : TaskOutboxStore {
        var failWrites = false
        private var operations: List<TaskOutboxOperation>? = emptyList()

        override suspend fun read(): List<TaskOutboxOperation>? = operations

        override suspend fun write(operations: List<TaskOutboxOperation>) {
            if (failWrites) throw IOException("发件箱写入失败")
            this.operations = operations.toList()
        }
    }
}