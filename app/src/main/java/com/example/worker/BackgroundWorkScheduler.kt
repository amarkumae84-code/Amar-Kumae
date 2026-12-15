package com.example.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class BackgroundWorkSummary(
    val memorySyncState: String = "Not scheduled",
    val periodicRefreshState: String = "Not scheduled"
)

class BackgroundWorkScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun triggerImmediateMemorySync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<MemorySyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(UNIQUE_ONE_TIME_SYNC, ExistingWorkPolicy.REPLACE, request)
    }

    fun setPeriodicMemorySync(enabled: Boolean) {
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_SYNC)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<MemorySyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_SYNC,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun setPeriodicRefresh(enabled: Boolean) {
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_REFRESH)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<BackgroundRefreshWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_REFRESH,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun observeWorkSummary(): Flow<BackgroundWorkSummary> {
        return workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_PERIODIC_SYNC)
            .map { syncInfos ->
                val refreshInfos = try {
                    workManager.getWorkInfosForUniqueWork(UNIQUE_PERIODIC_REFRESH).get()
                } catch (_: Exception) {
                    emptyList<WorkInfo>()
                }
                BackgroundWorkSummary(
                    memorySyncState = syncInfos.firstOrNull()?.state?.name ?: "Disabled",
                    periodicRefreshState = refreshInfos.firstOrNull()?.state?.name ?: "Disabled"
                )
            }
    }

    companion object {
        const val UNIQUE_ONE_TIME_SYNC = "jarvis_one_time_memory_sync"
        const val UNIQUE_PERIODIC_SYNC = "jarvis_periodic_memory_sync"
        const val UNIQUE_PERIODIC_REFRESH = "jarvis_periodic_refresh"
    }
}
