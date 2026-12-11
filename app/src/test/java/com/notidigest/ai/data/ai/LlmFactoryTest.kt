package com.notidigest.ai.data.ai

import org.junit.Assert.assertTrue
import org.junit.Test

class LlmFactoryTest {

    private val factory = LlmFactory()

    @Test
    fun `creates GeminiProvider for GEMINI type`() {
        val provider = factory.create(AiConfig(providerType = AiProviderType.GEMINI))
        assertTrue(provider is GeminiProvider)
    }

    @Test
    fun `creates OpenAiCompatibleProvider for OpenAI, Groq, OpenRouter, and Ollama`() {
        val openAiCompatTypes = listOf(
            AiProviderType.OPENAI,
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.OLLAMA
        )

        for (type in openAiCompatTypes) {
            val provider = factory.create(AiConfig(providerType = type))
            assertTrue("Expected OpenAiCompatibleProvider for $type", provider is OpenAiCompatibleProvider)
        }
    }
}
