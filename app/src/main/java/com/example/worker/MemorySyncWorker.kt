package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.database.AppDatabase
import com.example.memory.CloudMemoryRepository
import com.example.memory.MemoryManager
import com.example.memory.MemoryRepository
import com.example.settings.SettingsRepository
import kotlinx.coroutines.flow.first

class MemorySyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val localRepo = MemoryRepository(db.memoryDao(), db.conversationDao(), db.messageDao())
        val cloudRepo = CloudMemoryRepository(applicationContext)
        val settingsRepo = SettingsRepository(applicationContext)
        val settings = settingsRepo.settingsFlow.first()

        if (!settings.cloudSyncEnabled) {
            return Result.success()
        }
        if (!cloudRepo.isUserAuthenticated()) {
            return Result.failure()
        }

        val manager = MemoryManager(localRepo, cloudRepo, settingsRepo)
        val syncResult = manager.syncPendingAndPull()
        return syncResult.fold(
            onSuccess = { Result.success() },
            onFailure = {
                if (runAttemptCount < 3) Result.retry() else Result.failure()
            }
        )
    }
}
