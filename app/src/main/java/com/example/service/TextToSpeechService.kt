package com.example.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "TextToSpeechService"

data class TtsVoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String
)

class TextToSpeechService(context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false
    private var lastSpokenText: String = ""
    private var onCompleteCallback: (() -> Unit)? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<TtsVoiceOption>> = _availableVoices.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                refreshVoices()
            } else {
                Log.e(TAG, "TTS initialization failed with status $status")
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                onCompleteCallback?.invoke()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
            }
        })
    }

    private fun refreshVoices() {
        val engine = tts ?: return
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val filtered = voices.filter { v ->
            val lang = v.locale.language
            lang == "hi" || lang == "en"
        }.sortedByDescending { v ->
            val lower = v.name.lowercase()
            var score = 0
            if (v.locale.language == "hi") score += 10
            if (v.locale.country == "IN") score += 5
            if (lower.contains("female") || lower.contains("hif") || lower.contains("sfg") || lower.contains("ind")) score += 4
            if (!v.isNetworkConnectionRequired) score += 2
            score
        }

        _availableVoices.value = filtered.take(16).map { v ->
            val femaleHint = if (isLikelyFemaleVoice(v)) " (Female)" else ""
            TtsVoiceOption(
                name = v.name,
                displayLabel = "${v.locale.displayLanguage} (${v.locale.country})$femaleHint — ${v.name.takeLast(12)}",
                localeTag = v.locale.toLanguageTag()
            )
        }

        // Prefer natural Hindi/Indian female voice automatically
        val bestFemale = filtered.firstOrNull { v ->
            v.locale.language == "hi" && isLikelyFemaleVoice(v)
        } ?: filtered.firstOrNull { it.locale.language == "hi" }
        bestFemale?.let { engine.voice = it }
    }

    private fun isLikelyFemaleVoice(v: Voice): Boolean {
        val n = v.name.lowercase()
        return n.contains("female") || n.contains("hia") || n.contains("hid") ||
            n.contains("hif") || n.contains("ena") || n.contains("iob") || n.contains("ind")
    }

    fun speak(
        text: String,
        speed: Float = 1.0f,
        pitch: Float = 1.05f,
        preferredVoiceName: String = "",
        localeTag: String = "hi-IN",
        onDone: (() -> Unit)? = null
    ) {
        val clean = text
            .replace(Regex("[*#`_]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isBlank() || !isReady) return

        val engine = tts ?: return
        lastSpokenText = clean
        onCompleteCallback = onDone

        if (preferredVoiceName.isNotBlank()) {
            engine.voices?.firstOrNull { it.name == preferredVoiceName }?.let {
                engine.voice = it
            }
        } else {
            val targetLocale = Locale.forLanguageTag(localeTag)
            engine.language = targetLocale
        }

        engine.setSpeechRate(speed.coerceIn(0.5f, 1.8f))
        engine.setPitch(pitch.coerceIn(0.6f, 1.5f))

        val id = "yesmin_utt_${System.currentTimeMillis()}"
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun repeatLast(
        speed: Float,
        pitch: Float,
        preferredVoiceName: String,
        localeTag: String
    ): Boolean {
        if (lastSpokenText.isBlank()) return false
        speak(lastSpokenText, speed, pitch, preferredVoiceName, localeTag)
        return true
    }

    fun hasLastReply(): Boolean = lastSpokenText.isNotBlank()

    fun stop() {
        onCompleteCallback = null
        _isSpeaking.value = false
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
