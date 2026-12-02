package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import android.util.Log
import com.example.data.ChatMessageEntity
import com.example.model.AiProviderMode
import com.example.model.YesminSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiService"

data class AiDiagnosticEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val status: String,
    val detail: String,
    val isError: Boolean
)

class GeminiService(private val context: Context) {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val resolvedRestModelByKey = mutableMapOf<String, String>()

    private val _diagnostics = MutableStateFlow<List<AiDiagnosticEntry>>(emptyList())
    val diagnostics: StateFlow<List<AiDiagnosticEntry>> = _diagnostics.asStateFlow()

    @Suppress("DEPRECATION")
    fun isOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork
            if (network != null) {
                val caps = cm.getNetworkCapabilities(network)
                if (caps != null) {
                    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                }
            }
            cm.activeNetworkInfo?.isConnected == true
        } catch (_: Exception) {
            true // Do not falsely block Gemini calls if ConnectivityManager query throws
        }
    }

    private fun recordDiagnostic(status: String, detail: String, isError: Boolean) {
        val entry = AiDiagnosticEntry(status = status, detail = detail, isError = isError)
        _diagnostics.value = (listOf(entry) + _diagnostics.value).take(15)
    }

    private fun sanitizeAlternatingHistory(raw: List<ChatMessageEntity>): List<ChatMessageEntity> {
        val cleaned = mutableListOf<ChatMessageEntity>()
        for (msg in raw) {
            if (msg.content.isBlank()) continue
            val normalizedRole = if (msg.role == "user") "user" else "model"
            if (cleaned.isEmpty() && normalizedRole != "user") continue
            if (cleaned.isNotEmpty() && cleaned.last().role == normalizedRole) {
                // Keep the latest message of the same role to preserve strict user/model alternation
                cleaned[cleaned.lastIndex] = msg.copy(role = normalizedRole)
            } else {
                cleaned.add(msg.copy(role = normalizedRole))
            }
        }
        // History passed to startChat must end with "model" so the next turn is "user"
        if (cleaned.isNotEmpty() && cleaned.last().role == "user") {
            cleaned.removeAt(cleaned.lastIndex)
        }
        return cleaned
    }

    private fun buildFirebaseModel(settings: YesminSettings, systemPrompt: String) =
        Firebase.ai.generativeModel(
            modelName = settings.selectedModel.modelId,
            generationConfig = generationConfig {
                temperature = settings.temperature
                maxOutputTokens = settings.maxTokens
            },
            systemInstruction = content { text(systemPrompt) }
        )

    fun streamChatReply(
        settings: YesminSettings,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String
    ): Flow<String> = flow {
        if (!isOnline()) {
            val msg = "No internet connection available. Please turn on Wi-Fi or mobile data."
            recordDiagnostic("Offline", msg, true)
            throw IOException(msg)
        }

        val safeHistory = sanitizeAlternatingHistory(history)

        when (settings.providerMode) {
            AiProviderMode.FIREBASE_AI_LOGIC -> {
                val model = buildFirebaseModel(settings, systemPrompt)
                val firebaseHistory: List<Content> = safeHistory.map { msg ->
                    content(role = msg.role) {
                        text(msg.content)
                    }
                }
                val chat = model.startChat(history = firebaseHistory)
                val fullReply = StringBuilder()
                var streamFailedBeforeOutput = false
                try {
                    withTimeout(60_000L) {
                        chat.sendMessageStream(userPrompt).collect { chunk ->
                            val part = chunk.text.orEmpty()
                            if (part.isNotEmpty()) {
                                fullReply.append(part)
                                emit(fullReply.toString())
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (fullReply.isBlank()) {
                        Log.w(TAG, "Stream failed before emitting, falling back to unary generateContent", e)
                        streamFailedBeforeOutput = true
                    } else {
                        throw e
                    }
                }

                if (fullReply.isBlank() || streamFailedBeforeOutput) {
                    val fallbackChat = model.startChat(history = firebaseHistory)
                    val response = withTimeout(60_000L) {
                        fallbackChat.sendMessage(userPrompt)
                    }
                    val fallbackText = response.text.orEmpty()
                    if (fallbackText.isBlank()) {
                        throw IllegalStateException("Received an empty response from Gemini. Please try again.")
                    }
                    emit(fallbackText)
                }
                recordDiagnostic("Firebase AI OK", "Model: ${settings.selectedModel.modelId}", false)
            }

            AiProviderMode.CUSTOM_API_KEY -> {
                if (settings.customApiKey.isBlank()) {
                    throw IllegalStateException("Please enter your Gemini API Key in Settings or switch to Firebase AI Logic.")
                }
                val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                val reply = callDirectGeminiRestWithRetry(
                    apiKey = settings.customApiKey,
                    modelId = restModel,
                    systemPrompt = systemPrompt,
                    history = safeHistory,
                    userPrompt = userPrompt,
                    bitmap = null,
                    inlineAudioWav = null,
                    temperature = settings.temperature,
                    maxTokens = settings.maxTokens
                )
                emit(reply)
                recordDiagnostic("Custom Key OK", "Model: $restModel", false)
            }

            AiProviderMode.BACKEND_PROXY -> {
                if (settings.backendProxyUrl.isBlank()) {
                    throw IllegalStateException("Please enter a valid Backend Proxy URL in Settings.")
                }
                val reply = callBackendProxy(
                    proxyUrl = settings.backendProxyUrl,
                    modelId = settings.selectedModel.modelId,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    temperature = settings.temperature,
                    maxTokens = settings.maxTokens
                )
                emit(reply)
                recordDiagnostic("Proxy OK", settings.backendProxyUrl, false)
            }
        }
    }

    suspend fun generateSingleReply(
        settings: YesminSettings,
        systemPrompt: String,
        prompt: String
    ): String {
        if (!isOnline()) {
            throw IOException("Internet connection is off. Please check your network.")
        }
        return retryTransient {
            when (settings.providerMode) {
                AiProviderMode.FIREBASE_AI_LOGIC -> {
                    val model = buildFirebaseModel(settings, systemPrompt)
                    val response = withTimeout(60_000L) {
                        model.generateContent(prompt)
                    }
                    val text = response.text
                    if (text.isNullOrBlank()) {
                        throw IllegalStateException("No response received from AI.")
                    }
                    recordDiagnostic("Firebase AI OK", "Single reply (${settings.selectedModel.modelId})", false)
                    text
                }

                AiProviderMode.CUSTOM_API_KEY -> {
                    if (settings.customApiKey.isBlank()) {
                        throw IllegalStateException("Gemini API Key is empty. Set it in Settings.")
                    }
                    val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                    callDirectGeminiRestWithRetry(
                        apiKey = settings.customApiKey,
                        modelId = restModel,
                        systemPrompt = systemPrompt,
                        history = emptyList(),
                        userPrompt = prompt,
                        bitmap = null,
                        inlineAudioWav = null,
                        temperature = settings.temperature,
                        maxTokens = settings.maxTokens
                    )
                }

                AiProviderMode.BACKEND_PROXY -> {
                    if (settings.backendProxyUrl.isBlank()) {
                        throw IllegalStateException("Backend Proxy URL is empty.")
                    }
                    callBackendProxy(
                        proxyUrl = settings.backendProxyUrl,
                        modelId = settings.selectedModel.modelId,
                        systemPrompt = systemPrompt,
                        userPrompt = prompt,
                        temperature = settings.temperature,
                        maxTokens = settings.maxTokens
                    )
                }
            }
        }
    }

    suspend fun analyzeImage(
        settings: YesminSettings,
        systemPrompt: String,
        bitmap: Bitmap,
        prompt: String
    ): String {
        if (!isOnline()) {
            throw IOException("No internet connection. Please connect online to analyze photos.")
        }
        val scaledBitmap = scaleBitmapForLowRam(bitmap, maxDim = 1280)
        return retryTransient {
            when (settings.providerMode) {
                AiProviderMode.FIREBASE_AI_LOGIC -> {
                    val model = buildFirebaseModel(settings, systemPrompt)
                    val response = withTimeout(60_000L) {
                        model.generateContent(
                            content {
                                image(scaledBitmap)
                                text(prompt)
                            }
                        )
                    }
                    val text = response.text
                    if (text.isNullOrBlank()) {
                        throw IllegalStateException("Could not extract any information from the image.")
                    }
                    recordDiagnostic("Vision OK", "Analyzed photo via ${settings.selectedModel.modelId}", false)
                    text
                }

                AiProviderMode.CUSTOM_API_KEY -> {
                    if (settings.customApiKey.isBlank()) {
                        throw IllegalStateException("Gemini API Key is empty.")
                    }
                    val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                    callDirectGeminiRestWithRetry(
                        apiKey = settings.customApiKey,
                        modelId = restModel,
                        systemPrompt = systemPrompt,
                        history = emptyList(),
                        userPrompt = prompt,
                        bitmap = scaledBitmap,
                        inlineAudioWav = null,
                        temperature = settings.temperature,
                        maxTokens = settings.maxTokens
                    )
                }

                AiProviderMode.BACKEND_PROXY -> {
                    throw IllegalStateException("Select Firebase AI Logic or Personal API Key mode for photo analysis.")
                }
            }
        }
    }

    suspend fun transcribeSpokenAudio(
        settings: YesminSettings,
        wavBytes: ByteArray
    ): String {
        if (wavBytes.size <= 44) return ""
        if (!isOnline()) {
            throw IOException("Internet connection is off. Please turn on Wi-Fi or mobile data.")
        }

        val transcriptionPrompt = """
            Listen carefully to the user's spoken audio and transcribe EXACTLY what the user said.
            - The user may speak in Hindi, Hinglish, or English.
            - Preserve app names (WhatsApp, YouTube, Settings, Chrome, Maps) and "Yesmin" cleanly.
            - Return ONLY the clean spoken sentence without quotes, timestamps, or commentary.
            - If the audio contains only silence, breathing, tap noise, or unintelligible background sound with no words, reply with exactly: [NO_SPEECH]
        """.trimIndent()

        val rawTranscript = retryTransient {
            when (settings.providerMode) {
                AiProviderMode.FIREBASE_AI_LOGIC -> {
                    val model = Firebase.ai.generativeModel(
                        modelName = settings.selectedModel.modelId,
                        generationConfig = generationConfig {
                            temperature = 0.1f
                            maxOutputTokens = 180
                        }
                    )
                    val response = withTimeout(35_000L) {
                        model.generateContent(
                            content {
                                inlineData(wavBytes, "audio/wav")
                                text(transcriptionPrompt)
                            }
                        )
                    }
                    response.text.orEmpty()
                }

                AiProviderMode.CUSTOM_API_KEY -> {
                    if (settings.customApiKey.isBlank()) {
                        throw IllegalStateException("Gemini API Key is empty. Enter it in Settings or switch to Default AI.")
                    }
                    val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                    callDirectGeminiRestWithRetry(
                        apiKey = settings.customApiKey,
                        modelId = restModel,
                        systemPrompt = "You are an accurate multilingual speech-to-text transcriber for Hindi, Hinglish, and English.",
                        history = emptyList(),
                        userPrompt = transcriptionPrompt,
                        bitmap = null,
                        inlineAudioWav = wavBytes,
                        temperature = 0.1f,
                        maxTokens = 180
                    )
                }

                AiProviderMode.BACKEND_PROXY -> {
                    throw IllegalStateException("Direct voice audio requires Firebase AI Logic or Personal API Key mode in Settings.")
                }
            }
        }

        val cleaned = rawTranscript.trim()
        if (cleaned.isBlank() || cleaned.contains("[NO_SPEECH]", ignoreCase = true)) {
            return ""
        }
        recordDiagnostic("Voice Audio OK", "Heard: ${cleaned.take(60)}", false)
        return cleaned.trim('"', '\'', ' ')
    }

    suspend fun testConnection(settings: YesminSettings): Result<String> {
        return try {
            val start = System.currentTimeMillis()
            val reply = when (settings.providerMode) {
                AiProviderMode.CUSTOM_API_KEY -> {
                    val key = settings.customApiKey.trim()
                    if (key.isBlank()) {
                        throw IllegalStateException("Gemini API Key is empty. Please enter your key first.")
                    }
                    resolvedRestModelByKey.remove(key)
                    val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                    callDirectGeminiRestWithRetry(
                        apiKey = key,
                        modelId = restModel,
                        systemPrompt = "You are Yesmin AI. Reply with one warm short English confirmation line.",
                        history = emptyList(),
                        userPrompt = "Yesmin, is the connection test working? Give a short reply.",
                        bitmap = null,
                        inlineAudioWav = null,
                        temperature = settings.temperature,
                        maxTokens = 128
                    )
                }
                else -> {
                    generateSingleReply(
                        settings = settings,
                        systemPrompt = "You are Yesmin AI. Reply with one warm short English confirmation line.",
                        prompt = "Yesmin, is the connection test working? Give a short reply."
                    )
                }
            }
            val elapsed = System.currentTimeMillis() - start
            recordDiagnostic("Test Success (${elapsed}ms)", reply.take(80), false)
            Result.success("Connection successful (${elapsed} ms): $reply")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val friendlyError = toFriendlyHindiError(e)
            recordDiagnostic("Test Failed", friendlyError, true)
            Result.failure(Exception(friendlyError, e))
        }
    }

    fun toFriendlyHindiError(e: Throwable): String {
        val raw = e.localizedMessage ?: e.message.orEmpty()
        Log.w(TAG, "Gemini request warning: ${raw.take(200)}")
        return when {
            e is TimeoutCancellationException ->
                "Request timed out waiting for the server. Please check your network and try again."
            e is IOException -> {
                val detail = raw.take(120)
                if (detail.isNotBlank()) {
                    "Network/connection error: $detail"
                } else {
                    "Internet or network issue. Please check your mobile data or Wi-Fi."
                }
            }
            raw.contains("API_KEY_INVALID", ignoreCase = true) ||
                raw.contains("API key not valid", ignoreCase = true) ||
                raw.contains("HTTP 401") ->
                "Your Gemini API Key is invalid or incorrect. Copy a valid key (starts with AIza...) from Google AI Studio and save it."
            raw.contains("HTTP 403") || raw.contains("App Check", ignoreCase = true) ->
                "Permission / App Check error (403): ${raw.take(160)}"
            raw.contains("HTTP 404") ->
                "Selected Gemini model is unavailable (404). Select 'gemini-2.5-flash' and test again."
            raw.contains("429") || raw.contains("quota", ignoreCase = true) || raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ->
                "API quota or rate limit reached. Please try again in a little while."
            !isOnline() ->
                "Internet connection appears to be off. Please turn on mobile data or Wi-Fi."
            else ->
                if (raw.isNotBlank()) "AI Error: $raw" else "An unknown technical error occurred. Please try again."
        }
    }

    private suspend fun <T> retryTransient(block: suspend () -> T): T {
        var lastError: Exception? = null
        repeat(2) { attempt ->
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: TimeoutCancellationException) {
                lastError = e
                if (attempt == 0) delay(1000L)
            } catch (e: IOException) {
                lastError = e
                if (attempt == 0) delay(1200L)
            }
        }
        throw lastError ?: IllegalStateException("Request failed.")
    }

    private suspend fun callDirectGeminiRestWithRetry(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String,
        bitmap: Bitmap?,
        inlineAudioWav: ByteArray? = null,
        temperature: Float,
        maxTokens: Int
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim().replace(Regex("\\s+"), "")
        if (cleanKey.isBlank()) {
            throw IllegalStateException("Gemini API Key is empty.")
        }
        if (!cleanKey.startsWith("AIza") || cleanKey.length < 25) {
            throw IllegalStateException("API_KEY_INVALID: This does not look like a valid Google Gemini API Key (Google AI Studio keys start with 'AIza').")
        }
        val requestedModel = modelId.trim().removePrefix("models/").ifBlank { "gemini-2.5-flash" }
        val effectiveModel = resolvedRestModelByKey[cleanKey] ?: requestedModel

        val payload = buildRestPayload(systemPrompt, history, userPrompt, bitmap, inlineAudioWav, temperature, maxTokens)
        val firstResponse = executeRestGenerate(cleanKey, effectiveModel, payload)
        if (firstResponse.first == 404) {
            val discovered = discoverAvailableFlashModel(cleanKey)
            if (discovered != null && discovered != effectiveModel) {
                resolvedRestModelByKey[cleanKey] = discovered
                val retryResponse = executeRestGenerate(cleanKey, discovered, payload)
                if (retryResponse.first in 200..299) {
                    return@withContext parseRestText(retryResponse.second)
                }
                throw IllegalStateException(extractRestErrorMessage(retryResponse.first, retryResponse.second))
            }
        }
        if (firstResponse.first !in 200..299) {
            throw IllegalStateException(extractRestErrorMessage(firstResponse.first, firstResponse.second))
        }
        parseRestText(firstResponse.second)
    }

    private fun extractRestErrorMessage(code: Int, bodyStr: String): String {
        val parsed = runCatching {
            val err = JSONObject(bodyStr).optJSONObject("error")
            val msg = err?.optString("message").orEmpty()
            val status = err?.optString("status").orEmpty()
            val details = err?.optJSONArray("details")?.optJSONObject(0)?.optString("reason").orEmpty()
            listOf(status, details, msg).filter { it.isNotBlank() }.joinToString(" — ")
        }.getOrNull().orEmpty()
        val summary = parsed.ifBlank { bodyStr.replace(Regex("\\s+"), " ").take(220) }
        return "HTTP $code: $summary"
    }

    private fun buildRestPayload(
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String,
        bitmap: Bitmap?,
        inlineAudioWav: ByteArray?,
        temperature: Float,
        maxTokens: Int
    ): JSONObject {
        val contentsArray = JSONArray()
        history.takeLast(10).forEach { msg ->
            contentsArray.put(JSONObject().apply {
                put("role", if (msg.role == "user") "user" else "model")
                put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
            })
        }

        val currentParts = JSONArray()
        if (bitmap != null) {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            val b64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            currentParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", "image/jpeg")
                        put("data", b64)
                    }
                )
            )
        }
        if (inlineAudioWav != null && inlineAudioWav.size > 44) {
            val audioB64 = Base64.encodeToString(inlineAudioWav, Base64.NO_WRAP)
            currentParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", "audio/wav")
                        put("data", audioB64)
                    }
                )
            )
        }
        currentParts.put(JSONObject().put("text", userPrompt))

        contentsArray.put(JSONObject().apply {
            put("role", "user")
            put("parts", currentParts)
        })

        return JSONObject().apply {
            put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            put("contents", contentsArray)
            put("generationConfig", JSONObject().apply {
                put("temperature", temperature.toDouble())
                put("maxOutputTokens", maxTokens)
            })
        }
    }

    private fun executeRestGenerate(apiKey: String, modelId: String, payload: JSONObject): Pair<Int, String> {
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val encodedModel = URLEncoder.encode(modelId, "UTF-8")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent?key=$encodedKey"
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        return httpClient.newCall(request).execute().use { response ->
            response.code to (response.body?.string().orEmpty())
        }
    }

    private fun parseRestText(bodyStr: String): String {
        val json = JSONObject(bodyStr)
        val blockReason = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
        if (blockReason.isNotBlank()) {
            throw IllegalStateException("Response blocked by safety policy ($blockReason).")
        }
        val candidates = json.optJSONArray("candidates")
        val first = candidates?.optJSONObject(0)
        val content = first?.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        val text = parts?.optJSONObject(0)?.optString("text").orEmpty()
        if (text.isBlank()) {
            val finishReason = first?.optString("finishReason").orEmpty()
            if (finishReason.isNotBlank() && finishReason != "STOP") {
                throw IllegalStateException("Gemini response was incomplete/stopped ($finishReason).")
            }
            throw IllegalStateException("Received an empty response from Gemini REST.")
        }
        return text
    }

    private fun discoverAvailableFlashModel(apiKey: String): String? {
        return try {
            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?key=$encodedKey")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string().orEmpty())
                val models = json.optJSONArray("models") ?: return null
                val candidates = mutableListOf<String>()
                for (i in 0 until models.length()) {
                    val m = models.optJSONObject(i) ?: continue
                    val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                    var supportsGenerate = false
                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) == "generateContent") {
                            supportsGenerate = true
                            break
                        }
                    }
                    if (!supportsGenerate) continue
                    val name = m.optString("name").removePrefix("models/")
                    if (name.contains("gemini", ignoreCase = true) &&
                        !name.contains("embedding", ignoreCase = true)
                    ) {
                        candidates.add(name)
                    }
                }
                val preferredOrder = listOf(
                    "gemini-2.5-flash",
                    "gemini-2.5-flash-lite",
                    "gemini-2.0-flash",
                    "gemini-2.0-flash-lite",
                    "gemini-1.5-flash"
                )
                preferredOrder.firstOrNull { pref -> candidates.any { it == pref } }
                    ?: candidates.firstOrNull { it.contains("flash", ignoreCase = true) }
                    ?: candidates.firstOrNull()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Model discovery failed", e)
            null
        }
    }

    private suspend fun callBackendProxy(
        proxyUrl: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        maxTokens: Int
    ): String = withContext(Dispatchers.IO) {
        val cleanUrl = proxyUrl.trim()
        if (!cleanUrl.startsWith("https://")) {
            throw IllegalStateException("For security, Backend Proxy URL must start with 'https://'.")
        }
        val payload = JSONObject().apply {
            put("model", modelId)
            put("systemPrompt", systemPrompt)
            put("prompt", userPrompt)
            put("temperature", temperature.toDouble())
            put("maxOutputTokens", maxTokens)
        }
        val request = Request.Builder()
            .url(cleanUrl)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Proxy HTTP ${response.code}: ${bodyStr.take(180)}")
            }
            val json = runCatching { JSONObject(bodyStr) }.getOrNull()
            val extracted = json?.optString("text").orEmpty()
                .ifBlank { json?.optString("reply").orEmpty() }
                .ifBlank { json?.optString("response").orEmpty() }
                .ifBlank { bodyStr }
            if (extracted.isBlank()) {
                throw IllegalStateException("No response received from Backend Proxy.")
            }
            extracted
        }
    }

    private fun scaleBitmapForLowRam(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val ratio = width.toFloat() / height.toFloat()
        val targetW: Int
        val targetH: Int
        if (ratio > 1f) {
            targetW = maxDim
            targetH = (maxDim / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxDim
            targetW = (maxDim * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
