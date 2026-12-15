package com.example.network

import com.example.security.ApiCategory
import com.example.security.SecureCredentialStore
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class WeatherReport(
    val locationName: String,
    val temperatureCelsius: Double,
    val condition: String,
    val humidityPercent: Int,
    val windSpeedMps: Double,
    val forecastSummary: String?,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

sealed interface WeatherResult {
    data class Success(val report: WeatherReport) : WeatherResult
    data class SetupRequired(val message: String) : WeatherResult
    data class Error(val message: String) : WeatherResult
}

class WeatherRepository(
    private val credentialStore: SecureCredentialStore,
    private val client: OkHttpClient = ApiClient.createOkHttpClient()
) {
    suspend fun fetchCurrentWeather(city: String = "New Delhi"): WeatherResult = withContext(Dispatchers.IO) {
        val config = credentialStore.getConfig(ApiCategory.WEATHER)
        val apiKey = credentialStore.getDecryptedApiKey(ApiCategory.WEATHER)

        if (config.endpoint.isBlank() || apiKey.isNullOrBlank()) {
            return@withContext WeatherResult.SetupRequired(
                "Weather API key is not configured. Open API Settings to add your Weather API key."
            )
        }

        val baseUrl = config.endpoint.toHttpUrlOrNull()
            ?: return@withContext WeatherResult.Error("Invalid Weather API endpoint URL.")

        val requestUrl = baseUrl.newBuilder()
            .addQueryParameter("q", city.ifBlank { "New Delhi" })
            .addQueryParameter("appid", apiKey)
            .addQueryParameter("units", config.modelIdentifier.ifBlank { "metric" })
            .build()

        val request = Request.Builder()
            .url(requestUrl)
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = parseErrorMessage(body, "HTTP ${response.code}: ${response.message}")
                    credentialStore.updateConnectionResult(ApiCategory.WEATHER, false, errMsg)
                    return@withContext WeatherResult.Error(errMsg)
                }
                val json = JSONObject(body)
                val main = json.optJSONObject("main")
                    ?: return@withContext WeatherResult.Error("Unexpected weather response structure.")
                val weatherArr = json.optJSONArray("weather")
                val weatherObj = if (weatherArr != null && weatherArr.length() > 0) weatherArr.getJSONObject(0) else null
                val wind = json.optJSONObject("wind")

                val report = WeatherReport(
                    locationName = json.optString("name", city),
                    temperatureCelsius = main.optDouble("temp", Double.NaN),
                    condition = weatherObj?.optString("description", "Unknown")
                        ?.replaceFirstChar { it.uppercase() } ?: "Unknown",
                    humidityPercent = main.optInt("humidity", 0),
                    windSpeedMps = wind?.optDouble("speed", 0.0) ?: 0.0,
                    forecastSummary = weatherObj?.optString("main")
                )
                if (report.temperatureCelsius.isNaN()) {
                    return@withContext WeatherResult.Error("Weather payload missing temperature field.")
                }
                credentialStore.updateConnectionResult(ApiCategory.WEATHER, true, null)
                WeatherResult.Success(report)
            }
        } catch (e: IOException) {
            val msg = "Network error while fetching weather: ${e.localizedMessage ?: "Timeout or offline"}"
            credentialStore.updateConnectionResult(ApiCategory.WEATHER, false, msg)
            WeatherResult.Error(msg)
        } catch (e: Exception) {
            val msg = "Failed to parse weather data: ${e.localizedMessage ?: "Invalid response"}"
            credentialStore.updateConnectionResult(ApiCategory.WEATHER, false, msg)
            WeatherResult.Error(msg)
        }
    }

    private fun parseErrorMessage(body: String, fallback: String): String {
        return try {
            val obj = JSONObject(body)
            obj.optString("message").takeIf { it.isNotBlank() } ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }
}
