package com.example.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.GoogleSignInButton
import com.example.auth.signOutUser
import com.example.character.AnimeAssistantCanvas
import com.example.character.CharacterState
import com.example.settings.CharacterVisualPreset
import com.example.ui.JarvisViewModel
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.JarvisSubTopBar
import com.example.ui.theme.SignalCoral

@Composable
fun SettingsHubScreen(
    viewModel: JarvisViewModel,
    onOpenApiSettings: () -> Unit,
    onOpenModelCenter: () -> Unit,
    onOpenMemoryCenter: () -> Unit,
    onOpenTaskCenter: () -> Unit,
    onOpenAndroidControl: () -> Unit,
    onOpenCharacterSettings: () -> Unit,
    onOpenPrivacySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_hub_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings & System Hub", style = MaterialTheme.typography.headlineMedium)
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Dark Neural Theme", style = MaterialTheme.typography.titleMedium)
                            Text("Toggle obsidian dark or crisp light theme", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = settings.darkThemeEnabled,
                        onCheckedChange = { viewModel.setDarkThemeEnabled(it) },
                        modifier = Modifier.testTag("dark_theme_switch")
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsRowCard("API & Keystore Settings", "Configure AI, Weather, News, and Cloud endpoints", Icons.Filled.Key, onOpenApiSettings, "nav_api_settings")
                SettingsRowCard("AI Model Center", "Balanced local profile, hardware check, operating modes", Icons.Filled.Psychology, onOpenModelCenter, "nav_model_center")
                SettingsRowCard("Memory Center", "Search memories and manage Firestore cloud sync", Icons.Filled.Memory, onOpenMemoryCenter, "nav_memory_center")
                SettingsRowCard("Task Center", "Inspect task logs, retries, and active actions", Icons.Filled.TaskAlt, onOpenTaskCenter, "nav_task_center")
                SettingsRowCard("Android Control Center", "Permissions, system intents, installed app launcher", Icons.Filled.PhoneAndroid, onOpenAndroidControl, "nav_android_control")
                SettingsRowCard("Character Settings", "2D anime preset, motion intensity, voice lip-sync", Icons.Filled.Face, onOpenCharacterSettings, "nav_character_settings")
                SettingsRowCard("Privacy & Security Settings", "Google Sign-In/Out, action guardrails, data wipe", Icons.Filled.Security, onOpenPrivacySettings, "nav_privacy_settings")
                SettingsRowCard("Notification & Work Settings", "Reminders, background sync, and periodic refresh", Icons.Filled.Notifications, onOpenNotificationSettings, "nav_notification_settings")
                SettingsRowCard("Diagnostics & System Status", "Hardware, TTS, STT, Network, and WorkManager telemetry", Icons.Filled.BugReport, onOpenDiagnostics, "nav_diagnostics")
                SettingsRowCard("About JARVIS AI", "Architecture, AI honesty policy, capabilities", Icons.Filled.Info, onOpenAbout, "nav_about")
            }
        }
    }
}

