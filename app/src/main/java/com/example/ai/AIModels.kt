package com.example.ai

enum class LocalModelProfile(
    val displayName: String,
    val minTotalRamMb: Long,
    val minAvailableRamMb: Long,
    val minFreeStorageMb: Long,
    val minSdkInt: Int
) {
    BALANCED(
        displayName = "Balanced Local Profile",
        minTotalRamMb = 3500L,
        minAvailableRamMb = 1200L,
        minFreeStorageMb = 1500L,
        minSdkInt = 26
    )
}

enum class SupportedRuntimeType(val label: String) {
    MEDIAPIPE_GENAI("MediaPipe LLM Inference"),
    TFLITE("TensorFlow Lite"),
    ONNX_RUNTIME("ONNX Runtime"),
    NONE("No native LLM runtime bundled")
}

data class DeviceCapabilities(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val freeStorageMb: Long,
    val cpuAbis: List<String>,
    val cpuCores: Int,
    val androidSdkInt: Int,
    val androidRelease: String,
    val isLowRamDevice: Boolean,
    val detectedRuntimes: List<SupportedRuntimeType>
)

data class ModelCompatibilityReport(
    val profile: LocalModelProfile,
    val isCompatible: Boolean,
    val ramEligible: Boolean,
    val storageEligible: Boolean,
    val abiEligible: Boolean,
    val sdkEligible: Boolean,
    val runtimeAvailable: Boolean,
    val summary: String,
    val blockers: List<String>
)

enum class LocalModelInstallState {
    NOT_INSTALLED,
    DOWNLOADING,
    IMPORTING,
    INSTALLED_UNVERIFIED,
    VERIFIED_READY,
    RUNTIME_UNAVAILABLE,
    ERROR
}

data class LocalModelStatus(
    val state: LocalModelInstallState = LocalModelInstallState.NOT_INSTALLED,
    val modelName: String? = null,
    val filePath: String? = null,
    val fileSizeBytes: Long = 0L,
    val sha256: String? = null,
    val lastInferenceVerified: Boolean = false,
    val lastInferenceLatencyMs: Long? = null,
    val lastError: String? = null,
    val progressPercent: Int = 0
)

enum class AiEngineSource(val label: String) {
    LOCAL_MODEL("Local Balanced Model"),
    FIREBASE_GEMINI("Firebase AI Logic (Gemini)"),
    CUSTOM_ONLINE_API("Custom Online AI API"),
    OFFLINE_COMMAND_ENGINE("Offline Device Command Engine"),
    UNAVAILABLE("Unavailable")
}

data class ChatTurn(
    val role: String, // "user" or "model"
    val text: String
)

data class AiRequest(
    val prompt: String,
    val languageTag: String = "hi-IN",
    val memoryContext: String = "",
    val conversationHistory: List<ChatTurn> = emptyList()
)

data class AiResponse(
    val text: String,
    val engineUsed: AiEngineSource,
    val modelName: String,
    val latencyMs: Long,
    val fallbackNote: String? = null,
    val suggestedActionType: String? = null,
    val suggestedActionTarget: String? = null
)

sealed interface AiGenerationResult {
    data class Streaming(val partialText: String, val engine: AiEngineSource) : AiGenerationResult
    data class Success(val response: AiResponse) : AiGenerationResult
    data class Failure(
        val message: String,
        val engineAttempted: AiEngineSource,
        val isOffline: Boolean = false
    ) : AiGenerationResult
}
