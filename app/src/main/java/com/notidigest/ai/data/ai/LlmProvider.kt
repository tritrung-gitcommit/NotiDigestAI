package com.notidigest.ai.data.ai

interface LlmProvider {
    val displayLabel: String

    suspend fun complete(
        systemPrompt: String,
        messages: List<LlmMessage>,
        expectJson: Boolean = false
    ): String

    suspend fun testConnection(): Result<String>

    suspend fun fetchAvailableModels(): Result<List<String>>
}

class LlmException(message: String, cause: Throwable? = null) : Exception(message, cause)
