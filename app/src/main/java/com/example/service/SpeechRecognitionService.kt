package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "SpeechRecService"

class SpeechRecognitionService(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private var retriedWithDefaultLocale = false
    private var activeSessionId = 0L
    private var consecutiveBusyErrors = 0
    private var consecutiveNoMatchErrors = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _micAmplitude = MutableStateFlow(0f)
    val micAmplitude: StateFlow<Float> = _micAmplitude.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun buildSpeechDialogIntent(languageTag: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Yesmin is listening... Speak now")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
    }

    fun hasSpeechDialogActivity(): Boolean {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        return intent.resolveActivity(context.packageManager) != null
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun startListening(
        languageTag: String = "en-IN",
        continuousMode: Boolean = false,
        onResult: (String) -> Unit,
        onFallbackToDirectAudio: ((String) -> Unit)? = null,
        onFallbackDialog: (() -> Unit)? = null,
        onError: (String) -> Unit
    ) {
        runOnMain {
            if (!isAvailable()) {
                if (onFallbackToDirectAudio != null) {
                    onFallbackToDirectAudio("SpeechRecognizer unavailable")
                } else if (!continuousMode && hasSpeechDialogActivity() && onFallbackDialog != null) {
                    onFallbackDialog()
                } else {
                    val msg = "Voice input service is unavailable on this device — please type your question below."
                    _errorMessage.value = msg
                    onError(msg)
                }
                return@runOnMain
            }

            retriedWithDefaultLocale = false
            consecutiveBusyErrors = 0
            consecutiveNoMatchErrors = 0
            startInternal(
                languageTag = languageTag,
                continuousMode = continuousMode,
                onResult = onResult,
                onFallbackToDirectAudio = onFallbackToDirectAudio,
                onFallbackDialog = onFallbackDialog,
                onError = onError
            )
        }
    }

    private fun startInternal(
        languageTag: String,
        continuousMode: Boolean,
        onResult: (String) -> Unit,
        onFallbackToDirectAudio: ((String) -> Unit)?,
        onFallbackDialog: (() -> Unit)?,
        onError: (String) -> Unit
    ) {
        destroyRecognizerOnly()
        mainHandler.removeCallbacksAndMessages(null)
        val sessionId = ++activeSessionId
        _errorMessage.value = null
        _partialText.value = ""
        _micAmplitude.value = 0f

        try {
            val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionId != activeSessionId) return
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    if (sessionId != activeSessionId) return
                    _micAmplitude.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    if (sessionId != activeSessionId) return
                    _isListening.value = false
                    _micAmplitude.value = 0f
                }

                override fun onError(error: Int) {
                    if (sessionId != activeSessionId) return
                    _isListening.value = false
                    _micAmplitude.value = 0f

                    val salvagedPartial = _partialText.value.trim()
                    _partialText.value = ""
                    // Destroy recognizer immediately before scheduling restart so ServiceConnection finishes unbinding
                    destroyRecognizerOnly()

                    // If partial speech was captured right before NO_MATCH/TIMEOUT/CLIENT, don't lose the user's words
                    if (salvagedPartial.length >= 2 &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            error == SpeechRecognizer.ERROR_CLIENT)
                    ) {
                        consecutiveBusyErrors = 0
                        consecutiveNoMatchErrors = 0
                        onResult(salvagedPartial)
                        return
                    }

                    // Permission error must be surfaced directly
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        val msg = "Microphone permission is required."
                        _errorMessage.value = msg
                        onError(msg)
                        return
                    }

                    // Retry once with default locale if requested locale isn't installed locally
                    if ((error == 12 || error == 13) && !retriedWithDefaultLocale) {
                        retriedWithDefaultLocale = true
                        val fallbackTag = Locale.getDefault().toLanguageTag().ifBlank { "en-IN" }
                        mainHandler.postDelayed({
                            if (sessionId == activeSessionId) {
                                startInternal(fallbackTag, continuousMode, onResult, onFallbackToDirectAudio, onFallbackDialog, onError)
                            }
                        }, 550L)
                        return
                    }

                    // Immediately switch to Direct Mic VAD + Gemini Audio if Google ASR service is broken/blocked/unsupported
                    val isHardAsrFailure = error == SpeechRecognizer.ERROR_AUDIO ||
                        error == SpeechRecognizer.ERROR_NETWORK ||
                        error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                        error == 12 || error == 13
                    if (isHardAsrFailure && onFallbackToDirectAudio != null) {
                        onFallbackToDirectAudio("Google ASR error=$error")
                        return
                    }

                    if (error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == 11) {
                        consecutiveBusyErrors++
                        if (consecutiveBusyErrors >= 2 && onFallbackToDirectAudio != null) {
                            onFallbackToDirectAudio("Google ASR busy/client error=$error")
                            return
                        }
                        if (continuousMode && consecutiveBusyErrors < 2) {
                            mainHandler.postDelayed({
                                if (sessionId == activeSessionId) {
                                    startInternal(languageTag, true, onResult, onFallbackToDirectAudio, onFallbackDialog, onError)
                                }
                            }, 750L)
                            return
                        }
                    }

                    // On NO_MATCH / SPEECH_TIMEOUT, switch to Direct Mic VAD + Gemini Audio after 2 failures
                    // so bilingual Hindi/Hinglish/English speech or muted Google ASR never stalls
                    if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        consecutiveBusyErrors = 0
                        consecutiveNoMatchErrors++
                        if (consecutiveNoMatchErrors >= 2 && onFallbackToDirectAudio != null) {
                            onFallbackToDirectAudio("Switching to Direct Mic AI for clearer multilingual hearing")
                            return
                        }
                        if (continuousMode) {
                            mainHandler.postDelayed({
                                if (sessionId == activeSessionId) {
                                    startInternal(languageTag, true, onResult, onFallbackToDirectAudio, onFallbackDialog, onError)
                                }
                            }, 600L)
                            return
                        }
                    }

                    if (onFallbackToDirectAudio != null) {
                        onFallbackToDirectAudio("SpeechRecognizer fallback error=$error")
                        return
                    }

                    if (!continuousMode &&
                        (error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == 11) &&
                        hasSpeechDialogActivity() &&
                        onFallbackDialog != null
                    ) {
                        onFallbackDialog()
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO ->
                            "Could not record microphone audio."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Internet connection is required for voice recognition."
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "Could not catch that clearly, please speak a bit more clearly."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "No speech detected — tap the mic and speak again."
                        SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY, 11 ->
                            "Voice service is currently unavailable. Please type your message or check Google App."
                        else ->
                            "Could not start voice recognition — please type your message."
                    }
                    _errorMessage.value = msg
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    if (sessionId != activeSessionId) return
                    _isListening.value = false
                    _micAmplitude.value = 0f
                    consecutiveBusyErrors = 0
                    consecutiveNoMatchErrors = 0
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull().orEmpty().trim()
                    val fallbackPartial = _partialText.value.trim()
                    _partialText.value = ""
                    destroyRecognizerOnly()

                    val finalText = spoken.ifBlank { fallbackPartial }
                    if (finalText.isNotBlank()) {
                        onResult(finalText)
                    } else if (continuousMode) {
                        mainHandler.postDelayed({
                            if (sessionId == activeSessionId) {
                                startInternal(languageTag, true, onResult, onFallbackToDirectAudio, onFallbackDialog, onError)
                            }
                        }, 550L)
                    } else if (onFallbackToDirectAudio != null) {
                        onFallbackToDirectAudio("Empty ASR result")
                    } else {
                        onError("Could not understand speech clearly, please try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionId != activeSessionId) return
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        consecutiveBusyErrors = 0
                        consecutiveNoMatchErrors = 0
                        _partialText.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
            }
            sr.startListening(intent)
        } catch (e: Exception) {
            Log.w(TAG, "SpeechRecognizer start failed", e)
            _isListening.value = false
            _micAmplitude.value = 0f
            destroyRecognizerOnly()
            if (onFallbackToDirectAudio != null) {
                onFallbackToDirectAudio("SpeechRecognizer exception")
            } else if (!continuousMode && hasSpeechDialogActivity() && onFallbackDialog != null) {
                onFallbackDialog()
            } else {
                val msg = "Voice input is unavailable on this device — please type your question."
                _errorMessage.value = msg
                onError(msg)
            }
        }
    }

    private fun destroyRecognizerOnly() {
        val current = recognizer ?: return
        recognizer = null
        try {
            current.cancel()
            current.destroy()
        } catch (_: Exception) {
        }
    }

    fun stopListening() {
        runOnMain {
            activeSessionId++
            mainHandler.removeCallbacksAndMessages(null)
            _isListening.value = false
            _micAmplitude.value = 0f
            _partialText.value = ""
            destroyRecognizerOnly()
        }
    }
}
