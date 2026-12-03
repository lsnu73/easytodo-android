package com.easytodo.wang.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryTest {
    @Test
    fun updatesArePersistedAndLoaded() = runBlocking {
        val storage = InMemorySettingsStorage()
        val repository = SettingsRepository(storage)

        repository.setInstantNotifications(false)
        repository.setAnimationMode(AnimationMode.FAST)

        assertFalse(repository.settings.value.instantNotifications)
        assertEquals(AnimationMode.FAST, repository.settings.value.animationMode)

        val restored = SettingsRepository(storage)
        restored.load()
        assertFalse(restored.settings.value.instantNotifications)
        assertEquals(AnimationMode.FAST, restored.settings.value.animationMode)
        assertTrue(storage.read().instantNotifications.not())
    }

    @Test
    fun hideFromRecentsDefaultsOnAndPersists() = runBlocking {
        val storage = InMemorySettingsStorage()
        val repository = SettingsRepository(storage)

        assertTrue(repository.settings.value.hideFromRecents)
        repository.setHideFromRecents(false)
        assertFalse(repository.settings.value.hideFromRecents)

        val restored = SettingsRepository(storage)
        restored.load()
        assertFalse(restored.settings.value.hideFromRecents)
    }
}
