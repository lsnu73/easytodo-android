package com.easytodo.wang.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.easytodo.wang.data.ai.AiConfigRepository
import com.easytodo.wang.data.ai.AiModelConfig
import com.easytodo.wang.data.ai.AiModelListClient
import com.easytodo.wang.data.ai.AiParamDef
import com.easytodo.wang.data.ai.AiProviderConfig
import com.easytodo.wang.data.ai.AiProviderTemplate
import com.easytodo.wang.data.ai.AiProvidersConfig
import com.easytodo.wang.data.ai.AiThinkingLadder
import com.easytodo.wang.data.ai.AiThinkingLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class AiSettingsUiState(
    val config: AiProvidersConfig = AiProvidersConfig(),
    val availableModels: Map<String, List<String>> = emptyMap(),
    val busyProviderId: String? = null,
    val editingModelId: String? = null,
    val message: String? = null,
)

class AiSettingsViewModel(private val repository: AiConfigRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(AiSettingsUiState())
    private var requestGeneration = 0L
    private val modelClient = AiModelListClient()
    val uiState: StateFlow<AiSettingsUiState> = combine(repository.config, mutableState) { config, state ->
        state.copy(config = config)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AiSettingsUiState())

    init {
        viewModelScope.launch { runCatching { repository.load() } }
    }

    fun addProvider(template: AiProviderTemplate, onAdded: (String) -> Unit = {}) = launch {
        val provider = repository.addProvider(template)
        mutableState.value = mutableState.value.copy(editingModelId = null)
        onAdded(provider.id)
    }

    fun saveProvider(provider: AiProviderConfig, newKey: String? = null) = launch { repository.saveProvider(provider, newKey) }
    fun deleteProvider(id: String) = launch {
        repository.deleteProvider(id)
        requestGeneration++
        mutableState.value = mutableState.value.copy(availableModels = mutableState.value.availableModels - id)
    }
    fun selectProvider(id: String) = launch { repository.selectProvider(id) }
    fun selectModel(providerId: String, modelId: String) = launch { repository.selectModel(providerId, modelId) }
    fun editModel(id: String?) {
        mutableState.value = mutableState.value.copy(editingModelId = id)
    }

    fun addModel(providerId: String) = launch {
        val model = AiModelConfig("new-${UUID.randomUUID()}")
        updateProvider(providerId) { it.copy(models = it.models + model) }
        mutableState.value = mutableState.value.copy(editingModelId = model.id)
    }

    fun saveModel(providerId: String, originalId: String, model: AiModelConfig) = launch {
        updateProvider(providerId) { provider ->
            require(model.id.isNotBlank() && provider.models.none { it.id == model.id && it.id != originalId }) { "模型 ID 不能为空或重复" }
            val models = provider.models.map { if (it.id == originalId) model else it }
            provider.copy(
                models = if (models.any { it.id == model.id }) models else models + model,
                defaultModelId = if (provider.defaultModelId == originalId) model.id else provider.defaultModelId,
            )
        }
        mutableState.value = mutableState.value.copy(editingModelId = model.id)
    }

    fun saveLadderPath(providerId: String, modelId: String?, path: String) = updateOwner(providerId, modelId) {
        it.copy(ladder = (it.ladder ?: AiThinkingLadder("")).copy(path = path))
    }

    fun deleteModel(providerId: String, modelId: String) = launch {
        updateProvider(providerId) { provider ->
            val models = provider.models.filterNot { it.id == modelId }
            provider.copy(models = models, defaultModelId = provider.defaultModelId?.takeIf { id -> models.any { it.id == id } } ?: models.firstOrNull()?.id)
        }
        if (mutableState.value.editingModelId == modelId) editModel(null)
    }

    fun addFetchedModel(providerId: String, modelId: String) = launch {
        updateProvider(providerId) { provider ->
            if (provider.models.none { it.id == modelId }) provider.copy(models = provider.models + AiModelConfig(modelId)) else provider
        }
    }

    fun saveParam(providerId: String, modelId: String?, index: Int, param: AiParamDef) = updateOwner(providerId, modelId) {
        it.copy(staticParams = it.staticParams.mapIndexed { current, value -> if (current == index) param else value })
    }

    fun toggleParam(providerId: String, modelId: String?, index: Int) = updateOwner(providerId, modelId) {
        it.copy(staticParams = it.staticParams.mapIndexed { current, value -> if (current == index) value.copy(enabled = !value.enabled) else value })
    }

    fun addParam(providerId: String, modelId: String?) = updateOwner(providerId, modelId) { it.copy(staticParams = it.staticParams + AiParamDef("", null)) }
    fun deleteParam(providerId: String, modelId: String?, index: Int) = updateOwner(providerId, modelId) {
        it.copy(staticParams = it.staticParams.filterIndexed { current, _ -> current != index })
    }

    fun saveLevel(providerId: String, modelId: String?, index: Int, level: AiThinkingLevel) = updateOwner(providerId, modelId) {
        it.copy(ladder = it.ladder?.copy(levels = it.ladder.levels.mapIndexed { current, value -> if (current == index) level else value }))
    }

    fun addLevel(providerId: String, modelId: String?) = updateOwner(providerId, modelId) {
        val ladder = it.ladder ?: AiThinkingLadder("")
        it.copy(ladder = ladder.copy(levels = ladder.levels + AiThinkingLevel("level-${UUID.randomUUID().toString().take(6)}")))
    }

    fun deleteLevel(providerId: String, modelId: String?, index: Int) = updateOwner(providerId, modelId) {
        val levels = it.ladder?.levels?.filterIndexed { current, _ -> current != index }.orEmpty()
        it.copy(
            ladder = it.ladder?.copy(levels = levels),
            activeLevelId = it.activeLevelId?.takeIf { id -> levels.any { level -> level.id == id } } ?: levels.firstOrNull()?.id,
        )
    }

    fun selectLevel(providerId: String, modelId: String?, levelId: String) = updateOwner(providerId, modelId) { it.copy(activeLevelId = levelId) }

    fun testConnection(provider: AiProviderConfig, keyOverride: String?) = fetch(provider, keyOverride, false)
    fun fetchModels(provider: AiProviderConfig, keyOverride: String?) = fetch(provider, keyOverride, true)

    private fun fetch(provider: AiProviderConfig, keyOverride: String?, fetchModels: Boolean) = launch {
        val generation = ++requestGeneration
        mutableState.value = mutableState.value.copy(busyProviderId = provider.id)
        val result = withContext(Dispatchers.IO) {
            val saved = repository.saveProvider(provider, keyOverride)
            if (fetchModels) modelClient.fetchModels(saved, repository.apiKey(saved)) else modelClient.testConnection(saved, repository.apiKey(saved))
        }
        if (generation != requestGeneration) return@launch
        val current = repository.config.value.vendors.firstOrNull { it.id == provider.id }
        if (current == null || current.baseUrl != provider.baseUrl || current.authType != provider.authType || current.headerName != provider.headerName) {
            mutableState.value = mutableState.value.copy(
                busyProviderId = null,
                availableModels = mutableState.value.availableModels - provider.id,
            )
            message("连接配置已更改，请重新获取模型")
            return@launch
        }
        mutableState.value = mutableState.value.copy(
            busyProviderId = null,
            availableModels = if (result.success && fetchModels) mutableState.value.availableModels + (provider.id to result.models) else mutableState.value.availableModels - provider.id,
        )
        message(result.message)
    }

    private fun updateProvider(providerId: String, transform: (AiProviderConfig) -> AiProviderConfig) = launch {
        repository.saveProvider(transform(repository.config.value.vendors.first { it.id == providerId }))
    }

    private fun updateOwner(providerId: String, modelId: String?, transform: (AiModelConfig) -> AiModelConfig) = updateProvider(providerId) { provider ->
        if (modelId == null) {
            val owner = AiModelConfig("", staticParams = provider.staticParams, ladder = provider.ladder, activeLevelId = provider.activeLevelId)
            val updated = transform(owner)
            provider.copy(staticParams = updated.staticParams, ladder = updated.ladder, activeLevelId = updated.activeLevelId)
        } else {
            provider.copy(models = provider.models.map { if (it.id == modelId) transform(it) else it })
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() }.onFailure { message(it.message ?: "操作失败") } }
    }

    private fun message(text: String) {
        mutableState.value = mutableState.value.copy(message = text)
    }

    fun consumeMessage() {
        mutableState.value = mutableState.value.copy(message = null)
    }

    companion object {
        fun factory(repository: AiConfigRepository) = viewModelFactory { initializer { AiSettingsViewModel(repository) } }
    }
}
