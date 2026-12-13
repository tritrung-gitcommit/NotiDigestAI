package com.notidigest.ai.data.ai

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class LlmFactory(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val ollamaClient: OkHttpClient = defaultOllamaHttpClient()
) {
    fun create(config: AiConfig): LlmProvider {
        return when (config.providerType) {
            AiProviderType.GEMINI -> GeminiProvider(config, httpClient)
            AiProviderType.OLLAMA -> OpenAiCompatibleProvider(config, ollamaClient)
            AiProviderType.OPENAI,
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER -> OpenAiCompatibleProvider(config, httpClient)
        }
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()
        }

        fun defaultOllamaHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()
        }
    }
}
