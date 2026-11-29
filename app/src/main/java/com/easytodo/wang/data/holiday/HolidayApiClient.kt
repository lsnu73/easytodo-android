package com.easytodo.wang.data.holiday

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

internal data class HolidayApiEntry(
    val date: LocalDate,
    val name: String,
    val type: String,
)

internal object HolidayApi {
    const val BASE_URL = "https://api.apisbo.com/holidays/year"

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()
}

/** 解析 code/msg/data；非零 code、坏 JSON 或坏结构视为失败，坏条目逐条丢弃。 */
internal fun parseApiResponse(body: String): List<HolidayApiEntry> {
    val root = Json.parseToJsonElement(body).jsonObject
    val code = root["code"]?.jsonPrimitive?.intOrNull
        ?: throw IOException("节假日 API 缺少有效 code")
    if (code != 0) {
        val message = root["msg"]?.jsonPrimitive?.contentOrNull.orEmpty()
        throw IOException("节假日 API 返回失败：code=$code, msg=$message")
    }
    val data = root["data"]?.jsonArray
        ?: throw IOException("节假日 API 缺少 data 数组")

    return data.mapNotNull { element ->
        val item = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
        val rawDate = item["date"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        val date = runCatching { LocalDate.parse(rawDate) }.getOrNull() ?: return@mapNotNull null
        val type = item["type"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: return@mapNotNull null
        if (type != "holiday" && type != "workday") return@mapNotNull null
        val name = item["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        HolidayApiEntry(date, name, type)
    }
}

internal fun fetchHolidayYear(
    year: Int,
    httpClient: OkHttpClient = HolidayApi.client,
): List<HolidayApiEntry> {
    val request = Request.Builder()
        .url("${HolidayApi.BASE_URL}/$year")
        .get()
        .build()
    return httpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IOException("节假日 API HTTP ${response.code}")
        val body = response.body.string()
        if (body.isNullOrBlank()) throw IOException("节假日 API 响应为空")
        parseApiResponse(body)
    }
}

internal suspend fun fetchHolidayYearSuspend(year: Int): List<HolidayApiEntry> =
    withContext(Dispatchers.IO) { fetchHolidayYear(year) }
