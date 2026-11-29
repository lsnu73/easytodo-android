package com.easytodo.wang.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class AiModelListResult(val success: Boolean, val models: List<String> = emptyList(), val message: String)

class AiModelListClient(private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()) {
    suspend fun testConnection(provider: AiProviderConfig, apiKey: String?): AiModelListResult = request(provider, apiKey, false)
    suspend fun fetchModels(provider: AiProviderConfig, apiKey: String?): AiModelListResult = request(provider, apiKey, true)

    private fun request(provider: AiProviderConfig, apiKey: String?, fetch: Boolean): AiModelListResult {
        val base = provider.baseUrl.toHttpUrlOrNull()
            ?: return AiModelListResult(false, message = "Base URL 必须是完整的 http/https 地址")
        if (base.scheme !in setOf("http", "https")) return AiModelListResult(false, message = "Base URL 必须是 http/https 地址")
        val url = base.newBuilder().encodedPath(base.encodedPath.trimEnd('/') + "/models").query(null).fragment(null).build()
        val request = Request.Builder().url(url).get().applyAuth(provider, apiKey).build()
        return try {
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.code == 404 -> if (fetch) AiModelListResult(false, message = "无法获取模型列表，请手动填写模型 ID")
                        else AiModelListResult(true, message = "连接成功")
                    response.code == 401 || response.code == 403 -> AiModelListResult(false, message = "鉴权失败：HTTP ${response.code}，请检查 API Key 与鉴权类型")
                    !response.isSuccessful -> AiModelListResult(false, message = "连接失败：HTTP ${response.code}")
                    !fetch -> AiModelListResult(true, message = "连接成功，API Key 已通过鉴权")
                    else -> {
                        val data = runCatching { AiJson.json.parseToJsonElement(text) as? JsonObject }.getOrNull()?.get("data") as? JsonArray
                            ?: return AiModelListResult(false, message = "模型列表响应缺少 data 数组")
                        val models = data.mapNotNull { (it as? JsonObject)?.get("id")?.let { id -> (id as? JsonPrimitive)?.contentOrNull } }
                            .filter { it.isNotBlank() }.map { it.trim() }.distinct().sortedBy { it.lowercase() }
                        AiModelListResult(true, models, if (models.isEmpty()) "端点未返回模型" else "获取到 ${models.size} 个模型")
                    }
                }
            }
        } catch (error: Exception) {
            AiModelListResult(false, message = "连接失败：${error.message ?: "网络异常"}")
        }
    }
}

internal fun Request.Builder.applyAuth(provider: AiProviderConfig, apiKey: String?): Request.Builder = apply {
    if (apiKey.isNullOrBlank()) return@apply
    when (provider.authType) {
        "bearer" -> header("Authorization", "Bearer $apiKey")
        "x-api-key" -> header(provider.effectiveHeaderName, apiKey)
    }
}

internal val JsonMediaType = "application/json; charset=utf-8".toMediaType()
internal fun String.toJsonRequestBody() = toRequestBody(JsonMediaType)
