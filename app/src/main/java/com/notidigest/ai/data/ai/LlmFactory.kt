package com.notidigest.ai.data.ai

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class LlmFactory(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    fun create(config: AiConfig): LlmProvider {
        return when (config.providerType) {
            AiProviderType.GEMINI -> GeminiProvider(config, httpClient)
            AiProviderType.OPENAI,
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.OLLAMA -> OpenAiCompatibleProvider(config, httpClient)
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
    }
}
