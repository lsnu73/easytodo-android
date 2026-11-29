package com.easytodo.wang.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

@Serializable
data class CanvasPoint(val x: Float = 0f, val y: Float = 0f)

@Serializable
data class CanvasLayout(
    val cards: Map<String, CanvasPoint> = emptyMap(),
    val zoom: Float = 1f,
    val pan: CanvasPoint = CanvasPoint(),
)

class CanvasLayoutStore(private val file: File) {
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private var cached = CanvasLayout()

    suspend fun load(): CanvasLayout = mutex.withLock {
        cached = if (file.exists()) {
            try {
                json.decodeFromString(file.readText())
            } catch (_: Exception) {
                CanvasLayout()
            }
        } else {
            CanvasLayout()
        }
        cached.copy(cards = cached.cards.toMap())
    }

    suspend fun save(layout: CanvasLayout) = mutex.withLock {
        cached = layout.copy(cards = layout.cards.toMap())
        val parent = file.parentFile ?: error("Canvas storage path has no parent")
        if (!parent.exists() && !parent.mkdirs()) error("Cannot create canvas storage directory")
        val temporary = File(parent, "${file.name}.tmp")
        FileOutputStream(temporary).use {
            it.write(json.encodeToString(cached).toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        try {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }
}
