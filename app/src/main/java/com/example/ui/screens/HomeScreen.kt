package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AiProviderMode
import com.example.model.AppTab
import com.example.model.ToolRoute
import com.example.model.YesminSettings
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminAnimatedOrb
import com.example.ui.components.YesminHeaderBar
import com.example.ui.components.YesminStatusPill
import com.example.ui.theme.CompanionRose
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricViolet
import com.example.viewmodel.AiTaskState
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaBorder
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.NebulaSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class HomeQuickAction(
    val title: String,
    val hindiLabel: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    settings: YesminSettings,
    isOnline: Boolean,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    isProcessingAudio: Boolean,
    micAmplitude: Float,
    partialTranscript: String,
    chatState: AiTaskState,
    ttsError: String?,
    onMicToggle: () -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onStopSpeaking: () -> Unit,
    onRepeatLast: () -> Unit,
    onSpeakText: (String) -> Unit,
    onRetryLast: () -> Unit,
    onSwitchToFirebaseAi: () -> Unit,
    onSendQuickPrompt: (String) -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onOpenTool: (ToolRoute) -> Unit
) {
    var quickInput by rememberSaveable { mutableStateOf("") }

    val quickActions = listOf(
        HomeQuickAction("Talk to Yesmin", "Voice & Chat", Icons.AutoMirrored.Filled.Chat, ElectricViolet, "qa_talk") {
            onNavigateTab(AppTab.CHAT)
        },
        HomeQuickAction("Open Apps", "App Launcher", Icons.Filled.Apps, LuminousCyan, "qa_apps") {
            onOpenTool(ToolRoute.APP_LAUNCHER)
        },
        HomeQuickAction("Online Services", "Govt & Portals", Icons.Filled.Public, EmeraldOnline, "qa_online") {
            onNavigateTab(AppTab.ONLINE_KAAM)
        },
        HomeQuickAction("Camera", "Camera Vision", Icons.Filled.CameraAlt, CompanionRose, "qa_camera") {
            onOpenTool(ToolRoute.CAMERA_VISION)
        },
        HomeQuickAction("Coding", "Coding Studio", Icons.Filled.Code, LuminousCyan, "qa_coding") {
            onOpenTool(ToolRoute.CODING_STUDIO)
        },
        HomeQuickAction("Documents", "PDF & Files", Icons.Filled.Description, ElectricViolet, "qa_docs") {
            onOpenTool(ToolRoute.DOCUMENTS)
        },
        HomeQuickAction("Reminders", "Notes & Tasks", Icons.Filled.Alarm, CompanionRose, "qa_reminders") {
            onOpenTool(ToolRoute.REMINDERS)
        },
        HomeQuickAction("YouTube", "Songs & Videos", Icons.Filled.MusicNote, Color(0xFFFF4D6D), "qa_youtube") {
            onOpenTool(ToolRoute.YOUTUBE_MUSIC)
        },
        HomeQuickAction("Phone Control", "Accessibility", Icons.Filled.TouchApp, LuminousCyan, "qa_control") {
            onOpenTool(ToolRoute.PHONE_CONTROL)
        },
        HomeQuickAction("Settings", "AI Settings", Icons.Filled.Settings, ElectricViolet, "qa_settings") {
            onNavigateTab(AppTab.SETTINGS)
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBlack, Color(0xFF0A0D1A), ObsidianBlack)
                )
            )
    ) {
        val activeModelLabel = if (settings.providerMode == AiProviderMode.CUSTOM_API_KEY) {
            settings.customRestModelId
        } else {
            settings.selectedModel.modelId
        }
        YesminHeaderBar(
            title = "YESMIN AI",
            subtitle = "${settings.personality.displayName} • $activeModelLabel",
            trailingContent = {
                YesminStatusPill(isOnline = isOnline)
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier.widthIn(max = 620.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    YesminAnimatedOrb(
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        isThinking = isThinking || isProcessingAudio,
                        micAmplitude = micAmplitude,
                        size = 148.dp,
                        onClick = onMicToggle
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val greeting = when {
                        isProcessingAudio -> "Understanding what you said..."
                        isListening -> "I'm listening ${settings.userName}... Speak now"
                        isSpeaking -> "Yesmin is speaking..."
                        isThinking -> "Thinking..."
                        else -> "Hello ${settings.userName}, I'm Yesmin ✨"
                    }

                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (isListening) {
                        Spacer(modifier = Modifier.height(6.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { micAmplitude.coerceIn(0.08f, 1f) },
                            color = LuminousCyan,
                            trackColor = NebulaElevated,
                            modifier = Modifier
                                .width(160.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }

                    if (partialTranscript.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "\"$partialTranscript\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LuminousCyan,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                        val statusHint = when {
                            isProcessingAudio ->
                                "Processing your voice audio..."
                            isListening && settings.continuousVoiceMode ->
                                "Hands-free mic active — speak anytime without pressing any button"
                            isSpeaking && settings.continuousVoiceMode ->
                                "Yesmin will keep listening automatically after speaking"
                            settings.continuousVoiceMode ->
                                "Hands-free auto-talk is ON — no button tap needed"
                            else ->
                                "Tap the orb or mic to talk with Yesmin anytime"
                        }
                        Text(
                            text = statusHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    FilterChip(
                        selected = settings.continuousVoiceMode,
                        onClick = { onToggleHandsFree(!settings.continuousVoiceMode) },
                        label = {
                            Text(
                                if (settings.continuousVoiceMode) "Hands-Free Auto Talk: ON"
                                else "Hands-Free Auto Talk: OFF"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                            selectedLabelColor = LuminousCyan,
                            selectedLeadingIconColor = LuminousCyan
                        ),
                        modifier = Modifier.testTag("home_hands_free_chip")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Voice & Camera Primary Controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isListening) LuminousCyan else ElectricViolet,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onMicToggle)
                                .testTag("home_mic_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = "Voice Microphone",
                                    tint = if (isListening) ObsidianBlack else TextPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isListening) "Stop" else "Speak",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isListening) ObsidianBlack else TextPrimary
                                )
                            }
                        }

                        FilledIconButton(
                            onClick = onStopSpeaking,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = NebulaElevated),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_stop_tts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop speaking",
                                tint = CompanionRose
                            )
                        }

                        FilledIconButton(
                            onClick = onRepeatLast,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = NebulaElevated),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_repeat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = "Repeat last answer",
                                tint = LuminousCyan
                            )
                        }

                        FilledIconButton(
                            onClick = { onOpenTool(ToolRoute.CAMERA_VISION) },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = NebulaElevated),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Open Camera Vision",
                                tint = ElectricViolet
                            )
                        }
                    }
                }
            }

            // Quick Text Prompt Box
            item {
                NebulaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = quickInput,
                            onValueChange = { quickInput = it },
                            placeholder = {
                                Text(
                                    "Ask Yesmin anything or give a command...",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LuminousCyan,
                                unfocusedBorderColor = NebulaBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_quick_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledIconButton(
                            onClick = {
                                if (quickInput.isNotBlank()) {
                                    val text = quickInput
                                    quickInput = ""
                                    onSendQuickPrompt(text)
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = LuminousCyan),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("home_quick_send")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send prompt",
                                tint = ObsidianBlack
                            )
                        }
                    }
                }
            }

            // Live Yesmin Reply / Error Card directly on Home
            if (chatState !is AiTaskState.Idle) {
                item {
                    val border = when (chatState) {
                        is AiTaskState.Error -> CoralError
                        is AiTaskState.Success, is AiTaskState.Streaming -> LuminousCyan
                        else -> ElectricViolet
                    }
                    NebulaCard(
                        borderColor = border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 620.dp)
                    ) {
                        when (chatState) {
                            is AiTaskState.Loading -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = LuminousCyan,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Yesmin is preparing a reply...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            is AiTaskState.Streaming -> {
                                Text("Yesmin AI:", style = MaterialTheme.typography.labelSmall, color = LuminousCyan)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(chatState.partialText, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                            is AiTaskState.Success -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Yesmin AI:", style = MaterialTheme.typography.labelSmall, color = LuminousCyan)
                                    IconButton(
                                        onClick = { onSpeakText(chatState.text) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Speak reply",
                                            tint = LuminousCyan
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(chatState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                if (!ttsError.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(ttsError, style = MaterialTheme.typography.bodySmall, color = CoralError)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(onClick = { onNavigateTab(AppTab.CHAT) }) {
                                    Text("View Full Chat", color = LuminousCyan)
                                }
                            }
                            is AiTaskState.Error -> {
                                Text("Connection / AI Error:", style = MaterialTheme.typography.labelSmall, color = CoralError)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(chatState.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onRetryLast,
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                                    ) {
                                        Text("Retry")
                                    }
                                    OutlinedButton(onClick = { onNavigateTab(AppTab.SETTINGS) }) {
                                        Text("AI Settings", color = LuminousCyan)
                                    }
                                    if (settings.providerMode != AiProviderMode.FIREBASE_AI_LOGIC) {
                                        OutlinedButton(onClick = onSwitchToFirebaseAi) {
                                            Text("Default AI", color = EmeraldOnline)
                                        }
                                    }
                                }
                            }
                            else -> {}
                        }
                    }
                }
            }

            // 10 Quick Actions Grid
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                ) {
                    Text(
                        text = "Quick Actions",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        maxItemsInEachRow = 2
                    ) {
                        quickActions.forEach { action ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = NebulaSurface,
                                border = BorderStroke(1.dp, NebulaBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = action.onClick)
                                    .testTag(action.testTag)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(action.accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = action.icon,
                                            contentDescription = action.title,
                                            tint = action.accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = action.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = action.hindiLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
