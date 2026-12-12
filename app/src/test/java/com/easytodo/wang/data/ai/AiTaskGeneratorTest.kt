package com.easytodo.wang.data.ai

import com.easytodo.wang.data.ReminderMode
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
    fun parsesPrerequisiteIndexesIntoClientIdsAndDropsInvalidLinks() {
        val drafts = AiTaskGenerator.parseTasks(
            """
                {"tasks":[
                  {"title":"到工商银行换手机号","prerequisiteIndexes":[]},
                  {"title":"到建设银行换手机号","prerequisiteIndexes":[0,0,5,-1,1]},
                  {"title":"到邮政银行换手机号","prerequisiteIndexes":[1]},
                  {"title":"骑自行车","prerequisiteIndexes":[2]}
                ]}
            """.trimIndent(),
            null,
        )

        assertEquals(4, drafts.size)
        assertTrue(drafts[0].prerequisiteClientIds.isEmpty())
        assertEquals(listOf(drafts[0].clientId), drafts[1].prerequisiteClientIds)
        assertEquals(listOf(drafts[1].clientId), drafts[2].prerequisiteClientIds)
        assertEquals(listOf(drafts[2].clientId), drafts[3].prerequisiteClientIds)
    }

    @Test
    fun invalidDueTimeDoesNotBlockTaskCreation() {
        val drafts = AiTaskGenerator.parseTasks("""{"tasks":[{"title":"任务","dueAt":"昨天"}]}""", null)
        assertEquals(1, drafts.size)
        assertEquals(null, drafts[0].dueAtMillis)
    }

    @Test
    fun defaultsReminderToOnTimeWhenNotSpecified() {
        val drafts = AiTaskGenerator.parseTasks(
            """
                {"tasks":[
                  {"title":"开会","dueAt":"2026-12-01T15:00:00+08:00","steps":["准备资料"]},
                  {"title":"买牛奶"}
                ]}
            """.trimIndent(),
            null,
        )

        assertEquals(3, drafts.size)
        assertEquals(ReminderMode.ON_TIME, drafts[0].reminder.mode)
        assertEquals(ReminderMode.NONE, drafts[1].reminder.mode)
        assertEquals(ReminderMode.NONE, drafts[2].reminder.mode)
    }

    @Test
    fun parsesExplicitReminderModesAndRespectsNone() {
        val drafts = AiTaskGenerator.parseTasks(
            """
                {"tasks":[
                  {"title":"早起","dueAt":"2026-12-01T07:00:00+08:00","reminder":"before_5_minutes"},
                  {"title":"坐车","dueAt":"2026-12-01T08:00:00+08:00","reminder":"before_1_hour"},
                  {"title":"交表","dueAt":"2026-12-02T09:00:00+08:00","reminder":"before_1_day"},
                  {"title":"散步","dueAt":"2026-12-01T20:00:00+08:00","reminder":"none"},
                  {"title":"读书","dueAt":"2026-12-01T21:00:00+08:00","reminder":"whatever"}
                ]}
            """.trimIndent(),
            null,
        )

        assertEquals(5, drafts.size)
        assertEquals(ReminderMode.BEFORE_5_MINUTES, drafts[0].reminder.mode)
        assertEquals(ReminderMode.BEFORE_1_HOUR, drafts[1].reminder.mode)
        assertEquals(ReminderMode.BEFORE_1_DAY, drafts[2].reminder.mode)
        assertEquals(ReminderMode.NONE, drafts[3].reminder.mode)
        assertEquals(ReminderMode.ON_TIME, drafts[4].reminder.mode)
    }
}
