package com.easytodo.wang.data.widget

import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.time.QuickTaskParser
import java.time.ZonedDateTime

data class WidgetAddTaskState(
    val rawTitle: String = "",
    val note: String = "",
    val dueAtMillis: Long? = null,
    val reminder: ReminderRule = ReminderRule(),
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val dueManuallySet: Boolean = false,
    val reminderManuallySet: Boolean = false,
    val recurrenceManuallySet: Boolean = false,
)

data class WidgetTaskParams(
    val title: String,
    val note: String,
    val dueAtMillis: Long?,
    val reminder: ReminderRule,
    val recurrence: RecurrenceRule,
)

object WidgetAddTaskLogic {
    fun onTitleChanged(
        state: WidgetAddTaskState,
        rawTitle: String,
        now: ZonedDateTime,
        dateOnlyTime: java.time.LocalTime = now.toLocalTime().withSecond(0).withNano(0),
    ): WidgetAddTaskState {
        val parsed = QuickTaskParser.parse(rawTitle, now, dateOnlyTime)
        return state.copy(
            rawTitle = rawTitle,
            dueAtMillis = if (state.dueManuallySet) state.dueAtMillis else parsed.dueAtMillis,
            reminder = if (state.reminderManuallySet) state.reminder else parsed.reminder,
            recurrence = if (state.recurrenceManuallySet) state.recurrence else parsed.recurrence,
        )
    }

    fun withNote(state: WidgetAddTaskState, note: String): WidgetAddTaskState = state.copy(note = note)

    fun withDue(state: WidgetAddTaskState, dueAtMillis: Long?): WidgetAddTaskState =
        state.copy(dueAtMillis = dueAtMillis, dueManuallySet = true)

    fun withReminder(state: WidgetAddTaskState, reminder: ReminderRule): WidgetAddTaskState =
        state.copy(reminder = reminder, reminderManuallySet = true)

    fun withRecurrence(state: WidgetAddTaskState, recurrence: RecurrenceRule): WidgetAddTaskState =
        state.copy(recurrence = recurrence, recurrenceManuallySet = true)

    fun toParams(
        state: WidgetAddTaskState,
        now: ZonedDateTime,
        dateOnlyTime: java.time.LocalTime = now.toLocalTime().withSecond(0).withNano(0),
    ): WidgetTaskParams? {
        val parsed = QuickTaskParser.parse(state.rawTitle, now, dateOnlyTime)
        if (parsed.title.isBlank()) return null
        return WidgetTaskParams(
            title = parsed.title,
            note = state.note.trim(),
            dueAtMillis = state.dueAtMillis,
            reminder = state.reminder,
            recurrence = state.recurrence,
        )
    }
}
