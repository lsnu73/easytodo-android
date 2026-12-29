package com.easytodo.wang.sync

import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.ReminderUnit
import com.easytodo.wang.data.TaskKind
import com.easytodo.wang.data.TaskOutboxOperation
import com.easytodo.wang.data.TodoTask
import java.time.Instant
import kotlinx.serialization.Serializable

internal const val PROTOCOL_VERSION = 3
internal const val MAX_CHANGES_PER_REQUEST = 1000
internal const val DEFAULT_HTTP_PORT = 58080
internal const val DEFAULT_DISCOVERY_PORT = 58082
internal const val DISCOVERY_MAGIC = "EASYTODO"
internal const val MDNS_SERVICE_TYPE = "_easytodo._tcp."

/** 本机持久化的同步配置与对账状态。 */
@Serializable
internal data class SyncState(
    val deviceId: String = "",
    val deviceName: String = "",
    val enabled: Boolean = false,
    val hostUrl: String = "",
    val hostName: String = "",
    val token: String = "",
    val storeId: String = "",
    val cursor: Long = 0,
    val lastSyncedAtMillis: Long = 0,
    val resetRequired: Boolean = false,
    val recentHosts: List<SyncRecentHost> = emptyList(),
)

/** 最近连接过的主机；保留令牌以便从桌面快捷方式直接重连。 */
@Serializable
internal data class SyncRecentHost(
    val hostUrl: String = "",
    val hostName: String = "",
    val token: String = "",
    val storeId: String = "",
    val lastUsedAtMillis: Long = 0,
)

/** 暴露给界面与桌面快捷方式的最近主机摘要，不包含令牌。 */
data class SyncRecentHostInfo(
    val name: String,
    val hostUrl: String,
    val lastUsedAtMillis: Long,
)

@Serializable
internal data class HealthResponse(
    val status: String = "",
    val protocolVersion: Int = 0,
    val deviceId: String = "",
    val deviceName: String = "",
    val storeId: String = "",
    val revision: Long = 0,
)

@Serializable
internal data class PairChallengeRequest(val deviceId: String, val deviceName: String)

@Serializable
internal data class PairChallengeResponse(
    val challengeId: String = "",
    val serverNonce: String = "",
    val expiresAt: String? = null,
    val hostDeviceId: String = "",
    val protocolVersion: Int = 0,
)

@Serializable
internal data class PairConfirmRequest(
    val challengeId: String,
    val deviceId: String,
    val deviceName: String,
    val clientNonce: String,
    val proof: String,
)

@Serializable
internal data class PairConfirmResponse(
    val token: String = "",
    val deviceId: String = "",
    val storeId: String = "",
    val protocolVersion: Int = 0,
)

/** 与 Windows 端 TodoTask 契约一致的同步任务（camelCase、枚举字符串、ISO 时间）。 */
@Serializable
internal data class SyncTaskDto(
    val id: String,
    val title: String,
    val parentTaskId: String? = null,
    val kind: String = "Link",
    val prerequisiteIds: List<String> = emptyList(),
    val dueAt: String? = null,
    val reminder: SyncReminderDto? = null,
    val reminderAt: String? = null,
    val recurrence: String = "None",
    val status: String = "Active",
    val deletedAt: String? = null,
    val note: String = "",
    val updatedAt: String,
    val deviceId: String,
    val revision: Long = 0,
)

@Serializable
internal data class SyncReminderDto(val mode: String = "OnTime", val customOffset: String? = null)

@Serializable
internal data class SyncRequest(
    val deviceId: String,
    val storeId: String,
    val cursor: Long,
    val fullSync: Boolean,
    val mergeLocal: Boolean,
    val changes: List<SyncTaskDto>,
)

@Serializable
internal data class SyncRejected(val id: String = "", val reason: String = "")

@Serializable
internal data class SyncResponse(
    val storeId: String = "",
    val cursor: Long = 0,
    val applied: List<String> = emptyList(),
    val rejected: List<SyncRejected> = emptyList(),
    val changes: List<SyncTaskDto> = emptyList(),
    val resetRequired: Boolean = false,
)

@Serializable
internal data class HeartbeatResponse(val revision: Long = 0, val storeId: String = "")

