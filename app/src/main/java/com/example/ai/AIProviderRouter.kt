package com.example.ai

import com.example.ai.local.LocalInferenceEngine
import com.example.ai.online.CustomOnlineAIProvider
import com.example.ai.online.FirebaseGeminiProvider
import com.example.network.NetworkMonitor
import com.example.settings.AiOperatingMode
import com.example.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

class AIProviderRouter(
    private val localInferenceEngine: LocalInferenceEngine,
    private val firebaseGeminiProvider: FirebaseGeminiProvider,
    private val customOnlineAIProvider: CustomOnlineAIProvider,
    private val settingsRepository: SettingsRepository,
    private val networkMonitor: NetworkMonitor
) {
    fun routeStream(request: AiRequest): Flow<AiGenerationResult> = flow {
        val settings = settingsRepository.settingsFlow.first()
        if (!settings.assistantPoweredOn) {
            emit(
                AiGenerationResult.Failure(
                    message = "JARVIS AI is currently powered OFF. Turn Power ON from Home to run AI.",
                    engineAttempted = AiEngineSource.UNAVAILABLE
                )
            )
            return@flow
        }

        val isOnline = networkMonitor.refresh().isConnected

        when (settings.aiOperatingMode) {
            AiOperatingMode.OFFLINE_LIMITED -> {
                emit(
                    AiGenerationResult.Failure(
                        message = "Offline Limited Mode is active. Basic device commands, tasks, and local memories remain available without generative AI.",
                        engineAttempted = AiEngineSource.OFFLINE_COMMAND_ENGINE,
                        isOffline = !isOnline
                    )
                )
            }

            AiOperatingMode.LOCAL_ONLY -> {
                if (localInferenceEngine.isReady()) {
                    emitAll(localInferenceEngine.generateStream(request))
                } else {
                    emit(
                        AiGenerationResult.Failure(
                            message = "Local Mode is selected, but no verified Balanced Local Model runtime is ready. Check AI Model Center.",
                            engineAttempted = AiEngineSource.LOCAL_MODEL
                        )
                    )
                }
            }

            AiOperatingMode.ONLINE_ONLY -> {
                if (!isOnline) {
                    emit(
                        AiGenerationResult.Failure(
                            message = "Online Mode requires an internet connection.",
                            engineAttempted = AiEngineSource.FIREBASE_GEMINI,
                            isOffline = true
                        )
                    )
                    return@flow
                }
                val onlineProvider = chooseOnlineProvider()
                emitAll(onlineProvider.generateStream(request))
            }

            AiOperatingMode.AUTOMATIC -> {
                // Local-first strategy: try local engine if installed & verified
                if (localInferenceEngine.isReady()) {
                    var localSucceeded = false
                    localInferenceEngine.generateStream(request).collect { result ->
                        when (result) {
                            is AiGenerationResult.Streaming -> emit(result)
                            is AiGenerationResult.Success -> {
                                localSucceeded = true
                                emit(result)
                            }
                            is AiGenerationResult.Failure -> {
                                // Fall through to online fallback if available
                            }
                        }
                    }
                    if (localSucceeded) return@flow
                }

                // Online fallback when internet and online provider are ready
                if (isOnline) {
                    val onlineProvider = chooseOnlineProvider()
                    emitAll(onlineProvider.generateStream(request))
                } else {
                    emit(
                        AiGenerationResult.Failure(
                            message = "Internet is unavailable and no verified local LLM is installed. Basic offline commands (time, date, device shortcuts, tasks, local memory) still work.",
                            engineAttempted = AiEngineSource.UNAVAILABLE,
                            isOffline = true
                        )
                    )
                }
            }
        }
    }

    private suspend fun chooseOnlineProvider(): AIProvider {
        return if (customOnlineAIProvider.isReady()) {
            customOnlineAIProvider
        } else {
            firebaseGeminiProvider
        }
    }
}
