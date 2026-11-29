package com.easytodo.wang.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

interface AiConfigStorage {
    suspend fun read(): AiProvidersConfig?
    suspend fun write(config: AiProvidersConfig)
}

class JsonAiConfigStorage(private val file: File) : AiConfigStorage {
    override suspend fun read(): AiProvidersConfig? {
        if (!file.exists()) return null
        return try {
            val root = AiJson.json.parseToJsonElement(file.readText()) as? JsonObject ?: return null
            val providers = (root["vendors"] ?: root["providers"]) as? JsonArray ?: return null
            val normalized = buildJsonObject {
                root.forEach { (key, value) -> if (key != "vendors" && key != "providers") put(key, value) }
                if (root["activeVendorId"] == null && root["activeProviderId"] != null) put("activeVendorId", root.getValue("activeProviderId"))
                put("vendors", JsonArray(providers.map { node ->
                    val provider = node as? JsonObject ?: return@map node
                    val auth = provider["auth"] as? JsonObject
                    if (auth == null) provider else buildJsonObject {
                        provider.forEach { (key, value) -> put(key, value) }
                        if (provider["authType"] == null) put("authType", auth["type"] ?: JsonPrimitive("bearer"))
                        if (provider["headerName"] == null && auth["headerName"] != null) put("headerName", auth.getValue("headerName"))
                        if (provider["apiKey"] == null && auth["apiKey"] != null) put("apiKey", auth.getValue("apiKey"))
                    }
                }))
            }
            AiJson.json.decodeFromString<AiProvidersConfig>(normalized.toString())
        } catch (error: Exception) {
            file.copyTo(File(file.parentFile, "providers.corrupt-${System.currentTimeMillis()}.json"), overwrite = true)
            null
        }
    }

    override suspend fun write(config: AiProvidersConfig) {
        val parent = file.parentFile ?: error("AI 配置路径无效")
        if (!parent.exists() && !parent.mkdirs()) error("无法创建 AI 配置目录")
        val temporary = File(parent, "${file.name}.tmp")
        FileOutputStream(temporary).use {
            it.write(AiJson.json.encodeToString(config).toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        try {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (error: Exception) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }
}

class InMemoryAiConfigStorage(initial: AiProvidersConfig? = null) : AiConfigStorage {
    private var config = initial
    override suspend fun read(): AiProvidersConfig? = config
    override suspend fun write(config: AiProvidersConfig) {
        this.config = config
    }
}

class AiConfigRepository(
    private val storage: AiConfigStorage,
    private val keyCipher: AiKeyCipher,
) {
    private val mutex = Mutex()
    private val mutableConfig = MutableStateFlow(AiProvidersConfig())
    private val mutableError = MutableStateFlow<String?>(null)
    private val plainKeys = mutableMapOf<String, String>()
    val config: StateFlow<AiProvidersConfig> = mutableConfig.asStateFlow()
    val error: StateFlow<String?> = mutableError.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { storage.read() }.getOrNull()?.let { loaded ->
                var migrated = loaded
                loaded.vendors.filter { !it.apiKey.isNullOrBlank() }.forEach { provider ->
                    val encrypted = keyCipher.encrypt(provider.apiKey.orEmpty())
                    migrated = migrated.updateProvider(provider.copy(apiKeyCipher = encrypted, apiKey = null))
                    plainKeys[provider.id] = provider.apiKey.orEmpty()
                }
                mutableConfig.value = converge(migrated)
                if (migrated != loaded) persist(mutableConfig.value)
            }
        }
    }

    suspend fun saveProvider(provider: AiProviderConfig, newApiKey: String? = null): AiProviderConfig = withContext(Dispatchers.IO) {
        mutex.withLock {
            val previous = mutableConfig.value
            val oldProvider = previous.vendors.firstOrNull { it.id == provider.id }
            val clean = provider.copy(
                apiKey = null,
                apiKeyCipher = when {
                    !newApiKey.isNullOrBlank() -> keyCipher.encrypt(newApiKey)
                    else -> oldProvider?.apiKeyCipher ?: provider.apiKeyCipher
                },
                defaultModelId = provider.defaultModelId ?: provider.models.firstOrNull()?.id,
            )
            if (!newApiKey.isNullOrBlank()) plainKeys[clean.id] = newApiKey
            mutableConfig.value = previous.copy(
                vendors = if (oldProvider == null) previous.vendors + clean else previous.vendors.map { if (it.id == clean.id) clean else it },
                activeVendorId = previous.activeVendorId ?: clean.id,
            )
            mutableConfig.value = converge(mutableConfig.value)
            try {
                persist(mutableConfig.value)
            } catch (error: Exception) {
                mutableConfig.value = previous
                throw error
            }
            mutableConfig.value.vendors.first { it.id == clean.id }
        }
    }

    suspend fun addProvider(template: AiProviderTemplate): AiProviderConfig {
        val id = if (template.id == "custom") "custom-${UUID.randomUUID().toString().take(8)}" else template.id
        return saveProvider(template.createProvider().copy(id = id))
    }

    suspend fun deleteProvider(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            plainKeys.remove(id)
            val vendors = mutableConfig.value.vendors.filterNot { it.id == id }
            mutableConfig.value = mutableConfig.value.copy(
                vendors = vendors,
                activeVendorId = vendors.firstOrNull()?.id,
            )
            persist(mutableConfig.value)
        }
    }

