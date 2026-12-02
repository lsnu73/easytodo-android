package com.easytodo.wang.sync

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal interface SyncStateStore {
    suspend fun read(): SyncState
    suspend fun write(state: SyncState)
}

internal class JsonSyncStateStore(
    private val file: File,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
) : SyncStateStore {
    override suspend fun read(): SyncState = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext SyncState()
        runCatching { json.decodeFromString<SyncState>(file.readText()) }
            .getOrElse {
                runCatching {
                    file.copyTo(File(file.parentFile, "sync-state.corrupt-${System.currentTimeMillis()}.json"), overwrite = true)
                }
                SyncState()
            }
    }

    override suspend fun write(state: SyncState): Unit = withContext(Dispatchers.IO) {
        val parent = file.parentFile ?: error("Sync state path has no parent")
        if (!parent.exists() && !parent.mkdirs()) error("Cannot create sync state directory")
        val temporary = File(parent, "${file.name}.tmp")
        FileOutputStream(temporary).use { output ->
            output.write(json.encodeToString(state).toByteArray(Charsets.UTF_8))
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