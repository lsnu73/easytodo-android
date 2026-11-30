package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskRelationsTest {
    private val tasks = listOf(
        task("root"),
        task("first", parentId = "root", kind = TaskKind.STEP),
        task("second", parentId = "root", prerequisiteIds = listOf("first"), kind = TaskKind.STEP),
        task("third", prerequisiteIds = listOf("second")),
    )

    @Test
    fun prerequisiteAndAncestorChainBlocksDependents() {
        assertTrue(TaskRelations.isBlocked(tasks[2], tasks))
        assertEquals(1, TaskRelations.incompletePrerequisiteCount(tasks[2], tasks))
        assertFalse(TaskRelations.isBlocked(tasks[0], tasks))
    }

    @Test
    fun connectedFamilyIncludesParentsPrerequisitesAndDependents() {
        assertEquals(setOf("root", "first", "second", "third"), TaskRelations.connectedComponent("second", tasks))
        assertEquals(setOf("root", "first", "second", "third"), TaskRelations.stepFamily("second", tasks).toSet())
        assertEquals(listOf("first", "second", "third"), TaskRelations.layeredOrder(setOf("third", "second", "first"), tasks))
    }

    @Test
    fun prerequisiteValidationRejectsSelfDuplicatesMissingAndCycles() {
        assertTrue(TaskRelations.validatePrerequisites("first", listOf("first"), tasks).isNotEmpty())
        assertTrue(TaskRelations.validatePrerequisites("first", listOf("second", "second"), tasks).isNotEmpty())
        assertTrue(TaskRelations.validatePrerequisites("first", listOf("missing"), tasks).isNotEmpty())
        assertTrue(TaskRelations.validatePrerequisites("first", listOf("third"), tasks).isNotEmpty())
        assertTrue(TaskRelations.validatePrerequisites("third", listOf("first"), tasks).isEmpty())
    }

    @Test
    fun timeOrderCheckRejectsEqualOrEarlierPrerequisite() {
        val timed = listOf(task("from", dueAtMillis = 3_000L), task("to", dueAtMillis = 2_000L))
        assertEquals(1, TaskRelations.timeOrderConflicts("to", listOf("from"), timed).size)
        assertTrue(TaskRelations.timeOrderConflicts("from", listOf("to"), timed).isEmpty())
        val equal = listOf(task("from", dueAtMillis = 2_000L), task("to", dueAtMillis = 2_000L))
        assertTrue(TaskRelations.timeOrderConflicts("to", listOf("from"), equal).isEmpty())
    }

    @Test
    fun timeUpdateChecksBothPrerequisitesAndDependentsOnlyWhenTimeChanges() {
        val timed = listOf(
            task("from", dueAtMillis = 3_000L),
            task("to", dueAtMillis = 4_000L, prerequisiteIds = listOf("from")),
        )
        assertEquals(1, TaskRelations.timeUpdateConflicts("from", 5_000L, timed).size)
        assertEquals(1, TaskRelations.timeUpdateConflicts("to", 2_000L, timed).size)
        assertTrue(TaskRelations.timeUpdateConflicts("from", 3_000L, timed).isEmpty())
        assertTrue(TaskRelations.timeUpdateConflicts("from", null, timed).isEmpty())
        assertTrue(TaskRelations.timeUpdateConflicts("to", null, timed).isEmpty())
    }

    private fun task(id: String, parentId: String? = null, prerequisiteIds: List<String> = emptyList(), kind: TaskKind = TaskKind.TASK, dueAtMillis: Long? = null) =
        TodoTask(id, id, dueAtMillis = dueAtMillis, createdAtMillis = 1L, updatedAtMillis = 1L, parentId = parentId, prerequisiteIds = prerequisiteIds, kind = kind)
}
