package com.easytodo.wang.data

import kotlinx.serialization.Serializable

@Serializable
data class TodoTask(
    val id: String,
    val title: String,
    val note: String = "",
    val dueAtMillis: Long? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val completedAtMillis: Long? = null,
    val deletedAtMillis: Long? = null,
) {
    val isCompleted: Boolean get() = completedAtMillis != null
    val isDeleted: Boolean get() = deletedAtMillis != null
}
