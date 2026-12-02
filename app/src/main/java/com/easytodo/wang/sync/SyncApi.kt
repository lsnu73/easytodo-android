package com.easytodo.wang.sync

import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal class SyncHttpException(val statusCode: Int, val errorCode: String, override val message: String) :
    IOException(message)

internal class SyncApi {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .proxy(Proxy.NO_PROXY)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private val sseClient: OkHttpClient = OkHttpClient.Builder()
        .proxy(Proxy.NO_PROXY)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun normalizeBaseUrl(raw: String): String {
        var value = raw.trim()
        if (value.isEmpty()) return ""
        if (!value.startsWith("http://", ignoreCase = true) && !value.startsWith("https://", ignoreCase = true)) {
            value = "http://$value"
        }
        return value.trimEnd('/')
    }

    suspend fun health(baseUrl: String): HealthResponse = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("$baseUrl/api/v1/health").get().build()
        execute(request) { json.decodeFromString(it) }
    }

    suspend fun pairChallenge(
        baseUrl: String,
        deviceId: String,
        deviceName: String,
    ): PairChallengeResponse = withContext(Dispatchers.IO) {
        val body = json.encodeToString(PairChallengeRequest(deviceId, deviceName)).toRequestBody(mediaType)
        val request = Request.Builder().url("$baseUrl/api/v1/pair/challenge").post(body).build()
        execute(request) { json.decodeFromString(it) }
    }

    suspend fun pairConfirm(baseUrl: String, request: PairConfirmRequest): PairConfirmResponse =
        withContext(Dispatchers.IO) {
            val body = json.encodeToString(request).toRequestBody(mediaType)
            val http = Request.Builder().url("$baseUrl/api/v1/pair/confirm").post(body).build()
            execute(http) { json.decodeFromString(it) }
        }

    suspend fun sync(baseUrl: String, token: String, request: SyncRequest): SyncResponse =
        withContext(Dispatchers.IO) {
            val body = json.encodeToString(request).toRequestBody(mediaType)
            val http = Request.Builder()
                .url("$baseUrl/api/v1/sync")
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()
            execute(http) { json.decodeFromString(it) }
        }

    suspend fun heartbeat(baseUrl: String, token: String, deviceId: String): HeartbeatResponse =
        withContext(Dispatchers.IO) {
            val body = json.encodeToString(mapOf("deviceId" to deviceId)).toRequestBody(mediaType)
            val http = Request.Builder()
                .url("$baseUrl/api/v1/heartbeat")
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()
            execute(http) { json.decodeFromString(it) }
        }

    suspend fun disconnect(baseUrl: String, token: String) = withContext(Dispatchers.IO) {
        val http = Request.Builder()
            .url("$baseUrl/api/v1/disconnect")
            .header("Authorization", "Bearer $token")
            .post(ByteArray(0).toRequestBody(mediaType))
            .build()
        runCatching { execute<Unit>(http) { } }
        Unit
    }

    fun newEventsCall(baseUrl: String, token: String): okhttp3.Call {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/events")
            .header("Authorization", "Bearer $token")
            .header("Accept", "text/event-stream")
            .get()
            .build()
        return sseClient.newCall(request)
    }

    private inline fun <T> execute(request: Request, parse: (String) -> T): T {
        client.newCall(request).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) {
                val error = runCatching { json.decodeFromString<SyncErrorBody>(body) }.getOrNull()
                throw SyncHttpException(
                    response.code,
                    error?.error.orEmpty(),
                    error?.message?.ifBlank { null } ?: "同步请求失败 HTTP ${response.code}",
                )
            }
            if (body.isBlank()) throw IOException("同步服务返回空响应")
            return parse(body)
        }
    }
}