package com.easytodo.wang.data.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiConfigRepositoryTest {
    private class FakeCipher : AiKeyCipher {
        override fun encrypt(plaintext: String): String = "enc:$plaintext"
        override fun decrypt(ciphertext: String): String = ciphertext.removePrefix("enc:")
    }

    @Test
    fun migratesPlainKeyAndNeverPersistsPlaintext() = runBlocking {
        val storage = InMemoryAiConfigStorage(AiProvidersConfig(vendors = listOf(AiProviderConfig(id = "p", label = "P", apiKey = "secret"))))
        val repository = AiConfigRepository(storage, FakeCipher())
        repository.load()

        assertEquals("secret", repository.apiKey(repository.config.value.vendors.single()))
        assertEquals("enc:secret", storage.read()!!.vendors.single().apiKeyCipher)
        assertNull(storage.read()!!.vendors.single().apiKey)
    }

    @Test
    fun blankKeyDoesNotReplaceSavedCipher() = runBlocking {
        val repository = AiConfigRepository(InMemoryAiConfigStorage(), FakeCipher())
        repository.saveProvider(AiProviderConfig(id = "p", label = "P", baseUrl = "https://example.com/v1", models = listOf(AiModelConfig("m"))), "secret")
        repository.saveProvider(repository.config.value.vendors.single().copy(label = " renamed "), " ")

        assertEquals("renamed", repository.config.value.vendors.single().label)
        assertEquals("enc:secret", repository.config.value.vendors.single().apiKeyCipher)
        assertEquals("secret", repository.apiKey(repository.config.value.vendors.single()))
        assertEquals("m", repository.config.value.activeProvider!!.defaultModelId)
    }

    @Test
    fun selectingAndDeletingProvidersKeepsActiveSelectionValid() = runBlocking {
        val repository = AiConfigRepository(InMemoryAiConfigStorage(), FakeCipher())
        repository.addProvider(AiProviderTemplate("p1", "P1", "https://example.com/v1"))
        repository.addProvider(AiProviderTemplate("p2", "P2", "https://example.com/v2"))
        repository.selectProvider("p2")
        assertEquals("p2", repository.config.value.activeVendorId)
        repository.deleteProvider("p2")
        assertEquals("p1", repository.config.value.activeVendorId)
    }

    @Test
    fun unfinishedModelDraftDoesNotBecomeGenerationDefault() = runBlocking {
        val storage = InMemoryAiConfigStorage(AiProvidersConfig(
            activeVendorId = "p",
            vendors = listOf(AiProviderConfig(
                id = "p",
                defaultModelId = "new-draft",
                models = listOf(AiModelConfig("new-draft"), AiModelConfig("ready-model")),
            )),
        ))
        val repository = AiConfigRepository(storage, FakeCipher())
        repository.load()

        assertEquals("ready-model", repository.config.value.activeProvider!!.defaultModelId)
        assertEquals("ready-model", repository.config.value.defaultModel(repository.config.value.activeProvider!!)?.id)
    }

    @Test
    fun templatesMatchDesktopProviders() {
        assertTrue(AiProviderTemplates.all.any { it.id == "deepseek" && it.baseUrl == "https://api.deepseek.com/v1" })
        assertTrue(AiProviderTemplates.all.any { it.id == "custom" && it.authType == "none" })
        assertFalse(AiProviderTemplates.all.any { it.id == "sync" })
        assertTrue(AiProviderTemplates.all.all { it.createProvider().ladder == null })
    }
}
