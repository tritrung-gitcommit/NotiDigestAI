package com.notidigest.ai.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProfilesTest {

    @Test
    fun `every provider has up-to-date default model, suggested models, and default baseUrl`() {
        assertEquals("gemini-3.5-flash-lite", AiProviderType.GEMINI.defaultModel)
        for (type in AiProviderType.entries) {
            assertTrue("Missing defaultModel for $type", type.defaultModel.isNotBlank())
            assertTrue("Missing suggestedModels for $type", type.suggestedModels.isNotEmpty())
            assertTrue(
                "defaultModel should appear in suggestedModels for $type",
                type.defaultModel in type.suggestedModels
            )
            assertTrue("Missing defaultBaseUrl for $type", type.defaultBaseUrl.startsWith("http"))
        }
    }

    @Test
    fun `migrates deprecated Gemini 2_0 and 2_5 models automatically while preserving current models`() {
        assertEquals(
            "gemini-3.5-flash-lite",
            AiProviderType.migrateDeprecatedModelIfNeeded(AiProviderType.GEMINI, "gemini-2.5-flash")
        )
        assertEquals(
            "gemini-3.5-flash-lite",
            AiProviderType.migrateDeprecatedModelIfNeeded(AiProviderType.GEMINI, "gemini-2.5-pro")
        )
        assertEquals(
            "gemini-3.5-flash-lite",
            AiProviderType.migrateDeprecatedModelIfNeeded(AiProviderType.GEMINI, "gemini-2.0-flash")
        )
        assertEquals(
            "gemini-3.8-flash",
            AiProviderType.migrateDeprecatedModelIfNeeded(AiProviderType.GEMINI, "gemini-3.8-flash")
        )
        assertEquals(
            "gemini-4-neon",
            AiProviderType.migrateDeprecatedModelIfNeeded(AiProviderType.GEMINI, "gemini-4-neon")
        )
    }

    @Test
    fun `AllAiProfiles keeps each provider key and model isolated`() {
        val geminiCfg = AiConfig(
            providerType = AiProviderType.GEMINI,
            apiKey = "AIza-gemini-key",
            baseUrl = AiProviderType.GEMINI.defaultBaseUrl,
            model = "gemini-3.8-flash"
        )
        val groqCfg = AiConfig(
            providerType = AiProviderType.GROQ,
            apiKey = "gsk-groq-key",
            baseUrl = AiProviderType.GROQ.defaultBaseUrl,
            model = "llama-3.3-70b-versatile"
        )

        val profiles = AllAiProfiles(
            activeProvider = AiProviderType.GROQ,
            profiles = AllAiProfiles.defaultProfiles() + mapOf(
                AiProviderType.GEMINI to geminiCfg,
                AiProviderType.GROQ to groqCfg
            )
        )

        assertEquals(groqCfg, profiles.activeConfig())
        assertEquals("AIza-gemini-key", profiles.profileFor(AiProviderType.GEMINI).apiKey)
        assertEquals("gemini-3.8-flash", profiles.profileFor(AiProviderType.GEMINI).model)
        assertEquals("", profiles.profileFor(AiProviderType.OPENAI).apiKey)
        assertTrue(profiles.profileFor(AiProviderType.GEMINI).isReady())
        assertTrue(profiles.profileFor(AiProviderType.GROQ).isReady())
        assertFalse(profiles.profileFor(AiProviderType.OPENAI).isReady())
        assertTrue(profiles.profileFor(AiProviderType.OLLAMA).isReady())
    }

    @Test
    fun `GeminiProvider parses live generateContent models and filters out non-text variants`() {
        val sampleJson = """
            {
              "models": [
                {"name": "models/gemini-3.5-flash-lite", "supportedGenerationMethods": ["generateContent"]},
                {"name": "models/gemini-4-neon", "supportedGenerationMethods": ["generateContent"]},
                {"name": "models/gemini-3.8-flash-lite-tts", "supportedGenerationMethods": ["generateContent"]},
                {"name": "models/text-embedding-004", "supportedGenerationMethods": ["embedContent"]},
                {"name": "models/gemini-3.8-flash", "supportedGenerationMethods": ["generateContent"]}
              ]
            }
        """.trimIndent()

        val models = GeminiProvider.parseAvailableModelsJson(sampleJson)
        assertEquals(listOf("gemini-4-neon", "gemini-3.8-flash", "gemini-3.5-flash-lite"), models)
    }

    @Test
    fun `OpenAiCompatibleProvider parses live chat models and excludes audio or embedding models`() {
        val sampleJson = """
            {
              "data": [
                {"id": "llama-3.3-70b-versatile"},
                {"id": "whisper-large-v3"},
                {"id": "llama-3.1-8b-instant"},
                {"id": "text-embedding-3-small"},
                {"id": "openai/gpt-oss-120b"}
              ]
            }
        """.trimIndent()

        val models = OpenAiCompatibleProvider.parseAvailableModelsJson(sampleJson)
        assertEquals(
            listOf("llama-3.1-8b-instant", "llama-3.3-70b-versatile", "openai/gpt-oss-120b"),
            models
        )
    }
}
