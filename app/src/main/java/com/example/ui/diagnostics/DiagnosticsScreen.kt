package com.example.ui.diagnostics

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.JarvisViewModel
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.JarvisSubTopBar

@Composable
fun DiagnosticsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val report by viewModel.diagnosticsReport.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshEnvironment()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { JarvisSubTopBar(title = "Diagnostics & Telemetry", onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("diagnostics_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(
                    onClick = { viewModel.refreshEnvironment() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refresh_diagnostics_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Refresh System Diagnostics")
                }
            }

            val diag = report
            if (diag != null) {
                item {
                    DiagSection("Device & Local AI Readiness") {
                        DiagLine("Android OS", "${diag.capabilities.androidRelease} (SDK ${diag.capabilities.androidSdkInt})")
                        DiagLine("RAM (Avail / Total)", "${diag.capabilities.availableRamMb} MB / ${diag.capabilities.totalRamMb} MB")
                        DiagLine("Free Internal Storage", "${diag.capabilities.freeStorageMb} MB")
                        DiagLine("CPU ABIs", diag.capabilities.cpuAbis.joinToString(", "))
                        DiagLine("Balanced Compatibility", diag.compatibilityReport.summary)
                        DiagLine("Local Model State", diag.localModelStatus.state.name)
                    }
                }

                item {
                    DiagSection("Connectivity & Cloud Auth") {
                        DiagLine("Network Connected", diag.networkStatus.isConnected.toString())
                        DiagLine("Transport", diag.networkStatus.transportLabel)
                        DiagLine("Metered Network", diag.networkStatus.isMetered.toString())
                        DiagLine("Google Cloud Auth", if (diag.googleSignedIn) "Signed in (${diag.firebaseUidMasked})" else "Signed out (Local offline mode)")
                    }
                }

                item {
                    DiagSection("Voice, Permissions & Background") {
                        DiagLine("Mic Permission", if (diag.permissions.microphoneGranted) "Granted" else "Denied")
                        DiagLine("Notifications Permission", if (diag.permissions.notificationsGranted) "Granted" else "Denied")
                        DiagLine("Speech Recognizer", diag.speechRecognition.availabilityDetails)
                        DiagLine("Hindi TTS Supported", diag.ttsStatus.hindiAvailable.toString())
                        DiagLine("Female Hindi Voice Found", diag.ttsStatus.femaleHindiVoiceAvailable.toString())
                        DiagLine("Offline Hindi TTS", diag.ttsStatus.offlineHindiAvailable.toString())
                        DiagLine("WorkManager Sync", diag.workSummary.memorySyncState)
                        DiagLine("WorkManager Refresh", diag.workSummary.periodicRefreshState)
                    }
                }

                item {
                    DiagSection("Configured API Providers") {
                        diag.apiConfigs.forEach { (cat, cfg) ->
                            DiagLine(cat.name, "${cfg.status.name} (Key present=${cfg.hasApiKey})")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagSection(title: String, content: @Composable () -> Unit) {
    JarvisGlassCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun DiagLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.44f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(0.56f)
        )
    }
}
