package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AiOperatingMode(val label: String, val description: String) {
    AUTOMATIC("Automatic Mode", "Tries local model first, then falls back to online AI when internet and credentials are available."),
    LOCAL_ONLY("Local Mode", "Runs exclusively on-device using installed local model and device commands."),
    ONLINE_ONLY("Online Mode", "Uses configured online AI provider (Firebase AI Logic or custom endpoint)."),
    OFFLINE_LIMITED("Offline Limited Mode", "Offline assistant utilities, device intents, tasks, and local memory without generative AI.")
}

enum class CharacterVisualPreset(val displayName: String) {
    AURORA_CYAN("Aurora Cyan"),
    NEBULA_VIOLET("Nebula Violet"),
    EMERALD_PULSE("Emerald Pulse")
}

data class JarvisSettings(
    val assistantPoweredOn: Boolean = true,
    val aiOperatingMode: AiOperatingMode = AiOperatingMode.AUTOMATIC,
    val preferredLanguage: String = "hi-IN",
    val selectedVoiceName: String? = null,
    val speechSpeed: Float = 1.0f,
    val speechVolume: Float = 1.0f,
    val cloudSyncEnabled: Boolean = false,
    val autoSyncConversations: Boolean = false,
    val characterPreset: CharacterVisualPreset = CharacterVisualPreset.AURORA_CYAN,
    val characterMotionIntensity: Float = 1.0f,
    val lipSyncEnabled: Boolean = true,
    val backgroundSyncEnabled: Boolean = false,
    val backgroundRefreshEnabled: Boolean = false,
    val remindersNotificationsEnabled: Boolean = true,
    val requireActionConfirmation: Boolean = true,
    val darkThemeEnabled: Boolean = true,
    val localModelPath: String? = null,
    val localModelName: String? = null,
    val localModelVerified: Boolean = false,
    val localModelSha256: String? = null
)

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ASSISTANT_POWERED_ON = booleanPreferencesKey("assistant_powered_on")
        val AI_MODE = stringPreferencesKey("ai_operating_mode")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val SELECTED_VOICE = stringPreferencesKey("selected_voice_name")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val SPEECH_VOLUME = floatPreferencesKey("speech_volume")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val AUTO_SYNC_CONVERSATIONS = booleanPreferencesKey("auto_sync_conversations")
        val CHARACTER_PRESET = stringPreferencesKey("character_preset")
        val CHARACTER_MOTION = floatPreferencesKey("character_motion_intensity")
        val LIP_SYNC_ENABLED = booleanPreferencesKey("lip_sync_enabled")
        val BG_SYNC_ENABLED = booleanPreferencesKey("bg_sync_enabled")
        val BG_REFRESH_ENABLED = booleanPreferencesKey("bg_refresh_enabled")
        val REMINDERS_NOTIFICATIONS = booleanPreferencesKey("reminders_notifications_enabled")
        val REQUIRE_CONFIRMATION = booleanPreferencesKey("require_action_confirmation")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val LOCAL_MODEL_PATH = stringPreferencesKey("local_model_path")
        val LOCAL_MODEL_NAME = stringPreferencesKey("local_model_name")
        val LOCAL_MODEL_VERIFIED = booleanPreferencesKey("local_model_verified")
        val LOCAL_MODEL_SHA256 = stringPreferencesKey("local_model_sha256")
    }

    val settingsFlow: Flow<JarvisSettings> = context.applicationContext.jarvisDataStore.data.map { prefs ->
        JarvisSettings(
            assistantPoweredOn = prefs[Keys.ASSISTANT_POWERED_ON] ?: true,
            aiOperatingMode = AiOperatingMode.entries.firstOrNull { it.name == prefs[Keys.AI_MODE] }
                ?: AiOperatingMode.AUTOMATIC,
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "hi-IN",
            selectedVoiceName = prefs[Keys.SELECTED_VOICE],
            speechSpeed = (prefs[Keys.SPEECH_SPEED] ?: 1.0f).coerceIn(0.6f, 1.6f),
            speechVolume = (prefs[Keys.SPEECH_VOLUME] ?: 1.0f).coerceIn(0.0f, 1.0f),
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: false,
            autoSyncConversations = prefs[Keys.AUTO_SYNC_CONVERSATIONS] ?: false,
            characterPreset = CharacterVisualPreset.entries.firstOrNull { it.name == prefs[Keys.CHARACTER_PRESET] }
                ?: CharacterVisualPreset.AURORA_CYAN,
            characterMotionIntensity = (prefs[Keys.CHARACTER_MOTION] ?: 1.0f).coerceIn(0.2f, 1.5f),
            lipSyncEnabled = prefs[Keys.LIP_SYNC_ENABLED] ?: true,
            backgroundSyncEnabled = prefs[Keys.BG_SYNC_ENABLED] ?: false,
            backgroundRefreshEnabled = prefs[Keys.BG_REFRESH_ENABLED] ?: false,
            remindersNotificationsEnabled = prefs[Keys.REMINDERS_NOTIFICATIONS] ?: true,
            requireActionConfirmation = prefs[Keys.REQUIRE_CONFIRMATION] ?: true,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            localModelPath = prefs[Keys.LOCAL_MODEL_PATH],
            localModelName = prefs[Keys.LOCAL_MODEL_NAME],
            localModelVerified = prefs[Keys.LOCAL_MODEL_VERIFIED] ?: false,
            localModelSha256 = prefs[Keys.LOCAL_MODEL_SHA256]
        )
    }

    suspend fun setAssistantPoweredOn(enabled: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.ASSISTANT_POWERED_ON] = enabled }
    }

    suspend fun setAiOperatingMode(mode: AiOperatingMode) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.AI_MODE] = mode.name }
    }

    suspend fun setPreferredLanguage(langTag: String) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = langTag }
    }

    suspend fun setSelectedVoiceName(voiceName: String?) {
        context.applicationContext.jarvisDataStore.edit {
            if (voiceName.isNullOrBlank()) it.remove(Keys.SELECTED_VOICE)
            else it[Keys.SELECTED_VOICE] = voiceName
        }
    }

    suspend fun setSpeechSpeed(speed: Float) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.SPEECH_SPEED] = speed.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setSpeechVolume(volume: Float) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.SPEECH_VOLUME] = volume.coerceIn(0.0f, 1.0f) }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
    }

    suspend fun setAutoSyncConversations(enabled: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.AUTO_SYNC_CONVERSATIONS] = enabled }
    }

    suspend fun setCharacterPreset(preset: CharacterVisualPreset) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.CHARACTER_PRESET] = preset.name }
    }

    suspend fun setCharacterMotionIntensity(intensity: Float) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.CHARACTER_MOTION] = intensity.coerceIn(0.2f, 1.5f) }
    }

    suspend fun setLipSyncEnabled(enabled: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.LIP_SYNC_ENABLED] = enabled }
    }

    suspend fun setBackgroundSyncEnabled(enabled: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.BG_SYNC_ENABLED] = enabled }
    }

    suspend fun setBackgroundRefreshEnabled(enabled: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.BG_REFRESH_ENABLED] = enabled }
    }

    suspend fun setRemindersNotificationsEnabled(enabled: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.REMINDERS_NOTIFICATIONS] = enabled }
    }

    suspend fun setRequireActionConfirmation(require: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.REQUIRE_CONFIRMATION] = require }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.applicationContext.jarvisDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setLocalModelInfo(path: String?, name: String?, verified: Boolean, sha256: String?) {
        context.applicationContext.jarvisDataStore.edit {
            if (path == null) it.remove(Keys.LOCAL_MODEL_PATH) else it[Keys.LOCAL_MODEL_PATH] = path
            if (name == null) it.remove(Keys.LOCAL_MODEL_NAME) else it[Keys.LOCAL_MODEL_NAME] = name
            it[Keys.LOCAL_MODEL_VERIFIED] = verified
            if (sha256 == null) it.remove(Keys.LOCAL_MODEL_SHA256) else it[Keys.LOCAL_MODEL_SHA256] = sha256
        }
    }
}
