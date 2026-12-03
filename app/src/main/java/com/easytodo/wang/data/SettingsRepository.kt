package com.easytodo.wang.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SettingsRepository(
    private val storage: SettingsStorage,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val mutableSettings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = mutableSettings.asStateFlow()

    suspend fun load() = withContext(dispatcher) {
        mutex.withLock { mutableSettings.value = storage.read() }
    }

    suspend fun setInstantNotifications(enabled: Boolean) = update { it.copy(instantNotifications = enabled) }

    suspend fun setHideFromRecents(hidden: Boolean) = update { it.copy(hideFromRecents = hidden) }

    suspend fun setAnimationMode(mode: AnimationMode) = update { it.copy(animationMode = mode) }

    suspend fun confirmAiPrivacy() = update { it.copy(aiPrivacyConfirmed = true) }

    private suspend fun update(transform: (AppSettings) -> AppSettings) = withContext(dispatcher) {
        mutex.withLock {
            val updated = transform(mutableSettings.value)
            storage.write(updated)
            mutableSettings.value = updated
        }
    }
}
