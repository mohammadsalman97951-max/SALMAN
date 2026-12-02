package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.example.model.AiProviderMode
import com.example.model.GeminiModelOption
import com.example.model.YesminLanguage
import com.example.model.YesminPersonality
import com.example.model.YesminSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "PrivacyManager"
private const val PREFS_NAME = "yesmin_ai_secure_prefs"
private const val KEYSTORE_ALIAS = "yesmin_ai_local_key_v1"

class PrivacyManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<YesminSettings> = _settings.asStateFlow()

    private fun loadSettings(): YesminSettings {
        val personality = runCatching {
            YesminPersonality.valueOf(prefs.getString("personality", YesminPersonality.ROMANTIC.name)!!)
        }.getOrDefault(YesminPersonality.ROMANTIC)

        val language = runCatching {
            YesminLanguage.valueOf(prefs.getString("language", YesminLanguage.ENGLISH.name)!!)
        }.getOrDefault(YesminLanguage.ENGLISH)

        val provider = runCatching {
            AiProviderMode.valueOf(prefs.getString("provider_mode", AiProviderMode.FIREBASE_AI_LOGIC.name)!!)
        }.getOrDefault(AiProviderMode.FIREBASE_AI_LOGIC)

        val model = runCatching {
            GeminiModelOption.valueOf(prefs.getString("selected_model", GeminiModelOption.GEMINI_3_8_FLASH.name)!!)
        }.getOrDefault(GeminiModelOption.GEMINI_3_8_FLASH)

        val encryptedKey = prefs.getString("custom_api_key_enc", "").orEmpty()
        val rawDecryptedKey = if (encryptedKey.isNotEmpty()) decryptSecret(encryptedKey) else ""
        val sanitizedKey = normalizeApiKey(rawDecryptedKey)
        val hasValidKeyFormat = sanitizedKey.startsWith("AIza") && sanitizedKey.length >= 25
        val effectiveKey = if (hasValidKeyFormat) sanitizedKey else ""
        val effectiveProvider = if (provider == AiProviderMode.CUSTOM_API_KEY && effectiveKey.isBlank()) {
            AiProviderMode.FIREBASE_AI_LOGIC
        } else {
            provider
        }

        val customRestModelId = prefs.getString("custom_rest_model_id", "gemini-2.5-flash")
            ?.ifBlank { "gemini-2.5-flash" } ?: "gemini-2.5-flash"

        return YesminSettings(
            userName = prefs.getString("user_name", "Friend") ?: "Friend",
            personality = personality,
            language = language,
            providerMode = effectiveProvider,
            customApiKey = effectiveKey,
            backendProxyUrl = prefs.getString("backend_proxy_url", "").orEmpty(),
            selectedModel = model,
            customRestModelId = customRestModelId,
            temperature = prefs.getFloat("temperature", 0.7f).coerceIn(0f, 1.5f),
            maxTokens = prefs.getInt("max_tokens", 1024).coerceIn(128, 4096),
            memoryEnabled = prefs.getBoolean("memory_enabled", true),
            autoSpeakReplies = prefs.getBoolean("auto_speak", true),
            continuousVoiceMode = prefs.getBoolean("continuous_voice", true),
            voiceSpeed = prefs.getFloat("voice_speed", 1.0f).coerceIn(0.5f, 1.8f),
            voicePitch = prefs.getFloat("voice_pitch", 1.05f).coerceIn(0.6f, 1.5f),
            preferredVoiceName = prefs.getString("preferred_voice_name", "").orEmpty(),
            phoneAutomationMasterEnabled = prefs.getBoolean("automation_master", false),
            notificationsEnabled = prefs.getBoolean("notifications_enabled", true)
        )
    }

    private fun normalizeApiKey(raw: String): String {
        return raw
            .trim()
            .removePrefix("GEMINI_API_KEY=")
            .trim('"', '\'', ' ')
            .replace(Regex("\\s+"), "")
    }

    fun updateSettings(transform: (YesminSettings) -> YesminSettings) {
        val rawUpdated = transform(_settings.value)
        val updated = rawUpdated.copy(
            customApiKey = normalizeApiKey(rawUpdated.customApiKey),
            backendProxyUrl = rawUpdated.backendProxyUrl.trim(),
            customRestModelId = rawUpdated.customRestModelId.trim().ifBlank { "gemini-2.5-flash" }
        )
        _settings.value = updated
        val encryptedKey = if (updated.customApiKey.isNotBlank()) encryptSecret(updated.customApiKey) else ""
        prefs.edit()
            .putString("user_name", updated.userName.ifBlank { "Friend" })
            .putString("personality", updated.personality.name)
            .putString("language", updated.language.name)
            .putString("provider_mode", updated.providerMode.name)
            .putString("custom_api_key_enc", encryptedKey)
            .putString("backend_proxy_url", updated.backendProxyUrl)
            .putString("selected_model", updated.selectedModel.name)
            .putString("custom_rest_model_id", updated.customRestModelId)
            .putFloat("temperature", updated.temperature)
            .putInt("max_tokens", updated.maxTokens)
            .putBoolean("memory_enabled", updated.memoryEnabled)
            .putBoolean("auto_speak", updated.autoSpeakReplies)
            .putBoolean("continuous_voice", updated.continuousVoiceMode)
            .putFloat("voice_speed", updated.voiceSpeed)
            .putFloat("voice_pitch", updated.voicePitch)
            .putString("preferred_voice_name", updated.preferredVoiceName)
            .putBoolean("automation_master", updated.phoneAutomationMasterEnabled)
            .putBoolean("notifications_enabled", updated.notificationsEnabled)
            .commit()
    }

    fun clearSensitiveKeys() {
        updateSettings { it.copy(customApiKey = "", backendProxyUrl = "") }
    }

    fun buildExportPayload(
        messages: List<ChatMessageEntity>,
        memories: List<MemoryFactEntity>,
        items: List<AssistantItemEntity>
    ): String {
        val root = JSONObject()
        val s = _settings.value
        root.put("app", "YESMIN AI")
        root.put("exportedAt", System.currentTimeMillis())
        root.put(
            "profile",
            JSONObject().apply {
                put("userName", s.userName)
                put("personality", s.personality.name)
                put("language", s.language.name)
                put("model", s.selectedModel.modelId)
            }
        )
        root.put(
            "memories",
            JSONArray().apply {
                memories.forEach { m ->
                    put(JSONObject().apply {
                        put("category", m.category)
                        put("fact", m.fact)
                        put("timestamp", m.timestamp)
                    })
                }
            }
        )
        root.put(
            "assistantItems",
            JSONArray().apply {
                items.forEach { item ->
                    put(JSONObject().apply {
                        put("category", item.category)
                        put("title", item.title)
                        put("details", item.details)
                        put("dueText", item.dueText)
                        put("amountText", item.amountText)
                        put("isDone", item.isDone)
                    })
                }
            }
        )
        root.put(
            "chatHistory",
            JSONArray().apply {
                messages.forEach { msg ->
                    put(JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                        put("timestamp", msg.timestamp)
                    })
                }
            }
        )
        return root.toString(2)
    }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
            )
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (e: Exception) {
            Log.e(TAG, "Keystore key error", e)
            null
        }
    }

    private fun encryptSecret(plainText: String): String {
        val trimmed = normalizeApiKey(plainText)
        if (trimmed.isEmpty()) return ""
        return try {
            val key = getOrCreateKey()
            if (key != null) {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val cipherBytes = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
                val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
                val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
                val candidate = "gcm:$ivB64:$dataB64"
                if (decryptSecret(candidate) == trimmed) {
                    candidate
                } else {
                    encodePrivateFallback(trimmed)
                }
            } else {
                encodePrivateFallback(trimmed)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Keystore encrypt unavailable, using MODE_PRIVATE fallback", e)
            encodePrivateFallback(trimmed)
        }
    }

    private fun decryptSecret(stored: String): String {
        if (stored.isBlank()) return ""
        if (stored.startsWith("obf:")) {
            return decodePrivateFallback(stored.removePrefix("obf:"))
        }
        val payload = if (stored.startsWith("gcm:")) stored.removePrefix("gcm:") else stored
        return try {
            val parts = payload.split(":")
            if (parts.size != 2) return ""
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val key = getOrCreateKey() ?: return ""
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Decrypt secret failed", e)
            ""
        }
    }

    private fun encodePrivateFallback(plainText: String): String {
        val salt = KEYSTORE_ALIAS.toByteArray(Charsets.UTF_8)
        val input = plainText.toByteArray(Charsets.UTF_8)
        val out = ByteArray(input.size) { idx ->
            (input[idx].toInt() xor salt[idx % salt.size].toInt()).toByte()
        }
        return "obf:" + Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun decodePrivateFallback(encoded: String): String {
        return try {
            val salt = KEYSTORE_ALIAS.toByteArray(Charsets.UTF_8)
            val data = Base64.decode(encoded, Base64.NO_WRAP)
            val out = ByteArray(data.size) { idx ->
                (data[idx].toInt() xor salt[idx % salt.size].toInt()).toByte()
            }
            String(out, Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }
}
