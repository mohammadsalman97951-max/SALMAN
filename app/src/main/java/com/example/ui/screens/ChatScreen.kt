package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessageEntity
import com.example.model.ActionSuggestionType
import com.example.model.YesminActionSuggestion
import com.example.model.YesminSettings
import com.example.ui.components.YesminHeaderBar
import com.example.ui.components.YesminStatusPill
import com.example.ui.theme.CompanionRose
import com.example.ui.theme.CoralError
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaBorder
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.NebulaSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiTaskState

@Composable
fun ChatScreen(
    settings: YesminSettings,
    isOnline: Boolean,
    messages: List<ChatMessageEntity>,
    chatState: AiTaskState,
    isListening: Boolean,
    isSpeaking: Boolean,
    isProcessingAudio: Boolean,
    micAmplitude: Float,
    partialTranscript: String,
    ttsError: String?,
    onSendMessage: (String) -> Unit,
    onMicToggle: () -> Unit,
    onStopSpeaking: () -> Unit,
    onRepeatLast: () -> Unit,
    onSpeakText: (String) -> Unit,
    onToggleContinuousVoice: (Boolean) -> Unit,
    onClearChat: () -> Unit,
    onRetryLast: () -> Unit,
    onSwitchToFirebaseAi: () -> Unit,
    onOpenSettings: () -> Unit,
    onExecuteAction: (YesminActionSuggestion) -> Unit
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, chatState) {
        val hasTrailingStateItem = chatState is AiTaskState.Loading ||
            chatState is AiTaskState.Streaming ||
            chatState is AiTaskState.Error
        val totalItems = messages.size + if (hasTrailingStateItem) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val samplePrompts = listOf(
        "Search Arijit Singh songs on YouTube",
        "Yesmin open WhatsApp",
        "Remind me tomorrow at 8 AM",
        "Tell me about UP e-District portal",
        "Explain what is on my screen"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .imePadding()
    ) {
        YesminHeaderBar(
            title = "Chat with Yesmin",
            subtitle = "${settings.personality.displayName} • ${settings.language.displayName}",
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    YesminStatusPill(isOnline = isOnline)
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear chat history",
                            tint = TextSecondary
                        )
                    }
                }
            }
        )

        // Voice Bar
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = settings.continuousVoiceMode,
                    onClick = { onToggleContinuousVoice(!settings.continuousVoiceMode) },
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
                        selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                        selectedLabelColor = LuminousCyan,
                        selectedLeadingIconColor = LuminousCyan
                    )
                )
            }
            if (isSpeaking) {
                item {
                    AssistChip(
                        onClick = onStopSpeaking,
                        label = { Text("Stop Speaking") },
                        leadingIcon = { Icon(Icons.Filled.Stop, null, tint = CompanionRose) }
                    )
                }
            }
            item {
                AssistChip(
                    onClick = onRepeatLast,
                    label = { Text("Repeat") },
                    leadingIcon = { Icon(Icons.Filled.Replay, null, tint = LuminousCyan) }
                )
            }
        }

        // Chat Feed
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty() && chatState is AiTaskState.Idle) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Hello ${settings.userName} 💜",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "I'm Yesmin, your personal assistant. Talk or type anytime to ask questions, play songs, open apps, or get help with daily tasks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(samplePrompts) { prompt ->
                            AssistChip(
                                onClick = { onSendMessage(prompt) },
                                label = { Text(prompt, maxLines = 1) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = NebulaElevated,
                                    labelColor = LuminousCyan
                                )
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubble(
                            msg = msg,
                            onSpeakText = onSpeakText,
                            onExecuteAction = onExecuteAction
                        )
                    }

                    when (chatState) {
                        is AiTaskState.Loading -> {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = LuminousCyan,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        "Yesmin is thinking...",
                                        color = TextSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                        is AiTaskState.Streaming -> {
                            item {
                                ChatBubble(
                                    msg = ChatMessageEntity(role = "model", content = chatState.partialText),
                                    onSpeakText = onSpeakText,
                                    onExecuteAction = onExecuteAction
                                )
                            }
                        }
                        is AiTaskState.Error -> {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = CoralError.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = chatState.message,
                                            color = TextPrimary,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = onRetryLast,
                                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                                            ) {
                                                Text("Retry", color = TextPrimary)
                                            }
                                            androidx.compose.material3.OutlinedButton(onClick = onOpenSettings) {
                                                Text("AI Settings", color = LuminousCyan)
                                            }
                                            if (settings.providerMode != com.example.model.AiProviderMode.FIREBASE_AI_LOGIC) {
                                                androidx.compose.material3.OutlinedButton(onClick = onSwitchToFirebaseAi) {
                                                    Text("Default AI", color = com.example.ui.theme.EmeraldOnline)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {}
                    }
                }
            }
        }

        // Voice partial preview or TTS status notice
        if (!ttsError.isNullOrBlank()) {
            Surface(
                color = CoralError.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = ttsError,
                    color = CoralError,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
        if (isListening || isProcessingAudio || partialTranscript.isNotBlank()) {
            Surface(
                color = NebulaElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        text = when {
                            isProcessingAudio -> "Understanding what you said..."
                            partialTranscript.isNotBlank() -> "Listening: $partialTranscript"
                            else -> "Mic is active... Speak now"
                        },
                        color = LuminousCyan,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (isListening) {
                        Spacer(modifier = Modifier.height(4.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { micAmplitude.coerceIn(0.08f, 1f) },
                            color = LuminousCyan,
                            trackColor = NebulaSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                        )
                    }
                }
            }
        }

        // Composer
        Surface(
            color = NebulaSurface,
            border = BorderStroke(1.dp, NebulaBorder.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onMicToggle,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListening) LuminousCyan else NebulaElevated
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_mic_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = "Voice Mic",
                        tint = if (isListening) ObsidianBlack else LuminousCyan
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Message Yesmin...", color = TextMuted) },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricViolet,
                        unfocusedBorderColor = NebulaBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )

                Spacer(modifier = Modifier.width(8.dp))

                FilledIconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            val prompt = inputText
                            inputText = ""
                            onSendMessage(prompt)
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = ElectricViolet),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    msg: ChatMessageEntity,
    onSpeakText: (String) -> Unit,
    onExecuteAction: (YesminActionSuggestion) -> Unit
) {
    val isUser = msg.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) DeepViolet.copy(alpha = 0.45f) else NebulaSurface,
            border = BorderStroke(
                width = 1.dp,
                color = if (isUser) ElectricViolet.copy(alpha = 0.6f) else NebulaBorder
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) "You" else "Yesmin AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) LuminousCyan else CompanionRose
                    )
                    if (!isUser && msg.content.isNotBlank()) {
                        IconButton(
                            onClick = { onSpeakText(msg.content) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Speak reply aloud",
                                tint = LuminousCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                if (!msg.actionLabel.isNullOrBlank() && !msg.actionPayload.isNullOrBlank() && !msg.actionType.isNullOrBlank()) {
                    val actionType = runCatching { ActionSuggestionType.valueOf(msg.actionType) }.getOrNull()
                    if (actionType != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onExecuteAction(
                                    YesminActionSuggestion(msg.actionLabel, actionType, msg.actionPayload)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.OpenInNew, null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(msg.actionLabel, color = ObsidianBlack, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