/** 判断一次到点是否真的需要请求 /sync：有发件箱、全量或主机领先时才执行。 */
internal fun shouldRunSync(
    triggerRevision: Long?,
    cursor: Long,
    fullSync: Boolean,
    hasLocalChanges: Boolean,
    serverRevision: Long,
): Boolean {
    if (fullSync) return true
    if (hasLocalChanges) return true
    if (triggerRevision != null && triggerRevision <= cursor) return false
    return serverRevision > cursor
}

/** 单次同步最多上传 1000 条发件箱操作，其余留给下一轮。 */
internal fun takeSyncBatch(operations: List<TaskOutboxOperation>): List<TaskOutboxOperation> =
    operations.take(MAX_CHANGES_PER_REQUEST)

@Serializable
internal data class SsePayload(val revision: Long = 0, val storeId: String = "")

@Serializable
internal data class DiscoveryRequest(
    val magic: String = DISCOVERY_MAGIC,
    val ver: Int = PROTOCOL_VERSION,
    val type: String = "DISCOVER",
    @kotlinx.serialization.SerialName("client_nonce") val clientNonce: String,
)

@Serializable
internal data class DiscoveryOffer(
    val magic: String = "",
    val ver: Int = 0,
    val type: String = "",
    @kotlinx.serialization.SerialName("client_nonce") val clientNonce: String = "",
    @kotlinx.serialization.SerialName("device_id") val deviceId: String = "",
    @kotlinx.serialization.SerialName("store_id") val storeId: String = "",
    @kotlinx.serialization.SerialName("device_name") val deviceName: String = "",
    @kotlinx.serialization.SerialName("http_port") val httpPort: Int = 0,
)

@Serializable
internal data class SyncErrorBody(val error: String = "", val message: String = "")

enum class SyncConnectionState { IDLE, CONNECTING, ONLINE, OFFLINE, PAIRING, ERROR }

data class SyncCandidate(
    val deviceId: String,
    val deviceName: String,
    val storeId: String,
    val hostUrl: String,
    val source: String,
)

data class SyncRuntimeState(
    val enabled: Boolean = false,
    val deviceId: String = "",
    val deviceName: String = "",
    val hostUrl: String = "",
    val hostName: String = "",
    val storeId: String = "",
    val token: String = "",
    val cursor: Long = 0,
    val lastSyncedAtMillis: Long = 0,
    val connection: SyncConnectionState = SyncConnectionState.IDLE,
    val message: String = "",
    val discovering: Boolean = false,
    val discoveryAttempted: Boolean = false,
    val candidates: List<SyncCandidate> = emptyList(),
    val lastError: String = "",
    val retryStopped: Boolean = false,
    val recentHosts: List<SyncRecentHostInfo> = emptyList(),
)

/** 安卓提醒规则与 Windows 契约的映射。 */
internal fun ReminderRule.toSyncDto(): SyncReminderDto? = when (mode) {
    ReminderMode.NONE -> null
    ReminderMode.ON_TIME -> SyncReminderDto("OnTime")
    ReminderMode.BEFORE_5_MINUTES -> SyncReminderDto("Before5Minutes")
    ReminderMode.BEFORE_1_HOUR -> SyncReminderDto("Before1Hour")
    ReminderMode.BEFORE_1_DAY -> SyncReminderDto("Custom", formatTimeSpan(24L * 60L))
    ReminderMode.CUSTOM -> SyncReminderDto(
        "Custom",
        formatTimeSpan(
            customAmount.coerceAtLeast(1).toLong() * when (customUnit) {
                ReminderUnit.MINUTE -> 1L
                ReminderUnit.HOUR -> 60L
                ReminderUnit.DAY -> 24L * 60L
            },
        ),
    )
}

internal fun SyncReminderDto.toReminderRule(): ReminderRule = when (mode) {
    "OnTime" -> ReminderRule(ReminderMode.ON_TIME)
    "Before5Minutes" -> ReminderRule(ReminderMode.BEFORE_5_MINUTES)
    "Before1Hour" -> ReminderRule(ReminderMode.BEFORE_1_HOUR)
    "Custom" -> {
        val minutes = parseTimeSpanMinutes(customOffset).coerceAtLeast(1L)
        ReminderRule(ReminderMode.CUSTOM, customAmount = minutes.toInt(), customUnit = ReminderUnit.MINUTE)
    }
    else -> ReminderRule(ReminderMode.NONE)
}

