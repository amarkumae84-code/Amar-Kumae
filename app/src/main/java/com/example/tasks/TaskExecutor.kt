package com.example.tasks

import com.example.android.ActionExecutionResult
import com.example.android.AndroidActionManager
import com.example.data.entities.TaskEntity
import com.example.data.entities.TaskStatus
import com.example.database.TaskDao
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class TaskExecutionRepository(
    private val taskDao: TaskDao
) {
    fun observeAllTasks(): Flow<List<TaskEntity>> = taskDao.observeAllTasks()

    suspend fun createTask(
        title: String,
        description: String,
        actionType: AndroidActionType,
        targetPayload: String?,
        requiresConfirmation: Boolean
    ): TaskEntity {
        val now = System.currentTimeMillis()
        val task = TaskEntity(
            id = "task_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            title = title,
            description = description,
            actionType = actionType.name,
            targetPayload = targetPayload,
            status = TaskStatus.PENDING.name,
            requiresConfirmation = requiresConfirmation,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        taskDao.upsert(task)
        return task
    }

    suspend fun updateStatus(
        taskId: String,
        status: TaskStatus,
        resultMessage: String? = null,
        errorMessage: String? = null
    ) {
        val existing = taskDao.getById(taskId) ?: return
        taskDao.upsert(
            existing.copy(
                status = status.name,
                resultMessage = resultMessage,
                errorMessage = errorMessage,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun getTask(taskId: String): TaskEntity? = taskDao.getById(taskId)

    suspend fun deleteTask(taskId: String) = taskDao.deleteById(taskId)

    suspend fun clearFinished() = taskDao.clearFinishedTasks()
}

class TaskExecutor(
    private val taskRepository: TaskExecutionRepository,
    private val actionManager: AndroidActionManager
) {
    suspend fun executeTask(taskId: String): ActionExecutionResult {
        val task = taskRepository.getTask(taskId)
            ?: return ActionExecutionResult.Unavailable("Task not found.")
        val actionType = AndroidActionType.entries.firstOrNull { it.name == task.actionType }
            ?: return ActionExecutionResult.Unavailable("Unsupported action type: ${task.actionType}")

        taskRepository.updateStatus(taskId, TaskStatus.RUNNING)
        val result = actionManager.executeAction(actionType, task.targetPayload)
        when (result) {
            is ActionExecutionResult.Success -> {
                taskRepository.updateStatus(taskId, TaskStatus.COMPLETED, resultMessage = result.message)
            }
            is ActionExecutionResult.RequiresUiPicker -> {
                taskRepository.updateStatus(
                    taskId,
                    TaskStatus.COMPLETED,
                    resultMessage = "Opened system picker (${result.pickerType})."
                )
            }
            is ActionExecutionResult.Unavailable -> {
                taskRepository.updateStatus(taskId, TaskStatus.FAILED, errorMessage = result.message)
            }
        }
        return result
    }

    suspend fun cancelTask(taskId: String) {
        taskRepository.updateStatus(taskId, TaskStatus.CANCELLED, errorMessage = "Cancelled by user.")
    }

    suspend fun retryTask(taskId: String): ActionExecutionResult {
        val task = taskRepository.getTask(taskId)
            ?: return ActionExecutionResult.Unavailable("Task no longer exists.")
        taskRepository.updateStatus(task.id, TaskStatus.PENDING, errorMessage = null, resultMessage = null)
        return executeTask(task.id)
    }
}
