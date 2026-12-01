package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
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

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun buildSpeechDialogIntent(languageTag: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "येसमिन सुन रही है... बोलिए")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
    }

    fun hasSpeechDialogActivity(): Boolean {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        return intent.resolveActivity(context.packageManager) != null
    }

    fun startListening(
        languageTag: String = "hi-IN",
        onResult: (String) -> Unit,
        onFallbackDialog: (() -> Unit)? = null,
        onError: (String) -> Unit
    ) {
        if (!isAvailable()) {
            if (hasSpeechDialogActivity() && onFallbackDialog != null) {
                onFallbackDialog()
            } else {
                val msg = "इस डिवाइस में Google Voice इनपुट सेवा उपलब्ध नहीं है — कृपया नीचे लिखकर पूछें।"
                _errorMessage.value = msg
                onError(msg)
            }
            return
        }

        retriedWithDefaultLocale = false
        startInternal(languageTag, onResult, onFallbackDialog, onError)
    }

    private fun startInternal(
        languageTag: String,
        onResult: (String) -> Unit,
        onFallbackDialog: (() -> Unit)?,
        onError: (String) -> Unit
    ) {
        stopListening()
        _errorMessage.value = null
        _partialText.value = ""

        try {
            val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    // Retry once with default locale if hi-IN isn't installed locally
                    if ((error == 12 || error == 13) && !retriedWithDefaultLocale) {
                        retriedWithDefaultLocale = true
                        val fallbackTag = Locale.getDefault().toLanguageTag().ifBlank { "en-IN" }
                        startInternal(fallbackTag, onResult, onFallbackDialog, onError)
                        return
                    }

                    // Fall back to system speech dialog if headless SpeechRecognizer fails with client/busy/service error
                    if ((error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == 11) &&
                        hasSpeechDialogActivity() &&
                        onFallbackDialog != null
                    ) {
                        onFallbackDialog()
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO ->
                            "माइक्रोफ़ोन ऑडियो रिकॉर्ड नहीं हो सका।"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "माइक्रोफ़ोन अनुमति (Microphone Permission) ज़रूरी है।"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "वॉइस पहचान के लिए इंटरनेट कनेक्शन की ज़रूरत है।"
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "आवाज़ साफ समझ नहीं आई, कृपया थोड़ा और साफ बोलें।"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "कोई आवाज़ सुनाई नहीं दी — माइक दबाकर फिर बोलें।"
                        SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY, 11 ->
                            "वॉइस सेवा अभी उपलब्ध नहीं है। कृपया लिखकर पूछें या Google App अपडेट करें।"
                        else ->
                            "वॉइस पहचान शुरू नहीं हो सकी — कृपया टाइप करके पूछें।"
                    }
                    _errorMessage.value = msg
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull().orEmpty().trim()
                    _partialText.value = ""
                    if (spoken.isNotBlank()) {
                        onResult(spoken)
                    } else {
                        onError("आवाज़ साफ समझ नहीं आई, कृपया फिर बोलें।")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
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
            }
            sr.startListening(intent)
        } catch (e: Exception) {
            Log.w(TAG, "SpeechRecognizer start failed", e)
            _isListening.value = false
            if (hasSpeechDialogActivity() && onFallbackDialog != null) {
                onFallbackDialog()
            } else {
                val msg = "इस डिवाइस पर वॉइस इनपुट उपलब्ध नहीं है — कृपया टाइप करके पूछें।"
                _errorMessage.value = msg
                onError(msg)
            }
        }
    }

    fun stopListening() {
        _isListening.value = false
        val current = recognizer ?: return
        recognizer = null
        try {
            current.cancel()
            current.destroy()
        } catch (_: Exception) {
        }
    }
}
