package com.easytodo.wang.data.ai

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

object AiRequestBodyComposer {
    val protectedKeys = setOf("messages", "model", "stream", "tools", "tool_choice", "input", "response_format", "n")
    private val THINKING_TYPES = setOf("enabled", "disabled", "auto")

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
        completeThinkingShape(body)
        return JsonObject(body) to warnings
    }

    /**
     * 智谱、火山、Anthropic 等厂商的 thinking 是对象且必填 type。
     * 用户只配置了 thinking 的子字段（如 budget_tokens）时补齐 type，保留全部自定义参数。
     */
    private fun completeThinkingShape(body: MutableMap<String, JsonElement>) {
        when (val thinking = body["thinking"]) {
            is JsonObject -> if (!thinking.containsKey("type")) {
                body["thinking"] = JsonObject(thinking + ("type" to JsonPrimitive("enabled")))
            }
            is JsonPrimitive -> {
                val type = thinking.contentOrNull
                if (type != null && type in THINKING_TYPES) {
                    body["thinking"] = buildJsonObject { put("type", type) }
                }
            }
            else -> Unit
        }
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
        setAtPath(target, normalized.split('.'), value)
    }

    private fun setAtPath(target: MutableMap<String, JsonElement>, parts: List<String>, value: JsonElement) {
        val part = parts.first()
        if (parts.size == 1) {
            target[part] = value
            return
        }
        val nested = (target[part] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
        setAtPath(nested, parts.drop(1), value)
        target[part] = JsonObject(nested)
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
                        put("title", buildJsonObject {
                            put("type", "string")
                            put("description", "经过提炼的简短任务标题，保留动作与对象，不照抄用户原句")
                        })
                        put("details", buildJsonObject {
                            put("type", "string")
                            put("description", "按用户实际提供的信息用【地点】【时间】【事件】等标签分行列出，未提及的项省略；末尾附“原文依据：”并原样引用用户输入")
                        })
                        put("dueAt", buildJsonObject {
                            put("type", "string")
                            put("description", "东八区 UTC+8 时间 ISO8601（+08:00）；有日期但无具体时刻时取当日 09:00；完全没有日期则为 null")
                        })
                        put("recurrence", buildJsonObject {
                            put("type", "string")
                            put("enum", buildJsonArray {
                                listOf("none", "daily", "weekly", "monthly", "yearly", "workdays", "holidays")
                                    .forEach { add(JsonPrimitive(it)) }
                            })
                            put("description", "重复规则：每天 daily / 每周 weekly / 每月 monthly / 每年 yearly / 只工作日 workdays / 只节假日 holidays；没有重复词写 none")
                        })
                        put("reminder", buildJsonObject {
                            put("type", "string")
                            put("enum", buildJsonArray {
                                listOf("on_time", "before_5_minutes", "before_1_hour", "before_1_day", "none")
                                    .forEach { add(JsonPrimitive(it)) }
                            })
                            put(
                                "description",
                                "提醒方式：用户没有明确指出提醒方式时写 on_time（准时）；" +
                                    "明确说提前5分钟/提前1小时/提前1天时分别写 before_5_minutes、before_1_hour、before_1_day；" +
                                    "只有用户明确说不需要提醒时才写 none",
                            )
                        })
                        put("steps", buildJsonObject {
                            put("type", "array")
                            put("items", buildJsonObject { put("type", "string") })
                            put("description", "一层步骤列表；只放同一任务的细分动作，不要用步骤表达多件独立待办，可为空")
                        })
                        put("prerequisiteIndexes", buildJsonObject {
                            put("type", "array")
                            put("items", buildJsonObject { put("type", "integer") })
                            put("description", "前置任务在本次 tasks 数组中的下标（从 0 开始），表示必须先完成后本任务；无前置写空数组")
                        })
                    })
                })
            })
        })
    }

    fun build(title: String, details: String?, now: java.time.OffsetDateTime): Pair<String, String> {
        val system = """
            你是待办任务助手。把用户的自然语言整理成结构化任务，只写与待办直接相关的内容，不要套用固定模板。
            规则：
            1. 严格输出 JSON，符合 tasks[{title, details, dueAt, reminder, recurrence, steps[], prerequisiteIndexes[]}] 结构；
            2. 所有时间统一使用东八区（UTC+8）；dueAt 用 ISO8601 并固定带 +08:00 时区；用户给出日期但没有具体时刻时，dueAt 取该日 09:00；完全没有日期则为 null；
            3. 时间词（明天/周五/下午3点 等）按东八区解释并写入 dueAt，不要残留在 title；
            4. 输入含重复词时，recurrence 写对应值：每天 daily、每周 weekly、每月 monthly、每年 yearly、只工作日 workdays、只节假日 holidays；没有重复词写 none；dueAt 仍取最近一次发生时间；
            5. 用户没有明确指出提醒方式时，reminder 一律写 on_time（默认为准时）；用户说“提前5分钟”“提前1小时/一小时”“提前1天/一天”时分别写 before_5_minutes、before_1_hour、before_1_day；只有用户明确表示不需要提醒时才写 none；
            6. 每个 title 都必须经过处理提炼：用“动作 + 对象”形成简短、明确的标题，删除寒暄、口语、时间、提醒和重复词，不得直接照抄用户输入；steps 中每个步骤标题同样需要提炼；
            7. details 按输入中实际存在的信息分行列出，每行以【地点】【时间】【事件】等标签开头；用户没提到的项直接省略，不要写“未提及”，不要补全、推测或为了凑格式而编造；
            8. details 最后一行写“原文依据：”，后接用户原始输入，原样引用，不拆解、不解释、不逐项对应；
            9. 不要输出与待办无关的内容，例如注意事项、分析、推理或说明；
            10. 只有同一个任务需要拆出细分动作时才使用 steps（一层，不嵌套），steps 里的每一项不得是另一件独立待办；若用户描述的是先后发生的多件独立事情（例如“A，然后 B，然后 C”），必须为每件事输出独立任务，并把前一任务在 tasks 数组中的下标写入后一任务的 prerequisiteIndexes（从 0 开始）；第一件事的 prerequisiteIndexes 为空数组；
            11. 严禁生成“任务总结”“总任务”“汇总”“安排”等只用于汇总其他任务的父任务，也不要用一个父任务把多件独立待办包进 steps；
            12. 不编造用户没说的信息。
        """.trimIndent()
        val chinaNow = now.withOffsetSameInstant(java.time.ZoneOffset.ofHours(8))
        val time = chinaNow.format(
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm EEE xxx", java.util.Locale.SIMPLIFIED_CHINESE),
        )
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