@Composable
private fun SettingsRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    JarvisGlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp)
                .testTag(tag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
fun CharacterSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val charState by viewModel.characterController.state.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { JarvisSubTopBar(title = "Character Settings", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("character_settings_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            JarvisGlassCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimeAssistantCanvas(
                        state = if (charState == CharacterState.OFFLINE) CharacterState.IDLE else charState,
                        mouthOpenness = 0.2f,
                        mouthWidthFactor = 0.7f,
                        preset = settings.characterPreset,
                        motionIntensity = settings.characterMotionIntensity,
                        modifier = Modifier.height(210.dp).fillMaxWidth()
                    )
                    Text("Live Character Preset Preview", style = MaterialTheme.typography.labelLarge)
                }
            }

            JarvisGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Visual Palette Preset", style = MaterialTheme.typography.titleMedium)
                    CharacterVisualPreset.entries.forEach { preset ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.characterPreset == preset,
                                onClick = { viewModel.setCharacterPreset(preset) }
                            )
                            Text(preset.displayName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }

                    Text("Motion & Breathing Intensity: ${"%.2f".format(settings.characterMotionIntensity)}x")
                    Slider(
                        value = settings.characterMotionIntensity,
                        onValueChange = { viewModel.setCharacterMotionIntensity(it) },
                        valueRange = 0.2f..1.5f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Voice-Synced Lip Movement", style = MaterialTheme.typography.titleMedium)
                            Text("Animate mouth shapes when TTS is speaking", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.lipSyncEnabled,
                            onCheckedChange = { viewModel.setLipSyncEnabled(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacySettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showConfirmWipe by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { JarvisSubTopBar(title = "Privacy & Security", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("privacy_settings_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            JarvisGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Google Cloud Account", style = MaterialTheme.typography.titleMedium)
                    if (viewModel.currentUserId == null) {
                        Text("Signed out (Local offline mode active).", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        GoogleSignInButton(
                            onAuthSuccess = { onShowMessage("Signed in to Google Cloud Memory.") },
                            onAuthError = onShowMessage
                        )
                    } else {
                        Text("Signed in to Google account for private Firestore memory sync.")
                        OutlinedButton(
                            onClick = {
                                signOutUser(credentialManager, scope) {
                                    onShowMessage("Signed out cleanly.")
                                }
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            JarvisGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require Action Confirmation", style = MaterialTheme.typography.titleMedium)
                            Text("Ask confirmation before browser, dialer, share, or app launch intents", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.requireActionConfirmation,
                            onCheckedChange = { viewModel.setRequireActionConfirmation(it) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Sync Conversation Summaries", style = MaterialTheme.typography.titleMedium)
                            Text("Only applies when signed in and Cloud Sync is ON", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.autoSyncConversations,
                            onCheckedChange = { viewModel.setAutoSyncConversations(it) }
                        )
                    }
                }
            }

            JarvisGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Local Data & Keystore Wipe", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Permanently delete local Room memories, conversation history, and all Android Keystore encrypted API keys.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showConfirmWipe = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalCoral),
                        modifier = Modifier.fillMaxWidth().testTag("wipe_local_data_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Local Memory, Chats & Keys")
                    }
                }
            }
        }
    }

    if (showConfirmWipe) {
        AlertDialog(
            onDismissRequest = { showConfirmWipe = false },
            title = { Text("Wipe All Local Data?") },
            text = { Text("This deletes all local memories, chat messages, and stored API credentials. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllLocalData()
                        showConfirmWipe = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalCoral)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmWipe = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun NotificationSettingsScreen(
    viewModel: JarvisViewModel,
    onRequestNotificationPermission: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val workSummary by viewModel.workSummary.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { JarvisSubTopBar(title = "Notifications & Background", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("notification_settings_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            JarvisGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (permissions.notificationsRequiredByOs && !permissions.notificationsGranted) {
                        Text("Notification permission is not granted on Android 13+.", color = SignalCoral)
                        Button(onClick = onRequestNotificationPermission) {
                            Text("Request Notification Permission")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Assistant Reminders", style = MaterialTheme.typography.titleMedium)
                            Text("Allow JARVIS to display task reminder notifications", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.remindersNotificationsEnabled,
                            onCheckedChange = { viewModel.setRemindersNotificationsEnabled(it) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Periodic Background Cloud Sync", style = MaterialTheme.typography.titleMedium)
                            Text("WorkManager status: ${workSummary.memorySyncState}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.backgroundSyncEnabled,
                            onCheckedChange = { viewModel.setBackgroundSyncEnabled(it) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Periodic Weather & News Refresh", style = MaterialTheme.typography.titleMedium)
                            Text("WorkManager status: ${workSummary.periodicRefreshState}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.backgroundRefreshEnabled,
                            onCheckedChange = { viewModel.setBackgroundRefreshEnabled(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { JarvisSubTopBar(title = "About JARVIS AI", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("about_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            JarvisGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("JARVIS AI — Personal Neural Assistant", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "An original native Android personal assistant built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager, Android Keystore encryption, Firebase AI Logic, and Cloud Firestore.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            JarvisGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Truthful Architecture Commitments", style = MaterialTheme.typography.titleMedium)
                    Text("• Local-first routing only claims local AI ready after real file verification and runtime self-test.")
                    Text("• Online intelligence uses Firebase AI Logic or your encrypted HTTPS provider.")
                    Text("• All API credentials are encrypted using Android Keystore AES-256-GCM.")
                    Text("• Hindi Voice Assistant uses Android SpeechRecognizer & TextToSpeech with honest availability reporting.")
                    Text("• System actions obey Android permissions and user confirmation guardrails.")
                }
            }
        }
    }
}
