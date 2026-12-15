package com.example.voice

import android.speech.tts.Voice
import com.example.settings.SettingsRepository
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class VoiceOptionInfo(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isNetworkConnectionRequired: Boolean,
    val isLikelyFemaleHindi: Boolean
)

data class VoiceSettingsState(
    val languageTag: String = "hi-IN",
    val selectedVoiceName: String? = null,
    val speechSpeed: Float = 1.0f,
    val speechVolume: Float = 1.0f
)

class VoiceSettingsRepository(private val settingsRepository: SettingsRepository) {
    val voiceSettingsFlow: Flow<VoiceSettingsState> = settingsRepository.settingsFlow.map { s ->
        VoiceSettingsState(
            languageTag = s.preferredLanguage,
            selectedVoiceName = s.selectedVoiceName,
            speechSpeed = s.speechSpeed,
            speechVolume = s.speechVolume
        )
    }

    suspend fun setLanguageTag(tag: String) = settingsRepository.setPreferredLanguage(tag)
    suspend fun setSelectedVoiceName(name: String?) = settingsRepository.setSelectedVoiceName(name)
    suspend fun setSpeechSpeed(speed: Float) = settingsRepository.setSpeechSpeed(speed)
    suspend fun setSpeechVolume(volume: Float) = settingsRepository.setSpeechVolume(volume)

    companion object {
        fun classifyVoice(voice: Voice): VoiceOptionInfo {
            val lowerName = voice.name.lowercase(Locale.ROOT)
            val isHindi = voice.locale.language.equals("hi", ignoreCase = true)
            val femaleHint = lowerName.contains("female") ||
                lowerName.contains("-hie-") ||
                lowerName.contains("-hia-") ||
                lowerName.contains("-hid-") ||
                lowerName.contains("-f-") ||
                lowerName.endsWith("-f")
            val langLabel = voice.locale.displayName.ifBlank { voice.locale.toLanguageTag() }
            val qualityTag = if (voice.isNetworkConnectionRequired) "Online" else "Offline"
            val tagSuffix = if (isHindi && femaleHint) " • Sweet Hindi Female Match" else ""
            return VoiceOptionInfo(
                name = voice.name,
                displayLabel = "$langLabel (${voice.name.takeLast(14)}, $qualityTag)$tagSuffix",
                localeTag = voice.locale.toLanguageTag(),
                isNetworkConnectionRequired = voice.isNetworkConnectionRequired,
                isLikelyFemaleHindi = isHindi && femaleHint
            )
        }
    }
}
