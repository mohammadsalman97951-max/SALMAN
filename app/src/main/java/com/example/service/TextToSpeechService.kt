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
    private var currentUtteranceId: String? = null
    private var utteranceWatchdog: Runnable? = null
    private var initTimeoutRunnable: Runnable? = null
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

    private fun clearTimers() {
        utteranceWatchdog?.let { mainHandler.removeCallbacks(it) }
        utteranceWatchdog = null
        initTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        initTimeoutRunnable = null
    }

    private fun completeCurrentUtterance(utteranceId: String?, delayMs: Long) {
        if (utteranceId != null && currentUtteranceId != null && utteranceId != currentUtteranceId) {
            return
        }
        utteranceWatchdog?.let { mainHandler.removeCallbacks(it) }
        utteranceWatchdog = null
        currentUtteranceId = null
        _isSpeaking.value = false
        val cb = onCompleteCallback ?: return
        onCompleteCallback = null
        mainHandler.postDelayed({ cb.invoke() }, delayMs)
    }

    private fun scheduleUtteranceWatchdog(utteranceId: String, textLength: Int) {
        utteranceWatchdog?.let { mainHandler.removeCallbacks(it) }
        val timeoutMs = (textLength * 90L + 3800L).coerceIn(4500L, 24_000L)
        val watchdog = Runnable {
            if (currentUtteranceId == utteranceId) {
                Log.w(TAG, "TTS utterance watchdog expired for id=$utteranceId after ${timeoutMs}ms; releasing voice state")
                completeCurrentUtterance(utteranceId, 250L)
            }
        }
        utteranceWatchdog = watchdog
        mainHandler.postDelayed(watchdog, timeoutMs)
    }

    private fun initTtsEngine(preferredEngine: String?) {
        val listener = TextToSpeech.OnInitListener { status ->
            initTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            initTimeoutRunnable = null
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
                    _ttsError.value = "Could not initialize Text-to-Speech engine on this phone. Check TTS in System Settings."
                    val queued = pendingRequest
                    pendingRequest = null
                    queued?.onDone?.let { cb ->
                        mainHandler.postDelayed({ cb.invoke() }, 350L)
                    }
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
                if (utteranceId == null || currentUtteranceId == null || utteranceId == currentUtteranceId) {
                    _isSpeaking.value = true
                    _ttsError.value = null
                }
            }

            override fun onDone(utteranceId: String?) {
                // Give Android audio hardware 400ms to release speaker focus before opening the mic
                completeCurrentUtterance(utteranceId, 400L)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleSpeakError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.w(TAG, "TTS utterance errorCode=$errorCode id=$utteranceId")
                handleSpeakError(utteranceId)
            }
        })
    }

    private fun handleSpeakError(utteranceId: String?) {
        if (utteranceId != null && currentUtteranceId != null && utteranceId != currentUtteranceId) {
            return
        }
        utteranceWatchdog?.let { mainHandler.removeCallbacks(it) }
        utteranceWatchdog = null
        _isSpeaking.value = false
        val active = activeSpeakRequest
        if (active != null && !retriedFallbackForCurrent) {
            retriedFallbackForCurrent = true
            mainHandler.post {
                speakWithDefaultFallback(active)
            }
        } else {
            _ttsError.value = "Speech playback failed. Please check English/Hindi voice data in your phone's TTS Settings."
            completeCurrentUtterance(null, 350L)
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
            isVoiceUsableOffline(v) && v.locale.language == "en" && v.locale.country == "IN" && isLikelyFemaleVoice(v)
        } ?: filtered.firstOrNull { v ->
            isVoiceUsableOffline(v) && v.locale.language == "en" && isLikelyFemaleVoice(v)
        } ?: filtered.firstOrNull { v ->
            isVoiceUsableOffline(v) && v.locale.language == "en"
        } ?: filtered.firstOrNull { v ->
            isVoiceUsableOffline(v) && v.locale.language == "hi"
        }

        if (bestOfflineFemale != null) {
            runCatching { engine.voice = bestOfflineFemale }
        } else {
            selectSupportedLanguage(engine, "en-IN")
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
        localeTag: String = "en-IN",
        onDone: (() -> Unit)? = null
    ) {
        val clean = cleanForSpeech(text)
        if (clean.isBlank()) {
            onDone?.let { cb -> mainHandler.post { cb.invoke() } }
            return
        }

        clearTimers()
        mainHandler.removeCallbacksAndMessages(null)
        val req = PendingSpeakRequest(clean, speed, pitch, preferredVoiceName, localeTag, onDone)
        lastSpokenText = clean

        if (!isReady || tts == null) {
            pendingRequest = req
            val timeout = Runnable {
                val stalled = pendingRequest
                if (!isReady && stalled === req) {
                    pendingRequest = null
                    _isSpeaking.value = false
                    Log.w(TAG, "TTS init timed out after 3000ms; invoking completion callback so mic can start.")
                    stalled.onDone?.invoke()
                }
            }
            initTimeoutRunnable = timeout
            mainHandler.postDelayed(timeout, 3000L)
            return
        }

        if (isMediaVolumeMuted()) {
            _ttsError.value = "Media volume is muted (0) — turn up your volume to hear Yesmin."
        } else {
            _ttsError.value = null
        }

        val engine = tts ?: run {
            onDone?.let { cb -> mainHandler.post { cb.invoke() } }
            return
        }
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
        currentUtteranceId = id
        _isSpeaking.value = true
        scheduleUtteranceWatchdog(id, clipped.length)

        val speakRes = runCatching {
            engine.speak(clipped, TextToSpeech.QUEUE_FLUSH, null, id)
        }.getOrDefault(TextToSpeech.ERROR)

        if (speakRes == TextToSpeech.ERROR) {
            retriedFallbackForCurrent = true
            speakWithDefaultFallback(req)
        }
    }

    private fun speakWithDefaultFallback(req: PendingSpeakRequest) {
        val engine = tts ?: run {
            completeCurrentUtterance(null, 250L)
            return
        }
        runCatching {
            engine.defaultVoice?.let { engine.voice = it }
            selectSupportedLanguage(engine, "en-IN")
            engine.setSpeechRate(req.speed.coerceIn(0.5f, 1.8f))
            engine.setPitch(req.pitch.coerceIn(0.6f, 1.5f))
            val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(3500)
            val clipped = req.text.take(maxLen)
            val fbId = "yesmin_fb_${System.currentTimeMillis()}"
            currentUtteranceId = fbId
            _isSpeaking.value = true
            scheduleUtteranceWatchdog(fbId, clipped.length)
            val res = engine.speak(clipped, TextToSpeech.QUEUE_FLUSH, null, fbId)
            if (res == TextToSpeech.ERROR) {
                _ttsError.value = "Unable to play voice output on this device. Download voice data in System TTS Settings."
                completeCurrentUtterance(fbId, 350L)
            }
        }.onFailure {
            completeCurrentUtterance(null, 350L)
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
        clearTimers()
        mainHandler.removeCallbacksAndMessages(null)
        pendingRequest = null
        activeSpeakRequest = null
        currentUtteranceId = null
        onCompleteCallback = null
        _isSpeaking.value = false
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        clearTimers()
        mainHandler.removeCallbacksAndMessages(null)
        pendingRequest = null
        activeSpeakRequest = null
        currentUtteranceId = null
        onCompleteCallback = null
        _isSpeaking.value = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
