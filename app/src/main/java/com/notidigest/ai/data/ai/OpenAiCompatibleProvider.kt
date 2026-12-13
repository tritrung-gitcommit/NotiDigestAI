package com.notidigest.ai.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class OpenAiCompatibleProvider(
    private val config: AiConfig,
    private val httpClient: OkHttpClient
) : LlmProvider {

    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    override val displayLabel: String
        get() = config.displayLabel()

    override suspend fun complete(
        systemPrompt: String,
        messages: List<LlmMessage>,
        expectJson: Boolean
    ): String = withContext(Dispatchers.IO) {
        val apiKey = config.apiKey.trim()
        if (config.providerType.requiresApiKey && apiKey.isEmpty()) {
            throw LlmException("Chưa nhập API Key cho ${config.providerType.displayName}. Hãy vào Cài đặt để cấu hình.")
        }

        val firstAttempt = callChatCompletions(
            systemPrompt = systemPrompt,
            messages = messages,
            includeJsonResponseFormat = expectJson
        )

        if (firstAttempt.isSuccess) {
            return@withContext firstAttempt.getOrThrow()
        }

        // Một số model Groq / Ollama / LM Studio không hỗ trợ strict response_format: json_object → thử lại không kèm cờ này
        val firstError = firstAttempt.exceptionOrNull()
        if (expectJson && firstError is HttpStatusException && (firstError.code == 400 || firstError.code == 422)) {
            val retry = callChatCompletions(
                systemPrompt = systemPrompt,
                messages = messages,
                includeJsonResponseFormat = false
            )
            if (retry.isSuccess) {
                return@withContext retry.getOrThrow()
            }
        }

        throw firstError ?: LlmException("Lỗi không xác định khi gọi ${config.providerType.displayName}.")
    }

    override suspend fun testConnection(): Result<String> = runCatching {
        val reply = complete(
            systemPrompt = "Trả lời thật ngắn gọn bằng tiếng Việt.",
            messages = listOf(LlmMessage("user", "Chỉ trả lời đúng 2 chữ: Kết nối OK")),
            expectJson = false
        )
        "Kết nối thành công tới $displayLabel (${reply.trim().take(40)})"
    }

    override suspend fun fetchAvailableModels(): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = config.apiKey.trim()
            if (config.providerType.requiresApiKey && apiKey.isEmpty()) {
                throw LlmException("Hãy dán API Key của ${config.providerType.displayName} trước khi tải danh sách Model.")
            }

            val baseUrl = config.effectiveBaseUrl().trimEnd('/')
            val openAiAttempt = runCatching { fetchOpenAiModelsEndpoint(baseUrl, apiKey) }
            if (openAiAttempt.isSuccess) {
                val models = openAiAttempt.getOrThrow()
                if (models.isNotEmpty()) {
                    return@runCatching models
                }
            }

            // Riêng Ollama: fallback sang API gốc /api/tags nếu /v1/models không khả dụng
            if (config.providerType == AiProviderType.OLLAMA) {
                val rootUrl = baseUrl.removeSuffix("/v1").trimEnd('/')
                val ollamaModels = fetchOllamaTagsEndpoint(rootUrl, apiKey)
                if (ollamaModels.isNotEmpty()) {
                    return@runCatching ollamaModels
                }
            }

            val err = openAiAttempt.exceptionOrNull()
            if (err != null) throw err
            throw LlmException("Không tìm thấy model văn bản nào từ ${config.providerType.displayName}.")
        }
    }

    private fun fetchOpenAiModelsEndpoint(baseUrl: String, apiKey: String): List<String> {
        val builder = Request.Builder()
            .url("$baseUrl/models")
            .get()
        if (apiKey.isNotEmpty()) {
            builder.addHeader("Authorization", "Bearer $apiKey")
        }

        val response = try {
            httpClient.newCall(builder.build()).execute()
        } catch (e: IOException) {
            val hint = if (config.providerType == AiProviderType.OLLAMA) {
                "Không kết nối được tới Ollama ($baseUrl). Hãy kiểm tra máy tính đã bật OLLAMA_HOST=0.0.0.0, mở Firewall cổng 11434 và chung mạng Wi-Fi chưa."
            } else {
                "Không kết nối được tới ${config.providerType.displayName} ($baseUrl) để tải danh sách Model."
            }
            throw LlmException(hint, e)
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw LlmException(formatApiError(res.code, rawBody))
            }
            return parseAvailableModelsJson(rawBody)
        }
    }

    private fun fetchOllamaTagsEndpoint(rootUrl: String, apiKey: String): List<String> {
        val builder = Request.Builder()
            .url("$rootUrl/api/tags")
            .get()
        if (apiKey.isNotEmpty()) {
            builder.addHeader("Authorization", "Bearer $apiKey")
        }

        val response = try {
            httpClient.newCall(builder.build()).execute()
        } catch (e: IOException) {
            throw LlmException(
                "Không kết nối được tới Ollama ($rootUrl). Kiểm tra PC đã bật OLLAMA_HOST=0.0.0.0, mở cổng 11434 và chung Wi-Fi chưa.",
                e
            )
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw LlmException(formatApiError(res.code, rawBody))
            }
            return parseOllamaTagsJson(rawBody)
        }
    }

    private fun callChatCompletions(
        systemPrompt: String,
        messages: List<LlmMessage>,
        includeJsonResponseFormat: Boolean
    ): Result<String> = runCatching {
        val baseUrl = config.effectiveBaseUrl().trimEnd('/')
        val url = "$baseUrl/chat/completions"

        val payload = buildJsonObject {
            put("model", config.effectiveModel())
            put("temperature", 0.2)
            if (includeJsonResponseFormat) {
                putJsonObject("response_format") {
                    put("type", "json_object")
                }
            }
            putJsonArray("messages") {
                if (systemPrompt.isNotBlank()) {
                    addJsonObject {
                        put("role", "system")
                        put("content", systemPrompt)
                    }
                }
                for (msg in messages) {
                    addJsonObject {
                        put("role", if (msg.role == "assistant") "assistant" else "user")
                        put("content", msg.content)
                    }
                }
            }
        }

        val builder = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(mediaType))

        val apiKey = config.apiKey.trim()
        if (apiKey.isNotEmpty()) {
            builder.addHeader("Authorization", "Bearer $apiKey")
        }
        if (config.providerType == AiProviderType.OPENROUTER) {
            builder.addHeader("X-Title", "NotiDigest AI")
        }

        val response = try {
            httpClient.newCall(builder.build()).execute()
        } catch (e: IOException) {
            val hint = if (config.providerType == AiProviderType.OLLAMA) {
                "Không kết nối được tới Ollama (${config.effectiveBaseUrl()}). Kiểm tra điện thoại và máy tính có chung Wi-Fi và Ollama đã mở cổng LAN chưa."
            } else {
                "Không thể kết nối tới ${config.providerType.displayName}. Kiểm tra lại kết nối mạng."
            }
            throw LlmException(hint, e)
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw HttpStatusException(res.code, formatApiError(res.code, rawBody))
            }

            parseChoiceContent(rawBody)
                ?: throw LlmException("${config.providerType.displayName} không trả về nội dung văn bản.")
        }
    }

    private fun parseChoiceContent(rawBody: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val choices = root["choices"]?.jsonArray ?: return null
            val message = choices.firstOrNull()?.jsonObject?.get("message")?.jsonObject ?: return null
            val contentElem = message["content"] ?: return null
            val text = when (contentElem) {
                is JsonPrimitive -> contentElem.contentOrNull.orEmpty()
                is JsonArray -> contentElem.mapNotNull { item ->
                    item.jsonObject["text"]?.jsonPrimitive?.contentOrNull
                }.joinToString("\n")
                else -> ""
            }.trim()
            text.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun formatApiError(code: Int, rawBody: String): String {
        val serverMsg = runCatching {
            json.parseToJsonElement(rawBody).jsonObject["error"]
                ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull()

        return when (code) {
            401, 403 -> "API Key của ${config.providerType.displayName} không hợp lệ hoặc bị từ chối ($code)."
            404 -> {
                val detail = serverMsg?.let { " Chi tiết: $it" } ?: ""
                "Model '${config.effectiveModel()}' không tồn tại hoặc không hỗ trợ Chat trên ${config.providerType.shortName} (404).$detail Hãy chọn model chat chuẩn như '${config.providerType.defaultModel}'."
            }
            429 -> "Đã vượt giới hạn gọi / tốc độ của ${config.providerType.displayName} (429).${serverMsg?.let { " $it" } ?: " Vui lòng thử lại sau ít giây."}"
            503 -> "Máy chủ ${config.providerType.displayName} đang quá tải tạm thời (503).${serverMsg?.let { " $it" } ?: ""}"
            else -> "Lỗi ${config.providerType.displayName} (HTTP $code): ${serverMsg ?: rawBody.take(180)}"
        }
    }

    private class HttpStatusException(val code: Int, message: String) : Exception(message)

    companion object {
        private val parserJson = Json { ignoreUnknownKeys = true }
        private val excludedSubstrings = listOf(
            "whisper", "tts", "embedding", "embed", "dall-e", "moderation", "audio",
            "realtime", "transcribe", "guard", "safeguard", "sora", "omni-moderation",
            "image", "orpheus", "playai", "canopylabs", "speech", "compound",
            "rerank", "bge-", "all-minilm", "llava", "bakllava", "allam"
        )

        fun parseAvailableModelsJson(rawBody: String): List<String> {
            return runCatching {
                val root = parserJson.parseToJsonElement(rawBody).jsonObject
                val dataArray = root["data"]?.jsonArray ?: return emptyList()
                dataArray.mapNotNull { elem ->
                    val id = elem.jsonObject["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (id.isEmpty()) return@mapNotNull null
                    val lower = id.lowercase()
                    if (excludedSubstrings.any { it in lower }) return@mapNotNull null
                    id
                }.distinct().sortedWith(
                    compareByDescending<String> { chatModelRank(it) }.thenBy { it }
                )
            }.getOrDefault(emptyList())
        }

        fun parseOllamaTagsJson(rawBody: String): List<String> {
            return runCatching {
                val root = parserJson.parseToJsonElement(rawBody).jsonObject
                val modelsArray = root["models"]?.jsonArray ?: return emptyList()
                modelsArray.mapNotNull { elem ->
                    val name = elem.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (name.isEmpty()) return@mapNotNull null
                    val lower = name.lowercase()
                    if (excludedSubstrings.any { it in lower }) return@mapNotNull null
                    name
                }.distinct()
            }.getOrDefault(emptyList())
        }

        private fun chatModelRank(id: String): Int {
            val lower = id.lowercase()
            return when {
                lower == "llama-3.3-70b-versatile" -> 500
                lower == "llama-3.1-8b-instant" -> 490
                "llama-4" in lower -> 470
                "llama-3.3" in lower -> 450
                "qwen3" in lower || "qwen-2.5" in lower || "qwen2.5" in lower -> 430
                "gpt-5" in lower -> 420
                "gpt-4.1" in lower -> 410
                "gpt-4o" in lower -> 400
                "gemini-3" in lower -> 390
                "deepseek" in lower -> 360
                "llama-3" in lower -> 350
                else -> 100
            }
        }
    }
}
