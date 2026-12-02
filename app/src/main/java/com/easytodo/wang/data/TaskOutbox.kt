package com.easytodo.wang.data

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 一条待确认的本地任务操作：完整任务快照 + 入队时间；删除用墓碑任务表达。 */
@Serializable
data class TaskOutboxOperation(
    val operationId: String,
    val enqueuedAtMillis: Long,
    val task: TodoTask,
)

/** 持久化发件箱。read() 返回 null 表示文件不存在或已损坏，调用方按首次升级处理。 */
interface TaskOutboxStore {
    suspend fun read(): List<TaskOutboxOperation>?
    suspend fun write(operations: List<TaskOutboxOperation>)
}

class JsonTaskOutboxStore(
    private val file: File,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
) : TaskOutboxStore {
    override suspend fun read(): List<TaskOutboxOperation>? {
        if (!file.exists()) return null
        return try {
            val state = json.decodeFromString<OutboxFile>(file.readText())
            state.pending
        } catch (_: Exception) {
            runCatching { file.copyTo(File(file.parentFile, "sync-outbox.corrupt-${System.currentTimeMillis()}.json"), overwrite = true) }
            null
        }
    }

    override suspend fun write(operations: List<TaskOutboxOperation>) {
        val parent = file.parentFile ?: error("Outbox path has no parent")
        if (!parent.exists() && !parent.mkdirs()) error("Cannot create outbox directory")
        val temporary = File(parent, "${file.name}.tmp")
        FileOutputStream(temporary).use { output ->
            output.write(json.encodeToString(OutboxFile(pending = operations)).toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        try {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: Exception) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }
}

class InMemoryTaskOutboxStore(
    initial: List<TaskOutboxOperation>? = emptyList(),
) : TaskOutboxStore {
    private var operations: List<TaskOutboxOperation>? = initial

    override suspend fun read(): List<TaskOutboxOperation>? = operations

    override suspend fun write(operations: List<TaskOutboxOperation>) {
        this.operations = operations.toList()
    }
}

@Serializable
internal data class OutboxFile(
    val schemaVersion: Int = 1,
    val pending: List<TaskOutboxOperation> = emptyList(),
)