package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TaskQueriesTest {
    private val zoneId = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 11, 29)
    private val now = today
        .atTime(12, 0)
        .atZone(zoneId)
        .toInstant()
        .toEpochMilli()

    @Test
    fun filtersSeparateActiveCompletedUnscheduledAndTrash() {
        val tasks = listOf(
            task("today", now),
            task("tomorrow", atDate(today.plusDays(1))),
            task("unscheduled", null),
            task("completed", now, completed = true),
            task("deleted", now, deleted = true),
        )

        assertEquals(
            listOf("today"),
            TaskQueries.filterTasks(tasks, TaskFilter.TODAY, nowMillis = now, zoneId = zoneId).map { it.title },
        )
        assertEquals(
            listOf("today", "tomorrow", "unscheduled"),
            TaskQueries.filterTasks(tasks, TaskFilter.ALL, nowMillis = now, zoneId = zoneId).map { it.title },
        )
        assertEquals(
            listOf("unscheduled"),
            TaskQueries.filterTasks(tasks, TaskFilter.UNSCHEDULED, nowMillis = now, zoneId = zoneId).map { it.title },
        )
        assertEquals(
            listOf("completed"),
            TaskQueries.filterTasks(tasks, TaskFilter.COMPLETED, nowMillis = now, zoneId = zoneId).map { it.title },
        )
        assertEquals(
            listOf("deleted"),
            TaskQueries.filterTasks(tasks, TaskFilter.TRASH, nowMillis = now, zoneId = zoneId).map { it.title },
        )
    }

    @Test
    fun searchMatchesTitleAndNoteIgnoringCase() {
        val tasks = listOf(task("Weekly Report", null, note = "Write Summary"))

        assertEquals(1, TaskQueries.filterTasks(tasks, TaskFilter.ALL, "report").size)
        assertEquals(1, TaskQueries.filterTasks(tasks, TaskFilter.ALL, "summary").size)
        assertTrue(TaskQueries.filterTasks(tasks, TaskFilter.ALL, "missing").isEmpty())
    }

    private fun atDate(date: LocalDate): Long =
        date.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()

    private fun task(
        title: String,
        dueAtMillis: Long?,
        note: String = "",
        completed: Boolean = false,
        deleted: Boolean = false,
    ) = TodoTask(
        id = title,
        title = title,
        note = note,
        dueAtMillis = dueAtMillis,
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
        completedAtMillis = if (completed) 2L else null,
        deletedAtMillis = if (deleted) 3L else null,
    )
}
