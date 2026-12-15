package com.example.ai

import kotlinx.coroutines.flow.Flow

interface AIProvider {
    val providerId: String
    val engineSource: AiEngineSource
    suspend fun isReady(): Boolean
    fun generateStream(request: AiRequest): Flow<AiGenerationResult>
}
