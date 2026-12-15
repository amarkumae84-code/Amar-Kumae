package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiEngineSource
import com.example.ai.AiGenerationResult
import com.example.ai.DeviceCapabilities
import com.example.ai.LocalModelStatus
import com.example.ai.ModelCompatibilityReport
import com.example.android.ActionExecutionResult
import com.example.android.LaunchableAppInfo
import com.example.android.PermissionSnapshot
import com.example.character.CharacterController
import com.example.character.CharacterState
import com.example.data.entities.ConversationEntity
import com.example.data.entities.MemoryCategory
import com.example.data.entities.MemoryEntity
import com.example.data.entities.MemorySource
import com.example.data.entities.MessageEntity
import com.example.data.entities.TaskEntity
import com.example.data.entities.TaskStatus
import com.example.di.AppContainer
import com.example.diagnostics.SystemDiagnosticsReport
import com.example.memory.CloudMemory
import com.example.network.DateTimeProvider
import com.example.network.NetworkStatus
import com.example.network.NewsResult
import com.example.network.WeatherResult
import com.example.security.ApiCategory
import com.example.security.ApiProviderConfig
import com.example.settings.AiOperatingMode
import com.example.settings.CharacterVisualPreset
import com.example.settings.JarvisSettings
import com.example.tasks.AndroidActionType
import com.example.tasks.CommandParser
import com.example.tasks.ParsedCommand
import com.example.tasks.PendingActionConfirmation
import com.example.voice.SpeechRecognitionState
import com.example.voice.TtsStatusState
import com.example.worker.BackgroundWorkSummary
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudMemoriesUiState {
    data object SignedOut : CloudMemoriesUiState
    data object Loading : CloudMemoriesUiState
    data class Success(val items: List<CloudMemory>) : CloudMemoriesUiState
    data class Error(val message: String) : CloudMemoriesUiState
}

