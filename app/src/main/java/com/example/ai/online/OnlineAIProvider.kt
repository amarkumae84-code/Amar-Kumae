package com.example.ai.online

import android.util.Log
import com.example.ai.AIProvider
import com.example.ai.AiEngineSource
import com.example.ai.AiGenerationResult
import com.example.ai.AiRequest
import com.example.ai.AiResponse
import com.example.network.ApiClient
import com.example.network.NetworkMonitor
import com.example.security.ApiCategory
import com.example.security.SecureCredentialStore
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class FirebaseGeminiProvider(
    private val networkMonitor: NetworkMonitor
) : AIProvider {

    override val providerId: String = "firebase_gemini"
    override val engineSource: AiEngineSource = AiEngineSource.FIREBASE_GEMINI

    private fun buildSystemInstruction(): Content = content {
        text(
            "You are JARVIS AI, an original, respectful, intelligent Android personal assistant. " +
                "When the user speaks or prefers Hindi (hi-IN), respond in warm, natural Hindi (Devanagari script) " +
                "that sounds pleasant and clear for text-to-speech. When the user writes in English, reply in clear English " +
                "or match the user's language seamlessly. Keep answers concise, accurate, and helpful. " +
                "Never pretend to execute system actions you cannot execute."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = buildSystemInstruction()
        )

    private val primaryModel: GenerativeModel by lazy {
        createModel(modelName = PRIMARY_MODEL, level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = FALLBACK_MODEL, level = ThinkingLevel.MINIMAL)
    }

    private fun createStructuredModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = Schema.obj(
                    properties = mapOf(
                        "reply" to Schema.string(description = "Helpful response in the user's language"),
                        "actionType" to Schema.enumeration(
                            values = listOf(
                                "NONE",
                                "OPEN_SETTINGS",
                                "OPEN_CAMERA",
                                "OPEN_BROWSER",
                                "OPEN_DIALER",
                                "OPEN_TASKS",
                                "OPEN_MEMORY",
                                "CHECK_WEATHER",
                                "CHECK_NEWS",
                                "CREATE_REMINDER",
                                "SHARE_TEXT"
                            ),
                            description = "Optional Android tool action to suggest"
                        ),
                        "actionTarget" to Schema.string(
                            description = "Optional target payload such as query, reminder text, or URL",
                            nullable = true
                        )
                    ),
                    optionalProperties = listOf("actionTarget")
                )
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = buildSystemInstruction()
        )

    private val primaryStructuredModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackStructuredModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    override suspend fun isReady(): Boolean = networkMonitor.refresh().isConnected

    override fun generateStream(request: AiRequest): Flow<AiGenerationResult> = flow {
        if (!networkMonitor.refresh().isConnected) {
            emit(
                AiGenerationResult.Failure(
                    message = "No internet connection for Online Gemini AI.",
                    engineAttempted = AiEngineSource.FIREBASE_GEMINI,
                    isOffline = true
                )
            )
            return@flow
        }

        val start = System.currentTimeMillis()
        var modelUsed = PRIMARY_MODEL
        val history = buildHistory(request)
        val promptWithMemory = buildUserPrompt(request)

        try {
            val fullText = runWithFallback(primaryModel, fallbackModel) { model, modelId ->
                modelUsed = modelId
                val accumulated = StringBuilder()
                val chat = model.startChat(history = history)
                chat.sendMessageStream(promptWithMemory).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(AiGenerationResult.Streaming(accumulated.toString(), AiEngineSource.FIREBASE_GEMINI))
                    }
                }
                accumulated.toString()
            }

            if (fullText.isBlank()) {
                emit(
                    AiGenerationResult.Failure(
                        message = "Gemini returned an empty response.",
                        engineAttempted = AiEngineSource.FIREBASE_GEMINI
                    )
                )
            } else {
                emit(
                    AiGenerationResult.Success(
                        AiResponse(
                            text = fullText.trim(),
                            engineUsed = AiEngineSource.FIREBASE_GEMINI,
                            modelName = modelUsed,
                            latencyMs = System.currentTimeMillis() - start
                        )
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI timed out after fallback attempt", e)
            emit(
                AiGenerationResult.Failure(
                    message = "Online AI request timed out. Please try again.",
                    engineAttempted = AiEngineSource.FIREBASE_GEMINI
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            emit(
                AiGenerationResult.Failure(
                    message = e.localizedMessage ?: "Firebase AI Logic request failed.",
                    engineAttempted = AiEngineSource.FIREBASE_GEMINI
                )
            )
        }
    }

    suspend fun planStructuredAssistantReply(request: AiRequest): Result<AiResponse> {
        if (!networkMonitor.refresh().isConnected) {
            return Result.failure(IllegalStateException("Internet unavailable for structured AI planning."))
        }
        val start = System.currentTimeMillis()
        var modelUsed = PRIMARY_MODEL
        return try {
            val jsonText = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model, id ->
                modelUsed = id
                val buffer = StringBuilder()
                model.generateContentStream(buildUserPrompt(request)).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val obj = JSONObject(jsonText)
            val reply = obj.optString("reply").trim()
            val actionType = obj.optString("actionType", "NONE").takeIf { it != "NONE" && it.isNotBlank() }
            val actionTarget = obj.optString("actionTarget").takeIf { it.isNotBlank() && it != "null" }
            Result.success(
                AiResponse(
                    text = reply,
                    engineUsed = AiEngineSource.FIREBASE_GEMINI,
                    modelName = modelUsed,
                    latencyMs = System.currentTimeMillis() - start,
                    suggestedActionType = actionType,
                    suggestedActionTarget = actionTarget
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Structured planning failed", e)
            Result.failure(e)
        }
    }

    suspend fun testConnection(): Result<String> {
        if (!networkMonitor.refresh().isConnected) {
            return Result.failure(IllegalStateException("No internet connection."))
        }
        return try {
            val start = System.currentTimeMillis()
            val reply = runWithFallback(primaryModel, fallbackModel) { model, modelId ->
                val resp = model.generateContent("Respond with OK.")
                "$modelId: ${resp.text.orEmpty().trim()}"
            }
            Result.success("Connected (${System.currentTimeMillis() - start}ms) — $reply")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI connection test failed", e)
            Result.failure(e)
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun buildHistory(request: AiRequest): List<Content> {
        return request.conversationHistory.takeLast(8).map { turn ->
            val role = if (turn.role.equals("user", ignoreCase = true)) "user" else "model"
            content(role) { text(turn.text) }
        }
    }

    private fun buildUserPrompt(request: AiRequest): String {
        val sb = StringBuilder()
        sb.append("[Preferred language: ${request.languageTag}]\n")
        if (request.memoryContext.isNotBlank()) {
            sb.append("User-approved saved context:\n${request.memoryContext}\n\n")
        }
        sb.append(request.prompt)
        return sb.toString()
    }

    companion object {
        private const val TAG = "FirebaseGeminiProvider"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}

class CustomOnlineAIProvider(
    private val credentialStore: SecureCredentialStore,
    private val networkMonitor: NetworkMonitor,
    private val client: OkHttpClient = ApiClient.createOkHttpClient()
) : AIProvider {

    override val providerId: String = "custom_online_api"
    override val engineSource: AiEngineSource = AiEngineSource.CUSTOM_ONLINE_API

    override suspend fun isReady(): Boolean {
        val cfg = credentialStore.getConfig(ApiCategory.AI)
        val key = credentialStore.getDecryptedApiKey(ApiCategory.AI)
        return networkMonitor.refresh().isConnected && cfg.endpoint.isNotBlank() && !key.isNullOrBlank()
    }

    override fun generateStream(request: AiRequest): Flow<AiGenerationResult> = flow {
        val cfg = credentialStore.getConfig(ApiCategory.AI)
        val apiKey = credentialStore.getDecryptedApiKey(ApiCategory.AI)
        if (cfg.endpoint.isBlank() || apiKey.isNullOrBlank()) {
            emit(
                AiGenerationResult.Failure(
                    message = "Custom AI provider is not configured.",
                    engineAttempted = AiEngineSource.CUSTOM_ONLINE_API
                )
            )
            return@flow
        }
        if (!networkMonitor.refresh().isConnected) {
            emit(
                AiGenerationResult.Failure(
                    message = "No internet connection for custom AI provider.",
                    engineAttempted = AiEngineSource.CUSTOM_ONLINE_API,
                    isOffline = true
                )
            )
            return@flow
        }

        val start = System.currentTimeMillis()
        val result = withContext(Dispatchers.IO) {
            executeChatRequest(cfg.endpoint, apiKey, cfg.modelIdentifier.ifBlank { "gpt-4o-mini" }, request)
        }
        result.fold(
            onSuccess = { text ->
                credentialStore.updateConnectionResult(ApiCategory.AI, true, null)
                emit(
                    AiGenerationResult.Success(
                        AiResponse(
                            text = text,
                            engineUsed = AiEngineSource.CUSTOM_ONLINE_API,
                            modelName = cfg.modelIdentifier.ifBlank { cfg.providerName },
                            latencyMs = System.currentTimeMillis() - start
                        )
                    )
                )
            },
            onFailure = { error ->
                val msg = error.localizedMessage ?: "Custom AI API failed."
                credentialStore.updateConnectionResult(ApiCategory.AI, false, msg)
                emit(
                    AiGenerationResult.Failure(
                        message = msg,
                        engineAttempted = AiEngineSource.CUSTOM_ONLINE_API
                    )
                )
            }
        )
    }

    suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        val cfg = credentialStore.getConfig(ApiCategory.AI)
        val apiKey = credentialStore.getDecryptedApiKey(ApiCategory.AI)
        if (cfg.endpoint.isBlank() || apiKey.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Endpoint and API key are required."))
        }
        val start = System.currentTimeMillis()
        val res = executeChatRequest(
            endpoint = cfg.endpoint,
            apiKey = apiKey,
            model = cfg.modelIdentifier.ifBlank { "gpt-4o-mini" },
            request = AiRequest(prompt = "Reply with OK.", languageTag = "en-US")
        )
        res.fold(
            onSuccess = { text ->
                credentialStore.updateConnectionResult(ApiCategory.AI, true, null)
                Result.success("Connected (${System.currentTimeMillis() - start}ms): ${text.take(60)}")
            },
            onFailure = { err ->
                val msg = err.localizedMessage ?: "Connection test failed"
                credentialStore.updateConnectionResult(ApiCategory.AI, false, msg)
                Result.failure(err)
            }
        )
    }

    private fun executeChatRequest(
        endpoint: String,
        apiKey: String,
        model: String,
        request: AiRequest
    ): Result<String> {
        val messages = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put(
                        "content",
                        "You are JARVIS AI assistant. Preferred language: ${request.languageTag}. " +
                            if (request.memoryContext.isNotBlank()) "Context:\n${request.memoryContext}" else ""
                    )
                }
            )
            request.conversationHistory.takeLast(6).forEach { turn ->
                put(
                    JSONObject().apply {
                        put("role", if (turn.role == "user") "user" else "assistant")
                        put("content", turn.text)
                    }
                )
            }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", request.prompt)
                }
            )
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.6)
        }.toString()

        val httpRequest = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        return try {
            client.newCall(httpRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val err = parseApiError(body, "HTTP ${response.code}: ${response.message}")
                    return Result.failure(IllegalStateException(err))
                }
                val json = JSONObject(body)
                val choices = json.optJSONArray("choices")
                val firstMsg = choices?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                val fallbackOutput = json.optString("output_text").takeIf { it.isNotBlank() }
                    ?: json.optString("reply").takeIf { it.isNotBlank() }
                val finalContent = firstMsg?.takeIf { it.isNotBlank() } ?: fallbackOutput
                    ?: return Result.failure(IllegalStateException("Unexpected AI API response format."))
                Result.success(finalContent.trim())
            }
        } catch (e: IOException) {
            Result.failure(IllegalStateException("Network error: ${e.localizedMessage ?: "Timeout"}", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseApiError(body: String, fallback: String): String {
        return try {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }
}
