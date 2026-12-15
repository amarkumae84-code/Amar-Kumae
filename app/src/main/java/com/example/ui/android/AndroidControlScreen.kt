package com.example.ui.android

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.network.NewsResult
import com.example.network.WeatherResult
import com.example.tasks.AndroidActionType
import com.example.tasks.CapabilityRegistry
import com.example.ui.JarvisViewModel
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.JarvisSubTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral

@Composable
fun AndroidControlScreen(
    viewModel: JarvisViewModel,
    onPickDocument: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val weatherResult by viewModel.weatherResult.collectAsStateWithLifecycle()
    val newsResult by viewModel.newsResult.collectAsStateWithLifecycle()

    var weatherCity by remember { mutableStateOf("New Delhi") }
    var reminderText by remember { mutableStateOf("Drink water and review tasks") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { JarvisSubTopBar(title = "Android Control Center", onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("android_control_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Permission Snapshot
            item {
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Runtime Permissions", style = MaterialTheme.typography.titleMedium)
                        PermissionRow(
                            label = "Microphone (Hindi Voice)",
                            granted = permissions.microphoneGranted,
                            onRequest = onRequestMicPermission,
                            tag = "request_mic_perm_button"
                        )
                        if (permissions.notificationsRequiredByOs) {
                            PermissionRow(
                                label = "Notifications (Reminders)",
                                granted = permissions.notificationsGranted,
                                onRequest = onRequestNotificationPermission,
                                tag = "request_notif_perm_button"
                            )
                        }
                    }
                }
            }

            // Quick System Actions
            item {
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("System Intents & Actions", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChipButton(
                                label = "Settings",
                                icon = Icons.Filled.Settings,
                                onClick = { viewModel.triggerActionFromControlCenter(AndroidActionType.OPEN_SETTINGS) },
                                modifier = Modifier.weight(1f).testTag("action_open_settings")
                            )
                            ActionChipButton(
                                label = "Camera",
                                icon = Icons.Filled.CameraAlt,
                                onClick = { viewModel.triggerActionFromControlCenter(AndroidActionType.OPEN_CAMERA) },
                                modifier = Modifier.weight(1f).testTag("action_open_camera")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChipButton(
                                label = "Browser",
                                icon = Icons.Filled.Language,
                                onClick = { viewModel.triggerActionFromControlCenter(AndroidActionType.OPEN_BROWSER, "https://www.google.com") },
                                modifier = Modifier.weight(1f).testTag("action_open_browser")
                            )
                            ActionChipButton(
                                label = "Dialer",
                                icon = Icons.Filled.Phone,
                                onClick = { viewModel.triggerActionFromControlCenter(AndroidActionType.OPEN_DIALER) },
                                modifier = Modifier.weight(1f).testTag("action_open_dialer")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChipButton(
                                label = "Pick File",
                                icon = Icons.Filled.FolderOpen,
                                onClick = onPickDocument,
                                modifier = Modifier.weight(1f).testTag("action_pick_document")
                            )
                            ActionChipButton(
                                label = "Share",
                                icon = Icons.Filled.Share,
                                onClick = { viewModel.triggerActionFromControlCenter(AndroidActionType.SHARE_TEXT, "Shared from JARVIS AI") },
                                modifier = Modifier.weight(1f).testTag("action_share_text")
                            )
                        }
                        ActionChipButton(
                            label = "Media Play / Pause",
                            icon = Icons.Filled.PlayArrow,
                            onClick = { viewModel.triggerActionFromControlCenter(AndroidActionType.MEDIA_PLAY_PAUSE) },
                            modifier = Modifier.fillMaxWidth().testTag("action_media_toggle")
                        )
                    }
                }
            }

            // Local Notification Reminder Card
            item {
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Reminder Notification", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = reminderText,
                            onValueChange = { reminderText = it },
                            label = { Text("Reminder message") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                viewModel.triggerActionFromControlCenter(AndroidActionType.CREATE_REMINDER, reminderText)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("send_reminder_button")
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Send Reminder Notification")
                        }
                    }
                }
            }

            // Live Weather & News Check Cards
            item {
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.WbSunny, contentDescription = null, tint = SignalAmber)
                            Text("Live Weather Check", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = weatherCity,
                                onValueChange = { weatherCity = it },
                                label = { Text("City") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.fetchWeather(weatherCity) },
                                modifier = Modifier.testTag("fetch_weather_button")
                            ) {
                                Text("Fetch")
                            }
                        }
                        when (val w = weatherResult) {
                            is WeatherResult.Success -> Text(
                                "${w.report.locationName}: ${w.report.temperatureCelsius}°C, ${w.report.condition}, Humidity ${w.report.humidityPercent}%",
                                color = AuroraMint
                            )
                            is WeatherResult.SetupRequired -> Text(w.message, color = SignalAmber)
                            is WeatherResult.Error -> Text(w.message, color = SignalCoral)
                            null -> Unit
                        }
                    }
                }
            }

            item {
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Newspaper, contentDescription = null, tint = CyberCyan)
                                Text("Live Headlines", style = MaterialTheme.typography.titleMedium)
                            }
                            FilledTonalButton(
                                onClick = { viewModel.fetchNews("general") },
                                modifier = Modifier.testTag("fetch_news_button")
                            ) {
                                Text("Load News")
                            }
                        }
                        when (val n = newsResult) {
                            is NewsResult.Success -> {
                                n.articles.take(4).forEach { article ->
                                    TextButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(article.articleUrl))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        }
                                    ) {
                                        Text("${article.title} (${article.source})")
                                    }
                                }
                            }
                            is NewsResult.SetupRequired -> Text(n.message, color = SignalAmber)
                            is NewsResult.Error -> Text(n.message, color = SignalCoral)
                            null -> Unit
                        }
                    }
                }
            }

            // Visible Installed Launcher Apps
            item {
                Text(
                    text = "Launchable Installed Apps (${installedApps.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(installedApps.take(15), key = { it.packageName }) { app ->
                JarvisGlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleMedium)
                            Text(app.packageName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.triggerActionFromControlCenter(
                                    AndroidActionType.OPEN_INSTALLED_APP,
                                    app.packageName,
                                    "Launch ${app.label}"
                                )
                            }
                        ) {
                            Icon(Icons.Filled.Launch, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Open")
                        }
                    }
                }
            }

            // Capability Registry Reference
            item {
                Text("Supported Command Capabilities", style = MaterialTheme.typography.titleMedium)
            }
            items(CapabilityRegistry.capabilities, key = { it.actionType.name }) { cap ->
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = CyberCyan)
                            Text(cap.actionType.title, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("Hindi: \"${cap.exampleHindiCommand}\"  •  English: \"${cap.exampleEnglishCommand}\"")
                        Text(cap.scopeNote, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onRequest: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (granted) {
            StatusPill("Granted", AuroraMint)
        } else {
            FilledTonalButton(onClick = onRequest, modifier = Modifier.testTag(tag)) {
                Text("Grant")
            }
        }
    }
}

@Composable
private fun ActionChipButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(onClick = onClick, modifier = modifier) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}
