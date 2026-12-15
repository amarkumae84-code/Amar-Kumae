package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpeechRecognitionState(
    val isAvailable: Boolean = false,
    val isOnDeviceAvailable: Boolean = false,
    val isListening: Boolean = false,
    val partialText: String = "",
    val finalText: String = "",
    val rmsDb: Float = 0f,
    val errorMessage: String? = null,
    val availabilityDetails: String = ""
)

class SpeechRecognitionManager(private val context: Context) {
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(checkAvailability())
    val state: StateFlow<SpeechRecognitionState> = _state.asStateFlow()

    fun refreshAvailability(): SpeechRecognitionState {
        val current = checkAvailability().copy(
            isListening = _state.value.isListening,
            partialText = _state.value.partialText,
            finalText = _state.value.finalText
        )
        _state.value = current
        return current
    }

    private fun checkAvailability(): SpeechRecognitionState {
        val available = SpeechRecognizer.isRecognitionAvailable(appContext)
        val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
        val details = when {
            !available -> "Speech recognition service is not installed on this device."
            onDevice -> "Speech recognition ready (on-device recognition supported)."
            else -> "Speech recognition ready (requires Google/system speech service & network for offline-unavailable languages)."
        }
        return SpeechRecognitionState(
            isAvailable = available,
            isOnDeviceAvailable = onDevice,
            availabilityDetails = details
        )
    }

    fun startListening(
        languageTag: String = "hi-IN",
        onFinalResult: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val availability = checkAvailability()
        if (!availability.isAvailable) {
            val msg = "Speech recognition is unavailable on this device."
            _state.value = availability.copy(isListening = false, errorMessage = msg)
            onError(msg)
            return
        }

        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = _state.value.copy(
                        isListening = true,
                        partialText = "",
                        errorMessage = null
                    )
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    _state.value = _state.value.copy(rmsDb = rmsdB.coerceAtLeast(0f))
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(isListening = false)
                }

                override fun onError(error: Int) {
                    val message = mapSpeechError(error)
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        errorMessage = message
                    )
                    onError(message)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty().trim()
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        finalText = text,
                        partialText = text,
                        errorMessage = if (text.isBlank()) "No speech detected." else null
                    )
                    if (text.isNotBlank()) {
                        onFinalResult(text)
                    } else {
                        onError("No speech detected.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _state.value = _state.value.copy(partialText = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            _state.value = availability.copy(isListening = true, partialText = "", errorMessage = null)
            recognizer.startListening(intent)
        } catch (e: Exception) {
            val msg = "Failed to start speech recognizer: ${e.localizedMessage ?: "Unknown error"}"
            _state.value = availability.copy(isListening = false, errorMessage = msg)
            onError(msg)
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
    }

    fun cancelListening() {
        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
    }

    fun destroy() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun mapSpeechError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
        SpeechRecognizer.ERROR_CLIENT -> "Speech client error."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
        SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network timeout."
        SpeechRecognizer.ERROR_NO_MATCH -> "Could not understand speech. Please try again."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Please wait a moment."
        SpeechRecognizer.ERROR_SERVER -> "Speech server error."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input heard."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "Selected language (hi-IN) is not supported by the active recognizer."
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Offline Hindi speech pack is unavailable on this device."
        else -> "Speech recognition error (code $code)."
    }
}
