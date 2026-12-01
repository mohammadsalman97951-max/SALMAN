package com.example.ui.screens

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsAccessibility
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.MemoryFactEntity
import com.example.model.AiProviderMode
import com.example.model.GeminiModelOption
import com.example.model.YesminLanguage
import com.example.model.YesminPersonality
import com.example.model.YesminSettings
import com.example.service.AiDiagnosticEntry
import com.example.service.TtsVoiceOption
import com.example.service.YesminAccessibilityService
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.components.YesminStatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CompanionRose
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaBorder
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: YesminSettings,
    isOnline: Boolean,
    diagnostics: List<AiDiagnosticEntry>,
    availableVoices: List<TtsVoiceOption>,
    memories: List<MemoryFactEntity>,
    isAccessibilityConnected: Boolean,
    connectionTestMessage: String?,
    isTestingConnection: Boolean,
    ttsError: String?,
    isSpeaking: Boolean,
    onUpdateSettings: ((YesminSettings) -> YesminSettings) -> Unit,
    onSaveApiKeyOnly: (String, String, Boolean) -> Unit,
    onSaveApiKeyAndTest: (String, String) -> Unit,
    onSwitchToFirebaseAi: () -> Unit,
    onTestConnection: () -> Unit,
    onTestVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onOpenSystemTtsSettings: () -> Unit,
    onClearChatHistory: () -> Unit,
    onAddMemory: (String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearAllMemories: () -> Unit,
    onExportDataUri: (android.net.Uri) -> Unit,
    onOpenTermuxGuide: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val sectionOffsets = remember { mutableStateMapOf<Int, Int>() }

    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var newMemoryText by rememberSaveable { mutableStateOf("") }
    var pasteNotice by remember { mutableStateOf<String?>(null) }

    // Stable draft states prevent ActionMode paste popup teardown during recomposition
    var userNameDraft by rememberSaveable { mutableStateOf(settings.userName) }
    var apiKeyDraft by rememberSaveable { mutableStateOf(settings.customApiKey) }
    var restModelDraft by rememberSaveable { mutableStateOf(settings.customRestModelId) }
    var proxyUrlDraft by rememberSaveable { mutableStateOf(settings.backendProxyUrl) }
    var tempDraft by remember(settings.temperature) { mutableFloatStateOf(settings.temperature) }
    var maxTokensDraft by remember(settings.maxTokens) { mutableIntStateOf(settings.maxTokens) }
    var speedDraft by remember(settings.voiceSpeed) { mutableFloatStateOf(settings.voiceSpeed) }
    var pitchDraft by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }

    LaunchedEffect(settings.customApiKey) {
        if (settings.customApiKey.isEmpty() && apiKeyDraft.isNotEmpty()) {
            // Only clear draft if cleared externally; otherwise sync initial non-empty saved key
        } else if (apiKeyDraft.isBlank() && settings.customApiKey.isNotBlank()) {
            apiKeyDraft = settings.customApiKey
        }
    }

    val latestKeyDraft by rememberUpdatedState(apiKeyDraft)
    val latestRestModelDraft by rememberUpdatedState(restModelDraft)
    val latestSavedKey by rememberUpdatedState(settings.customApiKey)

    DisposableEffect(Unit) {
        onDispose {
            val cleaned = latestKeyDraft.trim()
            if (cleaned.startsWith("AIza") && cleaned.length >= 25 && cleaned != latestSavedKey) {
                onSaveApiKeyOnly(cleaned, latestRestModelDraft, true)
            }
        }
    }

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> cameraGranted = granted }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> micGranted = granted }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { onExportDataUri(it) }
    }

    val sectionChips = listOf(
        "Gemini API Key",
        "Voice / आवाज़",
        "Personality",
        "Memory",
        "Permissions",
        "Backup & Logs"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "YESMIN AI सेटिंग्स",
            subtitle = "Gemini API Key, आवाज़, व्यक्तित्व, मेमोरी और अनुमतियां",
            trailingContent = {
                YesminStatusPill(isOnline = isOnline)
            }
        )

        // Quick-Jump Tabs inside Settings for effortless navigation on smaller screens
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(sectionChips) { index, label ->
                AssistChip(
                    onClick = {
                        val targetY = sectionOffsets[index] ?: 0
                        coroutineScope.launch {
                            scrollState.animateScrollTo(targetY)
                        }
                    },
                    label = { Text(label) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = NebulaElevated,
                        labelColor = LuminousCyan
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // SECTION 0: Google Gemini AI Brain & API Key (Placed first so user can enter/test key immediately)
            NebulaCard(
                borderColor = ElectricViolet,
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { sectionOffsets[0] = it.positionInParent().y.toInt() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, null, tint = ElectricViolet)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Google Gemini AI Brain & API Key", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))

                Text("AI Provider Mode:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                AiProviderMode.entries.forEach { mode ->
                    val isSelected = settings.providerMode == mode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) ElectricViolet.copy(alpha = 0.22f) else NebulaElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) LuminousCyan else NebulaBorder
                        ),
                        onClick = { onUpdateSettings { it.copy(providerMode = mode) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("provider_${mode.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isSelected) "✓ ${mode.title}" else mode.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) LuminousCyan else TextPrimary
                            )
                            Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "अपनी Personal Gemini API Key डालें:",
                        style = MaterialTheme.typography.labelLarge,
                        color = LuminousCyan,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clipText.isNotBlank()) {
                                val cleaned = clipText.trim().removePrefix("GEMINI_API_KEY=").trim('"', '\'', ' ')
                                apiKeyDraft = cleaned
                                pasteNotice = null
                                onSaveApiKeyOnly(cleaned, restModelDraft, false)
                            } else {
                                pasteNotice = "क्लिपबोर्ड खाली है — पहले अपनी API Key कॉपी करें।"
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("paste_api_key_button")
                    ) {
                        Icon(Icons.Filled.ContentPaste, null, tint = LuminousCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paste & Save", color = LuminousCyan, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { raw ->
                        apiKeyDraft = raw
                        pasteNotice = null
                    },
                    label = { Text("Gemini API Key (AIza...)") },
                    placeholder = { Text("यहाँ अपनी Gemini API Key पेस्ट करें...", color = TextMuted) },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showApiKey = !showApiKey },
                            modifier = Modifier.testTag("toggle_api_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Show or hide API key",
                                tint = LuminousCyan
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LuminousCyan,
                        unfocusedBorderColor = NebulaBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_api_key_input")
                )

                Spacer(modifier = Modifier.height(6.dp))
                val keyStatusText = when {
                    pasteNotice != null -> pasteNotice!!
                    apiKeyDraft.isNotBlank() && apiKeyDraft.trim() != settings.customApiKey ->
                        "बॉक्स की Key अभी सेव नहीं हुई — नीचे 'Save Key' दबाएं।"
                    settings.customApiKey.isNotBlank() ->
                        "✓ सुरक्षित सेव है (...${settings.customApiKey.takeLast(4)}) • Active Mode: ${settings.providerMode.title}"
                    else ->
                        "अभी कोई Personal Key सेव नहीं है।"
                }
                val keyStatusColor = when {
                    pasteNotice != null -> CoralError
                    apiKeyDraft.isNotBlank() && apiKeyDraft.trim() != settings.customApiKey -> AmberWarning
                    settings.customApiKey.isNotBlank() -> EmeraldOnline
                    else -> TextSecondary
                }
                Text(
                    text = keyStatusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = keyStatusColor
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Personal API Key Model (v1beta REST):",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash").forEach { mId ->
                        FilterChip(
                            selected = restModelDraft.trim() == mId,
                            onClick = {
                                restModelDraft = mId
                                onUpdateSettings { it.copy(customRestModelId = mId) }
                            },
                            label = { Text(mId) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuminousCyan.copy(alpha = 0.22f),
                                selectedLabelColor = LuminousCyan
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = restModelDraft,
                    onValueChange = { restModelDraft = it },
                    label = { Text("Custom REST Model ID (optional)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LuminousCyan,
                        unfocusedBorderColor = NebulaBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSaveApiKeyOnly(apiKeyDraft, restModelDraft, false) },
                        enabled = !isTestingConnection,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_api_key_only_button")
                    ) {
                        Text("Save Key", color = LuminousCyan)
                    }
                    Button(
                        onClick = { onSaveApiKeyAndTest(apiKeyDraft, restModelDraft) },
                        enabled = !isTestingConnection,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_and_test_api_key_button")
                    ) {
                        if (isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TextPrimary, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Save & Test", color = TextPrimary)
                    }
                }
                if (settings.customApiKey.isNotBlank() || apiKeyDraft.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            apiKeyDraft = ""
                            pasteNotice = null
                            onUpdateSettings {
                                it.copy(
                                    customApiKey = "",
                                    providerMode = AiProviderMode.FIREBASE_AI_LOGIC
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear Saved API Key & Reset to Firebase AI", color = CoralError)
                    }
                }

                if (!connectionTestMessage.isNullOrBlank() || isTestingConnection) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val statusMsg = connectionTestMessage ?: "कनेक्शन टेस्ट हो रहा है..."
                    val isSuccess = statusMsg.contains("सफल") || statusMsg.startsWith("✓")
                    val borderCol = when {
                        isTestingConnection -> LuminousCyan
                        isSuccess -> EmeraldOnline
                        else -> CoralError
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = borderCol.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, borderCol.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = statusMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                            if (!isTestingConnection && !isSuccess && settings.providerMode != AiProviderMode.FIREBASE_AI_LOGIC) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onSwitchToFirebaseAi,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Use Default Firebase AI (बिना Key के चलाएं)", color = LuminousCyan)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AmberWarning.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "सुरक्षा चेतावनी: किसी भी Android APK के अंदर सीधे API Key रखना 100% सुरक्षित नहीं होता (APK को डीकंपाइल किया जा सकता है)। Production उपयोग के लिए Backend Proxy URL या डिफ़ॉल्ट Firebase AI Logic (App Check) का उपयोग करें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberWarning,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (settings.providerMode == AiProviderMode.BACKEND_PROXY) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = proxyUrlDraft,
                        onValueChange = {
                            proxyUrlDraft = it
                            onUpdateSettings { s -> s.copy(backendProxyUrl = it) }
                        },
                        label = { Text("Secure HTTPS Backend Proxy URL") },
                        placeholder = { Text("https://your-server.example.com/api/gemini", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuminousCyan,
                            unfocusedBorderColor = NebulaBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (settings.providerMode == AiProviderMode.FIREBASE_AI_LOGIC) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Firebase AI Logic Model:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    GeminiModelOption.entries.forEach { m ->
                        FilterChip(
                            selected = settings.selectedModel == m,
                            onClick = { onUpdateSettings { it.copy(selectedModel = m) } },
                            label = { Text("${m.label} — ${m.note}") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuminousCyan.copy(alpha = 0.2f),
                                selectedLabelColor = LuminousCyan
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Temperature (रचनात्मकता): ${"%.1f".format(tempDraft)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
                Slider(
                    value = tempDraft,
                    onValueChange = { tempDraft = it },
                    onValueChangeFinished = { onUpdateSettings { it.copy(temperature = tempDraft) } },
                    valueRange = 0.0f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = LuminousCyan, activeTrackColor = ElectricViolet)
                )

                Text(
                    text = "Max Response Length: $maxTokensDraft tokens",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
                Slider(
                    value = maxTokensDraft.toFloat(),
                    onValueChange = { maxTokensDraft = (it / 128).roundToInt() * 128 },
                    onValueChangeFinished = { onUpdateSettings { it.copy(maxTokens = maxTokensDraft) } },
                    valueRange = 256f..4096f,
                    colors = SliderDefaults.colors(thumbColor = ElectricViolet, activeTrackColor = LuminousCyan)
                )

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (apiKeyDraft.isNotBlank() &&
                            (settings.providerMode == AiProviderMode.CUSTOM_API_KEY || apiKeyDraft.trim() != settings.customApiKey)
                        ) {
                            onSaveApiKeyAndTest(apiKeyDraft, restModelDraft)
                        } else {
                            onTestConnection()
                        }
                    },
                    enabled = !isTestingConnection,
                    colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_api_connection_button")
                ) {
                    if (isTestingConnection) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Connect / Test Gemini API", color = ObsidianBlack)
                }

                if (!connectionTestMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = connectionTestMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (connectionTestMessage.contains("सफल")) EmeraldOnline else CoralError
                    )
                }
            }

            // SECTION 1: Voice Settings (TTS & Female Voice)
            NebulaCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { sectionOffsets[1] = it.positionInParent().y.toInt() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.RecordVoiceOver, null, tint = LuminousCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("वॉइस सेटिंग्स (बोलकर जवाब देना)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))

                SettingSwitchRow(
                    title = "Auto Speak Replies (उत्तर बोलकर सुनाएं)",
                    checked = settings.autoSpeakReplies,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoSpeakReplies = v) } }
                )
                SettingSwitchRow(
                    title = "Continuous Voice Conversation Mode",
                    checked = settings.continuousVoiceMode,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(continuousVoiceMode = v) } }
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onTestVoice,
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_test_voice_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = ObsidianBlack, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("बोलकर जांचें", color = ObsidianBlack)
                    }
                    if (isSpeaking) {
                        OutlinedButton(onClick = onStopVoice) {
                            Icon(Icons.Filled.Stop, null, tint = CompanionRose, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("रुकें", color = CompanionRose)
                        }
                    } else {
                        OutlinedButton(onClick = onOpenSystemTtsSettings) {
                            Icon(Icons.Filled.Settings, null, tint = ElectricViolet, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Phone TTS", color = TextPrimary)
                        }
                    }
                }

                if (!ttsError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CoralError.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = ttsError,
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralError,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Voice Speed: ${"%.2f".format(speedDraft)}x", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                Slider(
                    value = speedDraft,
                    onValueChange = { speedDraft = it },
                    onValueChangeFinished = { onUpdateSettings { it.copy(voiceSpeed = speedDraft) } },
                    valueRange = 0.6f..1.6f
                )

                Text("Voice Pitch: ${"%.2f".format(pitchDraft)}x", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                Slider(
                    value = pitchDraft,
                    onValueChange = { pitchDraft = it },
                    onValueChangeFinished = { onUpdateSettings { it.copy(voicePitch = pitchDraft) } },
                    valueRange = 0.7f..1.4f
                )

                if (availableVoices.isNotEmpty()) {
                    Text("Available Hindi / Indian Voices:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    availableVoices.take(6).forEach { voice ->
                        FilterChip(
                            selected = settings.preferredVoiceName == voice.name,
                            onClick = { onUpdateSettings { it.copy(preferredVoiceName = voice.name) } },
                            label = { Text(voice.displayLabel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // SECTION 2: User Name & Personality
            NebulaCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { sectionOffsets[2] = it.positionInParent().y.toInt() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Psychology, null, tint = LuminousCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("व्यक्तित्व और भाषा (Personality & Language)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = userNameDraft,
                        onValueChange = {
                            userNameDraft = it
                            onUpdateSettings { s -> s.copy(userName = it) }
                        },
                        label = { Text("आपका नाम (Yesmin आपको इसी नाम से बुलाएगी)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuminousCyan,
                            unfocusedBorderColor = NebulaBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_username_input")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Yesmin Personality Mode:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))

                YesminPersonality.entries.chunked(2).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { p ->
                            FilterChip(
                                selected = settings.personality == p,
                                onClick = { onUpdateSettings { it.copy(personality = p) } },
                                label = { Text(p.displayName) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                                    selectedLabelColor = LuminousCyan
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Preferred Language:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YesminLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { onUpdateSettings { it.copy(language = lang) } },
                            label = { Text(lang.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuminousCyan.copy(alpha = 0.22f),
                                selectedLabelColor = LuminousCyan
                            )
                        )
                    }
                }
            }

            // SECTION 3: Memory & Privacy Controls
            NebulaCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { sectionOffsets[3] = it.positionInParent().y.toInt() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Memory, null, tint = ElectricViolet)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("मेमोरी और प्राइवेसी (Memory & History)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))

                SettingSwitchRow(
                    title = "Conversation Memory (बातें याद रखें)",
                    checked = settings.memoryEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(memoryEnabled = v) } }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onClearChatHistory,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear Chat", color = CoralError)
                    }
                    OutlinedButton(
                        onClick = onClearAllMemories,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear Memories", color = CoralError)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMemoryText,
                        onValueChange = { newMemoryText = it },
                        placeholder = { Text("नई मेमोरी जोड़ें (जैसे: मेरा शहर लखनऊ है)", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (newMemoryText.isNotBlank()) {
                                onAddMemory(newMemoryText)
                                newMemoryText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                    ) {
                        Text("Save")
                    }
                }

                if (memories.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    memories.take(8).forEach { mem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("• ${mem.fact}", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDeleteMemory(mem.id) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.Delete, "Delete memory", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // SECTION 4: Permissions & Phone Automation Status
            NebulaCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { sectionOffsets[4] = it.positionInParent().y.toInt() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, null, tint = LuminousCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("अनुमतियां और फोन कंट्रोल (Permissions)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(10.dp))

                SettingSwitchRow(
                    title = "Phone Automation Master Switch",
                    checked = settings.phoneAutomationMasterEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(phoneAutomationMasterEnabled = v) } }
                )

                PermissionStatusRow(
                    label = "Camera Permission",
                    granted = cameraGranted,
                    actionText = "Allow",
                    onAction = { cameraPermLauncher.launch(Manifest.permission.CAMERA) }
                )
                PermissionStatusRow(
                    label = "Microphone Permission",
                    granted = micGranted,
                    actionText = "Allow",
                    onAction = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
                PermissionStatusRow(
                    label = "Accessibility Service",
                    granted = isAccessibilityConnected,
                    actionText = "Open Settings",
                    onAction = { YesminAccessibilityService.openAccessibilitySettings(context) }
                )
            }

            // SECTION 5: Error Diagnostics, Export Data & About
            NebulaCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { sectionOffsets[5] = it.positionInParent().y.toInt() }
            ) {
                Text("डायग्नोस्टिक्स, बैकअप और जानकारी", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { exportLauncher.launch("yesmin_ai_backup.json") },
                    colors = ButtonDefaults.buttonColors(containerColor = NebulaElevated),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Download, null, tint = LuminousCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Local Backup (JSON)", color = TextPrimary)
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenTermuxGuide,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.SettingsAccessibility, null, tint = ElectricViolet)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("OPPO A7 Architecture & Termux APK Guide", color = TextPrimary)
                }

                if (diagnostics.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Recent AI Diagnostics:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    diagnostics.take(5).forEach { entry ->
                        Text(
                            text = "• [${entry.status}] ${entry.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (entry.isError) CoralError else EmeraldOnline
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "YESMIN AI v1.0 • Lightweight Native Kotlin + Jetpack Compose • Local-first privacy (no secret recording, no secret control, no hidden banking access).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = LuminousCyan,
                uncheckedTrackColor = NebulaElevated
            )
        )
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    actionText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = if (granted) EmeraldOnline else AmberWarning,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(
                text = if (granted) "Granted (चालू)" else "Not granted (अनुमति बाकी)",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) EmeraldOnline else AmberWarning
            )
        }
        OutlinedButton(onClick = onAction) {
            Text(actionText, color = LuminousCyan)
        }
    }
}
