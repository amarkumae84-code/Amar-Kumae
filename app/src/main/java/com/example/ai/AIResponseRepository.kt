package com.example.ai

import com.example.memory.MemoryManager
import com.example.memory.MemoryRepository
import com.example.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class AIResponseRepository(
    private val router: AIProviderRouter,
    private val memoryManager: MemoryManager,
    private val memoryRepository: MemoryRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend fun askAssistantStream(
        conversationId: String,
        userPrompt: String
    ): Flow<AiGenerationResult> {
        val settings = settingsRepository.settingsFlow.first()
        val memorySummary = memoryManager.buildContextPromptSummary()
        val priorMessages = memoryRepository.getMessages(conversationId)
            .takeLast(10)
            .map { msg ->
                ChatTurn(
                    role = if (msg.role == "USER") "user" else "model",
                    text = msg.content
                )
            }

        val request = AiRequest(
            prompt = userPrompt,
            languageTag = settings.preferredLanguage,
            memoryContext = memorySummary,
            conversationHistory = priorMessages
        )
        return router.routeStream(request)
    }
}
