package com.example.ai.local

import com.example.ai.AIProvider
import com.example.ai.AiEngineSource
import com.example.ai.AiGenerationResult
import com.example.ai.AiRequest
import com.example.ai.AiResponse
import com.example.ai.LocalModelInstallState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class LocalInferenceEngine(
    private val modelManager: LocalModelManager,
    private val runtime: LocalModelRuntime
) : AIProvider {

    override val providerId: String = "local_balanced_engine"
    override val engineSource: AiEngineSource = AiEngineSource.LOCAL_MODEL

    override suspend fun isReady(): Boolean {
        val status = modelManager.modelStatus.value
        return status.state == LocalModelInstallState.VERIFIED_READY &&
            !status.filePath.isNullOrBlank() &&
            runtime.isRuntimeSupported()
    }

    override fun generateStream(request: AiRequest): Flow<AiGenerationResult> = flow {
        val status = modelManager.modelStatus.value
        val path = status.filePath
        if (path.isNullOrBlank() || status.state != LocalModelInstallState.VERIFIED_READY) {
            emit(
                AiGenerationResult.Failure(
                    message = when (status.state) {
                        LocalModelInstallState.NOT_INSTALLED ->
                            "No Balanced Local AI model is installed. Import or download a compatible model in AI Model Center."
                        LocalModelInstallState.RUNTIME_UNAVAILABLE ->
                            status.lastError ?: "Local LLM native inference runtime is unavailable on this build."
                        else ->
                            status.lastError ?: "Local model is not yet verified with a passing inference test."
                    },
                    engineAttempted = AiEngineSource.LOCAL_MODEL
                )
            )
            return@flow
        }

        val fullPrompt = buildPrompt(request)
        when (val res = runtime.runInference(path, fullPrompt, request.languageTag)) {
            is LocalRuntimeResult.Success -> {
                emit(
                    AiGenerationResult.Success(
                        AiResponse(
                            text = res.text,
                            engineUsed = AiEngineSource.LOCAL_MODEL,
                            modelName = status.modelName ?: "Balanced Local Model",
                            latencyMs = res.latencyMs
                        )
                    )
                )
            }
            is LocalRuntimeResult.Unavailable -> {
                emit(
                    AiGenerationResult.Failure(
                        message = res.reason,
                        engineAttempted = AiEngineSource.LOCAL_MODEL
                    )
                )
            }
        }
    }

    private fun buildPrompt(request: AiRequest): String {
        val sb = StringBuilder()
        val langHint = if (request.languageTag.startsWith("hi")) {
            "Respond naturally in Hindi (Devanagari) unless user asks in English."
        } else {
            "Respond concisely in clear language."
        }
        sb.append("You are JARVIS AI, an original helpful Android assistant. ").append(langHint).append("\n")
        if (request.memoryContext.isNotBlank()) {
            sb.append("Saved user memories:\n").append(request.memoryContext).append("\n")
        }
        request.conversationHistory.takeLast(6).forEach { turn ->
            sb.append(turn.role).append(": ").append(turn.text).append("\n")
        }
        sb.append("user: ").append(request.prompt)
        return sb.toString()
    }
}