private fun RecurrenceRule.toSyncName(): String = when (this) {
    RecurrenceRule.NONE -> "None"
    RecurrenceRule.DAILY -> "Daily"
    RecurrenceRule.WEEKLY -> "Weekly"
    RecurrenceRule.MONTHLY -> "Monthly"
    RecurrenceRule.YEARLY -> "Yearly"
    RecurrenceRule.WORKDAYS -> "WorkdaysOnly"
    RecurrenceRule.HOLIDAYS -> "HolidaysOnly"
}

private fun recurrenceFromSync(name: String): RecurrenceRule = when (name) {
    "Daily" -> RecurrenceRule.DAILY
    "Weekly" -> RecurrenceRule.WEEKLY
    "Monthly" -> RecurrenceRule.MONTHLY
    "Yearly" -> RecurrenceRule.YEARLY
    "WorkdaysOnly" -> RecurrenceRule.WORKDAYS
    "HolidaysOnly" -> RecurrenceRule.HOLIDAYS
    else -> RecurrenceRule.NONE
}

internal fun TodoTask.toSyncDto(deviceId: String): SyncTaskDto = SyncTaskDto(
    id = id,
    title = title,
    parentTaskId = parentId,
    kind = if (kind == TaskKind.STEP) "Step" else "Link",
    prerequisiteIds = prerequisiteIds,
    dueAt = dueAtMillis?.toIsoString(),
    reminder = reminder.toSyncDto(),
    reminderAt = snoozedReminderAtMillis?.toIsoString(),
    recurrence = recurrence.toSyncName(),
    status = if (isCompleted) "Completed" else "Active",
    deletedAt = deletedAtMillis?.toIsoString(),
    note = note,
    updatedAt = updatedAtMillis.toIsoString(),
    deviceId = deviceId,
)

internal fun SyncTaskDto.toTask(createdFallbackMillis: Long): TodoTask {
    val updated = parseIsoMillis(updatedAt) ?: createdFallbackMillis
    val completed = status == "Completed"
    return TodoTask(
        id = id,
        title = title,
        note = note,
        dueAtMillis = parseIsoMillis(dueAt),
        createdAtMillis = updated,
        updatedAtMillis = updated,
        completedAtMillis = if (completed) updated else null,
        deletedAtMillis = parseIsoMillis(deletedAt),
        reminder = reminder?.toReminderRule() ?: ReminderRule(),
        snoozedReminderAtMillis = parseIsoMillis(reminderAt),
        recurrence = recurrenceFromSync(recurrence),
        parentId = parentTaskId,
        prerequisiteIds = prerequisiteIds,
        kind = if (kind == "Step") TaskKind.STEP else TaskKind.TASK,
    )
}

internal fun Long.toIsoString(): String = Instant.ofEpochMilli(this).toString()

internal fun parseIsoMillis(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
        ?: runCatching { java.time.OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
}

/** .NET TimeSpan 的 JSON 形式：[-][d.]hh:mm:ss。 */
internal fun formatTimeSpan(totalMinutes: Long): String {
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val minutes = totalMinutes % 60
    val hms = "%02d:%02d:00".format(hours, minutes)
    return if (days > 0) "$days.$hms" else hms
}

internal fun parseTimeSpanMinutes(value: String?): Long {
    if (value.isNullOrBlank()) return 0
    val negative = value.startsWith("-")
    val body = value.removePrefix("-")
    val dayPart = body.substringBefore('.', "")
    val timePart = if (dayPart.isEmpty()) body else body.substringAfter('.')
    val segments = timePart.split(':')
    val hours = segments.getOrNull(0)?.toLongOrNull() ?: 0
    val minutes = segments.getOrNull(1)?.toLongOrNull() ?: 0
    val days = dayPart.toLongOrNull() ?: 0
    val total = days * 24 * 60 + hours * 60 + minutes
    return if (negative) -total else total
}