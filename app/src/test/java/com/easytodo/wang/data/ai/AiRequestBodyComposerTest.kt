package com.easytodo.wang.data.ai

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRequestBodyComposerTest {
    @Test
    fun mergesProviderModelAndThinkingLevelInOrder() {
        val provider = AiProviderConfig(
            id = "p",
            staticParams = listOf(AiParamDef("temperature", JsonPrimitive(0.2)), AiParamDef("top_p", JsonPrimitive(0.8))),
            ladder = AiThinkingLadder("thinking.type", levels = listOf(AiThinkingLevel("off", value = JsonPrimitive("disabled")))),
            activeLevelId = "off",
        )
        val model = AiModelConfig(
            id = "m",
            staticParams = listOf(AiParamDef("temperature", JsonPrimitive(0.7)), AiParamDef("thinking.budget", JsonPrimitive(128))),
        )
        val (body, warnings) = AiRequestBodyComposer.composeRequest(provider, model, buildJsonObject {
            put("model", "m")
            put("stream", false)
        })

        assertTrue(warnings.isEmpty())
        assertEquals(JsonPrimitive(0.7), body["temperature"])
        assertEquals(JsonPrimitive(0.8), body["top_p"])
        assertEquals(JsonPrimitive(128), body["thinking"]!!.let { (it as kotlinx.serialization.json.JsonObject)["budget"] })
        assertEquals(JsonPrimitive("disabled"), body["thinking"]!!.let { (it as kotlinx.serialization.json.JsonObject)["type"] })
    }

    @Test
    fun modelLadderOverridesProviderAndSkipsProtectedKeys() {
        val provider = AiProviderConfig(
            id = "p",
            ladder = AiThinkingLadder("reasoning_effort", levels = listOf(AiThinkingLevel("high", value = JsonPrimitive("high")))),
            activeLevelId = "high",
            staticParams = listOf(AiParamDef("messages", JsonPrimitive("forbidden")), AiParamDef("seed", JsonPrimitive(1))),
        )
        val model = AiModelConfig(
            id = "m",
            ladder = AiThinkingLadder("reasoning_effort", levels = listOf(AiThinkingLevel("low", value = JsonPrimitive("low")))),
            activeLevelId = "low",
            staticParams = listOf(AiParamDef("seed", JsonPrimitive(2), enabled = false)),
        )
        val (body, warnings) = AiRequestBodyComposer.composeRequest(provider, model, buildJsonObject { put("model", "m") })

        assertEquals(JsonPrimitive("low"), body["reasoning_effort"])
        assertFalse(body.containsKey("messages"))
        assertFalse(body.containsKey("seed"))
        assertTrue(warnings.any { it.contains("传输独占") })
    }

    @Test
    fun nestedLadderPathKeepsAllFields() {
        val provider = AiProviderConfig(
            id = "p",
            ladder = AiThinkingLadder(
                "thinking.type",
                levels = listOf(AiThinkingLevel("on", value = JsonPrimitive("enabled"))),
            ),
            activeLevelId = "on",
            staticParams = listOf(AiParamDef("thinking.budget_tokens", JsonPrimitive(4096))),
        )
        val model = AiModelConfig(id = "m")

        val (body, _) = AiRequestBodyComposer.composeRequest(provider, model, buildJsonObject { put("model", "m") })

        val thinking = body["thinking"] as JsonObject
        assertEquals(JsonPrimitive("enabled"), thinking["type"])
        assertEquals(JsonPrimitive(4096), thinking["budget_tokens"])
    }

    @Test
    fun thinkingSubfieldsGetRequiredTypeWithoutDroppingParams() {
        val provider = AiProviderConfig(
            id = "p",
            staticParams = listOf(AiParamDef("thinking.budget_tokens", JsonPrimitive(4096))),
        )

        val (body, _) = AiRequestBodyComposer.composeRequest(provider, AiModelConfig("m"), buildJsonObject { put("model", "m") })

        val thinking = body["thinking"] as JsonObject
        assertEquals(JsonPrimitive("enabled"), thinking["type"])
        assertEquals(JsonPrimitive(4096), thinking["budget_tokens"])
    }

    @Test
    fun promptForbidsSummaryParentAndDescribesPrerequisiteIndexes() {
        val (system, _) = AiPromptBuilder.build("银行办事", null, java.time.OffsetDateTime.parse("2026-12-06T04:00:00Z"))

        assertTrue(system.contains("prerequisiteIndexes"))
        assertTrue(system.contains("严禁生成"))
        assertTrue(system.contains("任务总结"))
        val schema = AiPromptBuilder.structuredOutputSchema
        val items = ((schema["properties"] as JsonObject)["tasks"] as JsonObject)["items"] as JsonObject
        val props = items["properties"] as JsonObject
        assertTrue(props.containsKey("prerequisiteIndexes"))
    }

    @Test
    fun promptDeclaresReminderFieldWithOnTimeDefault() {
        val (system, _) = AiPromptBuilder.build("明天开会", null, java.time.OffsetDateTime.parse("2026-12-06T04:00:00Z"))
        assertTrue(system.contains("on_time"))
        assertTrue(system.contains("默认为准时"))
        val schema = AiPromptBuilder.structuredOutputSchema
        val items = ((schema["properties"] as JsonObject)["tasks"] as JsonObject)["items"] as JsonObject
        val reminder = (items["properties"] as JsonObject)["reminder"] as JsonObject
        val values = (reminder["enum"] as kotlinx.serialization.json.JsonArray).map { (it as JsonPrimitive).content }
        assertEquals(listOf("on_time", "before_5_minutes", "before_1_hour", "before_1_day", "none"), values)
    }

    @Test
    fun promptUsesChinaTimeAndIncludesDetails() {
        val (system, user) = AiPromptBuilder.build("明天开会", "地点：二楼", java.time.OffsetDateTime.parse("2026-11-29T20:30:00Z"))
        assertTrue(system.contains("东八区"))
        assertTrue(user.contains("2026-11-30 04:30 周一 +08:00"))
        assertTrue(user.contains("任务标题：明天开会"))
        assertTrue(user.contains("任务细节：地点：二楼"))
        val transport = AiPromptBuilder.transportBody(AiModelConfig("m"), system, user)
        val format = transport["response_format"] as kotlinx.serialization.json.JsonObject
        val schema = format["json_schema"] as kotlinx.serialization.json.JsonObject
        assertEquals(JsonPrimitive("easytodo_tasks"), schema["name"])
    }
}
