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
import kotlinx.serialization.json.jsonObject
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
        require(title.isNotBlank())
        val config = configRepository.config.value
        val provider = config.activeProvider
            ?: return@withContext localFallback(title, details, "未配置 AI 厂商，已创建任务")
        val apiKey = configRepository.apiKey(provider)
            ?: return@withContext localFallback(title, details, "AI 密钥不可用，已创建任务")
        val model = config.defaultModel(provider)
            ?: return@withContext localFallback(title, details, "AI 厂商未配置模型，已创建任务")
        val base = provider.baseUrl.toHttpUrlOrNull()
            ?: return@withContext localFallback(title, details, "AI Base URL 无效，已创建任务")
        val (system, user) = AiPromptBuilder.build(title, details, now())
        val transport = AiPromptBuilder.transportBody(model, system, user)
        val (body, _) = AiRequestBodyComposer.composeRequest(provider, model, transport)
        val url = base.newBuilder().encodedPath(base.encodedPath.trimEnd('/') + "/chat/completions").query(null).fragment(null).build()

        try {
            var response = send(url, provider, apiKey, body)
            if (response.code == 400 && rejectsResponseFormat(response.body?.string().orEmpty())) {
                response.close()
                response = send(url, provider, apiKey, JsonObject(body + ("response_format" to buildJsonObject { put("type", "json_object") })))
            }
            if (response.code == 400 && rejectsResponseFormat(response.body?.string().orEmpty())) {
                response.close()
                response = send(url, provider, apiKey, JsonObject(body - "response_format"))
            }
            response.use {
                val text = it.body?.string().orEmpty()
                if (!it.isSuccessful) return@withContext localFallback(title, details, "AI 请求失败（HTTP ${it.code}），已创建任务")
                val root = runCatching { AiJson.json.parseToJsonElement(text) as? JsonObject }.getOrNull()
                val content = ((root?.get("choices") as? JsonArray)?.firstOrNull() as? JsonObject)
                    ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                    ?: return@withContext localFallback(title, details, "AI 返回结构异常，已创建任务")
                val drafts = parseTasks(content, details)
                if (drafts.isEmpty()) return@withContext localFallback(title, details, "AI 返回内容校验失败，已创建任务")
                taskRepository.addGeneratedTasks(drafts)
                return@withContext AiGenerationResult(true, drafts.count { it.kind == TaskKind.TASK }, "AI 已生成 ${drafts.count { it.kind == TaskKind.TASK }} 条任务")
            }
        } catch (error: Exception) {
            return@withContext localFallback(title, details, "AI 请求失败（${error.message ?: "网络异常"}），已创建任务")
        }
    }

    private fun send(url: okhttp3.HttpUrl, provider: AiProviderConfig, apiKey: String, body: JsonObject): okhttp3.Response {
        val request = Request.Builder().url(url).post(body.toString().toJsonRequestBody()).applyAuth(provider, apiKey).build()
        return http.newCall(request).execute()
    }

    private fun rejectsResponseFormat(text: String): Boolean =
        text.contains("response_format", ignoreCase = true) || text.contains("json_schema", ignoreCase = true)

    private suspend fun localFallback(title: String, details: String?, reason: String): AiGenerationResult {
        val parsed = NaturalTimeParser.parse(title, ZonedDateTime.now())
        val cleaned = parsed.cleanedText.ifBlank { title.trim() }
        taskRepository.addTask(cleaned, details.orEmpty(), parsed.time?.toInstant()?.toEpochMilli(), parsed.reminder?.toRule() ?: ReminderRule(), parsed.recurrence.toRule())
        return AiGenerationResult(false, 1, reason)
    }

    companion object {
        fun parseTasks(content: String, inputDetails: String?): List<AiTaskDraft> {
            val trimmed = content.trim()
            val json = if (trimmed.startsWith("```")) {
                trimmed.substringAfter('\n').substringBeforeLast("```")
            } else trimmed
            val tasks = (runCatching { AiJson.json.parseToJsonElement(json) as? JsonObject }.getOrNull()?.get("tasks") as? JsonArray).orEmpty()
            val drafts = mutableListOf<AiTaskDraft>()
            tasks.forEachIndexed { index, node ->
                val task = node as? JsonObject ?: return@forEachIndexed
                val title = (task["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (title.isBlank()) return@forEachIndexed
                val clientId = UUID.randomUUID().toString()
                val returnedDetails = (task["details"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val dueAt = (task["dueAt"] as? JsonPrimitive)?.contentOrNull
                    ?.takeIf { it.isNotBlank() && it != "null" }
                    ?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
                drafts += AiTaskDraft(clientId, title = title, note = returnedDetails.ifBlank { inputDetails.orEmpty() }, dueAtMillis = dueAt)
                (task["steps"] as? JsonArray)?.forEach { step ->
                    val stepTitle = (step as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (stepTitle.isNotBlank()) drafts += AiTaskDraft(UUID.randomUUID().toString(), clientId, stepTitle, kind = TaskKind.STEP)
                }
            }
            return drafts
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
