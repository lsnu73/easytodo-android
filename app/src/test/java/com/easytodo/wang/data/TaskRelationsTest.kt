package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        // second 的前置 first 和父任务 root 都未完成
        assertEquals(2, TaskRelations.incompletePrerequisiteCount(tasks[2], tasks))
        assertFalse(TaskRelations.isBlocked(tasks[0], tasks))
    }

    @Test
    fun connectedFamilyIncludesParentsPrerequisitesAndDependents() {
        assertEquals(setOf("root", "first", "second", "third"), TaskRelations.connectedComponent("second", tasks))
        assertEquals(setOf("root", "first", "second", "third"), TaskRelations.stepFamily("second", tasks).toSet())
        assertEquals(listOf("first", "second", "third"), TaskRelations.layeredOrder(setOf("third", "second", "first"), tasks))
    }

    @Test
    fun timelineFamilyKeepsParentBeforeChildrenSoEdgesStayForward() {
        val family = TaskRelations.timelineFamily("second", tasks)

        assertEquals(listOf("root", "first", "second", "third"), family)
        val edges = listOf("root" to "first", "root" to "second", "first" to "second", "second" to "third")
        val rowIndex = family.withIndex().associate { (index, id) -> id to index }
        assertTrue(edges.all { (from, to) -> rowIndex.getValue(from) < rowIndex.getValue(to) })
    }

    @Test
    fun timelineFamilyPutsFanOutParentFirstAndKeepsSiblingOrder() {
        val fanOut = listOf(
            task("parent", updatedAtMillis = 1L),
            task("a", parentId = "parent", kind = TaskKind.STEP, updatedAtMillis = 2L),
            task("b", parentId = "parent", kind = TaskKind.STEP, updatedAtMillis = 3L),
            task("c", parentId = "parent", kind = TaskKind.STEP, updatedAtMillis = 4L),
        )

        assertEquals(listOf("parent", "a", "b", "c"), TaskRelations.timelineFamily("c", fanOut))
    }

    @Test
    fun timelineOrderFallsBackWithoutDroppingCyclicTasks() {
        val cyclic = listOf(
            task("a", prerequisiteIds = listOf("b")),
            task("b", prerequisiteIds = listOf("a")),
        )

        assertEquals(setOf("a", "b"), TaskRelations.timelineOrder(setOf("a", "b"), cyclic).toSet())
    }

    @Test
    fun parentFirstOrderingGivesRailLayoutRealBranches() {
        val fanOut = listOf(
            task("parent"),
            task("a", parentId = "parent", kind = TaskKind.STEP),
            task("b", parentId = "parent", kind = TaskKind.STEP),
            task("c", parentId = "parent", kind = TaskKind.STEP),
        )
        val family = TaskRelations.timelineFamily("b", fanOut)
        val edges = listOf("parent" to "a", "parent" to "b", "parent" to "c")

        val layout = RailLayout.layout(family, edges)

        assertNotNull(layout)
        assertTrue(layout!!.lanes >= 2)
        assertEquals(edges.size, layout.lane.size)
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

    @Test
    fun incompleteBlockersIncludePrerequisiteClosureAndParentChain() {
        assertEquals(setOf("first", "root"), TaskRelations.incompleteBlockers(tasks[2], tasks).toSet())
        assertEquals(setOf("second", "first"), TaskRelations.incompleteBlockers(tasks[3], tasks).toSet())
        assertTrue(TaskRelations.incompleteBlockers(tasks[0], tasks).isEmpty())
    }

    @Test
    fun followingStepsUseDisplayOrderAndSkipDeletedSiblings() {
        val family = listOf(
            task("parent"),
            step("first", dueAtMillis = 1_000L),
            step("second", dueAtMillis = 2_000L),
            step("third", dueAtMillis = 3_000L),
            step("removed", dueAtMillis = 4_000L, deletedAtMillis = 9L),
        )

        assertEquals(listOf("second", "third"), TaskRelations.followingSteps(family[1], family))
        assertTrue(TaskRelations.followingSteps(family[3], family).isEmpty())
        assertTrue(TaskRelations.followingSteps(family[0], family).isEmpty())
    }

    @Test
    fun followingStepsFollowPrerequisiteChain() {
        val chain = listOf(
            task("a"),
            task("b", prerequisiteIds = listOf("a")),
            task("c", prerequisiteIds = listOf("b")),
            task("other"),
        )

        assertEquals(listOf("b", "c"), TaskRelations.followingSteps(chain[0], chain))
        assertTrue(TaskRelations.followingSteps(chain[2], chain).isEmpty())
        assertTrue(TaskRelations.followingSteps(chain[3], chain).isEmpty())
    }

    private fun step(id: String, dueAtMillis: Long, deletedAtMillis: Long? = null) = TodoTask(
        id = id,
        title = id,
        dueAtMillis = dueAtMillis,
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
        deletedAtMillis = deletedAtMillis,
        parentId = "parent",
        kind = TaskKind.STEP,
    )

    private fun task(id: String, parentId: String? = null, prerequisiteIds: List<String> = emptyList(), kind: TaskKind = TaskKind.TASK, dueAtMillis: Long? = null, updatedAtMillis: Long = 1L) =
        TodoTask(id, id, dueAtMillis = dueAtMillis, createdAtMillis = 1L, updatedAtMillis = updatedAtMillis, parentId = parentId, prerequisiteIds = prerequisiteIds, kind = kind)
}
