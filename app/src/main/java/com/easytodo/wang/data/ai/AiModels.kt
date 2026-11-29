@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.easytodo.wang.data.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNames

@Serializable
data class AiProvidersConfig(
    val schemaVersion: Int = 2,
    @JsonNames("activeProviderId")
    val activeVendorId: String? = null,
    @JsonNames("providers")
    val vendors: List<AiProviderConfig> = emptyList(),
) {
    val activeProvider: AiProviderConfig?
        get() = vendors.firstOrNull { it.id == activeVendorId } ?: vendors.firstOrNull()

    fun defaultModel(provider: AiProviderConfig): AiModelConfig? =
        provider.models.firstOrNull { it.id == provider.defaultModelId && !it.id.startsWith("new-") }
            ?: provider.models.firstOrNull { !it.id.startsWith("new-") }
}

@Serializable
data class AiProviderConfig(
    val id: String,
    val label: String = id,
    val baseUrl: String = "",
    val authType: String = "bearer",
    val headerName: String? = null,
    val apiKeyCipher: String? = null,
    val apiKey: String? = null,
    val defaultModelId: String? = null,
    @JsonNames("params")
    val staticParams: List<AiParamDef> = emptyList(),
    val ladder: AiThinkingLadder? = null,
    val activeLevelId: String? = null,
    val models: List<AiModelConfig> = emptyList(),
) {
    val effectiveHeaderName: String get() = headerName?.takeIf { it.isNotBlank() } ?: "x-api-key"
}

@Serializable
data class AiModelConfig(
    val id: String,
    val label: String = id,
    @JsonNames("params")
    val staticParams: List<AiParamDef> = emptyList(),
    val ladder: AiThinkingLadder? = null,
    val activeLevelId: String? = null,
)

@Serializable
data class AiParamDef(
    val key: String,
    val value: JsonElement? = null,
    val enabled: Boolean = true,
)

@Serializable
data class AiThinkingLadder(
    val path: String,
    @JsonNames("defaultLevelId")
    val default: String? = null,
    val levels: List<AiThinkingLevel> = emptyList(),
) {
    fun resolveLevel(levelId: String?): AiThinkingLevel? =
        levels.firstOrNull { it.id == levelId } ?: levels.firstOrNull { it.id == default } ?: levels.firstOrNull()
}

@Serializable
data class AiThinkingLevel(
    val id: String,
    val label: String = id,
    val value: JsonElement? = null,
)

data class AiProviderTemplate(
    val id: String,
    val label: String,
    val baseUrl: String,
    val authType: String = "bearer",
) {
    fun createProvider(): AiProviderConfig = AiProviderConfig(
        id = id,
        label = label,
        baseUrl = baseUrl,
        authType = authType,
    )
}

object AiProviderTemplates {
    val all = listOf(
        AiProviderTemplate("zhipu-glm", "智谱 GLM", "https://open.bigmodel.cn/api/paas/v4"),
        AiProviderTemplate("deepseek", "DeepSeek", "https://api.deepseek.com/v1"),
        AiProviderTemplate("aliyun-qwen", "阿里云百炼 Qwen", "https://dashscope.aliyuncs.com/compatible-mode/v1"),
        AiProviderTemplate("moonshot-kimi", "月之暗面 Kimi", "https://api.moonshot.cn/v1"),
        AiProviderTemplate("volcengine-ark", "火山方舟 豆包", "https://ark.cn-beijing.volces.com/api/v3"),
        AiProviderTemplate("siliconflow", "硅基流动 SiliconFlow", "https://api.siliconflow.cn/v1"),
        AiProviderTemplate("minimax", "MiniMax", "https://api.minimax.chat/v1"),
        AiProviderTemplate("stepfun", "阶跃星辰 StepFun", "https://api.stepfun.com/v1"),
        AiProviderTemplate("tencent-hunyuan", "腾讯混元", "https://api.hunyuan.cloud.tencent.com/v1"),
        AiProviderTemplate("baidu-qianfan", "百度千帆", "https://qianfan.baidubce.com/v2"),
        AiProviderTemplate("custom", "自定义 / 本地", "", authType = "none"),
    )
}

object AiJson {
    val json = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
    fun parseValue(value: String) = json.parseToJsonElement(value)
}

fun normalizeParamPath(path: String): String = path.split('.').filter { it.isNotBlank() }.joinToString(".")
