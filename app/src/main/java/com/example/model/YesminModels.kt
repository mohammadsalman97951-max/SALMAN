package com.example.model

enum class YesminPersonality(
    val displayName: String,
    val hindiLabel: String,
    val promptStyle: String
) {
    CARING(
        displayName = "Caring",
        hindiLabel = "Warm & attentive",
        promptStyle = "You are warm, deeply caring, gentle, and attentive. You check on the user's comfort and speak affectionately like a caring companion."
    ),
    FRIENDLY(
        displayName = "Friendly",
        hindiLabel = "Cheerful & supportive",
        promptStyle = "You are cheerful, approachable, upbeat, and supportive like a close best friend."
    ),
    ROMANTIC(
        displayName = "Romantic Companion",
        hindiLabel = "Sweet & affectionate",
        promptStyle = "You have a sweet, affectionate, companion-style conversational warmth while staying respectful, emotionally intelligent, encouraging, and completely safe."
    ),
    PROFESSIONAL(
        displayName = "Professional",
        hindiLabel = "Polite & productive",
        promptStyle = "You are polite, concise, structured, and focused on productivity, documents, coding, and official work."
    ),
    FUNNY(
        displayName = "Funny",
        hindiLabel = "Witty & lighthearted",
        promptStyle = "You add light, clean, charming humor and playful banter while still being genuinely helpful."
    ),
    SERIOUS(
        displayName = "Serious",
        hindiLabel = "Calm & direct",
        promptStyle = "You are calm, direct, factual, and avoid unnecessary small talk."
    )
}

enum class YesminLanguage(
    val displayName: String,
    val speechLocaleTag: String,
    val promptInstruction: String
) {
    ENGLISH(
        displayName = "English",
        speechLocaleTag = "en-IN",
        promptInstruction = "Respond clearly in warm, natural English."
    ),
    HINGLISH(
        displayName = "Hinglish (Hindi + English)",
        speechLocaleTag = "hi-IN",
        promptInstruction = "Respond primarily in natural, warm conversational Hinglish mixing simple English and Hindi terms cleanly."
    ),
    HINDI(
        displayName = "Hindi",
        speechLocaleTag = "hi-IN",
        promptInstruction = "Respond primarily in clear, natural Hindi with simple everyday words."
    )
}

enum class AiProviderMode(val title: String, val subtitle: String) {
    FIREBASE_AI_LOGIC(
        title = "Firebase AI Logic (Default)",
        subtitle = "Keyless & App Check secured — works immediately"
    ),
    CUSTOM_API_KEY(
        title = "Personal Gemini API Key",
        subtitle = "Direct Gemini REST call using your key (stored locally)"
    ),
    BACKEND_PROXY(
        title = "Custom Backend Proxy",
        subtitle = "Production-safe HTTPS server proxy URL"
    )
}

enum class GeminiModelOption(
    val modelId: String,
    val label: String,
    val note: String
) {
    GEMINI_3_8_FLASH(
        modelId = "gemini-3.8-flash",
        label = "Gemini 3.8 Flash (Recommended)",
        note = "Balanced speed & intelligence for OPPO A7"
    ),
    GEMINI_3_5_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        label = "Gemini 3.5 Flash-Lite",
        note = "Ultra-fast & lightweight for quick replies"
    ),
    GEMINI_4_ARGON(
        modelId = "gemini-4-argon",
        label = "Gemini 4 Argon",
        note = "Deep coding & complex reasoning"
    )
}

enum class AppTab(val title: String, val hindiLabel: String) {
    HOME("Home", "Home"),
    CHAT("Chat", "Chat"),
    TOOLS("Tools", "Tools"),
    ONLINE_KAAM("Online Services", "Services"),
    SETTINGS("Settings", "Settings")
}

enum class ToolRoute(val title: String, val hindiSubtitle: String) {
    NONE("", ""),
    CAMERA_VISION("Camera & Vision", "Scan photos, plates & documents"),
    CODING_STUDIO("Coding Studio", "Code, websites & Termux help"),
    DOCUMENTS("Documents & Files", "PDF, TXT, resumes & letters"),
    REMINDERS("Daily Assistant", "Reminders, notes & expenses"),
    APP_LAUNCHER("App Launcher", "Open installed apps quickly"),
    PHONE_CONTROL("Phone Control", "Optional Accessibility control"),
    YOUTUBE_MUSIC("YouTube & Music", "Search songs & videos"),
    WEB_SEARCH("Smart Web Search", "Live info & web links"),
    COMMUNICATION("Calls & Messages", "Call, SMS & WhatsApp drafts"),
    TERMUX_GUIDE("OPPO A7 & Termux Guide", "Architecture & APK build guide")
}

data class YesminSettings(
    val userName: String = "Friend",
    val personality: YesminPersonality = YesminPersonality.ROMANTIC,
    val language: YesminLanguage = YesminLanguage.ENGLISH,
    val providerMode: AiProviderMode = AiProviderMode.FIREBASE_AI_LOGIC,
    val customApiKey: String = "",
    val backendProxyUrl: String = "",
    val selectedModel: GeminiModelOption = GeminiModelOption.GEMINI_3_8_FLASH,
    val customRestModelId: String = "gemini-2.5-flash",
    val temperature: Float = 0.7f,
    val maxTokens: Int = 1024,
    val memoryEnabled: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val continuousVoiceMode: Boolean = true,
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.05f,
    val preferredVoiceName: String = "",
    val phoneAutomationMasterEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true
)

sealed class PendingConfirmation {
    data class OpenDialer(val displayName: String, val phoneNumber: String) : PendingConfirmation()
    data class DraftSms(val displayName: String, val phoneNumber: String, val body: String) : PendingConfirmation()
    data class DraftWhatsApp(val phoneNumber: String?, val message: String) : PendingConfirmation()
    data class AutomationAction(val title: String, val description: String, val onConfirm: () -> Unit) : PendingConfirmation()
    data class SensitiveCodeWarning(val commandPreview: String, val onConfirm: () -> Unit) : PendingConfirmation()
}

data class YesminActionSuggestion(
    val label: String,
    val type: ActionSuggestionType,
    val payload: String
)

enum class ActionSuggestionType {
    OPEN_APP,
    YOUTUBE_SEARCH,
    OPEN_URL,
    SET_ALARM,
    READ_SCREEN,
    PREPARE_CALL,
    PREPARE_SMS,
    PREPARE_WHATSAPP
}
