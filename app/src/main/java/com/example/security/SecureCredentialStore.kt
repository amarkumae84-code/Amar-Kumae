package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class ApiCategory {
    AI,
    WEATHER,
    NEWS,
    CLOUD_MEMORY
}

@Serializable
enum class ConnectionStatus {
    NOT_CONFIGURED,
    SAVED_UNTESTED,
    CONNECTED,
    ERROR
}

@Serializable
data class ApiProviderConfig(
    val category: ApiCategory,
    val providerName: String = "",
    val endpoint: String = "",
    val modelIdentifier: String = "",
    val hasApiKey: Boolean = false,
    val status: ConnectionStatus = ConnectionStatus.NOT_CONFIGURED,
    val lastError: String? = null,
    val lastTestedAtMillis: Long? = null
)

class SecureCredentialStore(
    context: Context,
    private val cipher: TextCipher = AndroidKeystoreEncryptionManager()
) {
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _configs = MutableStateFlow(loadAllConfigs())
    val configsFlow: Flow<Map<ApiCategory, ApiProviderConfig>> = _configs.asStateFlow()

    fun getAllConfigs(): Map<ApiCategory, ApiProviderConfig> = _configs.value

    fun getConfig(category: ApiCategory): ApiProviderConfig =
        _configs.value[category] ?: defaultConfig(category)

    fun saveConfig(
        category: ApiCategory,
        providerName: String,
        endpoint: String,
        modelIdentifier: String,
        rawApiKey: String?
    ): Result<ApiProviderConfig> {
        return try {
            val trimmedEndpoint = endpoint.trim()
            if (trimmedEndpoint.isNotEmpty() && !trimmedEndpoint.startsWith("https://")) {
                return Result.failure(IllegalArgumentException("Endpoint must use HTTPS for security."))
            }

            val existingKey = readDecryptedApiKey(category)
            val keyToStore = rawApiKey?.trim()?.takeIf { it.isNotEmpty() } ?: existingKey
            if (!keyToStore.isNullOrEmpty()) {
                val encrypted = cipher.encrypt(keyToStore)
                prefs.edit().putString(apiKeyPrefKey(category), encrypted).commit()
            }

            val updated = ApiProviderConfig(
                category = category,
                providerName = providerName.trim(),
                endpoint = trimmedEndpoint,
                modelIdentifier = modelIdentifier.trim(),
                hasApiKey = !keyToStore.isNullOrEmpty(),
                status = if (!keyToStore.isNullOrEmpty() || trimmedEndpoint.isNotEmpty()) {
                    ConnectionStatus.SAVED_UNTESTED
                } else {
                    ConnectionStatus.NOT_CONFIGURED
                },
                lastError = null,
                lastTestedAtMillis = null
            )
            persistMetadata(updated)
            Result.success(updated)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save encrypted credential metadata for $category", e)
            Result.failure(e)
        }
    }

    fun getDecryptedApiKey(category: ApiCategory): String? = readDecryptedApiKey(category)

    fun updateConnectionResult(
        category: ApiCategory,
        connected: Boolean,
        errorMessage: String?,
        testedAtMillis: Long = System.currentTimeMillis()
    ) {
        val current = getConfig(category)
        val updated = current.copy(
            status = if (connected) ConnectionStatus.CONNECTED else ConnectionStatus.ERROR,
            lastError = if (connected) null else (errorMessage ?: "Connection test failed"),
            lastTestedAtMillis = testedAtMillis
        )
        persistMetadata(updated)
    }

    fun removeConfig(category: ApiCategory) {
        prefs.edit()
            .remove(apiKeyPrefKey(category))
            .remove(metaPrefKey(category))
            .commit()
        val updatedMap = _configs.value.toMutableMap()
        updatedMap[category] = defaultConfig(category)
        _configs.value = updatedMap
    }

    fun clearAllSecrets() {
        prefs.edit().clear().commit()
        _configs.value = ApiCategory.entries.associateWith { defaultConfig(it) }
    }

    private fun readDecryptedApiKey(category: ApiCategory): String? {
        val encrypted = prefs.getString(apiKeyPrefKey(category), null) ?: return null
        return try {
            cipher.decrypt(encrypted)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt key for $category", e)
            null
        }
    }

    private fun persistMetadata(config: ApiProviderConfig) {
        val serialized = json.encodeToString(config)
        prefs.edit().putString(metaPrefKey(config.category), serialized).commit()
        val updatedMap = _configs.value.toMutableMap()
        updatedMap[config.category] = config
        _configs.value = updatedMap
    }

    private fun loadAllConfigs(): Map<ApiCategory, ApiProviderConfig> {
        return ApiCategory.entries.associateWith { category ->
            val raw = prefs.getString(metaPrefKey(category), null)
            val parsed = if (raw != null) {
                try {
                    json.decodeFromString<ApiProviderConfig>(raw)
                } catch (_: Exception) {
                    defaultConfig(category)
                }
            } else {
                defaultConfig(category)
            }
            val keyExists = !prefs.getString(apiKeyPrefKey(category), null).isNullOrEmpty()
            parsed.copy(hasApiKey = keyExists)
        }
    }

    private fun defaultConfig(category: ApiCategory): ApiProviderConfig = when (category) {
        ApiCategory.AI -> ApiProviderConfig(
            category = ApiCategory.AI,
            providerName = "Custom OpenAI-Compatible",
            endpoint = "",
            modelIdentifier = ""
        )
        ApiCategory.WEATHER -> ApiProviderConfig(
            category = ApiCategory.WEATHER,
            providerName = "OpenWeatherMap",
            endpoint = "https://api.openweathermap.org/data/2.5/weather",
            modelIdentifier = "metric"
        )
        ApiCategory.NEWS -> ApiProviderConfig(
            category = ApiCategory.NEWS,
            providerName = "GNews / NewsAPI",
            endpoint = "https://gnews.io/api/v4/top-headlines",
            modelIdentifier = "in"
        )
        ApiCategory.CLOUD_MEMORY -> ApiProviderConfig(
            category = ApiCategory.CLOUD_MEMORY,
            providerName = "Custom Cloud Memory Endpoint",
            endpoint = "",
            modelIdentifier = "v1"
        )
    }

    private fun apiKeyPrefKey(category: ApiCategory) = "enc_key_${category.name}"
    private fun metaPrefKey(category: ApiCategory) = "meta_${category.name}"

    companion object {
        private const val TAG = "SecureCredentialStore"
        private const val PREFS_NAME = "jarvis_secure_credentials"
    }
}
