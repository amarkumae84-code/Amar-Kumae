package com.example.ai.online

import com.example.memory.CloudMemoryRepository
import com.example.network.ApiClient
import com.example.network.NewsRepository
import com.example.network.NewsResult
import com.example.network.WeatherRepository
import com.example.network.WeatherResult
import com.example.security.ApiCategory
import com.example.security.SecureCredentialStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class AIConnectionTester(
    private val credentialStore: SecureCredentialStore,
    private val firebaseGeminiProvider: FirebaseGeminiProvider,
    private val customOnlineAIProvider: CustomOnlineAIProvider,
    private val weatherRepository: WeatherRepository,
    private val newsRepository: NewsRepository,
    private val cloudMemoryRepository: CloudMemoryRepository,
    private val client: OkHttpClient = ApiClient.createOkHttpClient()
) {
    suspend fun testProvider(category: ApiCategory): Result<String> {
        return when (category) {
            ApiCategory.AI -> {
                val cfg = credentialStore.getConfig(ApiCategory.AI)
                if (cfg.endpoint.isNotBlank() && cfg.hasApiKey) {
                    customOnlineAIProvider.testConnection()
                } else {
                    firebaseGeminiProvider.testConnection()
                }
            }
            ApiCategory.WEATHER -> {
                when (val res = weatherRepository.fetchCurrentWeather("New Delhi")) {
                    is WeatherResult.Success -> Result.success(
                        "Connected: ${res.report.locationName} ${res.report.temperatureCelsius}°C (${res.report.condition})"
                    )
                    is WeatherResult.SetupRequired -> {
                        credentialStore.updateConnectionResult(ApiCategory.WEATHER, false, res.message)
                        Result.failure(IllegalStateException(res.message))
                    }
                    is WeatherResult.Error -> Result.failure(IllegalStateException(res.message))
                }
            }
            ApiCategory.NEWS -> {
                when (val res = newsRepository.fetchHeadlines("general")) {
                    is NewsResult.Success -> Result.success("Connected: fetched ${res.articles.size} live headlines.")
                    is NewsResult.SetupRequired -> {
                        credentialStore.updateConnectionResult(ApiCategory.NEWS, false, res.message)
                        Result.failure(IllegalStateException(res.message))
                    }
                    is NewsResult.Error -> Result.failure(IllegalStateException(res.message))
                }
            }
            ApiCategory.CLOUD_MEMORY -> testCloudMemoryConnection()
        }
    }

    private suspend fun testCloudMemoryConnection(): Result<String> {
        val cfg = credentialStore.getConfig(ApiCategory.CLOUD_MEMORY)
        if (cfg.endpoint.isNotBlank()) {
            val apiKey = credentialStore.getDecryptedApiKey(ApiCategory.CLOUD_MEMORY)
            return withContext(Dispatchers.IO) {
                try {
                    val reqBuilder = Request.Builder().url(cfg.endpoint).get()
                    if (!apiKey.isNullOrBlank()) {
                        reqBuilder.addHeader("Authorization", "Bearer $apiKey")
                    }
                    client.newCall(reqBuilder.build()).execute().use { response ->
                        if (response.isSuccessful) {
                            credentialStore.updateConnectionResult(ApiCategory.CLOUD_MEMORY, true, null)
                            Result.success("Connected to custom cloud memory endpoint (HTTP ${response.code}).")
                        } else {
                            val err = "HTTP ${response.code}: ${response.message}"
                            credentialStore.updateConnectionResult(ApiCategory.CLOUD_MEMORY, false, err)
                            Result.failure(IllegalStateException(err))
                        }
                    }
                } catch (e: Exception) {
                    val err = e.localizedMessage ?: "Cloud endpoint unreachable"
                    credentialStore.updateConnectionResult(ApiCategory.CLOUD_MEMORY, false, err)
                    Result.failure(e)
                }
            }
        }

        // Default built-in Firebase Firestore cloud memory test
        return if (!cloudMemoryRepository.isUserAuthenticated()) {
            val msg = "Firebase Firestore requires Google Sign-In before syncing memories."
            credentialStore.updateConnectionResult(ApiCategory.CLOUD_MEMORY, false, msg)
            Result.failure(IllegalStateException(msg))
        } else {
            val fetchRes = cloudMemoryRepository.fetchAllCloudMemories()
            fetchRes.fold(
                onSuccess = { items ->
                    credentialStore.updateConnectionResult(ApiCategory.CLOUD_MEMORY, true, null)
                    Result.success("Firestore connected (${items.size} cloud memories readable).")
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Firestore access error"
                    credentialStore.updateConnectionResult(ApiCategory.CLOUD_MEMORY, false, msg)
                    Result.failure(err)
                }
            )
        }
    }
}
