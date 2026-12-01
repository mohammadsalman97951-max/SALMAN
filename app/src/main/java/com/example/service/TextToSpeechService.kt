package com.example.service

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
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

private data class PendingSpeakRequest(
    val text: String,
    val speed: Float,
    val pitch: Float,
    val preferredVoiceName: String,
    val localeTag: String,
    val onDone: (() -> Unit)?
)

class TextToSpeechService(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var lastSpokenText: String = ""
    private var onCompleteCallback: (() -> Unit)? = null
    private var pendingRequest: PendingSpeakRequest? = null
    private var activeSpeakRequest: PendingSpeakRequest? = null
    private var retriedFallbackForCurrent = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<TtsVoiceOption>> = _availableVoices.asStateFlow()

    private val _ttsError = MutableStateFlow<String?>(null)
    val ttsError: StateFlow<String?> = _ttsError.asStateFlow()

    init {
        initTtsEngine(preferredEngine = null)
    }

    private fun initTtsEngine(preferredEngine: String?) {
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                _ttsError.value = null
                tts?.let { engine ->
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    attachProgressListener(engine)
                    refreshVoices()
                }
                val queued = pendingRequest
                if (queued != null) {
                    pendingRequest = null
                    mainHandler.post {
                        speak(
                            text = queued.text,
                            speed = queued.speed,
                            pitch = queued.pitch,
                            preferredVoiceName = queued.preferredVoiceName,
                            localeTag = queued.localeTag,
                            onDone = queued.onDone
                        )
                    }
                }
            } else {
                Log.e(TAG, "TTS initialization failed with status $status (engine=$preferredEngine)")
                if (preferredEngine == null) {
                    // Fallback explicitly to Google Speech Services / TTS if default failed
                    initTtsEngine("com.google.android.tts")
                } else {
                    isReady = false
                    _ttsError.value = "फोन में Text-to-Speech इंजन चालू नहीं हो पाया। Settings में TTS जांचें।"
                }
            }
        }
        tts = if (preferredEngine != null) {
            TextToSpeech(appContext, listener, preferredEngine)
        } else {
            TextToSpeech(appContext, listener)
        }
    }

    private fun attachProgressListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
                _ttsError.value = null
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                val cb = onCompleteCallback
                if (cb != null) {
                    mainHandler.post { cb.invoke() }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleSpeakError()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.w(TAG, "TTS utterance errorCode=$errorCode id=$utteranceId")
                handleSpeakError()
            }
        })
    }

    private fun handleSpeakError() {
        _isSpeaking.value = false
        val active = activeSpeakRequest
        if (active != null && !retriedFallbackForCurrent) {
            retriedFallbackForCurrent = true
            mainHandler.post {
                speakWithDefaultFallback(active)
            }
        } else {
            _ttsError.value = "आवाज़ बोलने में समस्या आई। कृपया फोन की TTS सेटिंग्स में Hindi/English Voice डेटा जांचें।"
        }
    }

    private fun isVoiceUsableOffline(v: Voice): Boolean {
        val features = v.features ?: emptySet()
        return !v.isNetworkConnectionRequired &&
            !features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
    }

    private fun refreshVoices() {
        val engine = tts ?: return
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val filtered = voices.filter { v ->
            val lang = v.locale.language
            lang == "hi" || lang == "en"
        }.sortedByDescending { v ->
            var score = 0
            if (isVoiceUsableOffline(v)) score += 30
            if (v.locale.language == "hi") score += 12
            if (v.locale.country == "IN") score += 6
            if (isLikelyFemaleVoice(v)) score += 4
            score
        }

        _availableVoices.value = filtered.take(16).map { v ->
            val femaleHint = if (isLikelyFemaleVoice(v)) " (Female)" else ""
            val offlineHint = if (isVoiceUsableOffline(v)) "" else " [Net]"
            TtsVoiceOption(
                name = v.name,
                displayLabel = "${v.locale.displayLanguage} (${v.locale.country})$femaleHint$offlineHint",
                localeTag = v.locale.toLanguageTag()
            )
        }

        val bestOfflineFemale = filtered.firstOrNull { v ->
            isVoiceUsableOffline(v) && v.locale.language == "hi" && isLikelyFemaleVoice(v)
        } ?: filtered.firstOrNull { v ->
            isVoiceUsableOffline(v) && v.locale.language == "hi"
        } ?: filtered.firstOrNull { v ->
            isVoiceUsableOffline(v) && v.locale.language == "en" && v.locale.country == "IN"
        }

        if (bestOfflineFemale != null) {
            runCatching { engine.voice = bestOfflineFemale }
        } else {
            selectSupportedLanguage(engine, "hi-IN")
        }
    }

    private fun isLikelyFemaleVoice(v: Voice): Boolean {
        val n = v.name.lowercase()
        return n.contains("female") || n.contains("hia") || n.contains("hid") ||
            n.contains("hif") || n.contains("ena") || n.contains("iob") || n.contains("ind")
    }

    private fun selectSupportedLanguage(engine: TextToSpeech, preferredTag: String): Boolean {
        val candidates = listOf(
            Locale.forLanguageTag(preferredTag),
            Locale("hi", "IN"),
            Locale("en", "IN"),
            Locale.US,
            Locale.getDefault()
        )
        for (loc in candidates) {
            val res = runCatching { engine.setLanguage(loc) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                return true
            }
        }
        return false
    }

    private fun cleanForSpeech(raw: String): String {
        return raw
            .replace(Regex("[*#`_~>|]"), " ")
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), " ")
            .replace(Regex("[\\u2600-\\u27BF\\uFE0F]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun isMediaVolumeMuted(): Boolean {
        return try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
        } catch (_: Exception) {
            false
        }
    }

    fun speak(
        text: String,
        speed: Float = 1.0f,
        pitch: Float = 1.05f,
        preferredVoiceName: String = "",
        localeTag: String = "hi-IN",
        onDone: (() -> Unit)? = null
    ) {
        val clean = cleanForSpeech(text)
        if (clean.isBlank()) return

        val req = PendingSpeakRequest(clean, speed, pitch, preferredVoiceName, localeTag, onDone)
        lastSpokenText = clean

        if (!isReady || tts == null) {
            pendingRequest = req
            return
        }

        if (isMediaVolumeMuted()) {
            _ttsError.value = "फोन का मीडिया वॉल्यूम 0 है — सुनने के लिए Volume बढ़ाएं।"
        } else {
            _ttsError.value = null
        }

        val engine = tts ?: return
        onCompleteCallback = onDone
        activeSpeakRequest = req
        retriedFallbackForCurrent = false

        var voiceAssigned = false
        if (preferredVoiceName.isNotBlank()) {
            val matched = runCatching { engine.voices?.firstOrNull { it.name == preferredVoiceName } }.getOrNull()
            if (matched != null && isVoiceUsableOffline(matched)) {
                voiceAssigned = runCatching { engine.voice = matched }.isSuccess
            }
        }
        if (!voiceAssigned) {
            val defaultBest = runCatching {
                engine.voices?.firstOrNull {
                    isVoiceUsableOffline(it) && it.locale.language == Locale.forLanguageTag(localeTag).language && isLikelyFemaleVoice(it)
                }
            }.getOrNull()
            if (defaultBest != null) {
                runCatching { engine.voice = defaultBest }
            } else {
                selectSupportedLanguage(engine, localeTag)
            }
        }

        engine.setSpeechRate(speed.coerceIn(0.5f, 1.8f))
        engine.setPitch(pitch.coerceIn(0.6f, 1.5f))

        val maxLen = runCatching { TextToSpeech.getMaxSpeechInputLength() }.getOrDefault(3500).coerceAtMost(3500)
        val clipped = if (clean.length > maxLen) clean.take(maxLen) else clean
        val id = "yesmin_utt_${System.currentTimeMillis()}"
        val speakRes = runCatching {
            engine.speak(clipped, TextToSpeech.QUEUE_FLUSH, null, id)
        }.getOrDefault(TextToSpeech.ERROR)

        if (speakRes == TextToSpeech.ERROR) {
            retriedFallbackForCurrent = true
            speakWithDefaultFallback(req)
        }
    }

    private fun speakWithDefaultFallback(req: PendingSpeakRequest) {
        val engine = tts ?: return
        runCatching {
            engine.defaultVoice?.let { engine.voice = it }
            selectSupportedLanguage(engine, "en-IN")
            engine.setSpeechRate(req.speed.coerceIn(0.5f, 1.8f))
            engine.setPitch(req.pitch.coerceIn(0.6f, 1.5f))
            val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(3500)
            val clipped = req.text.take(maxLen)
            val res = engine.speak(clipped, TextToSpeech.QUEUE_FLUSH, null, "yesmin_fb_${System.currentTimeMillis()}")
            if (res == TextToSpeech.ERROR) {
                _ttsError.value = "डिवाइस पर आवाज़ प्ले नहीं हो पा रही है। फोन की TTS Settings में Voice डेटा डाउनलोड करें।"
            }
        }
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

    fun openSystemTtsSettings() {
        val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun stop() {
        pendingRequest = null
        activeSpeakRequest = null
        onCompleteCallback = null
        _isSpeaking.value = false
        tts?.stop()
    }

    fun shutdown() {
        pendingRequest = null
        activeSpeakRequest = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
