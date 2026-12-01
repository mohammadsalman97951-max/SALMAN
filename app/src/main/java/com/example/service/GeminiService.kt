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
            val msg = "इंटरनेट कनेक्शन उपलब्ध नहीं है। कृपया Wi-Fi या मोबाइल डेटा चालू करें।"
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
                        throw IllegalStateException("Gemini से खाली उत्तर मिला। कृपया फिर से प्रयास करें।")
                    }
                    emit(fallbackText)
                }
                recordDiagnostic("Firebase AI OK", "Model: ${settings.selectedModel.modelId}", false)
            }

            AiProviderMode.CUSTOM_API_KEY -> {
                if (settings.customApiKey.isBlank()) {
                    throw IllegalStateException("कृपया Settings में अपना Gemini API Key दर्ज करें या Firebase AI Logic चुनें।")
                }
                val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                val reply = callDirectGeminiRestWithRetry(
                    apiKey = settings.customApiKey,
                    modelId = restModel,
                    systemPrompt = systemPrompt,
                    history = safeHistory,
                    userPrompt = userPrompt,
                    bitmap = null,
                    temperature = settings.temperature,
                    maxTokens = settings.maxTokens
                )
                emit(reply)
                recordDiagnostic("Custom Key OK", "Model: $restModel", false)
            }

            AiProviderMode.BACKEND_PROXY -> {
                if (settings.backendProxyUrl.isBlank()) {
                    throw IllegalStateException("कृपया Settings में वैध Backend Proxy URL दर्ज करें।")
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
            throw IOException("इंटरनेट कनेक्शन बंद है। कृपया नेटवर्क जांचें।")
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
                        throw IllegalStateException("AI से उत्तर प्राप्त नहीं हुआ।")
                    }
                    recordDiagnostic("Firebase AI OK", "Single reply (${settings.selectedModel.modelId})", false)
                    text
                }

                AiProviderMode.CUSTOM_API_KEY -> {
                    if (settings.customApiKey.isBlank()) {
                        throw IllegalStateException("Gemini API Key खाली है। Settings में सेट करें।")
                    }
                    val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                    callDirectGeminiRestWithRetry(
                        apiKey = settings.customApiKey,
                        modelId = restModel,
                        systemPrompt = systemPrompt,
                        history = emptyList(),
                        userPrompt = prompt,
                        bitmap = null,
                        temperature = settings.temperature,
                        maxTokens = settings.maxTokens
                    )
                }

                AiProviderMode.BACKEND_PROXY -> {
                    if (settings.backendProxyUrl.isBlank()) {
                        throw IllegalStateException("Backend Proxy URL खाली है।")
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
            throw IOException("इंटरनेट कनेक्शन उपलब्ध नहीं है। फोटो विश्लेषण के लिए ऑनलाइन होना ज़रूरी है।")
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
                        throw IllegalStateException("तस्वीर से कोई जानकारी नहीं मिल सकी।")
                    }
                    recordDiagnostic("Vision OK", "Analyzed photo via ${settings.selectedModel.modelId}", false)
                    text
                }

                AiProviderMode.CUSTOM_API_KEY -> {
                    if (settings.customApiKey.isBlank()) {
                        throw IllegalStateException("Gemini API Key खाली है।")
                    }
                    val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                    callDirectGeminiRestWithRetry(
                        apiKey = settings.customApiKey,
                        modelId = restModel,
                        systemPrompt = systemPrompt,
                        history = emptyList(),
                        userPrompt = prompt,
                        bitmap = scaledBitmap,
                        temperature = settings.temperature,
                        maxTokens = settings.maxTokens
                    )
                }

                AiProviderMode.BACKEND_PROXY -> {
                    throw IllegalStateException("फ़ोटो विश्लेषण के लिए Firebase AI Logic या Personal API Key मोड चुनें।")
                }
            }
        }
    }

    suspend fun testConnection(settings: YesminSettings): Result<String> {
        return try {
            val start = System.currentTimeMillis()
            val reply = when (settings.providerMode) {
                AiProviderMode.CUSTOM_API_KEY -> {
                    val key = settings.customApiKey.trim()
                    if (key.isBlank()) {
                        throw IllegalStateException("Gemini API Key खाली है। कृपया पहले अपनी Key डालें।")
                    }
                    resolvedRestModelByKey.remove(key)
                    val restModel = settings.customRestModelId.ifBlank { "gemini-2.5-flash" }
                    callDirectGeminiRestWithRetry(
                        apiKey = key,
                        modelId = restModel,
                        systemPrompt = "You are Yesmin AI. Reply with one warm short Hindi confirmation line.",
                        history = emptyList(),
                        userPrompt = "Yesmin, connection test successful hai kya? Ek chhota jawab do.",
                        bitmap = null,
                        temperature = settings.temperature,
                        maxTokens = 128
                    )
                }
                else -> {
                    generateSingleReply(
                        settings = settings,
                        systemPrompt = "You are Yesmin AI. Reply with one warm short Hindi confirmation line.",
                        prompt = "Yesmin, connection test successful hai kya? Ek chhota jawab do."
                    )
                }
            }
            val elapsed = System.currentTimeMillis() - start
            recordDiagnostic("Test Success (${elapsed}ms)", reply.take(80), false)
            Result.success("कनेक्शन सफल (${elapsed} ms): $reply")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val hindiError = toFriendlyHindiError(e)
            recordDiagnostic("Test Failed", hindiError, true)
            Result.failure(Exception(hindiError, e))
        }
    }

    fun toFriendlyHindiError(e: Throwable): String {
        val raw = e.localizedMessage ?: e.message.orEmpty()
        Log.w(TAG, "Gemini request warning: ${raw.take(200)}")
        return when {
            e is TimeoutCancellationException ->
                "सर्वर से जवाब आने में समय सीमा पूरी हो गई। कृपया नेटवर्क जांचें और फिर कोशिश करें।"
            e is IOException -> {
                val detail = raw.take(120)
                if (detail.isNotBlank()) {
                    "नेटवर्क/कनेक्शन त्रुटि: $detail"
                } else {
                    "इंटरनेट या नेटवर्क समस्या है। कृपया अपना मोबाइल डेटा/Wi-Fi जांचें।"
                }
            }
            raw.contains("API_KEY_INVALID", ignoreCase = true) ||
                raw.contains("API key not valid", ignoreCase = true) ||
                raw.contains("HTTP 401") ->
                "आपकी Gemini API Key गलत या अमान्य है। कृपया Google AI Studio से सही Key (AIza...) कॉपी करके Save करें।"
            raw.contains("HTTP 403") || raw.contains("App Check", ignoreCase = true) ->
                "अनुमति/App Check त्रुटि (403): ${raw.take(160)}"
            raw.contains("HTTP 404") ->
                "चुना गया Gemini मॉडल उपलब्ध नहीं है (404)। मॉडल 'gemini-2.5-flash' चुनकर दोबारा टेस्ट करें।"
            raw.contains("429") || raw.contains("quota", ignoreCase = true) || raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ->
                "API उपयोग सीमा (Quota/Rate Limit) पूरी हो गई है। थोड़ी देर बाद प्रयास करें।"
            !isOnline() ->
                "इंटरनेट कनेक्शन बंद दिख रहा है। कृपया अपना मोबाइल डेटा या Wi-Fi चालू करें।"
            else ->
                if (raw.isNotBlank()) "AI त्रुटि: $raw" else "अज्ञात तकनीकी समस्या हुई। कृपया पुनः प्रयास करें।"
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
        throw lastError ?: IllegalStateException("अनुरोध विफल रहा।")
    }

    private suspend fun callDirectGeminiRestWithRetry(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String,
        bitmap: Bitmap?,
        temperature: Float,
        maxTokens: Int
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim().replace(Regex("\\s+"), "")
        if (cleanKey.isBlank()) {
            throw IllegalStateException("Gemini API Key खाली है।")
        }
        if (!cleanKey.startsWith("AIza") || cleanKey.length < 25) {
            throw IllegalStateException("API_KEY_INVALID: यह मान्य Google Gemini API Key नहीं लगती (Google AI Studio की Key 'AIza' से शुरू होती है)।")
        }
        val requestedModel = modelId.trim().removePrefix("models/").ifBlank { "gemini-2.5-flash" }
        val effectiveModel = resolvedRestModelByKey[cleanKey] ?: requestedModel

        val payload = buildRestPayload(systemPrompt, history, userPrompt, bitmap, temperature, maxTokens)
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
            throw IllegalStateException("सुरक्षा नीति ($blockReason) के कारण उत्तर रोका गया।")
        }
        val candidates = json.optJSONArray("candidates")
        val first = candidates?.optJSONObject(0)
        val content = first?.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        val text = parts?.optJSONObject(0)?.optString("text").orEmpty()
        if (text.isBlank()) {
            val finishReason = first?.optString("finishReason").orEmpty()
            if (finishReason.isNotBlank() && finishReason != "STOP") {
                throw IllegalStateException("Gemini उत्तर अधूरा/रोका गया ($finishReason)।")
            }
            throw IllegalStateException("Gemini REST से खाली जवाब मिला।")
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
            throw IllegalStateException("सुरक्षा के लिए Backend Proxy URL 'https://' से शुरू होना चाहिए।")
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
                throw IllegalStateException("Proxy से कोई उत्तर नहीं मिला।")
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
