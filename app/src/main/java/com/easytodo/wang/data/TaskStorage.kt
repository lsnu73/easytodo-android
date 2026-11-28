package com.easytodo.wang.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

interface TaskStorage {
    suspend fun read(): List<TodoTask>
    suspend fun write(tasks: List<TodoTask>)
}

class JsonTaskStorage(
    private val file: File,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : TaskStorage {
    override suspend fun read(): List<TodoTask> {
        if (!file.exists()) return emptyList()

        return try {
            json.decodeFromString(file.readText())
        } catch (error: Exception) {
            val backup = File(file.parentFile, "tasks.corrupt-${System.currentTimeMillis()}.json")
            file.copyTo(backup, overwrite = true)
            emptyList()
        }
    }

    override suspend fun write(tasks: List<TodoTask>) {
        val parent = file.parentFile ?: error("Task storage path has no parent")
        if (!parent.exists() && !parent.mkdirs()) {
            error("Cannot create task storage directory")
        }

        val temporary = File(parent, "${file.name}.tmp")
        FileOutputStream(temporary).use { output ->
            output.write(json.encodeToString(tasks).toByteArray(Charsets.UTF_8))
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

class InMemoryTaskStorage(initialTasks: List<TodoTask> = emptyList()) : TaskStorage {
    private var tasks: List<TodoTask> = initialTasks

    override suspend fun read(): List<TodoTask> = tasks

    override suspend fun write(tasks: List<TodoTask>) {
        this.tasks = tasks.toList()
    }
}
