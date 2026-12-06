package com.easytodo.wang.data

data class AiTaskDraft(
    val clientId: String,
    val parentClientId: String? = null,
    val title: String,
    val note: String = "",
    val dueAtMillis: Long? = null,
    val reminder: ReminderRule = ReminderRule(),
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val kind: TaskKind = TaskKind.TASK,
    val prerequisiteClientIds: List<String> = emptyList(),
)
