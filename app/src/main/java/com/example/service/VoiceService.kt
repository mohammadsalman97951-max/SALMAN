package com.example.service

import android.content.Context
import com.example.model.YesminSettings
import kotlinx.coroutines.flow.StateFlow

class VoiceService(context: Context) {
    val speechRecognition = SpeechRecognitionService(context)
    val textToSpeech = TextToSpeechService(context)

    val isListening: StateFlow<Boolean> = speechRecognition.isListening
    val partialTranscript: StateFlow<String> = speechRecognition.partialText
    val isSpeaking: StateFlow<Boolean> = textToSpeech.isSpeaking
    val availableVoices: StateFlow<List<TtsVoiceOption>> = textToSpeech.availableVoices
    val ttsError: StateFlow<String?> = textToSpeech.ttsError

    fun buildSpeechDialogIntent(settings: YesminSettings) =
        speechRecognition.buildSpeechDialogIntent(settings.language.speechLocaleTag)

    fun startListening(
        settings: YesminSettings,
        onResult: (String) -> Unit,
        onFallbackDialog: (() -> Unit)? = null,
        onError: (String) -> Unit
    ) {
        textToSpeech.stop()
        speechRecognition.startListening(
            languageTag = settings.language.speechLocaleTag,
            onResult = onResult,
            onFallbackDialog = onFallbackDialog,
            onError = onError
        )
    }

    fun stopListening() {
        speechRecognition.stopListening()
    }

    fun speakReply(
        text: String,
        settings: YesminSettings,
        onFinished: (() -> Unit)? = null
    ) {
        textToSpeech.speak(
            text = text,
            speed = settings.voiceSpeed,
            pitch = settings.voicePitch,
            preferredVoiceName = settings.preferredVoiceName,
            localeTag = settings.language.speechLocaleTag,
            onDone = onFinished
        )
    }

    fun stopSpeaking() {
        textToSpeech.stop()
    }

    fun repeatLastReply(settings: YesminSettings): Boolean {
        return textToSpeech.repeatLast(
            speed = settings.voiceSpeed,
            pitch = settings.voicePitch,
            preferredVoiceName = settings.preferredVoiceName,
            localeTag = settings.language.speechLocaleTag
        )
    }

    fun openSystemTtsSettings() {
        textToSpeech.openSystemTtsSettings()
    }

    fun shutdown() {
        speechRecognition.stopListening()
        textToSpeech.shutdown()
    }
}
