package com.easytodo.wang.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CanvasLayoutStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun persistsCardsAndViewportTogether() = runBlocking {
        val file = File(folder.root, "canvas-layout.json")
        val layout = CanvasLayout(cards = mapOf("a" to CanvasPoint(120f, 80f)), zoom = 1.5f, pan = CanvasPoint(-30f, 40f))
        CanvasLayoutStore(file).save(layout)
        assertEquals(layout, CanvasLayoutStore(file).load())
    }

    @Test
    fun resetViewportKeepsCardsAndCorruptFileFallsBackToDefault() = runBlocking {
        val file = File(folder.root, "canvas-layout.json")
        val store = CanvasLayoutStore(file)
        store.save(CanvasLayout(cards = mapOf("a" to CanvasPoint(10f, 20f)), zoom = 2f, pan = CanvasPoint(5f, 6f)))
        val reset = CanvasLayout(cards = mapOf("a" to CanvasPoint(10f, 20f)))
        store.save(reset)
        assertEquals(reset, store.load())
        file.writeText("broken")
        assertEquals(CanvasLayout(), store.load())
    }
}
