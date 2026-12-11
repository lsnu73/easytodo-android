package com.easytodo.wang.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.easytodo.wang.sync.SyncClientController
import com.easytodo.wang.sync.SyncRuntimeState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SyncViewModel(private val controller: SyncClientController) : ViewModel() {
    val uiState: StateFlow<SyncRuntimeState> = controller.runtime

    init {
        viewModelScope.launch { controller.initialize() }
    }

    fun setEnabled(enabled: Boolean) = viewModelScope.launch { controller.setEnabled(enabled) }

    fun setDeviceName(name: String) = viewModelScope.launch { controller.setDeviceName(name) }

    fun setHostUrl(url: String) = viewModelScope.launch { controller.setHostUrl(url) }

    fun discover() = viewModelScope.launch { controller.discover() }

    fun pair(pin: String, host: String) = viewModelScope.launch { controller.pair(pin, host) }

    fun connect() = viewModelScope.launch { controller.connect() }

    fun connectToRecentHost(hostUrl: String) = viewModelScope.launch { controller.connectToRecentHost(hostUrl) }

    fun disconnect() = viewModelScope.launch { controller.disconnect() }

    fun clearPairing() = viewModelScope.launch { controller.resetPairing() }

    fun deleteHost(hostUrl: String) = viewModelScope.launch { controller.deleteHost(hostUrl) }

    fun syncNow(onResult: (String?) -> Unit = {}) = viewModelScope.launch {
        onResult(controller.syncNow())
    }

    companion object {
        fun factory(controller: SyncClientController) = viewModelFactory {
            initializer { SyncViewModel(controller) }
        }
    }
}