class JarvisViewModel(
    private val container: AppContainer,
    val currentUserId: String?
) : ViewModel() {

    val characterController = CharacterController(viewModelScope)

    val settings: StateFlow<JarvisSettings> = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), JarvisSettings())

    val networkStatus: StateFlow<NetworkStatus> = container.networkMonitor.status

    val modelStatus: StateFlow<LocalModelStatus> = container.localModelManager.modelStatus

    val speechState: StateFlow<SpeechRecognitionState> = container.voiceInputManager.recognitionState

    val ttsState: StateFlow<TtsStatusState> = container.voicePlaybackController.ttsState

    val apiConfigs: StateFlow<Map<ApiCategory, ApiProviderConfig>> =
        container.credentialStore.configsFlow.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            container.credentialStore.getAllConfigs()
        )

    val tasks: StateFlow<List<TaskEntity>> = container.taskExecutionRepository.observeAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = container.memoryRepository.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeConversationId = MutableStateFlow(DEFAULT_CONVERSATION_ID)
    val activeConversationId: StateFlow<String> = _activeConversationId.asStateFlow()

    val messages: StateFlow<List<MessageEntity>> = combine(
        _activeConversationId,
        container.memoryRepository.observeConversations()
    ) { convId, _ -> convId }
        .let { idFlow ->
            MutableStateFlow<List<MessageEntity>>(emptyList()).also { outFlow ->
                viewModelScope.launch {
                    var collectorJob: Job? = null
                    idFlow.collect { convId ->
                        collectorJob?.cancel()
                        collectorJob = launch {
                            container.memoryRepository.observeMessages(convId).collect { list ->
                                outFlow.value = list
                            }
                        }
                    }
                }
            }
        }

    private val _memorySearchQuery = MutableStateFlow("")
    val memorySearchQuery: StateFlow<String> = _memorySearchQuery.asStateFlow()

    val memories: StateFlow<List<MemoryEntity>> = combine(
        container.memoryManager.observeMemories(),
        _memorySearchQuery
    ) { all, q ->
        if (q.isBlank()) all
        else all.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.content.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Auth-gated cloud memory observation: never attaches Firestore listener when currentUserId == null
    val cloudMemoriesState: StateFlow<CloudMemoriesUiState> =
        if (currentUserId.isNullOrBlank()) {
            MutableStateFlow(CloudMemoriesUiState.SignedOut)
        } else {
            container.cloudMemoryRepository.observeCloudMemories()
                .map<List<CloudMemory>, CloudMemoriesUiState> { CloudMemoriesUiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing cloud memories", rootError)
                    emit(CloudMemoriesUiState.Error(rootError.message ?: "Failed to sync cloud memories"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudMemoriesUiState.Loading)
        }

    val pendingConfirmation: StateFlow<PendingActionConfirmation?> =
        container.taskConfirmationManager.pendingConfirmation

    val workSummary: StateFlow<BackgroundWorkSummary> =
        container.backgroundWorkScheduler.observeWorkSummary()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BackgroundWorkSummary())

    private val _deviceCapabilities = MutableStateFlow(container.localModelManager.inspectDevice())
    val deviceCapabilities: StateFlow<Pair<DeviceCapabilities, ModelCompatibilityReport>> =
        _deviceCapabilities.asStateFlow()

    private val _permissions = MutableStateFlow(container.permissionManager.getSnapshot())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _installedApps = MutableStateFlow<List<LaunchableAppInfo>>(emptyList())
    val installedApps: StateFlow<List<LaunchableAppInfo>> = _installedApps.asStateFlow()

    private val _weatherResult = MutableStateFlow<WeatherResult?>(null)
    val weatherResult: StateFlow<WeatherResult?> = _weatherResult.asStateFlow()

    private val _newsResult = MutableStateFlow<NewsResult?>(null)
    val newsResult: StateFlow<NewsResult?> = _newsResult.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _diagnosticsReport = MutableStateFlow<SystemDiagnosticsReport?>(null)
    val diagnosticsReport: StateFlow<SystemDiagnosticsReport?> = _diagnosticsReport.asStateFlow()

    private val _lastAssistantReply = MutableStateFlow<String?>(null)
    val lastAssistantReply: StateFlow<String?> = _lastAssistantReply.asStateFlow()

    private var pendingNavigateCallback: ((String) -> Unit)? = null

    init {
        viewModelScope.launch {
            container.localModelManager.initialize()
            container.notificationHelper.ensureChannel()
            refreshEnvironment()
        }
        viewModelScope.launch {
            settings.collect { s ->
                container.voicePlaybackController.updateSettings(
                    languageTag = s.preferredLanguage,
                    voiceName = s.selectedVoiceName,
                    speed = s.speechSpeed,
                    volume = s.speechVolume
                )
                if (!s.assistantPoweredOn) {
                    characterController.setState(CharacterState.OFFLINE)
                } else if (characterController.state.value == CharacterState.OFFLINE) {
                    characterController.setState(CharacterState.IDLE)
                }
            }
        }
        viewModelScope.launch {
            combine(ttsState, settings) { tts, s -> tts to s }.collect { (tts, s) ->
                characterController.syncVoice(tts.isSpeaking, tts.speechPulse, s.lipSyncEnabled)
                if (tts.isSpeaking) {
                    characterController.setState(CharacterState.SPEAKING)
                } else if (characterController.state.value == CharacterState.SPEAKING) {
                    characterController.setState(if (s.assistantPoweredOn) CharacterState.IDLE else CharacterState.OFFLINE)
                }
            }
        }
    }

    fun attachNavigationHandler(onNavigate: (String) -> Unit) {
        pendingNavigateCallback = onNavigate
    }

    fun refreshEnvironment() {
        _permissions.value = container.permissionManager.getSnapshot()
        _deviceCapabilities.value = container.localModelManager.inspectDevice()
        _installedApps.value = container.actionManager.getInstalledApps()
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        _diagnosticsReport.value = container.diagnosticsCollector.collect(workSummary.value)
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun togglePower() {
        viewModelScope.launch {
            val next = !settings.value.assistantPoweredOn
            container.settingsRepository.setAssistantPoweredOn(next)
            if (!next) {
                container.voicePlaybackController.stopSpeaking()
                container.voiceInputManager.cancelVoiceCapture()
                characterController.setState(CharacterState.OFFLINE)
                _statusBanner.value = "JARVIS AI powered OFF."
            } else {
                characterController.setState(CharacterState.IDLE)
                _statusBanner.value = "JARVIS AI powered ON and ready."
            }
        }
    }

    fun setAiOperatingMode(mode: AiOperatingMode) {
        viewModelScope.launch {
            container.settingsRepository.setAiOperatingMode(mode)
        }
    }

    fun selectConversation(id: String) {
        _activeConversationId.value = id
    }

    fun startNewConversation() {
        val newId = "conv_${System.currentTimeMillis()}"
        viewModelScope.launch {
            container.memoryRepository.ensureConversation(newId, "New Session")
            _activeConversationId.value = newId
        }
    }

    fun clearActiveConversation() {
        val convId = _activeConversationId.value
        viewModelScope.launch {
            container.memoryRepository.clearConversation(convId)
            val fresh = "conv_${System.currentTimeMillis()}"
            container.memoryRepository.ensureConversation(fresh, "Current Session")
            _activeConversationId.value = fresh
            _statusBanner.value = "Conversation cleared."
        }
    }

    fun sendUserMessage(rawText: String, speakResponse: Boolean = true) {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return

        viewModelScope.launch {
            if (!settings.value.assistantPoweredOn) {
                _statusBanner.value = "Assistant is powered OFF. Turn Power ON to continue."
                characterController.setState(CharacterState.OFFLINE)
                return@launch
            }

            // Interrupt any active TTS playback cleanly before processing new query
            container.voicePlaybackController.stopSpeaking()

            val convId = _activeConversationId.value
            container.memoryRepository.appendMessage(convId, "USER", trimmed, "USER_INPUT")

            // 1. Check direct Android / Device / Utility commands first
            when (val parsed = CommandParser.parse(trimmed)) {
                is ParsedCommand.ActionCommand -> {
                    handleCommand(convId, parsed, speakResponse)
                    return@launch
                }
                ParsedCommand.ConversationalQuery -> Unit
            }

            // 2. Route to AIProviderRouter (Local-first + Online fallback)
            _isThinking.value = true
            _streamingText.value = null
            characterController.setState(CharacterState.THINKING)

            var finished = false
            container.aiResponseRepository.askAssistantStream(convId, trimmed).collect { result ->
                when (result) {
                    is AiGenerationResult.Streaming -> {
                        _streamingText.value = result.partialText
                    }
                    is AiGenerationResult.Success -> {
                        finished = true
                        _isThinking.value = false
                        _streamingText.value = null
                        val reply = result.response.text
                        _lastAssistantReply.value = reply
                        container.memoryRepository.appendMessage(
                            convId,
                            "ASSISTANT",
                            reply,
                            "${result.response.engineUsed.label} (${result.response.modelName})"
                        )
                        if (speakResponse) {
                            characterController.setState(CharacterState.SPEAKING)
                            container.voicePlaybackController.speakResponse(reply)
                        } else {
                            characterController.triggerHappyResponse()
                        }
                        if (settings.value.autoSyncConversations &&
                            settings.value.cloudSyncEnabled &&
                            container.cloudMemoryRepository.isUserAuthenticated()
                        ) {
                            val msgCount = container.memoryRepository.getMessages(convId).size
                            container.cloudMemoryRepository.upsertConversationSummary(
                                conversationId = convId,
                                title = trimmed.take(60),
                                summary = reply.take(240),
                                messageCount = msgCount
                            )
                        }
                    }
                    is AiGenerationResult.Failure -> {
                        finished = true
                        _isThinking.value = false
                        _streamingText.value = null
                        characterController.setState(
                            if (result.isOffline) CharacterState.OFFLINE else CharacterState.ERROR
                        )
                        val errReply = result.message
                        _lastAssistantReply.value = errReply
                        container.memoryRepository.appendMessage(
                            convId,
                            "SYSTEM",
                            errReply,
                            result.engineAttempted.label
                        )
                    }
                }
            }
            if (!finished) {
                _isThinking.value = false
                _streamingText.value = null
                characterController.setState(CharacterState.IDLE)
            }
        }
    }

    private suspend fun handleCommand(
        convId: String,
        cmd: ParsedCommand.ActionCommand,
        speakResponse: Boolean
    ) {
        val hindi = settings.value.preferredLanguage.startsWith("hi")
        when (cmd.actionType) {
            AndroidActionType.DATE_TIME -> {
                val reply = DateTimeProvider.currentDateTimeSummary(hindi)
                respondAndRecord(convId, reply, "Device Clock (Offline)", speakResponse)
            }
            AndroidActionType.SHOW_TASKS -> {
                val activeCount = tasks.value.count {
                    it.status == TaskStatus.PENDING.name || it.status == TaskStatus.RUNNING.name
                }
                val reply = if (hindi) {
                    "आपके ${tasks.value.size} सेव किए गए टास्क हैं (${activeCount} सक्रिय)।"
                } else {
                    "You have ${tasks.value.size} saved tasks ($activeCount active). Opening Task Center."
                }
                respondAndRecord(convId, reply, "Task Center", speakResponse)
                pendingNavigateCallback?.invoke("TASKS")
            }
            AndroidActionType.CHECK_WEATHER -> {
                _isThinking.value = true
                characterController.setState(CharacterState.THINKING)
                val city = cmd.targetPayload ?: "New Delhi"
                val res = container.weatherRepository.fetchCurrentWeather(city)
                _weatherResult.value = res
                _isThinking.value = false
                val reply = when (res) {
                    is WeatherResult.Success -> {
                        val r = res.report
                        if (hindi) {
                            "${r.locationName} में तापमान ${r.temperatureCelsius}°C है, मौसम ${r.condition}, नमी ${r.humidityPercent}% और हवा ${r.windSpeedMps} m/s है।"
                        } else {
                            "Weather in ${r.locationName}: ${r.temperatureCelsius}°C, ${r.condition}, humidity ${r.humidityPercent}%, wind ${r.windSpeedMps} m/s."
                        }
                    }
                    is WeatherResult.SetupRequired -> res.message
                    is WeatherResult.Error -> res.message
                }
                respondAndRecord(convId, reply, "Weather API", speakResponse)
            }
            AndroidActionType.CHECK_NEWS -> {
                _isThinking.value = true
                characterController.setState(CharacterState.THINKING)
                val res = container.newsRepository.fetchHeadlines("general")
                _newsResult.value = res
                _isThinking.value = false
                val reply = when (res) {
                    is NewsResult.Success -> {
                        val top = res.articles.take(3)
                        if (top.isEmpty()) "No headlines returned by the News API."
                        else top.mapIndexed { idx, a -> "${idx + 1}. ${a.title} (${a.source})" }.joinToString("\n")
                    }
                    is NewsResult.SetupRequired -> res.message
                    is NewsResult.Error -> res.message
                }
                respondAndRecord(convId, reply, "News API", speakResponse)
            }
            else -> {
                val created = container.taskExecutionRepository.createTask(
                    title = cmd.displayTitle,
                    description = "Requested action: ${cmd.actionType.title}",
                    actionType = cmd.actionType,
                    targetPayload = cmd.targetPayload,
                    requiresConfirmation = cmd.requiresConfirmation && settings.value.requireActionConfirmation
                )
                if (created.requiresConfirmation) {
                    container.taskConfirmationManager.requestConfirmation(
                        PendingActionConfirmation(
                            id = created.id,
                            actionType = cmd.actionType,
                            title = created.title,
                            description = "JARVIS AI requests your confirmation before executing: ${cmd.actionType.description}",
                            payload = cmd.targetPayload
                        )
                    )
                    val reply = if (hindi) {
                        "कृपया \"${created.title}\" की पुष्टि करें।"
                    } else {
                        "Please confirm action: ${created.title}"
                    }
                    respondAndRecord(convId, reply, "Task Authorization", speakResponse)
                } else {
                    val execRes = container.taskExecutor.executeTask(created.id)
                    val reply = when (execRes) {
                        is ActionExecutionResult.Success -> execRes.message
                        is ActionExecutionResult.RequiresUiPicker -> "Please choose a document in the system picker."
                        is ActionExecutionResult.Unavailable -> execRes.message
                    }
                    respondAndRecord(convId, reply, "Android Action", speakResponse)
                }
            }
        }
    }

    private suspend fun respondAndRecord(
        convId: String,
        reply: String,
        engine: String,
        speakResponse: Boolean
    ) {
        _lastAssistantReply.value = reply
        container.memoryRepository.appendMessage(convId, "ASSISTANT", reply, engine)
        if (speakResponse) {
            characterController.setState(CharacterState.SPEAKING)
            container.voicePlaybackController.speakResponse(reply)
        } else {
            characterController.triggerHappyResponse()
        }
    }

    fun triggerActionFromControlCenter(
        actionType: AndroidActionType,
        payload: String? = null,
        titleOverride: String? = null
    ) {
        viewModelScope.launch {
            val task = container.taskExecutionRepository.createTask(
                title = titleOverride ?: actionType.title,
                description = actionType.description,
                actionType = actionType,
                targetPayload = payload,
                requiresConfirmation = actionType.requiresConfirmationByDefault && settings.value.requireActionConfirmation
            )
            if (task.requiresConfirmation) {
                container.taskConfirmationManager.requestConfirmation(
                    PendingActionConfirmation(
                        id = task.id,
                        actionType = actionType,
                        title = task.title,
                        description = actionType.description,
                        payload = payload
                    )
                )
            } else {
                val res = container.taskExecutor.executeTask(task.id)
                _statusBanner.value = when (res) {
                    is ActionExecutionResult.Success -> res.message
                    is ActionExecutionResult.Unavailable -> res.message
                    is ActionExecutionResult.RequiresUiPicker -> "Ready for document selection."
                }
            }
        }
    }

    fun confirmPendingAction() {
        val pending = pendingConfirmation.value ?: return
        container.taskConfirmationManager.dismiss()
        viewModelScope.launch {
            val res = container.taskExecutor.executeTask(pending.id)
            _statusBanner.value = when (res) {
                is ActionExecutionResult.Success -> res.message
                is ActionExecutionResult.Unavailable -> res.message
                is ActionExecutionResult.RequiresUiPicker -> "Opened system picker."
            }
        }
    }

    fun dismissPendingAction() {
        val pending = pendingConfirmation.value ?: return
        container.taskConfirmationManager.dismiss()
        viewModelScope.launch {
            container.taskExecutor.cancelTask(pending.id)
            _statusBanner.value = "Action cancelled by user."
        }
    }

    fun retryTask(taskId: String) {
        viewModelScope.launch {
            val res = container.taskExecutor.retryTask(taskId)
            _statusBanner.value = when (res) {
                is ActionExecutionResult.Success -> res.message
                is ActionExecutionResult.Unavailable -> res.message
                is ActionExecutionResult.RequiresUiPicker -> "Document picker action completed."
            }
        }
    }

    fun cancelTask(taskId: String) {
        viewModelScope.launch { container.taskExecutor.cancelTask(taskId) }
    }

    fun clearFinishedTasks() {
        viewModelScope.launch { container.taskExecutionRepository.clearFinished() }
    }

    fun startVoiceListening(speakReply: Boolean = true) {
        if (!settings.value.assistantPoweredOn) {
            _statusBanner.value = "JARVIS AI is OFF. Power ON first."
            return
        }
        container.voicePlaybackController.stopSpeaking()
        characterController.setState(CharacterState.LISTENING)
        container.voiceInputManager.startVoiceCapture(
            languageTag = settings.value.preferredLanguage,
            onResult = { spokenText ->
                sendUserMessage(spokenText, speakResponse = speakReply)
            },
            onError = { err ->
                characterController.setState(CharacterState.ERROR)
                _statusBanner.value = err
            }
        )
    }

    fun stopVoiceListening() {
        container.voiceInputManager.stopVoiceCapture()
        if (characterController.state.value == CharacterState.LISTENING) {
            characterController.setState(CharacterState.IDLE)
        }
    }

    fun speakText(text: String) {
        container.voicePlaybackController.speakResponse(text)
    }

    fun stopSpeaking() {
        container.voicePlaybackController.stopSpeaking()
        characterController.setState(if (settings.value.assistantPoweredOn) CharacterState.IDLE else CharacterState.OFFLINE)
    }

    fun replayLastResponse() {
        container.voicePlaybackController.replayLastResponse()
    }

    fun updateLanguage(tag: String) {
        viewModelScope.launch { container.voiceSettingsRepository.setLanguageTag(tag) }
    }

    fun updateSelectedVoice(voiceName: String?) {
        viewModelScope.launch { container.voiceSettingsRepository.setSelectedVoiceName(voiceName) }
    }

    fun updateSpeechSpeed(speed: Float) {
        viewModelScope.launch { container.voiceSettingsRepository.setSpeechSpeed(speed) }
    }

    fun updateSpeechVolume(volume: Float) {
        viewModelScope.launch { container.voiceSettingsRepository.setSpeechVolume(volume) }
    }

    fun setMemorySearchQuery(query: String) {
        _memorySearchQuery.value = query
    }

    fun addMemory(title: String, content: String, category: MemoryCategory, source: MemorySource = MemorySource.USER) {
        viewModelScope.launch {
            val res = container.memoryManager.saveUserApprovedMemory(title, content, category, source)
            _statusBanner.value = res.fold(
                onSuccess = { "Memory saved: ${it.title}" },
                onFailure = { it.localizedMessage ?: "Failed to save memory" }
            )
        }
    }

    fun editMemory(id: String, title: String, content: String, category: MemoryCategory) {
        viewModelScope.launch {
            val res = container.memoryManager.editMemory(id, title, content, category)
            _statusBanner.value = res.fold(
                onSuccess = { "Memory updated." },
                onFailure = { it.localizedMessage ?: "Failed to update memory" }
            )
        }
    }

    fun deleteMemory(id: String, alsoDeleteCloud: Boolean) {
        viewModelScope.launch {
            val res = container.memoryManager.deleteMemory(id, alsoDeleteCloud)
            _statusBanner.value = res.fold(
                onSuccess = { "Memory deleted." },
                onFailure = { "Deleted locally; cloud delete error: ${it.localizedMessage}" }
            )
        }
    }

    fun syncMemoriesNow() {
        viewModelScope.launch {
            val res = container.memoryManager.syncPendingAndPull()
            _statusBanner.value = res.fold(
                onSuccess = { it.message },
                onFailure = { it.localizedMessage ?: "Cloud sync failed." }
            )
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setCloudSyncEnabled(enabled)
            if (enabled) container.backgroundWorkScheduler.triggerImmediateMemorySync()
        }
    }

    fun setAutoSyncConversations(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setAutoSyncConversations(enabled) }
    }

    fun setCharacterPreset(preset: CharacterVisualPreset) {
        viewModelScope.launch { container.settingsRepository.setCharacterPreset(preset) }
    }

    fun setCharacterMotionIntensity(intensity: Float) {
        viewModelScope.launch { container.settingsRepository.setCharacterMotionIntensity(intensity) }
    }

    fun setLipSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setLipSyncEnabled(enabled) }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setBackgroundSyncEnabled(enabled)
            container.backgroundWorkScheduler.setPeriodicMemorySync(enabled)
        }
    }

    fun setBackgroundRefreshEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setBackgroundRefreshEnabled(enabled)
            container.backgroundWorkScheduler.setPeriodicRefresh(enabled)
        }
    }

    fun setRemindersNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setRemindersNotificationsEnabled(enabled) }
    }

    fun setRequireActionConfirmation(require: Boolean) {
        viewModelScope.launch { container.settingsRepository.setRequireActionConfirmation(require) }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setDarkThemeEnabled(enabled) }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            container.memoryRepository.clearAllLocalMemoryAndChats()
            container.credentialStore.clearAllSecrets()
            val fresh = "conv_${System.currentTimeMillis()}"
            container.memoryRepository.ensureConversation(fresh, "Current Session")
            _activeConversationId.value = fresh
            _statusBanner.value = "All local memories, chats, and encrypted API keys cleared."
        }
    }

    fun saveApiConfig(
        category: ApiCategory,
        providerName: String,
        endpoint: String,
        modelIdentifier: String,
        rawApiKey: String?
    ) {
        val res = container.credentialStore.saveConfig(
            category = category,
            providerName = providerName,
            endpoint = endpoint,
            modelIdentifier = modelIdentifier,
            rawApiKey = rawApiKey
        )
        _statusBanner.value = res.fold(
            onSuccess = { "${it.providerName} saved securely in Android Keystore. Tap Test Connection to verify." },
            onFailure = { it.localizedMessage ?: "Invalid API configuration." }
        )
    }

    fun testApiConnection(category: ApiCategory) {
        viewModelScope.launch {
            _statusBanner.value = "Testing ${category.name} connection..."
            val res = container.aiConnectionTester.testProvider(category)
            _statusBanner.value = res.fold(
                onSuccess = { it },
                onFailure = { "Connection failed: ${it.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    fun removeApiConfig(category: ApiCategory) {
        container.credentialStore.removeConfig(category)
        _statusBanner.value = "${category.name} configuration removed."
    }

    fun fetchWeather(city: String) {
        viewModelScope.launch {
            _weatherResult.value = container.weatherRepository.fetchCurrentWeather(city)
        }
    }

    fun fetchNews(category: String = "general") {
        viewModelScope.launch {
            _newsResult.value = container.newsRepository.fetchHeadlines(category)
        }
    }

    fun importLocalModel(uri: Uri) {
        viewModelScope.launch {
            val res = container.localModelManager.importModelFromUri(uri)
            _statusBanner.value = res.fold(
                onSuccess = { "Imported ${it.modelName}. Run Inference Self-Test to verify runtime." },
                onFailure = { it.localizedMessage ?: "Model import failed." }
            )
        }
    }

    fun downloadLocalModel(url: String, fileName: String) {
        viewModelScope.launch {
            val res = container.localModelManager.downloadModelFromUrl(url, fileName)
            _statusBanner.value = res.fold(
                onSuccess = { "Downloaded ${it.modelName}. Run Inference Self-Test to verify." },
                onFailure = { it.localizedMessage ?: "Model download failed." }
            )
        }
    }

    fun runLocalInferenceTest() {
        viewModelScope.launch {
            val res = container.localModelManager.runRealInferenceSelfTest()
            _statusBanner.value = res.fold(
                onSuccess = { it },
                onFailure = { it.localizedMessage ?: "Local inference test failed." }
            )
        }
    }

    fun removeLocalModel() {
        viewModelScope.launch {
            container.localModelManager.removeLocalModel()
            _statusBanner.value = "Local model removed."
        }
    }

    fun onDocumentPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val task = container.taskExecutionRepository.createTask(
                title = "Document Selected",
                description = "Selected URI via Storage Access Framework: $uri",
                actionType = AndroidActionType.OPEN_DOCUMENT,
                targetPayload = uri.toString(),
                requiresConfirmation = false
            )
            container.taskExecutionRepository.updateStatus(
                task.id,
                TaskStatus.COMPLETED,
                resultMessage = "Document access granted for $uri"
            )
            _statusBanner.value = "Selected document: ${uri.lastPathSegment ?: uri}"
        }
    }

    override fun onCleared() {
        super.onCleared()
        container.speechRecognitionManager.destroy()
        container.textToSpeechManager.shutdown()
    }

    companion object {
        private const val TAG = "JarvisViewModel"
        private const val DEFAULT_CONVERSATION_ID = "conv_primary"
    }
}