    suspend fun selectProvider(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (mutableConfig.value.vendors.any { it.id == id }) {
                mutableConfig.value = mutableConfig.value.copy(activeVendorId = id)
                persist(mutableConfig.value)
            }
        }
    }

    suspend fun selectModel(providerId: String, modelId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val provider = mutableConfig.value.vendors.first { it.id == providerId }
            require(!modelId.startsWith("new-") && provider.models.any { it.id == modelId }) { "请先填写模型 ID" }
            mutableConfig.value = mutableConfig.value.updateProvider(provider.copy(defaultModelId = modelId))
            persist(mutableConfig.value)
        }
    }

    fun apiKey(provider: AiProviderConfig): String? {
        plainKeys[provider.id]?.let { return it }
        val cipher = provider.apiKeyCipher ?: return null
        return try {
            keyCipher.decrypt(cipher).also { plainKeys[provider.id] = it }
        } catch (error: Exception) {
            mutableError.value = "API Key 无法解密，请重新录入"
            null
        }
    }

    private suspend fun persist(config: AiProvidersConfig) {
        try {
            storage.write(config)
            mutableError.value = null
        } catch (error: Exception) {
            mutableError.value = "AI 配置保存失败：${error.message}"
            throw error
        }
    }

    private fun converge(config: AiProvidersConfig): AiProvidersConfig {
        val seen = mutableSetOf<String>()
        val vendors = config.vendors.mapNotNull { provider ->
            val id = provider.id.trim()
            if (id.isBlank() || !seen.add(id)) null else provider.copy(
                id = id,
                label = provider.label.trim().ifBlank { id },
                baseUrl = provider.baseUrl.trim().trimEnd('/'),
                models = provider.models.mapNotNull { model ->
                    val modelId = model.id.trim()
                    model.takeIf { modelId.isNotBlank() }?.copy(id = modelId, label = model.label.ifBlank { modelId })
                }.distinctBy { it.id },
                defaultModelId = provider.defaultModelId?.takeIf { default -> provider.models.any { it.id == default && !it.id.startsWith("new-") } }
                    ?: provider.models.firstOrNull { !it.id.startsWith("new-") }?.id,
                activeLevelId = provider.activeLevelId?.takeIf { active -> provider.ladder?.levels?.any { it.id == active } == true },
            )
        }
        return config.copy(
            vendors = vendors,
            activeVendorId = config.activeVendorId?.takeIf { id -> vendors.any { it.id == id } } ?: vendors.firstOrNull()?.id,
        )
    }
}

private fun AiProvidersConfig.updateProvider(provider: AiProviderConfig): AiProvidersConfig = copy(
    vendors = if (vendors.any { it.id == provider.id }) vendors.map { if (it.id == provider.id) provider else it } else vendors + provider,
)
