package com.example.character

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LipSyncController {
    private val _mouthOpenness = MutableStateFlow(0f)
    val mouthOpenness: StateFlow<Float> = _mouthOpenness.asStateFlow()

    private val _mouthWidthFactor = MutableStateFlow(1f)
    val mouthWidthFactor: StateFlow<Float> = _mouthWidthFactor.asStateFlow()

    private var syncJob: Job? = null

    fun updateSpeechState(isSpeaking: Boolean, pulse: Float, enabled: Boolean, scope: CoroutineScope) {
        if (!isSpeaking || !enabled) {
            syncJob?.cancel()
            syncJob = null
            _mouthOpenness.value = 0f
            _mouthWidthFactor.value = 1f
            return
        }

        if (syncJob?.isActive == true) return
        syncJob = scope.launch {
            var tick = 0
            val pattern = floatArrayOf(0.25f, 0.85f, 0.55f, 0.95f, 0.35f, 0.72f, 0.15f)
            while (isActive) {
                val base = pattern[tick % pattern.size]
                val modulated = (base * (0.65f + pulse * 0.45f)).coerceIn(0.08f, 1.0f)
                _mouthOpenness.value = modulated
                _mouthWidthFactor.value = if (tick % 3 == 0) 0.88f else 1.05f
                tick++
                delay(95L)
            }
        }
    }
}

data class CharacterAnimationFrame(
    val blinkClosure: Float = 0f,
    val headTiltDegrees: Float = 0f,
    val breathingOffsetDp: Float = 0f,
    val auraPulse: Float = 0.5f,
    val eyeGlowAlpha: Float = 0.9f
)

class CharacterAnimator {
    fun computeHeadTilt(state: CharacterState, phaseRadians: Float, intensity: Float): Float {
        val base = when (state) {
            CharacterState.LISTENING -> 4.5f + kotlin.math.sin(phaseRadians) * 1.8f
            CharacterState.THINKING -> -5.0f + kotlin.math.cos(phaseRadians) * 1.4f
            CharacterState.SPEAKING -> kotlin.math.sin(phaseRadians * 2f) * 2.2f
            CharacterState.HAPPY -> kotlin.math.sin(phaseRadians * 2f) * 3.5f
            CharacterState.OFFLINE -> -6.0f
            CharacterState.ERROR -> kotlin.math.sin(phaseRadians * 6f) * 2.5f
            else -> kotlin.math.sin(phaseRadians) * 1.4f
        }
        return base * intensity
    }
}

class CharacterController(
    private val scope: CoroutineScope,
    val rendererAdapter: CharacterRendererAdapter = BuiltInComposeAnimeAdapter()
) {
    private val _state = MutableStateFlow(CharacterState.IDLE)
    val state: StateFlow<CharacterState> = _state.asStateFlow()

    val lipSyncController = LipSyncController()
    val animator = CharacterAnimator()

    private var transientResetJob: Job? = null

    fun setState(newState: CharacterState) {
        transientResetJob?.cancel()
        _state.value = newState
    }

    fun triggerHappyResponse(durationMs: Long = 2200L) {
        transientResetJob?.cancel()
        _state.value = CharacterState.HAPPY
        transientResetJob = scope.launch {
            delay(durationMs)
            if (_state.value == CharacterState.HAPPY) {
                _state.value = CharacterState.IDLE
            }
        }
    }

    fun syncVoice(isSpeaking: Boolean, pulse: Float, lipSyncEnabled: Boolean) {
        lipSyncController.updateSpeechState(isSpeaking, pulse, lipSyncEnabled, scope)
    }
}
