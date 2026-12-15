package com.example.ui.tasks

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entities.TaskEntity
import com.example.data.entities.TaskStatus
import com.example.network.DateTimeProvider
import com.example.ui.JarvisViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JarvisGlassCard
import com.example.ui.components.JarvisSubTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral

@Composable
fun TaskCenterScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    var selectedFilter by remember { mutableStateOf<String?>(null) }

    val filteredTasks = remember(tasks, selectedFilter) {
        if (selectedFilter == null) tasks
        else tasks.filter { it.status == selectedFilter }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            JarvisSubTopBar(
                title = "Task Center",
                onBack = onBack,
                actions = {
                    if (tasks.any {
                            it.status == TaskStatus.COMPLETED.name ||
                                it.status == TaskStatus.FAILED.name ||
                                it.status == TaskStatus.CANCELLED.name
                        }
                    ) {
                        IconButton(
                            onClick = { viewModel.clearFinishedTasks() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_finished_tasks_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear finished tasks")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("task_center_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("All (${tasks.size})") }
                    )
                    TaskStatus.entries.forEach { status ->
                        FilterChip(
                            selected = selectedFilter == status.name,
                            onClick = { selectedFilter = status.name },
                            label = { Text(status.name) }
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.TaskAlt,
                        title = "No tasks in this view",
                        description = "Assistant commands, reminders, and Android system actions appear here with execution logs."
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    TaskItemCard(
                        task = task,
                        onRetry = { viewModel.retryTask(task.id) },
                        onCancel = { viewModel.cancelTask(task.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskItemCard(
    task: TaskEntity,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val statusColor = when (task.status) {
        TaskStatus.COMPLETED.name -> AuroraMint
        TaskStatus.RUNNING.name -> CyberCyan
        TaskStatus.PENDING.name -> SignalAmber
        TaskStatus.FAILED.name -> SignalCoral
        else -> MutedSlate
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
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(task.status, statusColor)
            }
            Text(text = task.description, style = MaterialTheme.typography.bodyMedium)
            if (!task.targetPayload.isNullOrBlank()) {
                Text(
                    text = "Target: ${task.targetPayload}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!task.resultMessage.isNullOrBlank()) {
                Text(
                    text = task.resultMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuroraMint
                )
            }
            if (!task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SignalCoral
                )
            }
            Text(
                text = "Updated: ${DateTimeProvider.formattedDateTime(task.updatedAtMillis)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (task.status == TaskStatus.FAILED.name || task.status == TaskStatus.PENDING.name) {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("retry_task_${task.id}")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (task.status == TaskStatus.PENDING.name) "Run Now" else "Retry")
                    }
                }
                if (task.status == TaskStatus.PENDING.name || task.status == TaskStatus.RUNNING.name) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("cancel_task_${task.id}")
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
