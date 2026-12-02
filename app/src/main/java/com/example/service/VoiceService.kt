package com.example.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.model.YesminSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlin.math.max

private const val TAG = "VoiceService"

class VoiceService(context: Context) {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    val speechRecognition = SpeechRecognitionService(context)
    val audioCapture = VoiceAudioCaptureService(context)
    val textToSpeech = TextToSpeechService(context)

    @Volatile
    private var preferDirectAudioForSession = false

    val isListening: StateFlow<Boolean> = combine(
        speechRecognition.isListening,
        audioCapture.isListening
    ) { asrListening, vadListening ->
        asrListening || vadListening
    }.stateIn(serviceScope, SharingStarted.Eagerly, false)

    val isUsingDirectAudio: StateFlow<Boolean> = audioCapture.isListening

    val micAmplitude: StateFlow<Float> = combine(
        speechRecognition.micAmplitude,
        audioCapture.micAmplitude
    ) { asrAmp, vadAmp ->
        max(asrAmp, vadAmp)
    }.stateIn(serviceScope, SharingStarted.Eagerly, 0f)

    val partialTranscript: StateFlow<String> = combine(
        speechRecognition.partialText,
        audioCapture.statusHint
    ) { asrPartial, vadHint ->
        when {
            asrPartial.isNotBlank() -> asrPartial
            vadHint.isNotBlank() -> vadHint
            else -> ""
        }
    }.stateIn(serviceScope, SharingStarted.Eagerly, "")

    val isSpeaking: StateFlow<Boolean> = textToSpeech.isSpeaking
    val availableVoices: StateFlow<List<TtsVoiceOption>> = textToSpeech.availableVoices
    val ttsError: StateFlow<String?> = textToSpeech.ttsError

    fun buildSpeechDialogIntent(settings: YesminSettings) =
        speechRecognition.buildSpeechDialogIntent(settings.language.speechLocaleTag)

    fun startListening(
        settings: YesminSettings,
        continuousMode: Boolean = settings.continuousVoiceMode,
        onResult: (String) -> Unit,
        onAudioCaptured: (ByteArray) -> Unit,
        onFallbackDialog: (() -> Unit)? = null,
        onError: (String) -> Unit
    ) {
        mainHandler.removeCallbacksAndMessages(null)
        textToSpeech.stop()
        speechRecognition.stopListening()
        audioCapture.stopListening(commitIfSpeechDetected = false)

        if (preferDirectAudioForSession || !speechRecognition.isAvailable()) {
            Log.d(TAG, "Starting Direct Mic Audio Capture (preferDirect=$preferDirectAudioForSession, srAvailable=${speechRecognition.isAvailable()})")
            startDirectAudioLoop(
                continuousMode = continuousMode,
                onAudioCaptured = onAudioCaptured,
                onFallbackDialog = onFallbackDialog,
                onError = onError
            )
            return
        }

        speechRecognition.startListening(
            languageTag = settings.language.speechLocaleTag,
            continuousMode = continuousMode,
            onResult = onResult,
            onFallbackToDirectAudio = { reason ->
                Log.i(TAG, "Switching voice engine to Direct Mic VAD + Gemini Audio ($reason)")
                preferDirectAudioForSession = true
                startDirectAudioLoop(
                    continuousMode = continuousMode,
                    onAudioCaptured = onAudioCaptured,
                    onFallbackDialog = onFallbackDialog,
                    onError = onError
                )
            },
            onFallbackDialog = onFallbackDialog,
            onError = onError
        )
    }

    private fun startDirectAudioLoop(
        continuousMode: Boolean,
        onAudioCaptured: (ByteArray) -> Unit,
        onFallbackDialog: (() -> Unit)?,
        onError: (String) -> Unit
    ) {
        audioCapture.startCapture(
            continuousMode = continuousMode,
            onAudioCaptured = onAudioCaptured,
            onNoSpeech = {
                if (continuousMode) {
                    mainHandler.postDelayed({
                        if (!textToSpeech.isSpeaking.value) {
                            startDirectAudioLoop(
                                continuousMode = true,
                                onAudioCaptured = onAudioCaptured,
                                onFallbackDialog = onFallbackDialog,
                                onError = onError
                            )
                        }
                    }, 200L)
                } else {
                    onError("No speech detected — tap Speak and talk clearly into the mic.")
                }
            },
            onError = { err ->
                if (!continuousMode && !err.contains("permission", ignoreCase = true) &&
                    speechRecognition.hasSpeechDialogActivity() && onFallbackDialog != null
                ) {
                    onFallbackDialog()
                } else {
                    onError(err)
                }
            }
        )
    }

    fun stopListening(commitCapturedSpeech: Boolean = false) {
        mainHandler.removeCallbacksAndMessages(null)
        speechRecognition.stopListening()
        audioCapture.stopListening(commitIfSpeechDetected = commitCapturedSpeech)
    }

    fun speakReply(
        text: String,
        settings: YesminSettings,
        onFinished: (() -> Unit)? = null
    ) {
        mainHandler.removeCallbacksAndMessages(null)
        speechRecognition.stopListening()
        audioCapture.stopListening(commitIfSpeechDetected = false)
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
        mainHandler.removeCallbacksAndMessages(null)
        speechRecognition.stopListening()
        audioCapture.shutdown()
        textToSpeech.shutdown()
        serviceScope.cancel()
    }
}
