package com.example.ui.settings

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.network.DateTimeProvider
import com.example.security.ApiCategory
import com.example.security.ApiProviderConfig
import com.example.security.ConnectionStatus
import com.example.ui.JarvisViewModel
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.JarvisSubTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral

@Composable
fun ApiSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configs by viewModel.apiConfigs.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { JarvisSubTopBar(title = "API & Provider Settings", onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("api_settings_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = AuroraMint)
                            Text("Built-in Firebase AI Logic & Cloud Memory", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Online Gemini intelligence runs via Firebase AI Logic with App Check enabled. User-supplied API keys below are AES-256-GCM encrypted in Android Keystore and never logged.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { viewModel.testApiConnection(ApiCategory.AI) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_builtin_ai_button")
                        ) {
                            Icon(Icons.Filled.WifiFind, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Test Active Online AI")
                        }
                    }
                }
            }

            items(ApiCategory.entries, key = { it.name }) { category ->
                val cfg = configs[category] ?: ApiProviderConfig(category)
                ApiCategoryCard(
                    category = category,
                    config = cfg,
                    onSave = { name, endpoint, modelOrParam, key ->
                        viewModel.saveApiConfig(category, name, endpoint, modelOrParam, key)
                    },
                    onTest = { viewModel.testApiConnection(category) },
                    onRemove = { viewModel.removeApiConfig(category) }
                )
            }
        }
    }
}

@Composable
private fun ApiCategoryCard(
    category: ApiCategory,
    config: ApiProviderConfig,
    onSave: (String, String, String, String?) -> Unit,
    onTest: () -> Unit,
    onRemove: () -> Unit
) {
    var providerName by remember(config) { mutableStateOf(config.providerName) }
    var endpoint by remember(config) { mutableStateOf(config.endpoint) }
    var modelParam by remember(config) { mutableStateOf(config.modelIdentifier) }
    var apiKey by remember(config.category) { mutableStateOf("") }
    var revealKey by remember { mutableStateOf(false) }

    val (statusLabel, statusColor) = when (config.status) {
        ConnectionStatus.CONNECTED -> "Connected" to AuroraMint
        ConnectionStatus.ERROR -> "Error" to SignalCoral
        ConnectionStatus.SAVED_UNTESTED -> "Saved (Untested)" to SignalAmber
        ConnectionStatus.NOT_CONFIGURED -> "Not Configured" to MutedSlate
    }

    val categoryTitle = when (category) {
        ApiCategory.AI -> "Custom AI API (OpenAI-Compatible)"
        ApiCategory.WEATHER -> "Weather API (OpenWeatherMap)"
        ApiCategory.NEWS -> "News API (GNews / NewsAPI)"
        ApiCategory.CLOUD_MEMORY -> "Cloud Memory Sync Service"
    }

    val modelLabel = when (category) {
        ApiCategory.AI -> "Model Identifier (e.g. gpt-4o-mini)"
        ApiCategory.WEATHER -> "Units (metric / imperial)"
        ApiCategory.NEWS -> "Country Code (e.g. in)"
        ApiCategory.CLOUD_MEMORY -> "API Version"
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = CyberCyan)
                    Text(categoryTitle, style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(statusLabel, statusColor)
            }

            OutlinedTextField(
                value = providerName,
                onValueChange = { providerName = it },
                label = { Text("Provider Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it },
                label = { Text("HTTPS Endpoint URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = modelParam,
                onValueChange = { modelParam = it },
                label = { Text(modelLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = {
                    Text(
                        if (config.hasApiKey) "API Key (encrypted & saved — enter new to replace)"
                        else "API Key (stored encrypted in Android Keystore)"
                    )
                },
                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { revealKey = !revealKey },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (revealKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (revealKey) "Hide API key" else "Show API key"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_key_input_${category.name.lowercase()}")
            )

            if (config.lastTestedAtMillis != null) {
                Text(
                    text = "Last tested: ${DateTimeProvider.formattedDateTime(config.lastTestedAtMillis)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!config.lastError.isNullOrBlank()) {
                Text(
                    text = "Error details: ${config.lastError}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SignalCoral
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSave(providerName, endpoint, modelParam, apiKey.takeIf { it.isNotBlank() })
                        apiKey = ""
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_api_${category.name.lowercase()}")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Save")
                }

                FilledTonalButton(
                    onClick = onTest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_api_${category.name.lowercase()}")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Test")
                }

                OutlinedButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_api_${category.name.lowercase()}")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove ${category.name} configuration")
                }
            }
        }
    }
}
