package com.example.diagnostics

import com.example.ai.DeviceCapabilities
import com.example.ai.LocalModelStatus
import com.example.ai.ModelCompatibilityReport
import com.example.ai.local.LocalModelManager
import com.example.android.PermissionManager
import com.example.android.PermissionSnapshot
import com.example.memory.CloudMemoryRepository
import com.example.network.NetworkMonitor
import com.example.network.NetworkStatus
import com.example.security.ApiCategory
import com.example.security.ApiProviderConfig
import com.example.security.SecureCredentialStore
import com.example.voice.SpeechRecognitionManager
import com.example.voice.SpeechRecognitionState
import com.example.voice.TextToSpeechManager
import com.example.voice.TtsStatusState
import com.example.worker.BackgroundWorkSummary

data class SystemDiagnosticsReport(
    val capabilities: DeviceCapabilities,
    val compatibilityReport: ModelCompatibilityReport,
    val localModelStatus: LocalModelStatus,
    val networkStatus: NetworkStatus,
    val permissions: PermissionSnapshot,
    val speechRecognition: SpeechRecognitionState,
    val ttsStatus: TtsStatusState,
    val apiConfigs: Map<ApiCategory, ApiProviderConfig>,
    val googleSignedIn: Boolean,
    val firebaseUidMasked: String?,
    val workSummary: BackgroundWorkSummary
)

class DiagnosticsCollector(
    private val localModelManager: LocalModelManager,
    private val networkMonitor: NetworkMonitor,
    private val permissionManager: PermissionManager,
    private val speechRecognitionManager: SpeechRecognitionManager,
    private val ttsManager: TextToSpeechManager,
    private val credentialStore: SecureCredentialStore,
    private val cloudMemoryRepository: CloudMemoryRepository
) {
    fun collect(workSummary: BackgroundWorkSummary): SystemDiagnosticsReport {
        val (caps, compat) = localModelManager.inspectDevice()
        val uid = cloudMemoryRepository.currentUserIdOrNull()
        val maskedUid = uid?.let { if (it.length > 8) "${it.take(4)}...${it.takeLast(4)}" else "****" }
        return SystemDiagnosticsReport(
            capabilities = caps,
            compatibilityReport = compat,
            localModelStatus = localModelManager.modelStatus.value,
            networkStatus = networkMonitor.refresh(),
            permissions = permissionManager.getSnapshot(),
            speechRecognition = speechRecognitionManager.refreshAvailability(),
            ttsStatus = ttsManager.state.value,
            apiConfigs = credentialStore.getAllConfigs(),
            googleSignedIn = uid != null,
            firebaseUidMasked = maskedUid,
            workSummary = workSummary
        )
    }
}
