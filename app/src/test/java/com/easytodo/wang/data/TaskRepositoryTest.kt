package com.easytodo.wang.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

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
    fun reminderAndRecurrenceArePersistedOnAddAndUpdate() = runBlocking {
        val storage = InMemoryTaskStorage()
        val repository = TaskRepository(storage, { 1_000L })
        val reminder = ReminderRule(
            mode = ReminderMode.CUSTOM,
            customAmount = 2,
            customUnit = ReminderUnit.HOUR,
        )

        val task = repository.addTask(
            title = "喝水",
            dueAtMillis = 2_000L,
            reminder = reminder,
            recurrence = RecurrenceRule.DAILY,
        )

        assertEquals(reminder, storage.read().single().reminder)
        assertEquals(RecurrenceRule.DAILY, storage.read().single().recurrence)

        repository.updateTask(
            id = task.id,
            title = "喝水",
            note = "",
            dueAtMillis = 3_000L,
            reminder = ReminderRule(mode = ReminderMode.ON_TIME),
            recurrence = RecurrenceRule.WEEKLY,
        )

        assertEquals(ReminderRule(mode = ReminderMode.ON_TIME), storage.read().single().reminder)
        assertEquals(RecurrenceRule.WEEKLY, storage.read().single().recurrence)
    }

    @Test
    fun completingUnscheduledTaskRecordsTodayAndShowsInTodayPaper() = runBlocking {
        val zoneId = ZoneId.of("Asia/Shanghai")
        val today = LocalDate.of(2026, 11, 29)
        val now = today.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
        val repository = TaskRepository(InMemoryTaskStorage(), { now }, zoneId = zoneId)
        val task = repository.addTask("未定时任务")

        repository.setCompleted(task.id, true)

        val completed = repository.tasks.value.single()
        assertEquals(now, completed.completedAtMillis)
        val presentation = TaskListPresentation.build(
            repository.tasks.value,
            TaskFilter.TODAY,
            nowMillis = now,
            zoneId = zoneId,
        )
        assertTrue(presentation.items.any { it is TaskListItem.Task && it.task.id == task.id })
        assertTrue(TaskQueries.filterTasks(repository.tasks.value, TaskFilter.UNSCHEDULED, nowMillis = now, zoneId = zoneId).isEmpty())
    }

    @Test
    fun completingRecurringTaskAdvancesToNextOccurrenceAndStaysActive() = runBlocking {
        var now = 1_000L
        val repository = TaskRepository(
            storage = InMemoryTaskStorage(),
            nowMillis = { now },
            zoneId = ZoneId.of("UTC"),
        )
        val task = repository.addTask(
            title = "每日回顾",
            dueAtMillis = 2_000L,
            recurrence = RecurrenceRule.DAILY,
        )

        repository.setCompleted(task.id, true)

        val firstAdvance = repository.tasks.value.first { it.id == task.id }
        assertEquals(2_000L + 24L * 60L * 60L * 1000L, firstAdvance.dueAtMillis)
        assertNull(firstAdvance.completedAtMillis)
        assertFalse(firstAdvance.isCompleted)

        now = 3_000L
        repository.setCompleted(task.id, true)

        val secondAdvance = repository.tasks.value.first { it.id == task.id }
        assertEquals(2_000L + 2L * 24L * 60L * 60L * 1000L, secondAdvance.dueAtMillis)
        assertNull(secondAdvance.completedAtMillis)
    }

    @Test
    fun completingRecurringTaskRecordsTheFinishedOccurrence() = runBlocking {
        var now = 1_000L
        val repository = TaskRepository(
            storage = InMemoryTaskStorage(),
            nowMillis = { now },
            zoneId = ZoneId.of("UTC"),
        )
        val task = repository.addTask(
            title = "每日回顾",
            dueAtMillis = 2_000L,
            recurrence = RecurrenceRule.DAILY,
        )

        now = 3_000L
        repository.setCompleted(task.id, true)

        val history = repository.tasks.value.single { it.id != task.id }
        assertEquals("每日回顾", history.title)
        assertEquals(2_000L, history.dueAtMillis)
        assertEquals(3_000L, history.completedAtMillis)
        assertEquals(RecurrenceRule.NONE, history.recurrence)
        assertEquals(2, repository.tasks.value.size)
    }

    @Test
    fun skipOccurrenceAdvancesWithoutEndingRecurrence() = runBlocking {
        val repository = TaskRepository(
            storage = InMemoryTaskStorage(),
            nowMillis = { 1_000L },
            zoneId = ZoneId.of("UTC"),
        )
        val task = repository.addTask(
            title = "每日回顾",
            dueAtMillis = 2_000L,
            reminder = ReminderRule(ReminderMode.ON_TIME),
            recurrence = RecurrenceRule.DAILY,
        )
        repository.snoozeReminder(task.id, 15)

        repository.skipOccurrence(task.id)

        val skipped = repository.tasks.value.single()
        assertEquals(2_000L + 24L * 60L * 60L * 1000L, skipped.dueAtMillis)
        assertEquals(RecurrenceRule.DAILY, skipped.recurrence)
        assertNull(skipped.snoozedReminderAtMillis)
        assertFalse(skipped.isDeleted)
    }

    @Test
    fun stopRecurrenceKeepsCurrentTaskAndClearsRule() = runBlocking {
        val repository = TaskRepository(
            storage = InMemoryTaskStorage(),
            nowMillis = { 1_000L },
            zoneId = ZoneId.of("UTC"),
        )
        val task = repository.addTask(
            title = "每日回顾",
            dueAtMillis = 2_000L,
            recurrence = RecurrenceRule.DAILY,
        )

        repository.stopRecurrence(task.id)

        val stopped = repository.tasks.value.single()
        assertEquals(RecurrenceRule.NONE, stopped.recurrence)
        assertEquals(2_000L, stopped.dueAtMillis)
        assertFalse(stopped.isDeleted)
    }

    @Test
    fun snoozeReminderChangesOnlyTheNextReminderAndPersists() = runBlocking {
        val now = 1_000L
        val storage = InMemoryTaskStorage()
        val repository = TaskRepository(storage, { now })
        val reminder = ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES)
        val task = repository.addTask("推迟提醒", dueAtMillis = 601_000L, reminder = reminder)

        repository.snoozeReminder(task.id, 15)

        val updated = repository.tasks.value.single()
        assertEquals(601_000L, updated.dueAtMillis)
        assertEquals(reminder, updated.reminder)
        assertEquals(1_201_000L, updated.snoozedReminderAtMillis)
        assertEquals(1_201_000L, storage.read().single().snoozedReminderAtMillis)
    }

    @Test
    fun editingTaskClearsSnoozedReminder() = runBlocking {
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
        val task = repository.addTask(
            "编辑提醒",
            dueAtMillis = 601_000L,
            reminder = ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES),
        )
        repository.snoozeReminder(task.id, 15)

        repository.updateTask(
            task.id,
            "编辑提醒",
            "",
            901_000L,
            ReminderRule(mode = ReminderMode.ON_TIME),
            RecurrenceRule.NONE,
        )

        assertNull(repository.tasks.value.single().snoozedReminderAtMillis)
    }

    @Test
    fun snoozeRequiresAnExistingReminder() = runBlocking {
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
        val task = repository.addTask("没有提醒", dueAtMillis = 2_000L)

        assertThrows(IllegalStateException::class.java) {
            runBlocking { repository.snoozeReminder(task.id, 15) }
        }
        assertNull(repository.tasks.value.single().snoozedReminderAtMillis)
    }

    @Test
    fun completingNotificationInstanceIsIdempotentForRecurringTasks() = runBlocking {
        val repository = TaskRepository(
            storage = InMemoryTaskStorage(),
            nowMillis = { 1_000L },
            zoneId = ZoneId.of("UTC"),
        )
        val task = repository.addTask("每日任务", dueAtMillis = 2_000L, recurrence = RecurrenceRule.DAILY)

        assertTrue(repository.completeTaskIfDueAt(task.id, 2_000L))
        assertFalse(repository.completeTaskIfDueAt(task.id, 2_000L))

        assertEquals(2_000L + 24L * 60L * 60L * 1000L, repository.tasks.value.first { it.id == task.id }.dueAtMillis)
        assertEquals(1, repository.tasks.value.count { it.id != task.id && it.isCompleted })
    }

    @Test
    fun snoozingNotificationInstanceIsIdempotent() = runBlocking {
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
        val task = repository.addTask(
            "推迟一次",
            dueAtMillis = 601_000L,
            reminder = ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES),
        )
        val expectedReminderAt = 301_000L

        assertTrue(repository.snoozeReminderIfCurrent(task.id, expectedReminderAt, 15))
        assertFalse(repository.snoozeReminderIfCurrent(task.id, expectedReminderAt, 15))

        assertEquals(1_201_000L, repository.tasks.value.single().snoozedReminderAtMillis)
    }

    @Test
    fun snoozingPastReminderStartsFromNow() = runBlocking {
        val now = 10_000L
        val repository = TaskRepository(InMemoryTaskStorage(), { now })
        val task = repository.addTask(
            "过期提醒",
            dueAtMillis = 5_000L,
            reminder = ReminderRule(mode = ReminderMode.ON_TIME),
        )

        repository.snoozeReminderIfCurrent(task.id, 5_000L, 15)

        assertEquals(now + 15 * 60_000L, repository.tasks.value.single().snoozedReminderAtMillis)
    }

    @Test
    fun prerequisitesPersistAndInvalidEdgesDoNotChangeTasks() = runBlocking {
        val storage = InMemoryTaskStorage()
        val repository = TaskRepository(storage, { 1_000L })
        val first = repository.addTask("前置", dueAtMillis = 1_000L)
        val second = repository.addTask("后置", dueAtMillis = 2_000L)
        repository.setPrerequisites(second.id, listOf(first.id))
        assertEquals(listOf(first.id), storage.read().first { it.id == second.id }.prerequisiteIds)

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.setPrerequisites(first.id, listOf(second.id)) }
        }
        Unit
        assertTrue(storage.read().first { it.id == first.id }.prerequisiteIds.isEmpty())
    }

    @Test
    fun incrementalPrerequisitesKeepEveryEdgeAndRemoveOnlyOne() = runBlocking {
        val storage = InMemoryTaskStorage()
        val repository = TaskRepository(storage, { 1_000L })
        val first = repository.addTask("前置一")
        val second = repository.addTask("前置二")
        val target = repository.addTask("后置")

        repository.addPrerequisite(target.id, first.id)
        repository.addPrerequisite(target.id, second.id)
        repository.addPrerequisite(target.id, second.id)
        assertEquals(listOf(first.id, second.id), storage.read().first { it.id == target.id }.prerequisiteIds)

        repository.removePrerequisite(target.id, first.id)
        assertEquals(listOf(second.id), storage.read().first { it.id == target.id }.prerequisiteIds)
    }

    @Test
    fun newlyAddedTaskCanBecomeAPrerequisiteImmediately() = runBlocking {
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
        val target = repository.addTask("后置")
        val added = repository.addTask("画布新建")

        repository.addPrerequisite(target.id, added.id)

        assertEquals(listOf(added.id), repository.tasks.value.first { it.id == target.id }.prerequisiteIds)
        assertEquals(setOf(added.id, target.id), TaskRelations.connectedComponent(target.id, repository.tasks.value))
    }

    @Test
    fun deletingParentCascadesThroughNestedSteps() = runBlocking {
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
        val root = repository.addTask("父任务")
        val child = repository.addTask("子任务", parentId = root.id, kind = TaskKind.STEP)
        val grandchild = repository.addTask("孙任务", parentId = child.id, kind = TaskKind.STEP)
        repository.deleteTask(root.id)
        assertTrue(repository.tasks.value.all { it.isDeleted })
        repository.restoreTask(root.id)
        assertTrue(repository.tasks.value.none { it.isDeleted })
        assertTrue(repository.tasks.value.any { it.id == grandchild.id })
    }

    @Test
    fun deleteTaskWithFollowingStepsRemovesOnlyCurrentAndLaterSiblings() = runBlocking {
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
        val parent = repository.addTask("父任务")
        val earlier = repository.addTask("第一步", dueAtMillis = 500L, parentId = parent.id, kind = TaskKind.STEP)
        val current = repository.addTask("第二步", dueAtMillis = 1_000L, parentId = parent.id, kind = TaskKind.STEP)
        val later = repository.addTask("第三步", dueAtMillis = 1_500L, parentId = parent.id, kind = TaskKind.STEP)
        val otherParent = repository.addTask("另一个步骤", dueAtMillis = 2_000L, kind = TaskKind.STEP)

        repository.deleteTaskWithFollowingSteps(current.id)

        val deletedIds = repository.tasks.value.filter { it.isDeleted }.map { it.id }.toSet()
        assertEquals(setOf(current.id, later.id), deletedIds)
        assertFalse(repository.tasks.value.first { it.id == earlier.id }.isDeleted)
        assertFalse(repository.tasks.value.first { it.id == otherParent.id }.isDeleted)
        assertFalse(repository.tasks.value.first { it.id == parent.id }.isDeleted)
    }

    @Test
    fun deleteTaskWithFollowingStepsRemovesDownstreamPrerequisiteChain() = runBlocking {
        val repository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
        val first = repository.addTask("第一步")
        val second = repository.addTask("第二步", prerequisiteIds = listOf(first.id))
        val third = repository.addTask("第三步", prerequisiteIds = listOf(second.id))
        val independent = repository.addTask("无关待办")

        repository.deleteTaskWithFollowingSteps(second.id)

        val deletedIds = repository.tasks.value.filter { it.isDeleted }.map { it.id }.toSet()
        assertEquals(setOf(second.id, third.id), deletedIds)
        assertFalse(repository.tasks.value.first { it.id == first.id }.isDeleted)
        assertFalse(repository.tasks.value.first { it.id == independent.id }.isDeleted)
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
