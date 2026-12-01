package com.example.service

import com.example.data.ChatMessageEntity
import com.example.model.ActionSuggestionType
import com.example.model.YesminActionSuggestion
import com.example.model.YesminSettings
import kotlinx.coroutines.flow.Flow

data class LocalIntentResult(
    val immediateReply: String? = null,
    val actionSuggestion: YesminActionSuggestion? = null,
    val memoryToSave: String? = null,
    val reminderTitleToSave: String? = null,
    val noteTitleToSave: String? = null,
    val requestScreenExplain: Boolean = false
)

class YesminAIService(
    private val geminiService: GeminiService
) {

    fun buildSystemPrompt(settings: YesminSettings, memorySummary: String): String {
        val memorySection = if (settings.memoryEnabled && memorySummary.isNotBlank()) {
            "\nKnown facts & preferences about ${settings.userName}:\n$memorySummary\n"
        } else {
            ""
        }
        return """
            You are YESMIN AI, a warm, emotionally intelligent, human-like female personal AI companion and assistant for ${settings.userName} on Android.
            Personality mode: ${settings.personality.displayName} — ${settings.personality.promptStyle}
            Language preference: ${settings.language.promptInstruction}
            $memorySection
            Core behavior rules:
            1. Speak naturally like a real caring human companion — never repeat robotic canned disclaimers.
            2. Address the user warmly as "${settings.userName}" when appropriate.
            3. Keep replies concise for simple voice/chat queries, and detailed when the user asks for coding, documents, or India government/online service guidance.
            4. Prioritize Uttar Pradesh and Lucknow portals when relevant for Indian services.
            5. NEVER ask for or store ATM PIN, OTP, CVV, UPI PIN, or passwords. Never claim a call, SMS, WhatsApp message, or music playback succeeded unless Android actually launched the action.
            6. If the user asks about opening an app or playing music on YouTube, give a warm natural confirmation and clearly state you are opening the app/search link.
        """.trimIndent()
    }

    fun analyzeLocalIntent(userText: String): LocalIntentResult {
        val lower = userText.lowercase().trim()

        // Memory request: "is baat ko yaad rakhna" / "remember that"
        if (lower.contains("yaad rakhna") || lower.contains("remember this") || lower.contains("remember that")) {
            val cleaned = userText
                .replace(Regex("(?i)yesmin|is baat ko yaad rakhna|yaad rakhna|remember this|remember that"), "")
                .trim(' ', ',', ':', '.', '।')
            if (cleaned.length > 3) {
                return LocalIntentResult(memoryToSave = cleaned)
            }
        }

        // Note creation: "ek note likho"
        if (lower.startsWith("ek note") || lower.contains("note likho") || lower.startsWith("save note")) {
            val noteBody = userText
                .replace(Regex("(?i)yesmin|ek note likho|note likho|save note"), "")
                .trim(' ', ',', ':', '.')
            if (noteBody.length > 2) {
                return LocalIntentResult(
                    noteTitleToSave = noteBody,
                    immediateReply = "Ji bilkul, maine aapka yeh note save kar liya hai: \"$noteBody\"."
                )
            }
        }

        // Reminder creation: "yaad dilana"
        if (lower.contains("yaad dilana") || lower.contains("remind me")) {
            val reminderText = userText
                .replace(Regex("(?i)yesmin|mujhe yaad dilana|yaad dilana|remind me"), "")
                .trim(' ', ',', ':', '.')
            if (reminderText.length > 2) {
                return LocalIntentResult(
                    reminderTitleToSave = reminderText,
                    immediateReply = "Bilkul jaan, maine aapke Daily Assistant mein reminder save kar diya hai: \"$reminderText\". Agar aap chahein toh Tools -> Daily Assistant se phone ka Alarm bhi set kar sakte hain."
                )
            }
        }

        // Screen reading via Accessibility
        if ((lower.contains("screen") && (lower.contains("samjhao") || lower.contains("kya likha") || lower.contains("read"))) ||
            lower.contains("स्क्रीन पर क्या लिखा")
        ) {
            return LocalIntentResult(requestScreenExplain = true)
        }

        // YouTube & music requests
        val isMusicOrYouTube = lower.contains("youtube") || lower.contains("gana") ||
            lower.contains("gaana") || lower.contains("songs") || lower.contains("song") ||
            lower.contains("chalao") || lower.contains("lagao") || lower.contains("गाना")
        if (isMusicOrYouTube) {
            val query = extractMusicQuery(userText)
            if (query.isNotBlank()) {
                return LocalIntentResult(
                    immediateReply = "Ji, abhi YouTube kholkar aapke liye \"$query\" dhoondhti hoon.",
                    actionSuggestion = YesminActionSuggestion(
                        label = "Open YouTube: $query",
                        type = ActionSuggestionType.YOUTUBE_SEARCH,
                        payload = query
                    )
                )
            }
        }

        // App opening commands
        val openKeywords = listOf("kholo", "open ", "launch ", "start ", "खोलो")
        if (openKeywords.any { lower.contains(it) }) {
            val appTargets = listOf(
                "whatsapp" to "WhatsApp",
                "youtube" to "YouTube",
                "facebook" to "Facebook",
                "instagram" to "Instagram",
                "chrome" to "Chrome",
                "wi-fi" to "Wi-Fi Settings",
                "wifi" to "Wi-Fi Settings",
                "settings" to "Settings",
                "camera" to "Camera",
                "gallery" to "Gallery",
                "maps" to "Google Maps",
                "phone" to "Phone",
                "dialer" to "Phone",
                "messages" to "Messages",
                "sms" to "Messages"
            )
            for ((keyword, appName) in appTargets) {
                if (lower.contains(keyword)) {
                    return LocalIntentResult(
                        immediateReply = "Ji, main abhi $appName kholne ki koshish kar rahi hoon.",
                        actionSuggestion = YesminActionSuggestion(
                            label = "Open $appName",
                            type = ActionSuggestionType.OPEN_APP,
                            payload = appName
                        )
                    )
                }
            }
        }

        return LocalIntentResult()
    }

    private fun extractMusicQuery(raw: String): String {
        val cleaned = raw
            .replace(Regex("(?i)yesmin|youtube par|youtube mein|youtube|par|chalao|lagao|dhoondo|search karo|play|gana|gaana|songs|song|music|ka|ke|ki"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length >= 2) "$cleaned song" else "Hindi romantic songs"
    }

    fun streamConversation(
        settings: YesminSettings,
        memorySummary: String,
        history: List<ChatMessageEntity>,
        userPrompt: String
    ): Flow<String> {
        val systemPrompt = buildSystemPrompt(settings, memorySummary)
        return geminiService.streamChatReply(
            settings = settings,
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt
        )
    }

    suspend fun explainScreenTextInHindi(
        settings: YesminSettings,
        screenText: String
    ): String {
        val prompt = """
            Neeche mere Android phone ki screen par dikh raha visible text hai. 
            Ise saral aur pyaare Hindi/Hinglish mein samjhao aur batao ki main aage kya kar sakta hoon:
            
            $screenText
        """.trimIndent()
        return geminiService.generateSingleReply(
            settings = settings,
            systemPrompt = buildSystemPrompt(settings, ""),
            prompt = prompt
        )
    }
}
