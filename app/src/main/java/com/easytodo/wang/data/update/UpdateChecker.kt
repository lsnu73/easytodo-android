package com.easytodo.wang.data.update

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

data class UpdateRelease(
    val versionName: String,
    val releaseName: String,
    val releaseUrl: String,
    val downloadUrl: String? = null,
    val sha256: String? = null,
    val sizeBytes: Long? = null,
)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Available(val release: UpdateRelease) : UpdateCheckResult
    data object NoRelease : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

object UpdateChecker {
    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/lsnu73/easytodo-android/releases/latest"
    private const val USER_AGENT = "EasyTodo-Android-UpdateChecker"

    private val client = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun check(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext UpdateCheckResult.NoRelease
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Failed("检查更新失败（HTTP ${response.code}）")
                }
                val release = parseLatestRelease(response.body?.string().orEmpty())
                    ?: return@withContext UpdateCheckResult.Failed("发布信息格式异常")
                if (compareVersions(release.versionName, currentVersion) > 0) {
                    UpdateCheckResult.Available(release)
                } else {
                    UpdateCheckResult.UpToDate(currentVersion)
                }
            }
        }.getOrElse { error ->
            UpdateCheckResult.Failed("检查更新失败：${error.message ?: "网络异常"}")
        }
    }

    internal fun parseLatestRelease(body: String): UpdateRelease? {
        val root = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val url = root["html_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (tag.isBlank() || url.isBlank()) return null
        val version = tag.removePrefix("v").removePrefix("V")
        val name = root["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { tag }
        val apk = (root["assets"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.firstOrNull { asset ->
                val assetName = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val contentType = asset["content_type"]?.jsonPrimitive?.contentOrNull.orEmpty()
                assetName.endsWith(".apk", ignoreCase = true) ||
                    contentType == "application/vnd.android.package-archive"
            }
        val downloadUrl = apk?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?.takeIf { it.startsWith("https://") }
        val sha256 = apk?.get("digest")?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?.removePrefix("sha256:")
            ?.takeIf { it.isNotBlank() }
            ?.lowercase()
        val sizeBytes = apk?.get("size")?.jsonPrimitive?.contentOrNull?.toLongOrNull()
        return UpdateRelease(
            versionName = version,
            releaseName = name,
            releaseUrl = url,
            downloadUrl = downloadUrl,
            sha256 = sha256,
            sizeBytes = sizeBytes,
        )
    }

    internal fun compareVersions(left: String, right: String): Int {
        val a = versionParts(left)
        val b = versionParts(right)
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val x = a.getOrElse(index) { 0 }
            val y = b.getOrElse(index) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun versionParts(version: String): List<Int> =
        version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
}