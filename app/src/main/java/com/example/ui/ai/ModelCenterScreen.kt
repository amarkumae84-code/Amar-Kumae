package com.example.ui.ai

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.LocalModelInstallState
import com.example.ai.LocalModelProfile
import com.example.settings.AiOperatingMode
import com.example.ui.JarvisViewModel
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.JarvisSubTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral

@Composable
fun ModelCenterScreen(
    viewModel: JarvisViewModel,
    onPickModelFile: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val modelStatus by viewModel.modelStatus.collectAsStateWithLifecycle()
    val (caps, compat) = viewModel.deviceCapabilities.collectAsStateWithLifecycle().value

    var customModelUrl by remember { mutableStateOf("") }
    var customModelFileName by remember { mutableStateOf("balanced-model.task") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            JarvisSubTopBar(title = "AI Model Center", onBack = onBack)
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("model_center_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Balanced Local Profile & Honest Runtime Status
            item {
                val (badgeLabel, badgeColor) = when (modelStatus.state) {
                    LocalModelInstallState.VERIFIED_READY -> "Verified & Ready" to AuroraMint
                    LocalModelInstallState.INSTALLED_UNVERIFIED -> "Installed (Unverified)" to SignalAmber
                    LocalModelInstallState.DOWNLOADING -> "Downloading ${modelStatus.progressPercent}%" to CyberCyan
                    LocalModelInstallState.IMPORTING -> "Importing..." to CyberCyan
                    LocalModelInstallState.RUNTIME_UNAVAILABLE -> "Runtime Unavailable" to SignalAmber
                    LocalModelInstallState.ERROR -> "Error" to SignalCoral
                    LocalModelInstallState.NOT_INSTALLED -> "Not Installed" to SignalAmber
                }
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = LocalModelProfile.BALANCED.displayName,
                                style = MaterialTheme.typography.titleLarge
                            )
                            StatusPill(badgeLabel, badgeColor, Icons.Filled.Psychology)
                        }

                        if (modelStatus.state == LocalModelInstallState.DOWNLOADING ||
                            modelStatus.state == LocalModelInstallState.IMPORTING
                        ) {
                            LinearProgressIndicator(
                                progress = { (modelStatus.progressPercent / 100f).coerceIn(0.05f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text(
                            text = if (modelStatus.modelName != null) {
                                "Active file: ${modelStatus.modelName} (${modelStatus.fileSizeBytes / (1024 * 1024)} MB)"
                            } else {
                                "No local LLM file is currently installed. Local inference will only report Ready after a real file import/download and self-test pass."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )

                        if (modelStatus.sha256 != null) {
                            Text(
                                text = "SHA-256: ${modelStatus.sha256?.take(20)}...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (modelStatus.lastInferenceLatencyMs != null) {
                            Text(
                                text = "Verified inference latency: ${modelStatus.lastInferenceLatencyMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = AuroraMint
                            )
                        }
                        if (!modelStatus.lastError.isNullOrBlank()) {
                            Text(
                                text = modelStatus.lastError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SignalCoral
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.runLocalInferenceTest() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("run_local_test_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Self-Test")
                            }
                            FilledTonalButton(
                                onClick = onPickModelFile,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_local_model_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Import File")
                            }
                        }

                        if (modelStatus.filePath != null) {
                            OutlinedButton(
                                onClick = { viewModel.removeLocalModel() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("remove_local_model_button")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Remove Installed Local Model")
                            }
                        }
                    }
                }
            }

            // AI Operating Modes
            item {
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("AI Operating Mode", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Automatic Mode tries the local model first, then falls back to configured Online AI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AiOperatingMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.aiOperatingMode == mode,
                                    onClick = { viewModel.setAiOperatingMode(mode) },
                                    modifier = Modifier.testTag("ai_mode_${mode.name.lowercase()}")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = mode.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Device Hardware Compatibility Report
            item {
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = CyberCyan)
                            Text("Device Compatibility Check", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = compat.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (compat.isCompatible) AuroraMint else SignalAmber
                        )
                        CompatRow("Total / Free RAM", "${caps.totalRamMb} MB / ${caps.availableRamMb} MB", compat.ramEligible)
                        CompatRow("Free Internal Storage", "${caps.freeStorageMb} MB", compat.storageEligible)
                        CompatRow("CPU Architecture", caps.cpuAbis.joinToString(", ").ifBlank { "Unknown" } + " (${caps.cpuCores} cores)", compat.abiEligible)
                        CompatRow("Android Version", "Android ${caps.androidRelease} (SDK ${caps.androidSdkInt})", compat.sdkEligible)
                        CompatRow(
                            "Inference Runtime",
                            caps.detectedRuntimes.joinToString(", ") { it.label },
                            compat.runtimeAvailable
                        )

                        if (compat.blockers.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Detected Blockers:", style = MaterialTheme.typography.labelLarge, color = SignalCoral)
                            compat.blockers.forEach { blocker ->
                                Text(
                                    text = "• $blocker",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Optional User-Provided HTTPS Model Download
            item {
                JarvisGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Download Compatible Model (HTTPS)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "JARVIS AI never hardcodes unverified model URLs. Enter a trusted HTTPS download URL for a supported model package (.task, .tflite, .gguf, .onnx, .bin) or import locally above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = customModelUrl,
                            onValueChange = { customModelUrl = it },
                            label = { Text("HTTPS Model Download URL") },
                            placeholder = { Text("https://.../model.task") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("model_download_url_input")
                        )
                        OutlinedTextField(
                            value = customModelFileName,
                            onValueChange = { customModelFileName = it },
                            label = { Text("Target File Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { viewModel.downloadLocalModel(customModelUrl, customModelFileName) },
                            enabled = customModelUrl.trim().startsWith("https://"),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("download_model_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Download & Verify Model")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompatRow(label: String, value: String, passed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = if (passed) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            contentDescription = if (passed) "Compatible" else "Requirement unmet",
            tint = if (passed) AuroraMint else SignalAmber
        )
    }
}
