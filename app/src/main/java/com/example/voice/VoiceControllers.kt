package com.example.voice

import kotlinx.coroutines.flow.StateFlow

class VoiceInputManager(
    private val speechRecognitionManager: SpeechRecognitionManager,
    private val permissionManager: VoicePermissionManager
) {
    val recognitionState: StateFlow<SpeechRecognitionState> = speechRecognitionManager.state

    fun hasMicPermission(): Boolean = permissionManager.hasMicrophonePermission()

    fun startVoiceCapture(
        languageTag: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!permissionManager.hasMicrophonePermission()) {
            onError("Microphone permission is required for Hindi voice input.")
            return
        }
        speechRecognitionManager.startListening(
            languageTag = languageTag,
            onFinalResult = onResult,
            onError = onError
        )
    }

    fun stopVoiceCapture() = speechRecognitionManager.stopListening()
    fun cancelVoiceCapture() = speechRecognitionManager.cancelListening()
}

class VoicePlaybackController(
    private val ttsManager: TextToSpeechManager
) {
    val ttsState: StateFlow<TtsStatusState> = ttsManager.state

    fun speakResponse(text: String) = ttsManager.speak(text)
    fun stopSpeaking() = ttsManager.stop()
    fun replayLastResponse() = ttsManager.replayLast()

    fun updateSettings(languageTag: String, voiceName: String?, speed: Float, volume: Float) {
        ttsManager.applyLanguageAndVoice(languageTag, voiceName, speed, volume)
    }
}
