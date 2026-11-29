package com.easytodo.wang.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskRepositoryTest {
    @Test
    fun addUpdatesCompletesDeletesAndRestoresTask() = runBlocking {
        var now = 1_000L
        val storage = InMemoryTaskStorage()
        val repository = TaskRepository(storage, { now })

        val task = repository.addTask("  买牛奶  ", "低脂", 2_000L)
        assertEquals("买牛奶", task.title)
        assertEquals("低脂", task.note)
        assertEquals(2_000L, task.dueAtMillis)

        now = 2_000L
        repository.updateTask(task.id, "买燕麦奶", "无糖", 3_000L)
        assertEquals("买燕麦奶", repository.tasks.value.single().title)
        assertEquals(3_000L, repository.tasks.value.single().dueAtMillis)

        now = 3_000L
        repository.setCompleted(task.id, true)
        assertEquals(3_000L, repository.tasks.value.single().completedAtMillis)

        now = 4_000L
        repository.setCompleted(task.id, false)
        assertNull(repository.tasks.value.single().completedAtMillis)

        now = 5_000L
        repository.deleteTask(task.id)
        assertTrue(repository.tasks.value.single().isDeleted)

        now = 6_000L
        repository.restoreTask(task.id)
        assertFalse(repository.tasks.value.single().isDeleted)

        now = 7_000L
        repository.deleteTask(task.id)
        repository.emptyTrash()
        assertTrue(repository.tasks.value.isEmpty())
    }

    @Test
    fun loadReadsPersistedTasks() = runBlocking {
        val storage = InMemoryTaskStorage()
        val firstRepository = TaskRepository(storage, { 1_000L })
        firstRepository.addTask("写周报")

        val secondRepository = TaskRepository(storage, { 2_000L })
        secondRepository.load()

        assertEquals("写周报", secondRepository.tasks.value.single().title)
    }

    @Test
    fun blankTitleIsRejected() = runBlocking {
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L })

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.addTask("   ") }
        }
        Unit
    }
}
