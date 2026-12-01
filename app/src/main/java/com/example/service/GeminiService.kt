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

    private val _diagnostics = MutableStateFlow<List<AiDiagnosticEntry>>(emptyList())
    val diagnostics: StateFlow<List<AiDiagnosticEntry>> = _diagnostics.asStateFlow()

    fun isOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            false
        }
    }

    private fun recordDiagnostic(status: String, detail: String, isError: Boolean) {
        val entry = AiDiagnosticEntry(status = status, detail = detail, isError = isError)
        _diagnostics.value = (listOf(entry) + _diagnostics.value).take(15)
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

        when (settings.providerMode) {
            AiProviderMode.FIREBASE_AI_LOGIC -> {
                val model = buildFirebaseModel(settings, systemPrompt)
                val firebaseHistory: List<Content> = history.map { msg ->
                    content(role = if (msg.role == "user") "user" else "model") {
                        text(msg.content)
                    }
                }
                val chat = model.startChat(history = firebaseHistory)
                val fullReply = StringBuilder()
                withTimeout(60_000L) {
                    chat.sendMessageStream(userPrompt).collect { chunk ->
                        val part = chunk.text.orEmpty()
                        if (part.isNotEmpty()) {
                            fullReply.append(part)
                            emit(fullReply.toString())
                        }
                    }
                }
                if (fullReply.isBlank()) {
                    throw IllegalStateException("Gemini से खाली उत्तर मिला। कृपया फिर से प्रयास करें।")
                }
                recordDiagnostic("Firebase AI OK", "Model: ${settings.selectedModel.modelId}", false)
            }

            AiProviderMode.CUSTOM_API_KEY -> {
                if (settings.customApiKey.isBlank()) {
                    throw IllegalStateException("कृपया Settings में अपना Gemini API Key दर्ज करें या Firebase AI Logic चुनें।")
                }
                val reply = callDirectGeminiRestWithRetry(
                    apiKey = settings.customApiKey,
                    modelId = settings.selectedModel.modelId,
                    systemPrompt = systemPrompt,
                    history = history,
                    userPrompt = userPrompt,
                    bitmap = null,
                    temperature = settings.temperature,
                    maxTokens = settings.maxTokens
                )
                emit(reply)
                recordDiagnostic("Custom Key OK", "Model: ${settings.selectedModel.modelId}", false)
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
                    callDirectGeminiRestWithRetry(
                        apiKey = settings.customApiKey,
                        modelId = settings.selectedModel.modelId,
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
                    callDirectGeminiRestWithRetry(
                        apiKey = settings.customApiKey,
                        modelId = settings.selectedModel.modelId,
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
            val reply = generateSingleReply(
                settings = settings,
                systemPrompt = "You are Yesmin AI. Reply with one warm short Hindi confirmation line.",
                prompt = "Yesmin, connection test successful hai kya? Ek chhota jawab do."
            )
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
        Log.e(TAG, "Gemini error", e)
        val raw = e.localizedMessage ?: e.message.orEmpty()
        return when {
            e is TimeoutCancellationException ->
                "सर्वर से जवाब आने में 60 सेकंड से ज़्यादा समय लगा। कृपया नेटवर्क जांचें और फिर कोशिश करें।"
            !isOnline() || e is IOException ->
                "इंटरनेट या नेटवर्क समस्या है। कृपया अपना मोबाइल डेटा/Wi-Fi जांचें।"
            raw.contains("403") || raw.contains("App Check", ignoreCase = true) ->
                "App Check या API अनुमति त्रुटि (403)। Settings में कनेक्शन टेस्ट करें या Firebase AI Logic जांचें।"
            raw.contains("401") || raw.contains("API_KEY_INVALID", ignoreCase = true) ->
                "API Key गलत या अमान्य है। कृपया Settings में सही Key डालें या Firebase AI Logic चुनें।"
            raw.contains("429") || raw.contains("quota", ignoreCase = true) ->
                "AI उपयोग सीमा (Quota) अभी पूरी हो गई है। थोड़ी देर बाद प्रयास करें।"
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
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=${apiKey.trim()}"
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

        val payload = JSONObject().apply {
            put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            put("contents", contentsArray)
            put("generationConfig", JSONObject().apply {
                put("temperature", temperature.toDouble())
                put("maxOutputTokens", maxTokens)
            })
        }

        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${bodyStr.take(200)}")
            }
            val json = JSONObject(bodyStr)
            val candidates = json.optJSONArray("candidates")
            val first = candidates?.optJSONObject(0)
            val content = first?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text").orEmpty()
            if (text.isBlank()) {
                throw IllegalStateException("Gemini REST से खाली जवाब मिला।")
            }
            text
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
