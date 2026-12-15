package com.example.ai.local

import android.net.Uri
import com.example.ai.DeviceCapabilities
import com.example.ai.LocalModelInstallState
import com.example.ai.LocalModelStatus
import com.example.ai.ModelCompatibilityReport
import com.example.settings.SettingsRepository
import kotlinx.coroutines.flow.StateFlow

class LocalModelManager(
    private val capabilityDetector: DeviceCapabilityDetector,
    private val compatibilityChecker: ModelCompatibilityChecker,
    private val runtime: LocalModelRuntime,
    private val downloadManager: ModelDownloadManager,
    private val statusRepository: ModelStatusRepository,
    private val settingsRepository: SettingsRepository
) {
    val modelStatus: StateFlow<LocalModelStatus> = statusRepository.status

    fun inspectDevice(): Pair<DeviceCapabilities, ModelCompatibilityReport> {
        val caps = capabilityDetector.detect()
        val report = compatibilityChecker.check(caps)
        return caps to report
    }

    suspend fun initialize() {
        statusRepository.refreshFromDiskAndSettings()
    }

    suspend fun importModelFromUri(uri: Uri): Result<LocalModelStatus> {
        statusRepository.updateStatus(
            statusRepository.status.value.copy(
                state = LocalModelInstallState.IMPORTING,
                progressPercent = 10,
                lastError = null
            )
        )
        val result = downloadManager.importFromUri(uri) { pct ->
            statusRepository.updateStatus(statusRepository.status.value.copy(progressPercent = pct))
        }
        return result.fold(
            onSuccess = { artifact ->
                settingsRepository.setLocalModelInfo(
                    path = artifact.absolutePath,
                    name = artifact.fileName,
                    verified = false,
                    sha256 = artifact.sha256
                )
                val next = LocalModelStatus(
                    state = LocalModelInstallState.INSTALLED_UNVERIFIED,
                    modelName = artifact.fileName,
                    filePath = artifact.absolutePath,
                    fileSizeBytes = artifact.sizeBytes,
                    sha256 = artifact.sha256,
                    lastInferenceVerified = false,
                    progressPercent = 100
                )
                statusRepository.updateStatus(next)
                Result.success(next)
            },
            onFailure = { error ->
                val errStatus = LocalModelStatus(
                    state = LocalModelInstallState.ERROR,
                    lastError = error.localizedMessage ?: "Failed to import model file."
                )
                statusRepository.updateStatus(errStatus)
                Result.failure(error)
            }
        )
    }

    suspend fun downloadModelFromUrl(url: String, fileName: String): Result<LocalModelStatus> {
        statusRepository.updateStatus(
            statusRepository.status.value.copy(
                state = LocalModelInstallState.DOWNLOADING,
                progressPercent = 0,
                lastError = null
            )
        )
        val result = downloadManager.downloadFromUserUrl(url, fileName) { pct ->
            statusRepository.updateStatus(statusRepository.status.value.copy(progressPercent = pct))
        }
        return result.fold(
            onSuccess = { artifact ->
                settingsRepository.setLocalModelInfo(
                    path = artifact.absolutePath,
                    name = artifact.fileName,
                    verified = false,
                    sha256 = artifact.sha256
                )
                val next = LocalModelStatus(
                    state = LocalModelInstallState.INSTALLED_UNVERIFIED,
                    modelName = artifact.fileName,
                    filePath = artifact.absolutePath,
                    fileSizeBytes = artifact.sizeBytes,
                    sha256 = artifact.sha256,
                    lastInferenceVerified = false,
                    progressPercent = 100
                )
                statusRepository.updateStatus(next)
                Result.success(next)
            },
            onFailure = { error ->
                val errStatus = LocalModelStatus(
                    state = LocalModelInstallState.ERROR,
                    lastError = error.localizedMessage ?: "Model download failed."
                )
                statusRepository.updateStatus(errStatus)
                Result.failure(error)
            }
        )
    }

    suspend fun runRealInferenceSelfTest(): Result<String> {
        val current = statusRepository.status.value
        val path = current.filePath
            ?: return Result.failure(IllegalStateException("No local model file is installed yet."))

        val verifyHash = runtime.verifyModelFile(path)
        if (verifyHash.isFailure) {
            val msg = verifyHash.exceptionOrNull()?.localizedMessage ?: "Model file integrity check failed."
            statusRepository.updateStatus(
                current.copy(state = LocalModelInstallState.ERROR, lastInferenceVerified = false, lastError = msg)
            )
            return Result.failure(IllegalStateException(msg))
        }

        return when (val exec = runtime.runInference(path, "Say ready in one word.", "en-US")) {
            is LocalRuntimeResult.Success -> {
                settingsRepository.setLocalModelInfo(
                    path = path,
                    name = current.modelName,
                    verified = true,
                    sha256 = verifyHash.getOrNull()
                )
                statusRepository.updateStatus(
                    current.copy(
                        state = LocalModelInstallState.VERIFIED_READY,
                        lastInferenceVerified = true,
                        lastInferenceLatencyMs = exec.latencyMs,
                        lastError = null
                    )
                )
                Result.success("Inference test succeeded in ${exec.latencyMs}ms: ${exec.text}")
            }
            is LocalRuntimeResult.Unavailable -> {
                settingsRepository.setLocalModelInfo(
                    path = path,
                    name = current.modelName,
                    verified = false,
                    sha256 = verifyHash.getOrNull()
                )
                statusRepository.updateStatus(
                    current.copy(
                        state = LocalModelInstallState.RUNTIME_UNAVAILABLE,
                        lastInferenceVerified = false,
                        lastError = exec.reason
                    )
                )
                Result.failure(IllegalStateException(exec.reason))
            }
        }
    }

    suspend fun removeLocalModel() {
        val path = statusRepository.status.value.filePath
        downloadManager.deleteInstalledModel(path)
        settingsRepository.setLocalModelInfo(null, null, false, null)
        statusRepository.updateStatus(LocalModelStatus(state = LocalModelInstallState.NOT_INSTALLED))
    }
}
