package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class JsonTaskStorageTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun writeThenReadReturnsSameTasks() = kotlinx.coroutines.runBlocking {
        val file = File(temporaryFolder.root, "tasks.json")
        val storage = JsonTaskStorage(file)
        val tasks = listOf(
            TodoTask(
                id = "task-1",
                title = "买牛奶",
                note = "低脂",
                dueAtMillis = 1_000L,
                createdAtMillis = 1L,
                updatedAtMillis = 2L,
                reminder = ReminderRule(mode = ReminderMode.BEFORE_1_HOUR),
                recurrence = RecurrenceRule.WEEKLY,
            ),
        )

        storage.write(tasks)
        val loaded = storage.read()

        assertEquals(tasks, loaded)
    }

    @Test
    fun oldJsonWithoutReminderOrRecurrenceUsesDefaults() = kotlinx.coroutines.runBlocking {
        val file = temporaryFolder.newFile("tasks.json")
        file.writeText(
            """
            [{"id":"old-1","title":"旧任务","note":"","dueAtMillis":null,
              "createdAtMillis":1,"updatedAtMillis":2,"completedAtMillis":null,"deletedAtMillis":null}]
            """.trimIndent(),
        )

        val loaded = JsonTaskStorage(file).read()

        assertEquals(ReminderRule(), loaded.single().reminder)
        assertEquals(RecurrenceRule.NONE, loaded.single().recurrence)
    }

    @Test
    fun corruptFileIsBackedUpAndReadReturnsEmptyList() = kotlinx.coroutines.runBlocking {
        val file = temporaryFolder.newFile("tasks.json")
        file.writeText("not json")
        val storage = JsonTaskStorage(file)

        val loaded = storage.read()

        assertTrue(loaded.isEmpty())
        val backups = requireNotNull(file.parentFile).listFiles().orEmpty()
            .filter { it.name.startsWith("tasks.corrupt-") }
        assertEquals(1, backups.size)
        assertEquals("not json", backups.single().readText())
    }
}
