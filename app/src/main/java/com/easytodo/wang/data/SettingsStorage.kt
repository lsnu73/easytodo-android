package com.easytodo.wang.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

interface SettingsStorage {
    suspend fun read(): AppSettings
    suspend fun write(settings: AppSettings)
}

class JsonSettingsStorage(
    private val file: File,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : SettingsStorage {
    override suspend fun read(): AppSettings {
        if (!file.exists()) return AppSettings()
        return try {
            json.decodeFromString(file.readText())
        } catch (error: Exception) {
            val backup = File(file.parentFile, "settings.corrupt-${System.currentTimeMillis()}.json")
            file.copyTo(backup, overwrite = true)
            AppSettings()
        }
    }

    override suspend fun write(settings: AppSettings) {
        val parent = file.parentFile ?: error("Settings storage path has no parent")
        if (!parent.exists() && !parent.mkdirs()) {
            error("Cannot create settings storage directory")
        }
        val temporary = File(parent, "${file.name}.tmp")
        FileOutputStream(temporary).use { output ->
            output.write(json.encodeToString(settings).toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        try {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (error: Exception) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }
}

class InMemorySettingsStorage(initial: AppSettings = AppSettings()) : SettingsStorage {
    private var settings = initial

    override suspend fun read(): AppSettings = settings

    override suspend fun write(settings: AppSettings) {
        this.settings = settings
    }
}
