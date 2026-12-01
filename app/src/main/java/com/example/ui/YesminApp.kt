package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppTab
import com.example.model.ToolRoute
import com.example.ui.components.PendingConfirmationModal
import com.example.ui.components.YesminBottomNav
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnlineKaamScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.tools.AppLauncherScreen
import com.example.ui.screens.tools.CameraVisionScreen
import com.example.ui.screens.tools.CodingStudioScreen
import com.example.ui.screens.tools.CommunicationScreen
import com.example.ui.screens.tools.DocumentAssistantScreen
import com.example.ui.screens.tools.PhoneControlScreen
import com.example.ui.screens.tools.RemindersScreen
import com.example.ui.screens.tools.TermuxGuideScreen
import com.example.ui.screens.tools.WebSearchScreen
import com.example.ui.screens.tools.YouTubeMusicScreen
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.YesminViewModel

@Composable
fun YesminApp(
    viewModel: YesminViewModel = viewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val ttsError by viewModel.ttsError.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val assistantItems by viewModel.assistantItems.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()

    val visionBitmap by viewModel.visionBitmap.collectAsStateWithLifecycle()
    val visionState by viewModel.visionState.collectAsStateWithLifecycle()
    val codingLanguage by viewModel.codingLanguage.collectAsStateWithLifecycle()
    val codingOutput by viewModel.codingOutput.collectAsStateWithLifecycle()
    val codingState by viewModel.codingState.collectAsStateWithLifecycle()
    val loadedDocument by viewModel.loadedDocument.collectAsStateWithLifecycle()
    val documentOutput by viewModel.documentOutput.collectAsStateWithLifecycle()
    val documentState by viewModel.documentState.collectAsStateWithLifecycle()
    val webSearchResult by viewModel.webSearchResult.collectAsStateWithLifecycle()
    val webSearchState by viewModel.webSearchState.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val connectionTestMessage by viewModel.connectionTestMessage.collectAsStateWithLifecycle()
    val isTestingConnection by viewModel.isTestingConnection.collectAsStateWithLifecycle()
    val screenReadoutResult by viewModel.screenReadoutResult.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    val speechDialogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
                .trim()
            if (spoken.isNotBlank()) {
                viewModel.sendChatMessage(spoken)
            }
        }
    }

    val launchVoiceWithFallback: () -> Unit = {
        viewModel.startVoiceListening(
            onPermissionMissing = null,
            onFallbackDialog = {
                val intent = viewModel.voiceService.buildSpeechDialogIntent(viewModel.settings.value)
                runCatching { speechDialogLauncher.launch(intent) }.onFailure {
                    viewModel.showBanner("इस डिवाइस पर वॉइस इनपुट उपलब्ध नहीं है — कृपया लिखकर पूछें।")
                }
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchVoiceWithFallback()
        } else {
            viewModel.showBanner("वॉइस इस्तेमाल करने के लिए Microphone अनुमति देना ज़रूरी है।")
        }
    }

    val handleMicToggle: () -> Unit = {
        if (isListening) {
            viewModel.stopVoiceListening()
        } else {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                launchVoiceWithFallback()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    // Back handler when on non-home tab without active sub-tool
    BackHandler(enabled = currentTab != AppTab.HOME && activeTool == ToolRoute.NONE) {
        viewModel.navigateBack()
    }

    Scaffold(
        containerColor = ObsidianBlack,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = NebulaElevated,
                    contentColor = TextPrimary,
                    actionColor = LuminousCyan
                )
            }
        },
        bottomBar = {
            if (activeTool == ToolRoute.NONE) {
                YesminBottomNav(
                    currentTab = currentTab,
                    onSelectTab = { viewModel.selectTab(it) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            if (currentTab == AppTab.TOOLS && activeTool != ToolRoute.NONE) {
                when (activeTool) {
                    ToolRoute.CAMERA_VISION -> CameraVisionScreen(
                        cameraService = viewModel.cameraService,
                        capturedBitmap = visionBitmap,
                        visionState = visionState,
                        onBitmapCaptured = { viewModel.setVisionBitmap(it) },
                        onPickPhotoUri = { viewModel.loadVisionPhotoFromUri(it) },
                        onAnalyzePhoto = { viewModel.analyzeCurrentVisionBitmap(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.CODING_STUDIO -> CodingStudioScreen(
                        selectedLanguage = codingLanguage,
                        codingOutput = codingOutput,
                        codingState = codingState,
                        onSelectLanguage = { viewModel.setCodingLanguage(it) },
                        onUpdateOutput = { viewModel.updateCodingOutput(it) },
                        onRunCodingTask = { mode, input -> viewModel.runCodingTask(mode, input) },
                        onSaveCodeToUri = { uri, text -> viewModel.exportDocumentTxt(uri, text) },
                        onShareCode = { text -> viewModel.shareTextIntent("YESMIN AI Code", text) },
                        onShowMessage = { viewModel.showBanner(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.DOCUMENTS -> DocumentAssistantScreen(
                        loadedDocument = loadedDocument,
                        documentOutput = documentOutput,
                        documentState = documentState,
                        onPickDocumentUri = { viewModel.loadDocumentFromUri(it) },
                        onSummarizeDocument = { viewModel.summarizeLoadedDocument(it) },
                        onGenerateDraft = { type, details -> viewModel.generateDocumentDraft(type, details) },
                        onExportTxtUri = { uri, text -> viewModel.exportDocumentTxt(uri, text) },
                        onExportPdfUri = { uri, title, text -> viewModel.exportDocumentPdf(uri, title, text) },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.REMINDERS -> RemindersScreen(
                        reminderService = viewModel.reminderService,
                        items = assistantItems,
                        onAddItem = { cat, title, details, due, amt ->
                            viewModel.viewModelScopeLaunchAddItem(cat, title, details, due, amt)
                        },
                        onToggleDone = { item -> viewModel.viewModelScopeToggleItem(item) },
                        onDeleteItem = { id -> viewModel.viewModelScopeDeleteItem(id) },
                        onShowMessage = { viewModel.showBanner(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.APP_LAUNCHER -> AppLauncherScreen(
                        apps = installedApps,
                        onLaunchApp = { name ->
                            val (_, msg) = viewModel.appLauncherService.openAppByName(name)
                            viewModel.showBanner(msg)
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.PHONE_CONTROL -> PhoneControlScreen(
                        masterAutomationEnabled = settings.phoneAutomationMasterEnabled,
                        isAccessibilityConnected = isAccessibilityConnected,
                        screenReadoutResult = screenReadoutResult,
                        onToggleMasterAutomation = { enabled ->
                            viewModel.privacyManager.updateSettings {
                                it.copy(phoneAutomationMasterEnabled = enabled)
                            }
                        },
                        onExplainScreenInHindi = { viewModel.explainCurrentScreen() },
                        onRunAction = { label, block -> viewModel.runAccessibilityAction(label, block) },
                        onRequestConfirmation = { viewModel.requestConfirmation(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.YOUTUBE_MUSIC -> YouTubeMusicScreen(
                        onSearchYouTube = { query ->
                            val (_, msg) = viewModel.appLauncherService.openYouTubeSearch(query)
                            viewModel.showBanner(msg)
                        },
                        onVoiceSongRequest = {
                            viewModel.selectTab(AppTab.CHAT)
                            handleMicToggle()
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.WEB_SEARCH -> WebSearchScreen(
                        searchResult = webSearchResult,
                        searchState = webSearchState,
                        onRunSearch = { viewModel.runWebSearch(it) },
                        onOpenUrl = { url ->
                            val (_, msg) = viewModel.appLauncherService.openWebUrl(url)
                            viewModel.showBanner(msg)
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.COMMUNICATION -> CommunicationScreen(
                        onRequestConfirmation = { viewModel.requestConfirmation(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.TERMUX_GUIDE -> TermuxGuideScreen(
                        onBack = { viewModel.navigateBack() }
                    )
                    ToolRoute.NONE -> {}
                }
            } else {
                when (currentTab) {
                    AppTab.HOME -> HomeScreen(
                        settings = settings,
                        isOnline = isOnline,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        isThinking = chatState is AiTaskState.Loading || chatState is AiTaskState.Streaming,
                        partialTranscript = partialTranscript,
                        chatState = chatState,
                        ttsError = ttsError,
                        onMicToggle = handleMicToggle,
                        onStopSpeaking = { viewModel.stopSpeaking() },
                        onRepeatLast = { viewModel.repeatLastVoiceReply() },
                        onSpeakText = { viewModel.speakMessage(it) },
                        onRetryLast = { viewModel.retryLastPrompt() },
                        onSwitchToFirebaseAi = { viewModel.switchToDefaultFirebaseAi(testNow = false) },
                        onSendQuickPrompt = { prompt -> viewModel.sendChatMessage(prompt, switchToChatTab = true) },
                        onNavigateTab = { viewModel.selectTab(it) },
                        onOpenTool = { viewModel.openTool(it) }
                    )
                    AppTab.CHAT -> ChatScreen(
                        settings = settings,
                        isOnline = isOnline,
                        messages = chatMessages,
                        chatState = chatState,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        partialTranscript = partialTranscript,
                        ttsError = ttsError,
                        onSendMessage = { viewModel.sendChatMessage(it) },
                        onMicToggle = handleMicToggle,
                        onStopSpeaking = { viewModel.stopSpeaking() },
                        onRepeatLast = { viewModel.repeatLastVoiceReply() },
                        onSpeakText = { viewModel.speakMessage(it) },
                        onToggleContinuousVoice = { enabled ->
                            viewModel.privacyManager.updateSettings {
                                it.copy(continuousVoiceMode = enabled)
                            }
                        },
                        onClearChat = { viewModel.clearChatHistory() },
                        onRetryLast = { viewModel.retryLastPrompt() },
                        onSwitchToFirebaseAi = { viewModel.switchToDefaultFirebaseAi(testNow = false) },
                        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                        onExecuteAction = { suggestion ->
                            val (_, msg) = viewModel.executeActionSuggestion(suggestion)
                            viewModel.showBanner(msg)
                        }
                    )
                    AppTab.TOOLS -> ToolsHubScreen(
                        onOpenTool = { viewModel.openTool(it) }
                    )
                    AppTab.ONLINE_KAAM -> OnlineKaamScreen(
                        onOpenUrl = { url ->
                            val (_, msg) = viewModel.appLauncherService.openWebUrl(url)
                            viewModel.showBanner(msg)
                        },
                        onAskYesminAboutPortal = { title, url ->
                            viewModel.askYesminAboutPortal(title, url)
                        },
                        onExplainBankSms = { sms -> viewModel.explainBankSmsSafely(sms) }
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        isOnline = isOnline,
                        diagnostics = diagnostics,
                        availableVoices = availableVoices,
                        memories = memories,
                        isAccessibilityConnected = isAccessibilityConnected,
                        connectionTestMessage = connectionTestMessage,
                        isTestingConnection = isTestingConnection,
                        ttsError = ttsError,
                        isSpeaking = isSpeaking,
                        onUpdateSettings = { transform -> viewModel.privacyManager.updateSettings(transform) },
                        onSaveApiKeyOnly = { key, restModel, silent -> viewModel.saveApiKeyOnly(key, restModel, silent) },
                        onSaveApiKeyAndTest = { key, restModel -> viewModel.saveApiKeyAndTest(key, restModel) },
                        onSwitchToFirebaseAi = { viewModel.switchToDefaultFirebaseAi(testNow = true) },
                        onTestConnection = { viewModel.testGeminiConnection() },
                        onTestVoice = { viewModel.testVoiceOutput() },
                        onStopVoice = { viewModel.stopSpeaking() },
                        onOpenSystemTtsSettings = { viewModel.openSystemTtsSettings() },
                        onClearChatHistory = { viewModel.clearChatHistory() },
                        onAddMemory = { viewModel.addManualMemory(it) },
                        onDeleteMemory = { viewModel.deleteMemory(it) },
                        onClearAllMemories = { viewModel.clearAllMemories() },
                        onExportDataUri = { uri -> viewModel.exportAllDataToUri(uri) },
                        onOpenTermuxGuide = { viewModel.openTool(ToolRoute.TERMUX_GUIDE) }
                    )
                }
            }
        }
    }

    PendingConfirmationModal(
        confirmation = pendingConfirmation,
        onConfirm = { viewModel.confirmPendingAction() },
        onDismiss = { viewModel.dismissConfirmation() }
    )
}
