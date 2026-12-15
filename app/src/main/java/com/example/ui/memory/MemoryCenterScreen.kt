package com.example.ui.memory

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.GoogleSignInButton
import com.example.data.entities.MemoryCategory
import com.example.data.entities.MemoryEntity
import com.example.data.entities.SyncState
import com.example.ui.CloudMemoriesUiState
import com.example.ui.JarvisViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.JarvisSubTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral

@Composable
fun MemoryCenterScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val searchQuery by viewModel.memorySearchQuery.collectAsStateWithLifecycle()
    val cloudState by viewModel.cloudMemoriesState.collectAsStateWithLifecycle()

    var showEditor by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { JarvisSubTopBar(title = "Memory Center", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingMemory = null
                    showEditor = true
                },
                modifier = Modifier.testTag("add_memory_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add memory")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("memory_center_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cloud Sync Card
            item {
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Cloud Memory Sync", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Room offline DB stores all memories; sensitive items (passwords/OTPs/keys) are strictly blocked.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.cloudSyncEnabled,
                                onCheckedChange = { viewModel.setCloudSyncEnabled(it) },
                                modifier = Modifier.testTag("cloud_sync_switch")
                            )
                        }

                        if (viewModel.currentUserId == null) {
                            StatusPill("Google Sign-In required for Firestore sync", SignalAmber, Icons.Filled.CloudOff)
                            GoogleSignInButton(
                                onAuthSuccess = { onShowMessage("Google Sign-In active. You can now sync cloud memories.") },
                                onAuthError = onShowMessage
                            )
                        } else {
                            val syncSummary = when (val c = cloudState) {
                                is CloudMemoriesUiState.Success -> "Firestore synced (${c.items.size} cloud items)"
                                is CloudMemoriesUiState.Loading -> "Connecting to Firestore..."
                                is CloudMemoriesUiState.Error -> "Sync warning: ${c.message}"
                                CloudMemoriesUiState.SignedOut -> "Signed out"
                            }
                            StatusPill(
                                label = syncSummary,
                                accentColor = if (cloudState is CloudMemoriesUiState.Error) SignalCoral else AuroraMint,
                                icon = Icons.Filled.CloudDone
                            )
                            Button(
                                onClick = { viewModel.syncMemoriesNow() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sync_memories_now_button")
                            ) {
                                Icon(Icons.Filled.CloudSync, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Sync Pending & Pull Cloud Memories")
                            }
                        }
                    }
                }
            }

            // Search input
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setMemorySearchQuery(it) },
                    label = { Text("Search memories") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_search_input")
                )
            }

            if (memories.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Memory,
                        title = "No memories stored",
                        description = "Tap + to save user preferences, facts, or daily routines for JARVIS AI."
                    )
                }
            } else {
                items(memories, key = { it.id }) { mem ->
                    MemoryItemCard(
                        memory = mem,
                        onEdit = {
                            editingMemory = mem
                            showEditor = true
                        },
                        onDelete = {
                            viewModel.deleteMemory(mem.id, alsoDeleteCloud = viewModel.currentUserId != null)
                        }
                    )
                }
            }
        }
    }

    if (showEditor) {
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = { showEditor = false },
            onSave = { title, content, category ->
                val existing = editingMemory
                if (existing == null) {
                    viewModel.addMemory(title, content, category)
                } else {
                    viewModel.editMemory(existing.id, title, content, category)
                }
                showEditor = false
            }
        )
    }
}

@Composable
private fun MemoryItemCard(
    memory: MemoryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val syncColor = when (memory.syncState) {
        SyncState.SYNCED.name -> AuroraMint
        SyncState.PENDING_SYNC.name -> CyberCyan
        SyncState.SYNC_FAILED.name -> SignalCoral
        else -> SignalAmber
    }
    JarvisGlassCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = memory.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(memory.syncState.replace('_', ' '), syncColor)
            }
            Text(text = memory.content, style = MaterialTheme.typography.bodyMedium)
            if (!memory.lastSyncError.isNullOrBlank()) {
                Text(
                    text = "Sync error: ${memory.lastSyncError}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SignalCoral
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(memory.category, CyberCyan)
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_memory_${memory.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit memory")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_memory_${memory.id}")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete memory", tint = SignalCoral)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, MemoryCategory) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var category by remember {
        mutableStateOf(
            MemoryCategory.entries.firstOrNull { it.name == initial?.category } ?: MemoryCategory.CONTEXT
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Save New Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_title_input")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Memory Details (No passwords/OTPs/keys)") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_content_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.name.take(4)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content, category) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                modifier = Modifier.testTag("save_memory_dialog_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
