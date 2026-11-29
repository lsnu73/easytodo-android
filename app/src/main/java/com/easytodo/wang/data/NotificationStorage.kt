package com.easytodo.wang.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

interface NotificationStorage {
    suspend fun read(): List<AppNotification>
    suspend fun write(notifications: List<AppNotification>)
}

class JsonNotificationStorage(
    private val file: File,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : NotificationStorage {
    override suspend fun read(): List<AppNotification> {
        if (!file.exists()) return emptyList()
        return try {
            json.decodeFromString(file.readText())
        } catch (error: Exception) {
            val backup = File(file.parentFile, "notifications.corrupt-${System.currentTimeMillis()}.json")
            file.copyTo(backup, overwrite = true)
            emptyList()
        }
    }

    override suspend fun write(notifications: List<AppNotification>) {
        val parent = file.parentFile ?: error("Notification storage path has no parent")
        if (!parent.exists() && !parent.mkdirs()) {
            error("Cannot create notification storage directory")
        }
        val temporary = File(parent, "${file.name}.tmp")
        FileOutputStream(temporary).use { output ->
            output.write(json.encodeToString(notifications).toByteArray(Charsets.UTF_8))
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

class InMemoryNotificationStorage(initial: List<AppNotification> = emptyList()) : NotificationStorage {
    private var notifications = initial

    override suspend fun read(): List<AppNotification> = notifications

    override suspend fun write(notifications: List<AppNotification>) {
        this.notifications = notifications.toList()
    }
}
