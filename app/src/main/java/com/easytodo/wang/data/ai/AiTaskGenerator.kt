package com.easytodo.wang.data.ai

import com.easytodo.wang.data.AiTaskDraft
import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.ReminderUnit
import com.easytodo.wang.data.TaskKind
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.data.time.NaturalTimeParser
import com.easytodo.wang.data.time.RecurrenceHint
import com.easytodo.wang.data.time.ReminderHint
import com.easytodo.wang.data.time.ReminderUnit as TimeReminderUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit

data class AiGenerationResult(val usedAi: Boolean, val createdCount: Int, val message: String)

class AiTaskGenerator(
    private val configRepository: AiConfigRepository,
    private val taskRepository: TaskRepository,
    private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build(),
    private val now: () -> OffsetDateTime = { OffsetDateTime.now() },
) {
    suspend fun generate(title: String, details: String? = null): AiGenerationResult = withContext(Dispatchers.IO) {
        val inputTitle = title.trim()
        val inputDetails = details?.trim().orEmpty()
        // 标题为空时允许直接用细节里的自然语言发起拆解。
        val promptTitle = inputTitle.ifBlank { inputDetails }
        require(promptTitle.isNotBlank()) { "请输入任务标题或细节" }
        runCatching { configRepository.load() }
        val config = configRepository.config.value
        val provider = config.activeProvider
            ?: return@withContext localFallback(promptTitle, inputDetails, "未配置 AI 厂商，已创建任务")
        val apiKey = configRepository.apiKey(provider)
            ?: return@withContext localFallback(
                promptTitle,
                inputDetails,
                configRepository.error.value ?: "AI 密钥不可用，已创建任务",
            )
        val model = config.defaultModel(provider)
            ?: return@withContext localFallback(promptTitle, inputDetails, "AI 厂商未配置模型，已创建任务")
        val base = provider.baseUrl.toHttpUrlOrNull()
            ?: return@withContext localFallback(promptTitle, inputDetails, "AI Base URL 无效，已创建任务")
        val promptDetails = if (inputTitle.isBlank()) null else inputDetails.ifBlank { null }
        val (system, user) = AiPromptBuilder.build(promptTitle, promptDetails, now())
        val transport = AiPromptBuilder.transportBody(model, system, user)
        val (body, _) = AiRequestBodyComposer.composeRequest(provider, model, transport)
        val url = base.newBuilder().encodedPath(base.encodedPath.trimEnd('/') + "/chat/completions").query(null).fragment(null).build()

        try {
            var result = exchange(url, provider, apiKey, body)
            if (result.code in FALLBACK_CODES && rejectsResponseFormat(result.body)) {
                result = exchange(url, provider, apiKey, body.withJsonObjectFormat())
            }
            if (result.code in FALLBACK_CODES && rejectsResponseFormat(result.body)) {
                result = exchange(url, provider, apiKey, JsonObject(body - "response_format"))
            }
            if (result.code !in 200..299) {
                return@withContext localFallback(
                    promptTitle,
                    inputDetails,
                    "AI 请求失败（HTTP ${result.code}${providerErrorSuffix(result.body)}），已创建任务",
                )
            }
            val content = extractContent(result.body)
                ?: return@withContext localFallback(
                    promptTitle,
                    inputDetails,
                    "AI 返回结构异常${providerErrorSuffix(result.body)}，已创建任务",
                )
            val drafts = parseTasks(content, inputDetails)
            if (drafts.isEmpty()) return@withContext localFallback(promptTitle, inputDetails, "AI 返回内容校验失败，已创建任务")
            taskRepository.addGeneratedTasks(drafts)
            return@withContext AiGenerationResult(true, drafts.count { it.kind == TaskKind.TASK }, "AI 已生成 ${drafts.count { it.kind == TaskKind.TASK }} 条任务")
        } catch (error: Exception) {
            localFallback(promptTitle, inputDetails, "AI 请求失败（${error.message ?: "网络异常"}），已创建任务")
        }
    }

    private data class ExchangeResponse(val code: Int, val body: String)

    private fun exchange(url: okhttp3.HttpUrl, provider: AiProviderConfig, apiKey: String, body: JsonObject): ExchangeResponse =
        send(url, provider, apiKey, body).use { ExchangeResponse(it.code, it.body?.string().orEmpty()) }

    private fun send(url: okhttp3.HttpUrl, provider: AiProviderConfig, apiKey: String, body: JsonObject): okhttp3.Response {
        val request = Request.Builder().url(url).post(body.toString().toJsonRequestBody()).applyAuth(provider, apiKey).build()
        return http.newCall(request).execute()
    }

    private fun JsonObject.withJsonObjectFormat(): JsonObject =
        JsonObject(this + ("response_format" to buildJsonObject { put("type", "json_object") }))

    private fun rejectsResponseFormat(text: String): Boolean =
        text.contains("response_format", ignoreCase = true) || text.contains("json_schema", ignoreCase = true)

    private fun providerErrorSuffix(text: String): String {
        val root = runCatching { AiJson.json.parseToJsonElement(text) as? JsonObject }.getOrNull()
        val message = ((root?.get("error") as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull
            ?: (root?.get("message") as? JsonPrimitive)?.contentOrNull
            ?: text
        return message.trim().take(120).takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty()
    }

    private fun extractContent(text: String): String? {
        val root = runCatching { AiJson.json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return null
        val choice = (root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        val content = (choice["message"] as? JsonObject)?.get("content")?.let { element ->
            (element as? JsonPrimitive)?.contentOrNull
        } ?: choice["text"]?.jsonPrimitive?.contentOrNull
        return content?.takeIf { it.isNotBlank() }
    }

    private suspend fun localFallback(title: String, note: String, reason: String): AiGenerationResult {
        val parsed = NaturalTimeParser.parse(title, ZonedDateTime.now())
        val cleaned = parsed.cleanedText.ifBlank { title.trim() }
        taskRepository.addTask(cleaned, note, parsed.time?.toInstant()?.toEpochMilli(), parsed.reminder?.toRule() ?: ReminderRule(), parsed.recurrence.toRule())
        return AiGenerationResult(false, 1, reason)
    }

    companion object {
        private val FALLBACK_CODES = setOf(400, 422)

        fun parseTasks(content: String, inputDetails: String?): List<AiTaskDraft> {
            val trimmed = content.trim()
            val unwrapped = if (trimmed.startsWith("```")) {
                trimmed.substringAfter('\n').substringBeforeLast("```").trim()
            } else trimmed
            val start = unwrapped.indexOf('{')
            val end = unwrapped.lastIndexOf('}')
            val json = if (start >= 0 && end > start) unwrapped.substring(start, end + 1) else unwrapped
            val tasks = (runCatching { AiJson.json.parseToJsonElement(json) as? JsonObject }.getOrNull()?.get("tasks") as? JsonArray).orEmpty()
            val clientIds = MutableList<String?>(tasks.size) { null }
            val titles = MutableList<String?>(tasks.size) { null }
            tasks.forEachIndexed { index, node ->
                val task = node as? JsonObject ?: return@forEachIndexed
                val title = (task["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (title.isBlank()) return@forEachIndexed
                clientIds[index] = UUID.randomUUID().toString()
                titles[index] = title
            }
            val drafts = mutableListOf<AiTaskDraft>()
            tasks.forEachIndexed { index, node ->
                val task = node as? JsonObject ?: return@forEachIndexed
                val title = titles[index] ?: return@forEachIndexed
                val clientId = requireNotNull(clientIds[index])
                val returnedDetails = (task["details"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val dueAt = (task["dueAt"] as? JsonPrimitive)?.contentOrNull
                    ?.takeIf { it.isNotBlank() && it != "null" }
                    ?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
                val recurrence = (task["recurrence"] as? JsonPrimitive)?.contentOrNull?.toSyncRecurrence() ?: RecurrenceRule.NONE
                val reminder = (task["reminder"] as? JsonPrimitive)?.contentOrNull
                    ?.trim()
                    ?.lowercase()
                    ?.toSyncReminder(dueAt != null)
                    ?: ReminderRule(if (dueAt != null) ReminderMode.ON_TIME else ReminderMode.NONE)
                val prerequisiteClientIds = (task["prerequisiteIndexes"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.toIntOrNull() }
                    .orEmpty()
                    .filter { it in 0 until index && clientIds[it] != null }
                    .distinct()
                    .mapNotNull { clientIds[it] }
                drafts += AiTaskDraft(
                    clientId = clientId,
                    title = title,
                    note = returnedDetails.ifBlank { inputDetails.orEmpty() },
                    dueAtMillis = dueAt,
                    reminder = reminder,
                    recurrence = recurrence,
                    prerequisiteClientIds = prerequisiteClientIds,
                )
                (task["steps"] as? JsonArray)?.forEach { step ->
                    val stepTitle = (step as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (stepTitle.isNotBlank()) drafts += AiTaskDraft(UUID.randomUUID().toString(), clientId, stepTitle, kind = TaskKind.STEP)
                }
            }
            return drafts
        }

        private fun String.toSyncRecurrence(): RecurrenceRule = when (lowercase()) {
            "daily" -> RecurrenceRule.DAILY
            "weekly" -> RecurrenceRule.WEEKLY
            "monthly" -> RecurrenceRule.MONTHLY
            "yearly" -> RecurrenceRule.YEARLY
            "workdays" -> RecurrenceRule.WORKDAYS
            "holidays" -> RecurrenceRule.HOLIDAYS
            else -> RecurrenceRule.NONE
        }

        // 用户未明确提醒方式时默认为准时；没有时间的任务无从“准时”，保持不提醒。
        private fun String.toSyncReminder(hasDueTime: Boolean): ReminderRule = when (this) {
            "on_time" -> ReminderRule(ReminderMode.ON_TIME)
            "before_5_minutes" -> ReminderRule(ReminderMode.BEFORE_5_MINUTES)
            "before_1_hour" -> ReminderRule(ReminderMode.BEFORE_1_HOUR)
            "before_1_day" -> ReminderRule(ReminderMode.BEFORE_1_DAY)
            "none" -> ReminderRule()
            else -> ReminderRule(if (hasDueTime) ReminderMode.ON_TIME else ReminderMode.NONE)
        }

        private fun ReminderHint.toRule(): ReminderRule = when {
            amount == 0 -> ReminderRule(ReminderMode.ON_TIME)
            amount == 5 && unit == TimeReminderUnit.Minute -> ReminderRule(ReminderMode.BEFORE_5_MINUTES)
            amount == 1 && unit == TimeReminderUnit.Hour -> ReminderRule(ReminderMode.BEFORE_1_HOUR)
            amount == 1 && unit == TimeReminderUnit.Day -> ReminderRule(ReminderMode.BEFORE_1_DAY)
            else -> ReminderRule(ReminderMode.CUSTOM, amount.coerceAtLeast(1), when (unit) {
                TimeReminderUnit.Minute -> ReminderUnit.MINUTE
                TimeReminderUnit.Hour -> ReminderUnit.HOUR
                TimeReminderUnit.Day -> ReminderUnit.DAY
            })
        }

        private fun RecurrenceHint.toRule(): RecurrenceRule = when (this) {
            RecurrenceHint.None -> RecurrenceRule.NONE
            RecurrenceHint.Daily -> RecurrenceRule.DAILY
            RecurrenceHint.Weekly -> RecurrenceRule.WEEKLY
            RecurrenceHint.Monthly -> RecurrenceRule.MONTHLY
            RecurrenceHint.Yearly -> RecurrenceRule.YEARLY
            RecurrenceHint.WorkdaysOnly -> RecurrenceRule.WORKDAYS
            RecurrenceHint.HolidaysOnly -> RecurrenceRule.HOLIDAYS
        }
    }
}
