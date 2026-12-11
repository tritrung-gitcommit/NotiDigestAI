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

        // Một số model Ollama / LM Studio cục bộ không hỗ trợ response_format: json_object → thử lại không kèm cờ này
        val firstError = firstAttempt.exceptionOrNull()
        if (expectJson && firstError is HttpStatusException && firstError.code == 400) {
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
            val builder = Request.Builder()
                .url("$baseUrl/models")
                .get()
            if (apiKey.isNotEmpty()) {
                builder.addHeader("Authorization", "Bearer $apiKey")
            }

            val response = try {
                httpClient.newCall(builder.build()).execute()
            } catch (e: IOException) {
                throw LlmException(
                    "Không kết nối được tới ${config.providerType.displayName} (${config.effectiveBaseUrl()}) để tải danh sách Model.",
                    e
                )
            }

            response.use { res ->
                val rawBody = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw LlmException(formatApiError(res.code, rawBody))
                }
                val models = parseAvailableModelsJson(rawBody)
                if (models.isEmpty()) {
                    throw LlmException("Không tìm thấy model văn bản nào từ ${config.providerType.displayName}.")
                }
                models
            }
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
            401, 403 -> "API Key của ${config.providerType.displayName} không hợp lệ ($code)."
            404 -> "Không tìm thấy endpoint hoặc model '${config.effectiveModel()}' (404)."
            429 -> "Đã vượt giới hạn gọi hoặc hết quota của ${config.providerType.displayName} (429)."
            else -> "Lỗi ${config.providerType.displayName} (HTTP $code): ${serverMsg ?: rawBody.take(180)}"
        }
    }

    private class HttpStatusException(val code: Int, message: String) : Exception(message)

    companion object {
        private val parserJson = Json { ignoreUnknownKeys = true }
        private val excludedSubstrings = listOf(
            "whisper", "tts", "embedding", "dall-e", "moderation", "audio",
            "realtime", "transcribe", "guard", "safeguard", "sora", "omni-moderation", "image"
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
                }.distinct().sorted()
            }.getOrDefault(emptyList())
        }
    }
}
