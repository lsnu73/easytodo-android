package com.easytodo.wang.ui

import com.easytodo.wang.data.TaskFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class PaperOrderTest {
    @Test
    fun papersFollowRequestedSlotOrder() {
        assertEquals(
            listOf("未定时", "画布", "日历", "已删除", "近7天", "明天", "今天"),
            PaperView.entries.map { it.title },
        )
    }

    @Test
    fun filterLookupStillResolvesPapersAfterReorder() {
        assertEquals(PaperView.TODAY, PaperView.fromFilter(TaskFilter.TODAY))
        assertEquals(PaperView.TOMORROW, PaperView.fromFilter(TaskFilter.TOMORROW))
        assertEquals(PaperView.WEEK, PaperView.fromFilter(TaskFilter.NEXT_7_DAYS))
        assertEquals(PaperView.UNDATED, PaperView.fromFilter(TaskFilter.UNSCHEDULED))
        assertEquals(PaperView.TRASH, PaperView.fromFilter(TaskFilter.TRASH))
    }
}
