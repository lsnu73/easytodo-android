package com.easytodo.wang.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.easytodo.wang.data.AnimationMode
import com.easytodo.wang.data.AppSettings
import com.easytodo.wang.data.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    val uiState: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    init {
        viewModelScope.launch { repository.load() }
    }

    fun setInstantNotifications(enabled: Boolean) {
        viewModelScope.launch { repository.setInstantNotifications(enabled) }
    }

    fun setHideFromRecents(hidden: Boolean) {
        viewModelScope.launch { repository.setHideFromRecents(hidden) }
    }

    fun setAnimationMode(mode: AnimationMode) {
        viewModelScope.launch { repository.setAnimationMode(mode) }
    }

    fun confirmAiPrivacy() {
        viewModelScope.launch { repository.confirmAiPrivacy() }
    }

    companion object {
        fun factory(repository: SettingsRepository) = viewModelFactory {
            initializer { SettingsViewModel(repository) }
        }
    }
}
