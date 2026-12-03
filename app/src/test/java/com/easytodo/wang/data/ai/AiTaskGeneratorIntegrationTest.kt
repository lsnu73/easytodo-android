package com.easytodo.wang.data.ai

import com.easytodo.wang.data.InMemoryTaskStorage
import com.easytodo.wang.data.TaskFilter
import com.easytodo.wang.data.TaskKind
import com.easytodo.wang.data.TaskQueries
import com.easytodo.wang.data.TaskRepository
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTaskGeneratorIntegrationTest {
    private class FakeCipher : AiKeyCipher {
        override fun encrypt(plaintext: String) = plaintext
        override fun decrypt(ciphertext: String) = ciphertext
    }

    @Test
    fun generatedTasksUseRepositoryAndStepsStayOutOfLists() = runBlocking {
        val config = AiConfigRepository(InMemoryAiConfigStorage(AiProvidersConfig(
            activeVendorId = "p",
            vendors = listOf(AiProviderConfig(id = "p", label = "P", baseUrl = "https://example.com/v1", apiKey = "key", models = listOf(AiModelConfig("m")))),
        )), FakeCipher())
        config.load()
        val tasks = TaskRepository(InMemoryTaskStorage())
        val client = OkHttpClient.Builder().addInterceptor {
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"choices":[{"message":{"content":"{\"tasks\":[{\"title\":\"主任务\",\"details\":\"细节\",\"steps\":[\"步骤一\"]}]}"}}]}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()

        val result = AiTaskGenerator(config, tasks, client).generate("原始标题", "原始细节")

        assertTrue(result.usedAi)
        assertEquals(1, result.createdCount)
        assertEquals(2, tasks.tasks.value.size)
        val parent = tasks.tasks.value.single { it.kind == TaskKind.TASK }
        val step = tasks.tasks.value.single { it.kind == TaskKind.STEP }
        assertEquals(parent.id, step.parentId)
        assertEquals(1, TaskQueries.filterTasks(tasks.tasks.value, TaskFilter.ALL).size)
    }

    @Test
    fun blankTitleUsesDetailsAsAiInput() = runBlocking {
        val config = AiConfigRepository(InMemoryAiConfigStorage(AiProvidersConfig(
            activeVendorId = "p",
            vendors = listOf(AiProviderConfig(id = "p", baseUrl = "https://example.com/v1", apiKey = "key", models = listOf(AiModelConfig("m")))),
        )), FakeCipher())
        config.load()
        val tasks = TaskRepository(InMemoryTaskStorage())
        val bodies = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor {
            val buffer = okio.Buffer()
            it.request().body?.writeTo(buffer)
            bodies += buffer.readUtf8()
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"choices":[{"message":{"content":"{\"tasks\":[{\"title\":\"买牛奶\"}]}"}}]}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()

        val result = AiTaskGenerator(config, tasks, client).generate("", "明天买牛奶")

        assertTrue(result.usedAi)
        assertTrue(bodies.single().contains("任务标题：明天买牛奶"))
    }

    @Test
    fun responseFormatRejectionFallsBackAndRetries() = runBlocking {
        val config = AiConfigRepository(InMemoryAiConfigStorage(AiProvidersConfig(
            activeVendorId = "p",
            vendors = listOf(AiProviderConfig(id = "p", baseUrl = "https://example.com/v1", apiKey = "key", models = listOf(AiModelConfig("m")))),
        )), FakeCipher())
        config.load()
        val tasks = TaskRepository(InMemoryTaskStorage())
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor {
            calls++
            if (calls == 1) {
                Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(400).message("Bad Request")
                    .body("""{"error":{"message":"response_format json_schema is not supported"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            } else {
                Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body("""{"choices":[{"message":{"content":"{\"tasks\":[{\"title\":\"买牛奶\"}]}"}}]}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
        }.build()

        val result = AiTaskGenerator(config, tasks, client).generate("买牛奶", "")

        assertTrue(result.usedAi)
        assertEquals(2, calls)
    }

    @Test
    fun nestedThinkingTypeIsSentWithCustomParams() = runBlocking {
        val config = AiConfigRepository(InMemoryAiConfigStorage(AiProvidersConfig(
            activeVendorId = "p",
            vendors = listOf(AiProviderConfig(
                id = "p",
                baseUrl = "https://example.com/v1",
                apiKey = "key",
                ladder = AiThinkingLadder("thinking.type", levels = listOf(AiThinkingLevel("on", value = kotlinx.serialization.json.JsonPrimitive("enabled")))),
                activeLevelId = "on",
                models = listOf(AiModelConfig("m")),
            )),
        )), FakeCipher())
        config.load()
        val tasks = TaskRepository(InMemoryTaskStorage())
        val bodies = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor {
            val buffer = okio.Buffer()
            it.request().body?.writeTo(buffer)
            bodies += buffer.readUtf8()
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"choices":[{"message":{"content":"{\"tasks\":[{\"title\":\"买牛奶\"}]}"}}]}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()

        val result = AiTaskGenerator(config, tasks, client).generate("买牛奶", "")

        assertTrue(result.usedAi)
        assertTrue(bodies.single().contains("\"thinking\":{\"type\":\"enabled\"}"))
    }

    @Test
    fun invalidAiContentFallsBackToLocalTask() = runBlocking {
        val config = AiConfigRepository(InMemoryAiConfigStorage(AiProvidersConfig(
            activeVendorId = "p",
            vendors = listOf(AiProviderConfig(id = "p", baseUrl = "https://example.com/v1", apiKey = "key", models = listOf(AiModelConfig("m")))),
        )), FakeCipher())
        config.load()
        val tasks = TaskRepository(InMemoryTaskStorage())
        val client = OkHttpClient.Builder().addInterceptor {
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"choices":[{"message":{"content":"not json"}}]}""".toResponseBody("application/json".toMediaType())).build()
        }.build()

        val result = AiTaskGenerator(config, tasks, client).generate("买牛奶", "原备注")

        assertFalse(result.usedAi)
        assertEquals(1, tasks.tasks.value.size)
        assertEquals("买牛奶", tasks.tasks.value.single().title)
        assertEquals("原备注", tasks.tasks.value.single().note)
    }
}
