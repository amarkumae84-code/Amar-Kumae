package com.example.ui.character

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.character.AnimeAssistantCanvas
import com.example.character.CharacterState
import com.example.ui.JarvisViewModel
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.JarvisSubTopBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenCharacterSettings: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val charState by viewModel.characterController.state.collectAsStateWithLifecycle()
    val mouthOpenness by viewModel.characterController.lipSyncController.mouthOpenness.collectAsStateWithLifecycle()
    val mouthWidth by viewModel.characterController.lipSyncController.mouthWidthFactor.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val lastReply by viewModel.lastAssistantReply.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            JarvisSubTopBar(
                title = "Aria-J Companion",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onOpenCharacterSettings,
                        modifier = Modifier.testTag("character_settings_shortcut")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = "Character Settings")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("character_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            JarvisGlassCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimeAssistantCanvas(
                        state = charState,
                        mouthOpenness = mouthOpenness,
                        mouthWidthFactor = mouthWidth,
                        preset = settings.characterPreset,
                        motionIntensity = settings.characterMotionIntensity,
                        modifier = Modifier.size(300.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "State: ${charState.displayLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!lastReply.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = lastReply.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        if (speechState.isListening) viewModel.stopVoiceListening()
                        else viewModel.startVoiceListening(speakReply = true)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("character_mic_button")
                ) {
                    Icon(
                        imageVector = if (speechState.isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (speechState.isListening) "Stop Mic" else "Speak Hindi")
                }

                OutlinedButton(
                    onClick = {
                        if (ttsState.isSpeaking) viewModel.stopSpeaking()
                        else viewModel.speakText("नमस्ते! मैं जार्विस एआई हूँ। आज मैं आपकी क्या सहायता कर सकती हूँ?")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("character_demo_speech_button")
                ) {
                    Text(if (ttsState.isSpeaking) "Stop Voice" else "Test Lip-Sync")
                }
            }

            JarvisGlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Animation State Preview", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CharacterState.entries.forEach { stateOption ->
                            FilterChip(
                                selected = charState == stateOption,
                                onClick = { viewModel.characterController.setState(stateOption) },
                                label = { Text(stateOption.displayLabel) },
                                modifier = Modifier.testTag("state_chip_${stateOption.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = "Renderer: ${viewModel.characterController.rendererAdapter.manifest.displayName}. " +
                            "Live2D SDK slot is decoupled via CharacterRendererAdapter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
