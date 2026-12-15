package com.example.ui.voice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.JarvisViewModel
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral

@Composable
fun VoiceScreen(
    viewModel: JarvisViewModel,
    onRequestMicPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val lastReply by viewModel.lastAssistantReply.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("voice_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Hindi Voice Assistant", style = MaterialTheme.typography.headlineMedium)

        // Status Indicators: Listening / Thinking / Speaking / Offline Availability
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (speechState.isListening) {
                StatusPill("Listening...", AuroraMint, Icons.Filled.Mic)
            }
            if (isThinking) {
                StatusPill("Thinking...", NeuralViolet, Icons.Filled.GraphicEq)
            }
            if (ttsState.isSpeaking) {
                StatusPill("Speaking...", CyberCyan, Icons.Filled.GraphicEq)
            }
            if (!speechState.isListening && !isThinking && !ttsState.isSpeaking) {
                StatusPill("Standby", MaterialTheme.colorScheme.primary)
            }
        }

        // Main Voice Interaction Card
        JarvisGlassCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!permissions.microphoneGranted) {
                    Icon(
                        imageVector = Icons.Filled.MicOff,
                        contentDescription = "Microphone permission needed",
                        tint = SignalCoral,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Microphone permission is required for Hindi voice recognition.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = onRequestMicPermission,
                        modifier = Modifier.testTag("voice_grant_mic_button")
                    ) {
                        Text("Grant Microphone Permission")
                    }
                } else {
                    Button(
                        onClick = {
                            if (speechState.isListening) viewModel.stopVoiceListening()
                            else viewModel.startVoiceListening(speakReply = true)
                        },
                        modifier = Modifier
                            .size(92.dp)
                            .testTag("voice_ptt_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (speechState.isListening) SignalCoral else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = if (speechState.isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (speechState.isListening) "Stop listening" else "Start Hindi voice input",
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Text(
                        text = if (speechState.isListening) "Listening (बोलिए)..." else "Tap to speak in Hindi or English",
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (speechState.isListening) {
                        LinearProgressIndicator(
                            progress = { (speechState.rmsDb / 12f).coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (speechState.partialText.isNotBlank()) {
                    Text(
                        text = "Heard: \"${speechState.partialText}\"",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!speechState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = speechState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SignalCoral
                    )
                }

                if (!lastReply.isNullOrBlank()) {
                    Text(
                        text = lastReply.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.stopSpeaking() },
                        enabled = ttsState.isSpeaking,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_stop_speaking_button")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Stop Speaking")
                    }
                    OutlinedButton(
                        onClick = { viewModel.replayLastResponse() },
                        enabled = ttsState.lastSpokenText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_replay_button")
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Replay")
                    }
                }
            }
        }

        // Availability & Offline Honesty Card
        JarvisGlassCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Hindi Speech Engine Status", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Recognizer: ${speechState.availabilityDetails}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "TTS: ${ttsState.statusMessage}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (ttsState.hindiAvailable) AuroraMint else SignalAmber
                )
                Text(
                    text = "Offline Hindi Speech Pack: ${if (ttsState.offlineHindiAvailable) "Available" else "Not installed / Online TTS required"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Language, Speed & Volume Controls
        JarvisGlassCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Voice Language & Controls", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.preferredLanguage == "hi-IN",
                        onClick = { viewModel.updateLanguage("hi-IN") },
                        label = { Text("Hindi (hi-IN)") }
                    )
                    FilterChip(
                        selected = settings.preferredLanguage == "en-IN",
                        onClick = { viewModel.updateLanguage("en-IN") },
                        label = { Text("English (India)") }
                    )
                }

                Text("Speech Speed: ${"%.2f".format(settings.speechSpeed)}x")
                Slider(
                    value = settings.speechSpeed,
                    onValueChange = { viewModel.updateSpeechSpeed(it) },
                    valueRange = 0.6f..1.6f,
                    modifier = Modifier.testTag("voice_speed_slider")
                )

                Text("Speech Volume: ${(settings.speechVolume * 100).toInt()}%")
                Slider(
                    value = settings.speechVolume,
                    onValueChange = { viewModel.updateSpeechVolume(it) },
                    valueRange = 0.0f..1.0f,
                    modifier = Modifier.testTag("voice_volume_slider")
                )
            }
        }

        // Available System Voices
        JarvisGlassCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Installed System Voices", style = MaterialTheme.typography.titleMedium)
                if (ttsState.availableVoices.isEmpty()) {
                    Text(
                        text = "No selectable Hindi/English voices reported by the active Android TTS engine yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    ttsState.availableVoices.take(8).forEach { voice ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.selectedVoiceName == voice.name ||
                                    (settings.selectedVoiceName == null && ttsState.activeVoiceName == voice.name),
                                onClick = { viewModel.updateSelectedVoice(voice.name) }
                            )
                            Text(
                                text = voice.displayLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
