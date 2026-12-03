package com.easytodo.wang.data.ai

import com.easytodo.wang.data.TaskKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTaskGeneratorTest {
    @Test
    fun parsesTasksAndOneLevelSteps() {
        val drafts = AiTaskGenerator.parseTasks(
            """{"tasks":[{"title":"开会","details":"二楼","dueAt":"2026-12-01T15:00:00+08:00","steps":["准备资料","写纪要"]}]}""",
            "原始细节",
        )
        assertEquals(3, drafts.size)
        assertEquals("开会", drafts[0].title)
        assertEquals("二楼", drafts[0].note)
        assertEquals(TaskKind.TASK, drafts[0].kind)
        assertTrue(drafts.drop(1).all { it.kind == TaskKind.STEP && it.parentClientId == drafts[0].clientId })
    }

    @Test
    fun stripsCodeFenceSkipsInvalidTitlesAndFallsBackDetails() {
        val drafts = AiTaskGenerator.parseTasks(
            """
                ```json
                {"tasks":[{"title":"  ","steps":["忽略"]},{"title":"有效","details":""},{"title":"第二条"}]}
                ```
            """.trimIndent(),
            "输入细节",
        )
        assertEquals(2, drafts.size)
        assertEquals("输入细节", drafts[0].note)
        assertEquals("输入细节", drafts[1].note)
    }

    @Test
    fun parsesRecurrenceAndToleratesTextAroundJson() {
        val drafts = AiTaskGenerator.parseTasks(
            """好的，结果如下：
                {"tasks":[{"title":"晨跑","details":"原文依据：每天晨跑","recurrence":"daily"}]}
            """.trimIndent(),
            null,
        )

        assertEquals(1, drafts.size)
        assertEquals(com.easytodo.wang.data.RecurrenceRule.DAILY, drafts[0].recurrence)
    }

    @Test
    fun invalidDueTimeDoesNotBlockTaskCreation() {
        val drafts = AiTaskGenerator.parseTasks("""{"tasks":[{"title":"任务","dueAt":"昨天"}]}""", null)
        assertEquals(1, drafts.size)
        assertEquals(null, drafts[0].dueAtMillis)
    }
}
