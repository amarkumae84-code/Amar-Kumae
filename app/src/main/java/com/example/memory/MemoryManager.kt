package com.example.memory

import com.example.data.entities.MemoryCategory
import com.example.data.entities.MemoryEntity
import com.example.data.entities.MemorySource
import com.example.data.entities.SyncState
import com.example.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class SyncReport(
    val uploadedCount: Int,
    val downloadedCount: Int,
    val failedCount: Int,
    val message: String
)

class MemoryManager(
    private val localRepo: MemoryRepository,
    private val cloudRepo: CloudMemoryRepository,
    private val settingsRepo: SettingsRepository
) {
    fun observeMemories(): Flow<List<MemoryEntity>> = localRepo.observeAllMemories()

    fun searchMemories(query: String): Flow<List<MemoryEntity>> = localRepo.searchMemories(query)

    suspend fun saveUserApprovedMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        source: MemorySource = MemorySource.USER
    ): Result<MemoryEntity> {
        val settings = settingsRepo.settingsFlow.first()
        val result = localRepo.saveMemory(
            title = title,
            content = content,
            category = category,
            source = source,
            approved = true,
            cloudSyncEnabled = settings.cloudSyncEnabled
        )
        val saved = result.getOrNull() ?: return result
        if (settings.cloudSyncEnabled && cloudRepo.isUserAuthenticated()) {
            val cloudResult = cloudRepo.upsertMemory(saved)
            localRepo.markSyncResult(
                saved.id,
                synced = cloudResult.isSuccess,
                error = cloudResult.exceptionOrNull()?.localizedMessage
            )
        }
        return Result.success(saved)
    }

    suspend fun editMemory(
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory
    ): Result<MemoryEntity> {
        val settings = settingsRepo.settingsFlow.first()
        val result = localRepo.updateMemory(
            memoryId = memoryId,
            title = title,
            content = content,
            category = category,
            cloudSyncEnabled = settings.cloudSyncEnabled
        )
        val updated = result.getOrNull() ?: return result
        if (settings.cloudSyncEnabled && cloudRepo.isUserAuthenticated()) {
            val cloudResult = cloudRepo.upsertMemory(updated)
            localRepo.markSyncResult(
                updated.id,
                synced = cloudResult.isSuccess,
                error = cloudResult.exceptionOrNull()?.localizedMessage
            )
        }
        return Result.success(updated)
    }

    suspend fun deleteMemory(memoryId: String, alsoDeleteFromCloud: Boolean): Result<Unit> {
        localRepo.deleteLocalMemory(memoryId)
        if (alsoDeleteFromCloud && cloudRepo.isUserAuthenticated()) {
            return cloudRepo.deleteMemory(memoryId)
        }
        return Result.success(Unit)
    }

    suspend fun syncPendingAndPull(): Result<SyncReport> {
        val settings = settingsRepo.settingsFlow.first()
        if (!settings.cloudSyncEnabled) {
            return Result.failure(IllegalStateException("Cloud memory sync is disabled in Privacy/Memory settings."))
        }
        if (!cloudRepo.isUserAuthenticated()) {
            return Result.failure(IllegalStateException("Sign in with Google to synchronize memories with Firestore."))
        }

        val allToPush = localRepo.getPendingSyncMemories()
        var uploaded = 0
        var failed = 0
        for (mem in allToPush) {
            val res = cloudRepo.upsertMemory(mem)
            if (res.isSuccess) {
                localRepo.markSyncResult(mem.id, synced = true, error = null)
                uploaded++
            } else {
                localRepo.markSyncResult(
                    mem.id,
                    synced = false,
                    error = res.exceptionOrNull()?.localizedMessage ?: "Sync error"
                )
                failed++
            }
        }

        val pullResult = cloudRepo.fetchAllCloudMemories()
        var downloaded = 0
        if (pullResult.isSuccess) {
            val cloudItems = pullResult.getOrDefault(emptyList())
            for (cloudItem in cloudItems) {
                localRepo.upsertFromCloud(cloudItem)
                downloaded++
            }
        } else {
            return Result.failure(pullResult.exceptionOrNull() ?: IllegalStateException("Cloud fetch failed"))
        }

        return Result.success(
            SyncReport(
                uploadedCount = uploaded,
                downloadedCount = downloaded,
                failedCount = failed,
                message = "Synced: $uploaded uploaded, $downloaded pulled, $failed failed."
            )
        )
    }

    suspend fun buildContextPromptSummary(limit: Int = 6): String {
        val memories = localRepo.observeAllMemories().first()
            .filter { it.approved && it.syncState != SyncState.SYNC_FAILED.name }
            .take(limit)
        if (memories.isEmpty()) return ""
        return memories.joinToString(separator = "\n") { "- [${it.category}] ${it.title}: ${it.content}" }
    }
}
