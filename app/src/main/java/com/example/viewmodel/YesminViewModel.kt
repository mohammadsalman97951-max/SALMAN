package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AssistantItemCategory
import com.example.data.AssistantItemEntity
import com.example.data.ChatMessageEntity
import com.example.data.MemoryFactEntity
import com.example.data.MemoryService
import com.example.data.PrivacyManager
import com.example.data.ReminderService
import com.example.data.YesminDatabase
import com.example.model.ActionSuggestionType
import com.example.model.AiProviderMode
import com.example.model.AppTab
import com.example.model.PendingConfirmation
import com.example.model.ToolRoute
import com.example.model.YesminActionSuggestion
import com.example.model.YesminSettings
import com.example.service.AiDiagnosticEntry
import com.example.service.AppLauncherService
import com.example.service.CameraService
import com.example.service.DocumentService
import com.example.service.GeminiService
import com.example.service.LaunchableApp
import com.example.service.LoadedDocumentInfo
import com.example.service.TtsVoiceOption
import com.example.service.VisionService
import com.example.service.VoiceService
import com.example.service.WebSearchResult
import com.example.service.WebSearchService
import com.example.service.YesminAIService
import com.example.service.YesminAccessibilityService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "YesminViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val partialText: String) : AiTaskState
    data class Success(val text: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

class YesminViewModel(application: Application) : AndroidViewModel(application) {

    private val db = YesminDatabase.getInstance(application)
    private val dao = db.yesminDao()

    val privacyManager = PrivacyManager(application)
    val memoryService = MemoryService(dao)
    val reminderService = ReminderService(dao)
    val geminiService = GeminiService(application)
    val aiService = YesminAIService(geminiService)
    val voiceService = VoiceService(application)
    val appLauncherService = AppLauncherService(application)
    val cameraService = CameraService(application)
    val visionService = VisionService(geminiService, aiService)
    val webSearchService = WebSearchService(geminiService, aiService)
    val documentService = DocumentService(application)

    val settings: StateFlow<YesminSettings> = privacyManager.settings
    val diagnostics: StateFlow<List<AiDiagnosticEntry>> = geminiService.diagnostics
    val availableVoices: StateFlow<List<TtsVoiceOption>> = voiceService.availableVoices
    val isListening: StateFlow<Boolean> = voiceService.isListening
    val isUsingDirectAudio: StateFlow<Boolean> = voiceService.isUsingDirectAudio
    val micAmplitude: StateFlow<Float> = voiceService.micAmplitude
    val partialTranscript: StateFlow<String> = voiceService.partialTranscript
    val isSpeaking: StateFlow<Boolean> = voiceService.isSpeaking
    val ttsError: StateFlow<String?> = voiceService.ttsError
    val isAccessibilityConnected: StateFlow<Boolean> = YesminAccessibilityService.isConnected

    private val _isProcessingAudio = MutableStateFlow(false)
    val isProcessingAudio: StateFlow<Boolean> = _isProcessingAudio.asStateFlow()

    val chatMessages: StateFlow<List<ChatMessageEntity>> = memoryService.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryFactEntity>> = memoryService.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val assistantItems: StateFlow<List<AssistantItemEntity>> = reminderService.allItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _activeTool = MutableStateFlow(ToolRoute.NONE)
    val activeTool: StateFlow<ToolRoute> = _activeTool.asStateFlow()

    private val _chatState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val chatState: StateFlow<AiTaskState> = _chatState.asStateFlow()

    private val _isOnline = MutableStateFlow(geminiService.isOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    // Vision state
    private val _visionBitmap = MutableStateFlow<Bitmap?>(null)
    val visionBitmap: StateFlow<Bitmap?> = _visionBitmap.asStateFlow()
    private val _visionState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val visionState: StateFlow<AiTaskState> = _visionState.asStateFlow()

    // Coding Studio state
    private val _codingLanguage = MutableStateFlow("Kotlin")
    val codingLanguage: StateFlow<String> = _codingLanguage.asStateFlow()
    private val _codingOutput = MutableStateFlow("")
    val codingOutput: StateFlow<String> = _codingOutput.asStateFlow()
    private val _codingState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val codingState: StateFlow<AiTaskState> = _codingState.asStateFlow()

    // Documents state
    private val _loadedDocument = MutableStateFlow<LoadedDocumentInfo?>(null)
    val loadedDocument: StateFlow<LoadedDocumentInfo?> = _loadedDocument.asStateFlow()
    private val _documentOutput = MutableStateFlow("")
    val documentOutput: StateFlow<String> = _documentOutput.asStateFlow()
    private val _documentState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val documentState: StateFlow<AiTaskState> = _documentState.asStateFlow()

    // Web Search state
    private val _webSearchResult = MutableStateFlow<WebSearchResult?>(null)
    val webSearchResult: StateFlow<WebSearchResult?> = _webSearchResult.asStateFlow()
    private val _webSearchState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val webSearchState: StateFlow<AiTaskState> = _webSearchState.asStateFlow()

    // App inventory
    private val _installedApps = MutableStateFlow(appLauncherService.getAppInventory())
    val installedApps: StateFlow<List<LaunchableApp>> = _installedApps.asStateFlow()

    // Connection test result
    private val _connectionTestMessage = MutableStateFlow<String?>(null)
    val connectionTestMessage: StateFlow<String?> = _connectionTestMessage.asStateFlow()
    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    // Accessibility screen readout
    private val _screenReadoutResult = MutableStateFlow("")
    val screenReadoutResult: StateFlow<String> = _screenReadoutResult.asStateFlow()

    private var chatJob: Job? = null
    private var lastUserPrompt: String = ""
    private var isAppInForeground: Boolean = false
    private var isMicPermissionGranted: Boolean = false
    private var isHandsFreePausedByUser: Boolean = false
    private var hasAutoGreetedThisSession: Boolean = false

    fun refreshConnectivityAndApps() {
        _isOnline.value = geminiService.isOnline()
        _installedApps.value = appLauncherService.getAppInventory()
    }

    private fun shouldAutoListenOnCurrentScreen(): Boolean {
        return _activeTool.value == ToolRoute.NONE &&
            (_currentTab.value == AppTab.HOME || _currentTab.value == AppTab.CHAT) &&
            _pendingConfirmation.value == null
    }

    fun onLifecycleForegroundChanged(inForeground: Boolean, micGranted: Boolean, readyForAutoStart: Boolean) {
        isAppInForeground = inForeground
        isMicPermissionGranted = micGranted
        if (!inForeground) {
            voiceService.stopListening()
            return
        }
        if (!readyForAutoStart) return

        val currentSettings = settings.value
        if (!hasAutoGreetedThisSession && currentSettings.continuousVoiceMode) {
            startAutoHandsFreeSession(micGranted)
        } else {
            resumeHandsFreeIfEligible()
        }
    }

    fun startAutoHandsFreeSession(micGranted: Boolean) {
        isMicPermissionGranted = micGranted
        if (micGranted) {
            isAppInForeground = true
        }
        if (hasAutoGreetedThisSession) {
            resumeHandsFreeIfEligible()
            return
        }
        hasAutoGreetedThisSession = true
        val currentSettings = settings.value
        if (!currentSettings.continuousVoiceMode || isHandsFreePausedByUser) return

        val greeting = "Hello ${currentSettings.userName}! I am Yesmin. I'm listening now, just talk to me anytime."
        if (_chatState.value is AiTaskState.Idle) {
            _chatState.value = AiTaskState.Success(greeting)
        }
        if (currentSettings.autoSpeakReplies) {
            voiceService.speakReply(greeting, currentSettings) {
                resumeHandsFreeIfEligible()
            }
        } else {
            resumeHandsFreeIfEligible()
        }
    }

    fun resumeHandsFreeIfEligible() {
        val currentSettings = settings.value
        if (!isAppInForeground || !isMicPermissionGranted) return
        if (!currentSettings.continuousVoiceMode || isHandsFreePausedByUser) return
        if (!shouldAutoListenOnCurrentScreen()) return
        if (isListening.value || isSpeaking.value || _isProcessingAudio.value) return
        if (_chatState.value is AiTaskState.Loading || _chatState.value is AiTaskState.Streaming) return

        startVoiceListening(isAutoTriggered = true)
    }

    fun toggleHandsFreeVoice(enabled: Boolean, micGranted: Boolean) {
        isMicPermissionGranted = micGranted
        isHandsFreePausedByUser = !enabled
        privacyManager.updateSettings { it.copy(continuousVoiceMode = enabled) }
        if (enabled) {
            if (micGranted && shouldAutoListenOnCurrentScreen() && !isSpeaking.value) {
                startVoiceListening(isAutoTriggered = true)
            }
        } else {
            voiceService.stopListening()
        }
    }

    fun updateSettingsFromUi(transform: (YesminSettings) -> YesminSettings) {
        val prev = settings.value.continuousVoiceMode
        privacyManager.updateSettings(transform)
        val next = settings.value.continuousVoiceMode
        if (!prev && next) {
            isHandsFreePausedByUser = false
        } else if (!next) {
            voiceService.stopListening()
        }
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        if (tab != AppTab.TOOLS) {
            _activeTool.value = ToolRoute.NONE
        }
        refreshConnectivityAndApps()
        if (shouldAutoListenOnCurrentScreen()) {
            resumeHandsFreeIfEligible()
        } else {
            voiceService.stopListening()
        }
    }

    fun openTool(route: ToolRoute) {
        _currentTab.value = AppTab.TOOLS
        _activeTool.value = route
        voiceService.stopListening()
        refreshConnectivityAndApps()
    }

    fun navigateBack(): Boolean {
        return if (_activeTool.value != ToolRoute.NONE) {
            _activeTool.value = ToolRoute.NONE
            if (shouldAutoListenOnCurrentScreen()) resumeHandsFreeIfEligible()
            true
        } else if (_currentTab.value != AppTab.HOME) {
            _currentTab.value = AppTab.HOME
            resumeHandsFreeIfEligible()
            true
        } else {
            false
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun requestConfirmation(confirmation: PendingConfirmation) {
        _pendingConfirmation.value = confirmation
    }

    fun confirmPendingAction() {
        val current = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        when (current) {
            is PendingConfirmation.OpenDialer -> {
                val (_, msg) = appLauncherService.prepareDialer(current.phoneNumber)
                _statusBanner.value = msg
            }
            is PendingConfirmation.DraftSms -> {
                val (_, msg) = appLauncherService.prepareSmsDraft(current.phoneNumber, current.body)
                _statusBanner.value = msg
            }
            is PendingConfirmation.DraftWhatsApp -> {
                val (_, msg) = appLauncherService.prepareWhatsAppDraft(current.phoneNumber, current.message)
                _statusBanner.value = msg
            }
            is PendingConfirmation.AutomationAction -> current.onConfirm()
            is PendingConfirmation.SensitiveCodeWarning -> current.onConfirm()
        }
    }

    // --- Chat & Voice ---

    fun retryLastPrompt() {
        if (lastUserPrompt.isNotBlank()) {
            sendChatMessage(lastUserPrompt)
        }
    }

    fun sendChatMessage(rawPrompt: String, switchToChatTab: Boolean = false) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        lastUserPrompt = prompt
        if (switchToChatTab) {
            _currentTab.value = AppTab.CHAT
        }
        _isOnline.value = geminiService.isOnline()

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            memoryService.saveMessage("user", prompt)

            val localIntent = aiService.analyzeLocalIntent(prompt)
            val currentSettings = settings.value

            // Handle local memory request
            if (localIntent.memoryToSave != null) {
                if (currentSettings.memoryEnabled) {
                    memoryService.addMemory(localIntent.memoryToSave, "Voice / Chat Memory")
                    val reply = "Sure ${currentSettings.userName}, I have remembered this: \"${localIntent.memoryToSave}\"."
                    memoryService.saveMessage("model", reply)
                    _chatState.value = AiTaskState.Success(reply)
                    maybeSpeakAndContinueVoice(reply, currentSettings)
                } else {
                    val reply = "Memory is currently turned off in Settings, so I didn't save this. You can turn Memory on anytime."
                    memoryService.saveMessage("model", reply)
                    _chatState.value = AiTaskState.Success(reply)
                    maybeSpeakAndContinueVoice(reply, currentSettings)
                }
                return@launch
            }

            if (localIntent.noteTitleToSave != null) {
                reminderService.addItem(AssistantItemCategory.NOTE, localIntent.noteTitleToSave)
                val reply = localIntent.immediateReply.orEmpty()
                memoryService.saveMessage("model", reply)
                _chatState.value = AiTaskState.Success(reply)
                maybeSpeakAndContinueVoice(reply, currentSettings)
                return@launch
            }

            if (localIntent.reminderTitleToSave != null) {
                reminderService.addItem(AssistantItemCategory.REMINDER, localIntent.reminderTitleToSave)
                val reply = localIntent.immediateReply.orEmpty()
                memoryService.saveMessage("model", reply)
                _chatState.value = AiTaskState.Success(reply)
                maybeSpeakAndContinueVoice(reply, currentSettings)
                return@launch
            }

            if (localIntent.requestScreenExplain) {
                explainCurrentScreen()
                return@launch
            }

            // If direct app open or YouTube search intent matched
            if (localIntent.immediateReply != null && localIntent.actionSuggestion != null) {
                val action = localIntent.actionSuggestion
                val (launched, actionResultMsg) = executeActionSuggestion(action)
                val finalReply = if (launched) {
                    "${localIntent.immediateReply}\n($actionResultMsg)"
                } else {
                    actionResultMsg
                }
                memoryService.saveMessage("model", finalReply, action)
                _chatState.value = AiTaskState.Success(finalReply)
                maybeSpeakAndContinueVoice(finalReply, currentSettings)
                return@launch
            }

            // Otherwise stream from Gemini AI Brain
            _chatState.value = AiTaskState.Loading
            try {
                val history = if (currentSettings.memoryEnabled) {
                    val recent = memoryService.getRecentConversation(12)
                    if (recent.lastOrNull()?.role == "user" && recent.lastOrNull()?.content == prompt) {
                        recent.dropLast(1)
                    } else {
                        recent
                    }
                } else {
                    emptyList()
                }
                val memoryContext = if (currentSettings.memoryEnabled) {
                    memoryService.buildMemorySummary()
                } else {
                    ""
                }

                var finalReply = ""
                aiService.streamConversation(
                    settings = currentSettings,
                    memorySummary = memoryContext,
                    history = history,
                    userPrompt = prompt
                ).collect { accumulated ->
                    finalReply = accumulated
                    _chatState.value = AiTaskState.Streaming(accumulated)
                }

                if (finalReply.isBlank()) {
                    throw IllegalStateException("No response received from Gemini. Please try again.")
                }

                memoryService.saveMessage("model", finalReply)
                _chatState.value = AiTaskState.Success(finalReply)
                maybeSpeakAndContinueVoice(finalReply, currentSettings)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val friendly = geminiService.toFriendlyHindiError(e)
                _chatState.value = AiTaskState.Error(friendly)
                if (currentSettings.continuousVoiceMode && !isHandsFreePausedByUser) {
                    maybeSpeakAndContinueVoice(friendly, currentSettings)
                }
            }
        }
    }

    private fun maybeSpeakAndContinueVoice(reply: String, currentSettings: YesminSettings) {
        if (currentSettings.autoSpeakReplies) {
            voiceService.speakReply(reply, currentSettings) {
                resumeHandsFreeIfEligible()
            }
        } else {
            resumeHandsFreeIfEligible()
        }
    }

    fun startVoiceListening(
        isAutoTriggered: Boolean = false,
        onPermissionMissing: (() -> Unit)? = null,
        onFallbackDialog: (() -> Unit)? = null
    ) {
        if (!isAutoTriggered) {
            isHandsFreePausedByUser = false
        }
        val currentSettings = settings.value
        voiceService.startListening(
            settings = currentSettings,
            continuousMode = currentSettings.continuousVoiceMode && !isHandsFreePausedByUser,
            onResult = { spoken ->
                sendChatMessage(spoken)
            },
            onAudioCaptured = { wavBytes ->
                handleCapturedSpokenAudio(wavBytes)
            },
            onFallbackDialog = onFallbackDialog,
            onError = { err ->
                if (err.contains("Permission", ignoreCase = true)) {
                    onPermissionMissing?.invoke()
                }
                _statusBanner.value = err
            }
        )
    }

    private fun handleCapturedSpokenAudio(wavBytes: ByteArray) {
        if (wavBytes.size <= 44) {
            resumeHandsFreeIfEligible()
            return
        }
        viewModelScope.launch {
            _isProcessingAudio.value = true
            try {
                val transcript = geminiService.transcribeSpokenAudio(settings.value, wavBytes)
                _isProcessingAudio.value = false
                if (transcript.isNotBlank()) {
                    sendChatMessage(transcript)
                } else {
                    resumeHandsFreeIfEligible()
                }
            } catch (e: CancellationException) {
                _isProcessingAudio.value = false
                throw e
            } catch (e: Exception) {
                _isProcessingAudio.value = false
                val friendly = geminiService.toFriendlyHindiError(e)
                _chatState.value = AiTaskState.Error(friendly)
                _statusBanner.value = friendly
                val isConfigOrAuthError = friendly.contains("API Key", ignoreCase = true) ||
                    friendly.contains("App Check", ignoreCase = true) ||
                    friendly.contains("Backend Proxy", ignoreCase = true) ||
                    friendly.contains("Internet", ignoreCase = true)
                val currentSettings = settings.value
                if (currentSettings.autoSpeakReplies && currentSettings.continuousVoiceMode && !isHandsFreePausedByUser) {
                    voiceService.speakReply(friendly, currentSettings) {
                        if (!isConfigOrAuthError) {
                            resumeHandsFreeIfEligible()
                        }
                    }
                }
            }
        }
    }

    fun stopVoiceListening(byUser: Boolean = true) {
        if (byUser) {
            isHandsFreePausedByUser = true
        }
        voiceService.stopListening(commitCapturedSpeech = false)
    }

    fun stopSpeaking() {
        voiceService.stopSpeaking()
    }

    fun speakMessage(text: String) {
        if (text.isBlank()) return
        voiceService.speakReply(text, settings.value)
        if (voiceService.textToSpeech.isMediaVolumeMuted()) {
            _statusBanner.value = "Media volume is muted (0) — turn up volume to hear Yesmin."
        }
    }

    fun testVoiceOutput() {
        val current = settings.value
        val sample = "Hello ${current.userName}, I am Yesmin. My voice output is working properly."
        voiceService.speakReply(sample, current)
        if (voiceService.textToSpeech.isMediaVolumeMuted()) {
            _statusBanner.value = "Media volume is muted (0) — please turn up your volume."
        } else {
            _statusBanner.value = "Yesmin is testing voice output..."
        }
    }

    fun openSystemTtsSettings() {
        voiceService.openSystemTtsSettings()
    }

    fun repeatLastVoiceReply() {
        val ok = voiceService.repeatLastReply(settings.value)
        if (!ok) {
            val latestModelReply = chatMessages.value.lastOrNull { it.role != "user" }?.content
            if (!latestModelReply.isNullOrBlank()) {
                voiceService.speakReply(latestModelReply, settings.value)
            } else {
                _statusBanner.value = "There is no previous reply to repeat yet."
            }
        }
    }

    fun executeActionSuggestion(suggestion: YesminActionSuggestion): Pair<Boolean, String> {
        return when (suggestion.type) {
            ActionSuggestionType.OPEN_APP -> appLauncherService.openAppByName(suggestion.payload)
            ActionSuggestionType.YOUTUBE_SEARCH -> appLauncherService.openYouTubeSearch(suggestion.payload)
            ActionSuggestionType.OPEN_URL -> appLauncherService.openWebUrl(suggestion.payload)
            ActionSuggestionType.READ_SCREEN -> {
                explainCurrentScreen()
                true to "Reading screen..."
            }
            ActionSuggestionType.PREPARE_CALL -> {
                requestConfirmation(PendingConfirmation.OpenDialer("Call", suggestion.payload))
                true to "Please confirm before opening the dialer."
            }
            ActionSuggestionType.PREPARE_SMS -> {
                requestConfirmation(PendingConfirmation.DraftSms("SMS", suggestion.payload, ""))
                true to "Please confirm SMS draft."
            }
            ActionSuggestionType.PREPARE_WHATSAPP -> {
                requestConfirmation(PendingConfirmation.DraftWhatsApp(null, suggestion.payload))
                true to "Please confirm WhatsApp draft."
            }
            ActionSuggestionType.SET_ALARM -> true to "Open Daily Assistant to set an alarm."
        }
    }

    // --- Accessibility Phone Control ---

    fun explainCurrentScreen() {
        val service = YesminAccessibilityService.instance
        if (service == null) {
            val msg = "Yesmin Phone Control (Accessibility) is not enabled. Enable it in Settings or Phone Control."
            _screenReadoutResult.value = msg
            _statusBanner.value = msg
            return
        }
        val (ok, screenText) = service.readVisibleScreenText(settings.value.phoneAutomationMasterEnabled)
        if (!ok) {
            _screenReadoutResult.value = screenText
            _statusBanner.value = screenText
            return
        }
        viewModelScope.launch {
            _chatState.value = AiTaskState.Loading
            try {
                val explanation = aiService.explainScreenTextInHindi(settings.value, screenText)
                _screenReadoutResult.value = explanation
                memoryService.saveMessage("model", explanation)
                _chatState.value = AiTaskState.Success(explanation)
                maybeSpeakAndContinueVoice(explanation, settings.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = geminiService.toFriendlyHindiError(e)
                _screenReadoutResult.value = err
                _chatState.value = AiTaskState.Error(err)
                if (settings.value.continuousVoiceMode && !isHandsFreePausedByUser) {
                    maybeSpeakAndContinueVoice(err, settings.value)
                }
            }
        }
    }

    fun runAccessibilityAction(actionLabel: String, block: (YesminAccessibilityService, Boolean) -> Pair<Boolean, String>) {
        val service = YesminAccessibilityService.instance
        if (service == null) {
            _statusBanner.value = "Accessibility service is not enabled."
            return
        }
        val master = settings.value.phoneAutomationMasterEnabled
        val (_, resultMsg) = block(service, master)
        _screenReadoutResult.value = resultMsg
        _statusBanner.value = "$actionLabel: $resultMsg"
    }

    // --- Camera & Vision ---

    fun setVisionBitmap(bitmap: Bitmap?) {
        _visionBitmap.value = bitmap
        _visionState.value = AiTaskState.Idle
    }

    fun loadVisionPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmp = cameraService.decodeSampledBitmapFromUri(uri)
            if (bmp != null) {
                _visionBitmap.value = bmp
                _visionState.value = AiTaskState.Idle
            } else {
                _statusBanner.value = "Could not load photo."
            }
        }
    }

    fun analyzeCurrentVisionBitmap(question: String) {
        val bmp = _visionBitmap.value
        if (bmp == null) {
            _visionState.value = AiTaskState.Error("Capture a photo with the camera or pick one from the gallery first.")
            return
        }
        viewModelScope.launch {
            _visionState.value = AiTaskState.Loading
            try {
                val reply = visionService.analyzePhoto(settings.value, bmp, question)
                _visionState.value = AiTaskState.Success(reply)
                if (settings.value.autoSpeakReplies) {
                    voiceService.speakReply(reply, settings.value)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _visionState.value = AiTaskState.Error(geminiService.toFriendlyHindiError(e))
            }
        }
    }

    // --- Coding Studio ---

    fun setCodingLanguage(lang: String) {
        _codingLanguage.value = lang
    }

    fun updateCodingOutput(newText: String) {
        _codingOutput.value = newText
    }

    fun runCodingTask(mode: String, promptOrCode: String) {
        val input = promptOrCode.trim()
        if (input.isEmpty()) return
        val lang = _codingLanguage.value

        val fullPrompt = when (mode) {
            "GENERATE" -> "Generate clean, complete, production-ready $lang code for: $input. Add brief English comments explaining key parts."
            "EXPLAIN" -> "Explain the following $lang code step-by-step in clear, simple English:\n\n$input"
            "DEBUG" -> "Find bugs, fix errors, and provide the corrected $lang code with an explanation in English:\n\n$input"
            "TERMUX" -> "Provide safe, step-by-step Termux commands and explanation in simple English for: $input. Warn clearly before any file deletion or system change."
            else -> input
        }

        val invokeAi = {
            viewModelScope.launch {
                _codingState.value = AiTaskState.Loading
                try {
                    val result = geminiService.generateSingleReply(
                        settings = settings.value,
                        systemPrompt = "You are an expert Android, Web, Python, and Termux coding mentor explaining clearly in English.",
                        prompt = fullPrompt
                    )
                    _codingOutput.value = result
                    _codingState.value = AiTaskState.Success(result)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _codingState.value = AiTaskState.Error(geminiService.toFriendlyHindiError(e))
                }
            }
        }

        val lower = input.lowercase()
        if (lower.contains("rm -rf") || lower.contains("format") || lower.contains("su ") || lower.contains("chmod 777")) {
            requestConfirmation(
                PendingConfirmation.SensitiveCodeWarning(
                    commandPreview = input.take(120),
                    onConfirm = { invokeAi() }
                )
            )
        } else {
            invokeAi()
        }
    }

    // --- Document Assistant ---

    fun loadDocumentFromUri(uri: Uri) {
        viewModelScope.launch {
            _documentState.value = AiTaskState.Loading
            try {
                val doc = documentService.readDocumentFromUri(uri)
                _loadedDocument.value = doc
                _documentState.value = AiTaskState.Idle
                _statusBanner.value = "Loaded ${doc.displayName}."
            } catch (e: Exception) {
                _documentState.value = AiTaskState.Error("Error reading file: ${e.localizedMessage}")
            }
        }
    }

    fun summarizeLoadedDocument(customQuestion: String = "") {
        val doc = _loadedDocument.value ?: return
        viewModelScope.launch {
            _documentState.value = AiTaskState.Loading
            try {
                val result = if (doc.isPdf && doc.pdfPagePreview != null) {
                    val q = customQuestion.ifBlank {
                        "Read this PDF document page (${doc.displayName}, total pages: ${doc.pageCount}) and provide a clear summary and key points in English."
                    }
                    visionService.analyzePhoto(settings.value, doc.pdfPagePreview, q)
                } else {
                    val q = customQuestion.ifBlank { "Provide a clear summary and key takeaways in English." }
                    geminiService.generateSingleReply(
                        settings = settings.value,
                        systemPrompt = aiService.buildSystemPrompt(settings.value, ""),
                        prompt = "Document (${doc.displayName}):\n${doc.textContent}\n\nInstruction: $q"
                    )
                }
                _documentOutput.value = result
                _documentState.value = AiTaskState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _documentState.value = AiTaskState.Error(geminiService.toFriendlyHindiError(e))
            }
        }
    }

    fun generateDocumentDraft(docType: String, details: String) {
        viewModelScope.launch {
            _documentState.value = AiTaskState.Loading
            try {
                val prompt = "Create a clean, well-formatted $docType based on these details (ready to export as PDF or TXT):\n$details"
                val result = geminiService.generateSingleReply(
                    settings = settings.value,
                    systemPrompt = "You are Yesmin AI Document Assistant. Produce clean, well-structured text suitable for printing or saving as PDF/TXT.",
                    prompt = prompt
                )
                _documentOutput.value = result
                _documentState.value = AiTaskState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _documentState.value = AiTaskState.Error(geminiService.toFriendlyHindiError(e))
            }
        }
    }

    fun exportDocumentTxt(uri: Uri, content: String) {
        viewModelScope.launch {
            val ok = documentService.writeTextToUri(uri, content)
            _statusBanner.value = if (ok) "TXT file saved successfully." else "Failed to save TXT file."
        }
    }

    fun exportDocumentPdf(uri: Uri, title: String, content: String) {
        viewModelScope.launch {
            val ok = documentService.writePdfToUri(uri, title, content)
            _statusBanner.value = if (ok) "PDF document saved successfully." else "Failed to generate PDF."
        }
    }

    // --- Smart Web Search ---

    fun runWebSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _webSearchState.value = AiTaskState.Loading
            try {
                val result = webSearchService.search(clean, settings.value)
                _webSearchResult.value = result
                _webSearchState.value = AiTaskState.Success(result.summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _webSearchState.value = AiTaskState.Error(geminiService.toFriendlyHindiError(e))
            }
        }
    }

    // --- Online Services AI Helper ---

    fun askYesminAboutPortal(portalTitle: String, url: String) {
        openTool(ToolRoute.NONE)
        selectTab(AppTab.CHAT)
        sendChatMessage(
            "Yesmin, how do I use \"$portalTitle\" ($url)? Explain step-by-step in simple English and list the required documents."
        )
    }

    fun explainBankSmsSafely(smsText: String) {
        selectTab(AppTab.CHAT)
        sendChatMessage(
            "Yesmin, explain this bank SMS/passbook entry safely in English (remember I will never share OTP or PIN): \"$smsText\""
        )
    }

    // --- Settings, Memory & Diagnostics ---

    private fun cleanApiKeyInput(raw: String): String {
        return raw
            .trim()
            .removePrefix("GEMINI_API_KEY=")
            .trim('"', '\'', ' ')
            .replace(Regex("\\s+"), "")
    }

    private fun isValidGeminiKeyFormat(key: String): Boolean {
        return key.startsWith("AIza") && key.length >= 25
    }

    fun switchToDefaultFirebaseAi(testNow: Boolean = true) {
        privacyManager.updateSettings {
            it.copy(providerMode = AiProviderMode.FIREBASE_AI_LOGIC)
        }
        _chatState.value = AiTaskState.Idle
        _connectionTestMessage.value = "✓ Switched to Default Firebase AI Logic (Keyless)."
        _statusBanner.value = "Default Firebase AI Logic enabled."
        if (testNow) {
            testGeminiConnection()
        } else {
            resumeHandsFreeIfEligible()
        }
    }

    fun saveApiKeyOnly(apiKey: String, customRestModelId: String, silentIfBlank: Boolean = false) {
        val cleanKey = cleanApiKeyInput(apiKey)
        val cleanModel = customRestModelId.trim().ifBlank { "gemini-2.5-flash" }
        if (cleanKey.isBlank()) {
            if (!silentIfBlank) {
                _connectionTestMessage.value = "Please paste your Gemini API Key in the box first."
                _statusBanner.value = "API Key is empty."
            }
            return
        }
        if (!isValidGeminiKeyFormat(cleanKey)) {
            if (!silentIfBlank) {
                _connectionTestMessage.value =
                    "This does not look like a valid Gemini API Key (Google AI Studio keys start with 'AIza'). To run without a key, choose 'Use Default Firebase AI'."
                _statusBanner.value = "Please enter a valid 'AIza...' Gemini API Key."
            }
            return
        }
        privacyManager.updateSettings {
            it.copy(
                providerMode = AiProviderMode.CUSTOM_API_KEY,
                customApiKey = cleanKey,
                customRestModelId = cleanModel
            )
        }
        val tail = cleanKey.takeLast(4)
        _connectionTestMessage.value = "✓ Gemini API Key (...$tail) saved. Now run connection test."
        _statusBanner.value = "API Key (...$tail) saved."
    }

    fun saveApiKeyAndTest(apiKey: String, customRestModelId: String) {
        val cleanKey = cleanApiKeyInput(apiKey)
        val cleanModel = customRestModelId.trim().ifBlank { "gemini-2.5-flash" }
        if (cleanKey.isBlank()) {
            _connectionTestMessage.value = "Please paste your Gemini API Key in the box first."
            _statusBanner.value = "API Key is empty."
            return
        }
        if (!isValidGeminiKeyFormat(cleanKey)) {
            _connectionTestMessage.value =
                "This does not look like a valid Gemini API Key (Google AI Studio keys start with 'AIza'). To run without a key, choose 'Use Default Firebase AI'."
            _statusBanner.value = "Please enter a valid 'AIza...' Gemini API Key."
            return
        }
        privacyManager.updateSettings {
            it.copy(
                providerMode = AiProviderMode.CUSTOM_API_KEY,
                customApiKey = cleanKey,
                customRestModelId = cleanModel
            )
        }
        _statusBanner.value = "Gemini API Key saved — testing connection..."
        testGeminiConnection()
    }

    fun testGeminiConnection() {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestMessage.value = "Testing connection..."
            val res = geminiService.testConnection(settings.value)
            val resultMsg = res.fold(
                onSuccess = { it },
                onFailure = { it.message ?: "Connection failed." }
            )
            _connectionTestMessage.value = resultMsg
            _isTestingConnection.value = false
            _isOnline.value = geminiService.isOnline()
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            memoryService.clearChatHistory()
            _chatState.value = AiTaskState.Idle
            _statusBanner.value = "Chat history cleared."
        }
    }

    fun addManualMemory(fact: String) {
        viewModelScope.launch {
            memoryService.addMemory(fact, "Manual Note")
            _statusBanner.value = "Memory saved."
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            memoryService.deleteMemory(id)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryService.clearAllMemories()
            _statusBanner.value = "All memories cleared."
        }
    }

    fun exportAllDataToUri(uri: Uri) {
        viewModelScope.launch {
            val payload = privacyManager.buildExportPayload(
                messages = chatMessages.value,
                memories = memories.value,
                items = assistantItems.value
            )
            val ok = documentService.writeTextToUri(uri, payload)
            _statusBanner.value = if (ok) "Backup data exported successfully." else "Export failed."
        }
    }

    fun shareTextIntent(title: String, body: String): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
    }

    fun viewModelScopeLaunchAddItem(
        category: AssistantItemCategory,
        title: String,
        details: String,
        dueText: String,
        amountText: String
    ) {
        viewModelScope.launch {
            reminderService.addItem(category, title, details, dueText, amountText)
            _statusBanner.value = "${category.title} saved."
        }
    }

    fun viewModelScopeToggleItem(item: AssistantItemEntity) {
        viewModelScope.launch {
            reminderService.toggleDone(item)
        }
    }

    fun viewModelScopeDeleteItem(id: Long) {
        viewModelScope.launch {
            reminderService.deleteItem(id)
        }
    }

    override fun onCleared() {
        voiceService.shutdown()
        super.onCleared()
    }
}
