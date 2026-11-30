package com.easytodo.wang.ui

import com.easytodo.wang.data.TaskFilter

enum class PaperView(
    val title: String,
    val filter: TaskFilter?,
    val glyph: String,
) {
    TODAY("今天", TaskFilter.TODAY, "今"),
    TOMORROW("明天", TaskFilter.TOMORROW, "明"),
    WEEK("近7天", TaskFilter.NEXT_7_DAYS, "近"),
    CALENDAR("日历", null, "历"),
    CANVAS("画布", null, "画"),
    UNDATED("未定时", TaskFilter.UNSCHEDULED, "随"),
    TRASH("已删除", TaskFilter.TRASH, "篓"),
    ;

    companion object {
        fun fromFilter(filter: TaskFilter): PaperView =
            entries.firstOrNull { it.filter == filter } ?: TODAY
    }
}
