package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.LocalModelInstallState
import com.example.auth.GoogleSignInButton
import com.example.character.AnimeAssistantCanvas
import com.example.character.CharacterState
import com.example.network.DateTimeProvider
import com.example.network.WeatherResult
import com.example.ui.JarvisViewModel
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.PowerTogglePill
import com.example.ui.components.StatusPill
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral

@Composable
fun HomeScreen(
    viewModel: JarvisViewModel,
    onOpenCharacter: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenModelCenter: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenAndroidControl: () -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val charState by viewModel.characterController.state.collectAsStateWithLifecycle()
    val mouthOpenness by viewModel.characterController.lipSyncController.mouthOpenness.collectAsStateWithLifecycle()
    val mouthWidth by viewModel.characterController.lipSyncController.mouthWidthFactor.collectAsStateWithLifecycle()
    val netStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val modelStatus by viewModel.modelStatus.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val weather by viewModel.weatherResult.collectAsStateWithLifecycle()

    val aiStatusText = when {
        !settings.assistantPoweredOn -> "Powered OFF"
        modelStatus.state == LocalModelInstallState.VERIFIED_READY -> "Local Ready + ${settings.aiOperatingMode.label}"
        else -> settings.aiOperatingMode.label
    }
    val pendingTasks = tasks.count { it.status == "PENDING" || it.status == "RUNNING" }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: JARVIS Branding + Power Toggle + Settings shortcut
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "JARVIS AI",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = DateTimeProvider.currentDateTimeSummary(
                            hindi = settings.preferredLanguage.startsWith("hi")
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PowerTogglePill(
                        isOn = settings.assistantPoweredOn,
                        onToggle = { viewModel.togglePower() }
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Open Settings"
                        )
                    }
                }
            }
        }

        // Live Status Pills: Assistant State, AI Engine, Network
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    label = charState.displayLabel,
                    accentColor = when (charState) {
                        CharacterState.LISTENING -> AuroraMint
                        CharacterState.ERROR -> SignalCoral
                        CharacterState.OFFLINE -> SignalAmber
                        else -> CyberCyan
                    },
                    icon = Icons.Filled.Psychology
                )
                StatusPill(
                    label = if (netStatus.isConnected) netStatus.transportLabel else "Offline",
                    accentColor = if (netStatus.isConnected) AuroraMint else SignalCoral,
                    icon = if (netStatus.isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff
                )
                StatusPill(
                    label = aiStatusText,
                    accentColor = NeuralViolet,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        // Hero Character Stage Card
        item {
            JarvisGlassCard(
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(236.dp)
                            .clickable(onClick = onOpenCharacter)
                            .testTag("home_character_preview"),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimeAssistantCanvas(
                            state = charState,
                            mouthOpenness = mouthOpenness,
                            mouthWidthFactor = mouthWidth,
                            preset = settings.characterPreset,
                            motionIntensity = settings.characterMotionIntensity,
                            modifier = Modifier.size(230.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (settings.assistantPoweredOn) {
                            "नमस्ते! मैं JARVIS हूँ — बोलकर या लिखकर पूछें"
                        } else {
                            "Assistant is OFF — tap POWER ON to activate"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenVoice,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("home_mic_button"),
                            shape = CircleShape
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Hindi Voice")
                        }
                        FilledTonalButton(
                            onClick = onOpenChat,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("home_chat_button"),
                            shape = CircleShape
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open Chat")
                        }
                    }
                }
            }
        }

        // Quick Action Grid: Tasks, AI Model Center, Memory Center, Android Control
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickTileCard(
                    title = "Tasks",
                    subtitle = "$pendingTasks active / ${tasks.size} total",
                    icon = Icons.Filled.TaskAlt,
                    onClick = onOpenTasks,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_tasks_shortcut")
                )
                QuickTileCard(
                    title = "AI Models",
                    subtitle = if (modelStatus.lastInferenceVerified) "Balanced Ready" else "Setup / Status",
                    icon = Icons.Filled.Psychology,
                    onClick = onOpenModelCenter,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_models_shortcut")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickTileCard(
                    title = "Memory",
                    subtitle = "${memories.size} saved items",
                    icon = Icons.Filled.Memory,
                    onClick = onOpenMemory,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_memory_shortcut")
                )
                QuickTileCard(
                    title = "Android Hub",
                    subtitle = "Intents & Actions",
                    icon = Icons.Filled.PhoneAndroid,
                    onClick = onOpenAndroidControl,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_android_shortcut")
                )
            }
        }

        // Cloud Auth & Weather Card
        item {
            JarvisGlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (viewModel.currentUserId != null) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (viewModel.currentUserId != null) AuroraMint else SignalAmber
                        )
                        Text(
                            text = if (viewModel.currentUserId != null) {
                                "Cloud Memory Account Connected"
                            } else {
                                "Local Offline Session (Sign in for Cloud Sync)"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (viewModel.currentUserId == null) {
                        GoogleSignInButton(
                            onAuthSuccess = { onShowMessage("Signed in with Google for Cloud Memory sync.") },
                            onAuthError = { err -> onShowMessage(err) }
                        )
                    }
                }
            }
        }

        item {
            JarvisGlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = null,
                            tint = SignalAmber
                        )
                        Column {
                            Text("Live Weather", style = MaterialTheme.typography.titleMedium)
                            val wText = when (val w = weather) {
                                is WeatherResult.Success ->
                                    "${w.report.locationName}: ${w.report.temperatureCelsius}°C • ${w.report.condition}"
                                is WeatherResult.SetupRequired -> "Configure Weather API key in Settings"
                                is WeatherResult.Error -> w.message
                                null -> "Tap Refresh to fetch live weather"
                            }
                            Text(
                                text = wText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { viewModel.fetchWeather("New Delhi") },
                        modifier = Modifier.testTag("home_refresh_weather_button")
                    ) {
                        Text("Refresh")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp)
                )
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
