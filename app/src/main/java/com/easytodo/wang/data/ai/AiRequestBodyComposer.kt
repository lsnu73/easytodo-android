package com.easytodo.wang.data.ai

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object AiRequestBodyComposer {
    val protectedKeys = setOf("messages", "model", "stream", "tools", "tool_choice", "input", "response_format", "n")

    fun composeRequest(
        provider: AiProviderConfig,
        model: AiModelConfig?,
        transportBody: JsonObject,
    ): Pair<JsonObject, List<String>> {
        val warnings = mutableListOf<String>()
        val userLayer = mutableMapOf<String, JsonElement>()
        mergeParams(provider.staticParams, model?.staticParams.orEmpty()).forEach { param ->
            if (param.enabled && param.value != null && param.value != JsonNull) {
                applyAtPath(userLayer, param.key, param.value, warnings, "参数 ${param.key}")
            }
        }
        val ladder = model?.ladder ?: provider.ladder
        val level = ladder?.resolveLevel(if (model?.ladder == null) provider.activeLevelId else model.activeLevelId)
        if (ladder != null && level != null && level.value != null && level.value != JsonNull) {
            applyAtPath(userLayer, ladder.path, level.value, warnings, "档位 ${level.id}")
        }
        val body = transportBody.toMutableMap()
        mergeObjects(body, JsonObject(userLayer))
        return JsonObject(body) to warnings
    }

    private fun mergeParams(provider: List<AiParamDef>, model: List<AiParamDef>): List<AiParamDef> {
        val result = provider.toMutableList()
        model.forEach { param ->
            val index = result.indexOfFirst { it.key == param.key }
            if (index >= 0) result[index] = param else result += param
        }
        return result
    }

    private fun applyAtPath(target: MutableMap<String, JsonElement>, path: String, value: JsonElement, warnings: MutableList<String>, source: String) {
        val normalized = normalizeParamPath(path)
        val root = normalized.substringBefore('.')
        if (normalized.isBlank() || root in protectedKeys) {
            warnings += "$source 是无效或传输独占路径，已跳过"
            return
        }
        val parts = normalized.split('.')
        var current = target
        parts.dropLast(1).forEach { part ->
            val nested = (current[part] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            current[part] = JsonObject(nested)
            current = nested
        }
        current[parts.last()] = value
    }

    private fun mergeObjects(target: MutableMap<String, JsonElement>, incoming: JsonObject) {
        incoming.forEach { (key, value) ->
            if (value == JsonNull) target.remove(key)
            else if (value is JsonObject) {
                val existing = target[key] as? JsonObject
                val nested = existing?.toMutableMap() ?: mutableMapOf()
                mergeObjects(nested, value)
                target[key] = JsonObject(nested)
            } else target[key] = value
        }
    }
}

object AiPromptBuilder {
    val structuredOutputSchema = buildJsonObject {
        put("type", "object")
        put("required", buildJsonArray { add(JsonPrimitive("tasks")) })
        put("properties", buildJsonObject {
            put("tasks", buildJsonObject {
                put("type", "array")
                put("items", buildJsonObject {
                    put("type", "object")
                    put("required", buildJsonArray { add(JsonPrimitive("title")); add(JsonPrimitive("details")) })
                    put("properties", buildJsonObject {
                        put("title", buildJsonObject { put("type", "string") })
                        put("details", buildJsonObject { put("type", "string") })
                        put("dueAt", buildJsonObject { put("type", JsonArray(listOf(JsonPrimitive("string"), JsonPrimitive("null")))) })
                        put("steps", buildJsonObject {
                            put("type", "array")
                            put("items", buildJsonObject { put("type", "string") })
                        })
                    })
                })
            })
        })
    }

    fun build(title: String, details: String?, now: java.time.OffsetDateTime): Pair<String, String> {
        val system = """
            你是待办任务助手。把用户的自然语言拆解为结构化任务。
            规则：
            1. 严格输出 JSON，符合 tasks[{title, details, dueAt, steps[]}] 结构；
            2. 所有时间统一使用东八区（UTC+8）；dueAt 用 ISO8601 并固定带 +08:00 时区，用户未说时间则为 null；
            3. 时间词按东八区解释并写入 dueAt，不要残留在 title；
            4. title 用“动作 + 对象”提炼，删除寒暄、口语、时间、提醒和重复词；
            5. details 整理地点、事件、注意事项，未提及的项写“未提及”，不得编造；
            6. details 末尾增加“原文依据”，逐项列出提炼信息的原文；
            7. 复杂任务拆出一层 steps，简单任务 steps 为空数组；
            8. 不编造用户没说的信息。
        """.trimIndent()
        val chinaNow = now.withOffsetSameInstant(java.time.ZoneOffset.ofHours(8))
        val time = chinaNow.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm xxx"))
        val user = buildString {
            append("当前时间（东八区）：$time\n任务标题：$title")
            if (!details.isNullOrBlank()) append("\n任务细节：$details")
        }
        return system to user
    }

    fun transportBody(model: AiModelConfig, system: String, user: String): JsonObject = buildJsonObject {
        put("model", model.id)
        put("messages", buildJsonArray {
            add(buildJsonObject { put("role", "system"); put("content", system) })
            add(buildJsonObject { put("role", "user"); put("content", user) })
        })
        put("stream", false)
        put("response_format", buildJsonObject {
            put("type", "json_schema")
            put("json_schema", buildJsonObject {
                put("name", "easytodo_tasks")
                put("schema", structuredOutputSchema)
            })
        })
    }
}
