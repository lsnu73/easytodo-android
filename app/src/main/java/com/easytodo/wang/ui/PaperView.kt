package com.easytodo.wang.ui

import com.easytodo.wang.data.TaskFilter

enum class PaperView(
    val title: String,
    val filter: TaskFilter?,
) {
    TODAY("今天", TaskFilter.TODAY),
    TOMORROW("明天", TaskFilter.TOMORROW),
    WEEK("近7天", TaskFilter.NEXT_7_DAYS),
    CALENDAR("日历", null),
    CANVAS("画布", null),
    UNDATED("未定时", TaskFilter.UNSCHEDULED),
    TRASH("已删除", TaskFilter.TRASH),
    ;

    companion object {
        fun fromFilter(filter: TaskFilter): PaperView =
            entries.firstOrNull { it.filter == filter } ?: TODAY
    }
}
