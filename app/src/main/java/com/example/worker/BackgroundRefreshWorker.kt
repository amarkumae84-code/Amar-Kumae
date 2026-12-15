package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.android.NotificationHelper
import com.example.network.WeatherRepository
import com.example.network.WeatherResult
import com.example.security.SecureCredentialStore
import com.example.settings.SettingsRepository
import kotlinx.coroutines.flow.first

class BackgroundRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext).settingsFlow.first()
        if (!settings.backgroundRefreshEnabled || !settings.assistantPoweredOn) {
            return Result.success()
        }

        val credentialStore = SecureCredentialStore(applicationContext)
        val weatherRepo = WeatherRepository(credentialStore)
        val weatherRes = weatherRepo.fetchCurrentWeather("New Delhi")

        if (weatherRes is WeatherResult.Success && settings.remindersNotificationsEnabled) {
            val report = weatherRes.report
            NotificationHelper(applicationContext).showNotification(
                title = "JARVIS Briefing • ${report.locationName}",
                body = "${report.temperatureCelsius}°C • ${report.condition} • Humidity ${report.humidityPercent}%",
                notificationId = 4001
            )
        }
        return when (weatherRes) {
            is WeatherResult.Success, is WeatherResult.SetupRequired -> Result.success()
            is WeatherResult.Error -> if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}
