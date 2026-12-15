package com.example.ai.local

import com.example.ai.LocalModelInstallState
import com.example.ai.LocalModelStatus
import com.example.settings.SettingsRepository
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

class ModelStatusRepository(
    private val settingsRepository: SettingsRepository
) {
    private val _status = MutableStateFlow(LocalModelStatus())
    val status: StateFlow<LocalModelStatus> = _status.asStateFlow()

    suspend fun refreshFromDiskAndSettings() {
        val settings = settingsRepository.settingsFlow.first()
        val path = settings.localModelPath
        if (path.isNullOrBlank()) {
            _status.value = LocalModelStatus(state = LocalModelInstallState.NOT_INSTALLED)
            return
        }
        val file = File(path)
        if (!file.exists()) {
            settingsRepository.setLocalModelInfo(null, null, false, null)
            _status.value = LocalModelStatus(
                state = LocalModelInstallState.NOT_INSTALLED,
                lastError = "Previously configured model file is no longer on disk."
            )
            return
        }
        _status.value = _status.value.copy(
            state = if (settings.localModelVerified) {
                LocalModelInstallState.VERIFIED_READY
            } else {
                LocalModelInstallState.INSTALLED_UNVERIFIED
            },
            modelName = settings.localModelName ?: file.name,
            filePath = path,
            fileSizeBytes = file.length(),
            sha256 = settings.localModelSha256,
            lastInferenceVerified = settings.localModelVerified
        )
    }

    fun updateStatus(newStatus: LocalModelStatus) {
        _status.value = newStatus
    }
}
