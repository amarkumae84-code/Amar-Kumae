package com.example.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TtsStatusState(
    val initialized: Boolean = false,
    val isSpeaking: Boolean = false,
    val hindiAvailable: Boolean = false,
    val offlineHindiAvailable: Boolean = false,
    val femaleHindiVoiceAvailable: Boolean = false,
    val activeVoiceName: String? = null,
    val availableVoices: List<VoiceOptionInfo> = emptyList(),
    val lastSpokenText: String = "",
    val speechPulse: Float = 0f,
    val statusMessage: String = "Initializing speech engine..."
)

class TextToSpeechManager(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var currentSpeed: Float = 1.0f
    private var currentVolume: Float = 1.0f
    private var preferredLanguageTag: String = "hi-IN"
    private var preferredVoiceName: String? = null

    private val _state = MutableStateFlow(TtsStatusState())
    val state: StateFlow<TtsStatusState> = _state.asStateFlow()

    init {
        initializeEngine()
    }

    private fun initializeEngine() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    setupListeners()
                    refreshCapabilities()
                } else {
                    _state.value = _state.value.copy(
                        initialized = false,
                        statusMessage = "Android TextToSpeech engine failed to initialize (status=$status)."
                    )
                }
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                initialized = false,
                statusMessage = "TTS unavailable: ${e.localizedMessage ?: "Init failed"}"
            )
        }
    }

    private fun setupListeners() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _state.value = _state.value.copy(isSpeaking = true, speechPulse = 0.7f)
            }

            override fun onDone(utteranceId: String?) {
                _state.value = _state.value.copy(isSpeaking = false, speechPulse = 0f)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _state.value = _state.value.copy(isSpeaking = false, speechPulse = 0f)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _state.value = _state.value.copy(
                    isSpeaking = false,
                    speechPulse = 0f,
                    statusMessage = "TTS playback error (code $errorCode)."
                )
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                val pulse = 0.45f + ((start + end) % 5) * 0.12f
                _state.value = _state.value.copy(isSpeaking = true, speechPulse = pulse.coerceIn(0.3f, 1f))
            }
        })
    }

    fun refreshCapabilities() {
        val engine = tts ?: return
        val hindiLocale = Locale.forLanguageTag("hi-IN")
        val langResult = try {
            engine.isLanguageAvailable(hindiLocale)
        } catch (_: Exception) {
            TextToSpeech.LANG_NOT_SUPPORTED
        }
        val hindiSupported = langResult >= TextToSpeech.LANG_AVAILABLE

        val voicesRaw: Set<Voice> = try {
            engine.voices.orEmpty()
        } catch (_: Exception) {
            emptySet()
        }

        val classified = voicesRaw
            .filter {
                it.locale.language.equals("hi", ignoreCase = true) ||
                    it.locale.language.equals("en", ignoreCase = true)
            }
            .map { VoiceSettingsRepository.classifyVoice(it) }
            .sortedWith(
                compareByDescending<VoiceOptionInfo> { it.isLikelyFemaleHindi }
                    .thenByDescending { it.localeTag.startsWith("hi") }
                    .thenBy { it.isNetworkConnectionRequired }
            )

        val femaleHindi = classified.firstOrNull { it.isLikelyFemaleHindi }
        val offlineHindi = classified.any { it.localeTag.startsWith("hi") && !it.isNetworkConnectionRequired }

        applyLanguageAndVoice(preferredLanguageTag, preferredVoiceName, currentSpeed, currentVolume)

        val activeVoice = try {
            engine.voice?.name
        } catch (_: Exception) {
            null
        }

        val statusMsg = when {
            !hindiSupported -> "Hindi (hi-IN) TTS voice data is not installed on this device."
            femaleHindi != null -> "Hindi TTS ready with female Hindi voice option (${femaleHindi.name})."
            offlineHindi -> "Hindi TTS ready (offline voice available; specific female metadata not exposed by engine)."
            else -> "Hindi TTS available via system speech engine."
        }

        _state.value = _state.value.copy(
            initialized = true,
            hindiAvailable = hindiSupported,
            offlineHindiAvailable = offlineHindi,
            femaleHindiVoiceAvailable = femaleHindi != null,
            activeVoiceName = activeVoice,
            availableVoices = classified,
            statusMessage = statusMsg
        )
    }

    fun applyLanguageAndVoice(
        languageTag: String,
        voiceName: String?,
        speed: Float,
        volume: Float
    ) {
        preferredLanguageTag = languageTag
        preferredVoiceName = voiceName
        currentSpeed = speed.coerceIn(0.6f, 1.6f)
        currentVolume = volume.coerceIn(0.0f, 1.0f)

        val engine = tts ?: return
        try {
            val targetLocale = Locale.forLanguageTag(languageTag)
            engine.language = targetLocale
            engine.setSpeechRate(currentSpeed)
            engine.setPitch(if (languageTag.startsWith("hi")) 1.06f else 1.0f)

            val allVoices = engine.voices.orEmpty()
            val selected = if (!voiceName.isNullOrBlank()) {
                allVoices.firstOrNull { it.name == voiceName }
            } else {
                // Prefer sweet female Hindi voice when available
                allVoices.firstOrNull {
                    val info = VoiceSettingsRepository.classifyVoice(it)
                    info.isLikelyFemaleHindi && !it.isNetworkConnectionRequired
                } ?: allVoices.firstOrNull {
                    VoiceSettingsRepository.classifyVoice(it).isLikelyFemaleHindi
                } ?: allVoices.firstOrNull {
                    it.locale.language.equals(targetLocale.language, ignoreCase = true)
                }
            }
            if (selected != null) {
                engine.voice = selected
                _state.value = _state.value.copy(activeVoiceName = selected.name)
            }
        } catch (_: Exception) {
        }
    }

    fun speak(text: String) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) return
        val engine = tts ?: return
        if (!_state.value.initialized) return

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume)
        }
        val utteranceId = UUID.randomUUID().toString()
        _state.value = _state.value.copy(lastSpokenText = cleaned, isSpeaking = true, speechPulse = 0.6f)
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun replayLast() {
        val last = _state.value.lastSpokenText
        if (last.isNotBlank()) {
            speak(last)
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isSpeaking = false, speechPulse = 0f)
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
