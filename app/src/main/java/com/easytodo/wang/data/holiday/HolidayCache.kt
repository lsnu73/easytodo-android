package com.easytodo.wang.data.holiday

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate

@Serializable
internal data class CachedHolidayYear(
    val holidays: Set<String> = emptySet(),
    val workdays: Set<String> = emptySet(),
)

@Serializable
internal data class HolidayCacheDocument(
    val lastManualFetch: String? = null,
    val years: Map<Int, CachedHolidayYear> = emptyMap(),
)

internal data class LoadedHolidayCache(
    val years: Map<Int, HolidayYear>,
    val lastManualFetch: LocalDate?,
)

/** 应用私有目录 holidays-cache.json；损坏或不可读时整体忽略，写入采用同目录原子替换。 */
internal class HolidayCache(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): LoadedHolidayCache {
        if (!file.isFile) return LoadedHolidayCache(emptyMap(), null)
        return try {
            val root = Json.parseToJsonElement(file.readText()).jsonObject
            val lastManualFetch = root["lastManualFetch"]?.jsonPrimitive?.contentOrNull?.toDateOrNull()
            val years = root["years"]?.jsonObject.orEmpty().entries.mapNotNull { (key, value) ->
                val year = key.toIntOrNull() ?: return@mapNotNull null
                if (year !in 1..9999) return@mapNotNull null
                val yearObject = runCatching { value.jsonObject }.getOrNull() ?: return@mapNotNull null
                val holidays = readDates(yearObject["holidays"])
                val workdays = readDates(yearObject["workdays"])
                if (holidays.isEmpty() && workdays.isEmpty()) return@mapNotNull null
                year to HolidayYear(year, holidays, workdays)
            }.toMap()
            LoadedHolidayCache(years, lastManualFetch)
        } catch (_: Exception) {
            LoadedHolidayCache(emptyMap(), null)
        }
    }

    private fun readDates(element: JsonElement?): Set<LocalDate> {
        val array = runCatching { element?.jsonArray }.getOrNull() ?: return emptySet()
        return array.mapNotNull { item ->
            val text = runCatching { item.jsonPrimitive.contentOrNull }.getOrNull()
            text?.toDateOrNull()
        }.toSet()
    }

    fun write(years: Map<Int, HolidayYear>, lastManualFetch: LocalDate?): Boolean {
        val temporary = File(file.parentFile, "${file.name}.tmp")
        return try {
            val parent = file.parentFile
            if (parent != null && !parent.isDirectory && !parent.mkdirs()) {
                return false
            }
            val document = HolidayCacheDocument(
                lastManualFetch = lastManualFetch?.toString(),
                years = years.mapValues { (_, value) ->
                    CachedHolidayYear(
                        holidays = value.holidays.map { it.toString() }.toSet(),
                        workdays = value.adjustedWorkdays.map { it.toString() }.toSet(),
                    )
                },
            )
            FileOutputStream(temporary).use { output ->
                output.write(json.encodeToString(document).toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            try {
                Files.move(
                    temporary.toPath(),
                    file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                // 文件系统不支持原子替换时保留旧缓存，绝不退化为可能写出半截文件的直接覆盖。
                temporary.delete()
                return false
            }
            true
        } catch (_: Exception) {
            temporary.delete()
            false
        }
    }

    private fun String.toDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()
}
