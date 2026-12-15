package com.example.di

import android.content.Context
import com.example.R
import com.example.ai.AIProviderRouter
import com.example.ai.AIResponseRepository
import com.example.ai.local.AndroidLocalModelRuntime
import com.example.ai.local.DeviceCapabilityDetector
import com.example.ai.local.LocalInferenceEngine
import com.example.ai.local.LocalModelManager
import com.example.ai.local.ModelCompatibilityChecker
import com.example.ai.local.ModelDownloadManager
import com.example.ai.local.ModelStatusRepository
import com.example.ai.online.AIConnectionTester
import com.example.ai.online.CustomOnlineAIProvider
import com.example.ai.online.FirebaseGeminiProvider
import com.example.android.AndroidActionManager
import com.example.android.AndroidIntentResolver
import com.example.android.NotificationHelper
import com.example.android.PermissionManager
import com.example.database.AppDatabase
import com.example.diagnostics.DiagnosticsCollector
import com.example.memory.CloudMemoryRepository
import com.example.memory.MemoryManager
import com.example.memory.MemoryRepository
import com.example.network.ApiClient
import com.example.network.NetworkMonitor
import com.example.network.NewsRepository
import com.example.network.WeatherRepository
import com.example.security.SecureCredentialStore
import com.example.settings.SettingsRepository
import com.example.tasks.TaskConfirmationManager
import com.example.tasks.TaskExecutionRepository
import com.example.tasks.TaskExecutor
import com.example.voice.SpeechRecognitionManager
import com.example.voice.TextToSpeechManager
import com.example.voice.VoiceInputManager
import com.example.voice.VoicePermissionManager
import com.example.voice.VoicePlaybackController
import com.example.voice.VoiceSettingsRepository
import com.example.worker.BackgroundWorkScheduler
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val credentialStore: SecureCredentialStore by lazy { SecureCredentialStore(appContext) }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(appContext) }
    val okHttpClient by lazy { ApiClient.createOkHttpClient() }

    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val cloudMemoryRepository: CloudMemoryRepository by lazy { CloudMemoryRepository(firestore) }
    val memoryRepository: MemoryRepository by lazy {
        MemoryRepository(database.memoryDao(), database.conversationDao(), database.messageDao())
    }
    val memoryManager: MemoryManager by lazy {
        MemoryManager(memoryRepository, cloudMemoryRepository, settingsRepository)
    }

    val capabilityDetector: DeviceCapabilityDetector by lazy { DeviceCapabilityDetector(appContext) }
    val compatibilityChecker: ModelCompatibilityChecker by lazy { ModelCompatibilityChecker() }
    val localModelRuntime: AndroidLocalModelRuntime by lazy {
        AndroidLocalModelRuntime(appContext, capabilityDetector)
    }
    val modelDownloadManager: ModelDownloadManager by lazy {
        ModelDownloadManager(appContext, capabilityDetector, okHttpClient)
    }
    val modelStatusRepository: ModelStatusRepository by lazy { ModelStatusRepository(settingsRepository) }
    val localModelManager: LocalModelManager by lazy {
        LocalModelManager(
            capabilityDetector,
            compatibilityChecker,
            localModelRuntime,
            modelDownloadManager,
            modelStatusRepository,
            settingsRepository
        )
    }
    val localInferenceEngine: LocalInferenceEngine by lazy {
        LocalInferenceEngine(localModelManager, localModelRuntime)
    }

    val firebaseGeminiProvider: FirebaseGeminiProvider by lazy {
        FirebaseGeminiProvider(networkMonitor)
    }
    val customOnlineAIProvider: CustomOnlineAIProvider by lazy {
        CustomOnlineAIProvider(credentialStore, networkMonitor, okHttpClient)
    }
    val aiProviderRouter: AIProviderRouter by lazy {
        AIProviderRouter(
            localInferenceEngine,
            firebaseGeminiProvider,
            customOnlineAIProvider,
            settingsRepository,
            networkMonitor
        )
    }
    val aiResponseRepository: AIResponseRepository by lazy {
        AIResponseRepository(aiProviderRouter, memoryManager, memoryRepository, settingsRepository)
    }

    val weatherRepository: WeatherRepository by lazy { WeatherRepository(credentialStore, okHttpClient) }
    val newsRepository: NewsRepository by lazy { NewsRepository(credentialStore, okHttpClient) }
    val aiConnectionTester: AIConnectionTester by lazy {
        AIConnectionTester(
            credentialStore,
            firebaseGeminiProvider,
            customOnlineAIProvider,
            weatherRepository,
            newsRepository,
            cloudMemoryRepository,
            okHttpClient
        )
    }

    val voicePermissionManager: VoicePermissionManager by lazy { VoicePermissionManager(appContext) }
    val voiceSettingsRepository: VoiceSettingsRepository by lazy { VoiceSettingsRepository(settingsRepository) }
    val speechRecognitionManager: SpeechRecognitionManager by lazy { SpeechRecognitionManager(appContext) }
    val textToSpeechManager: TextToSpeechManager by lazy { TextToSpeechManager(appContext) }
    val voiceInputManager: VoiceInputManager by lazy {
        VoiceInputManager(speechRecognitionManager, voicePermissionManager)
    }
    val voicePlaybackController: VoicePlaybackController by lazy {
        VoicePlaybackController(textToSpeechManager)
    }

    val permissionManager: PermissionManager by lazy { PermissionManager(appContext) }
    val notificationHelper: NotificationHelper by lazy { NotificationHelper(appContext) }
    val intentResolver: AndroidIntentResolver by lazy { AndroidIntentResolver(appContext) }
    val actionManager: AndroidActionManager by lazy {
        AndroidActionManager(appContext, intentResolver, notificationHelper)
    }
    val taskConfirmationManager: TaskConfirmationManager by lazy { TaskConfirmationManager() }
    val taskExecutionRepository: TaskExecutionRepository by lazy {
        TaskExecutionRepository(database.taskDao())
    }
    val taskExecutor: TaskExecutor by lazy {
        TaskExecutor(taskExecutionRepository, actionManager)
    }

    val backgroundWorkScheduler: BackgroundWorkScheduler by lazy { BackgroundWorkScheduler(appContext) }
    val diagnosticsCollector: DiagnosticsCollector by lazy {
        DiagnosticsCollector(
            localModelManager,
            networkMonitor,
            permissionManager,
            speechRecognitionManager,
            textToSpeechManager,
            credentialStore,
            cloudMemoryRepository
        )
    }
}
