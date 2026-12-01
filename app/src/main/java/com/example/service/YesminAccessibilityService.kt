package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class YesminAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Lightweight passive observation; actions only run when explicitly triggered by user
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        _isConnected.value = false
        instance = null
        return super.onUnbind(intent)
    }

    fun readVisibleScreenText(masterEnabled: Boolean): Pair<Boolean, String> {
        if (!masterEnabled) {
            return false to "Phone Automation का मास्टर स्विच बंद है। पहले Phone Control या Settings में इसे चालू करें।"
        }
        val root = rootInActiveWindow
            ?: return false to "अभी स्क्रीन का टेक्स्ट पढ़ा नहीं जा सका। किसी ऐप की स्क्रीन पर जाकर दोबारा कोशिश करें।"

        val packageName = root.packageName?.toString().orEmpty().lowercase()
        val sensitivePackages = listOf("paytm", "phonepe", "gpay", "tez", "bhim", "sbi", "hdfc", "icici", "axis", "kotak", "uidai")
        if (sensitivePackages.any { packageName.contains(it) }) {
            return false to "सुरक्षा कारणों से बैंकिंग, UPI या सरकारी ऑथेंटिकेशन स्क्रीन को पढ़ना ब्लॉक किया गया है।"
        }

        val collected = mutableListOf<String>()
        collectSafeText(root, collected, maxItems = 60)
        if (collected.isEmpty()) {
            return false to "इस स्क्रीन पर पढ़ने योग्य कोई सामान्य टेक्स्ट नहीं मिला।"
        }
        return true to collected.distinct().joinToString("\n")
    }

    private fun collectSafeText(node: AccessibilityNodeInfo?, out: MutableList<String>, maxItems: Int) {
        if (node == null || out.size >= maxItems) return
        // NEVER read password or masked sensitive nodes
        if (node.isPassword) return

        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val combined = when {
            text.isNotEmpty() -> text
            desc.isNotEmpty() -> desc
            else -> ""
        }
        if (combined.isNotEmpty() && !looksSensitive(combined)) {
            out.add(combined)
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            collectSafeText(node.getChild(i), out, maxItems)
        }
    }

    private fun looksSensitive(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("otp") || lower.contains("pin") || lower.contains("cvv") ||
            lower.contains("password") || lower.contains("पासवर्ड")
    }

    fun performBackAction(masterEnabled: Boolean): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation बंद है।"
        val ok = performGlobalAction(GLOBAL_ACTION_BACK)
        return ok to if (ok) "Back दबाया गया।" else "Back नहीं हो सका।"
    }

    fun performHomeAction(masterEnabled: Boolean): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation बंद है।"
        val ok = performGlobalAction(GLOBAL_ACTION_HOME)
        return ok to if (ok) "Home स्क्रीन पर वापस गए।" else "Home पर नहीं जा सके।"
    }

    fun takeScreenshotAction(masterEnabled: Boolean): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation बंद है।"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            ok to if (ok) "स्क्रीनशॉट कमांड भेजा गया।" else "इस डिवाइस पर स्क्रीनशॉट नहीं हो सका।"
        } else {
            false to "आपके Android वर्ज़न (Android 8/OPPO A7) में Accessibility से डायरेक्ट स्क्रीनशॉट समर्थित नहीं है; कृपया Power + Volume Down बटन दबाएं।"
        }
    }

    fun performScroll(masterEnabled: Boolean, forward: Boolean): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation बंद है।"
        val root = rootInActiveWindow ?: return false to "सक्रिय स्क्रीन नहीं मिली।"
        val scrollable = findFirstScrollable(root)
        if (scrollable != null) {
            val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            if (scrollable.performAction(action)) {
                return true to if (forward) "नीचे स्क्रॉल किया गया।" else "ऊपर स्क्रॉल किया गया।"
            }
        }
        // Fallback gesture swipe for API 24+
        return performSwipeGesture(up = forward)
    }

    fun performSwipeGesture(up: Boolean): Pair<Boolean, String> {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = if (up) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.28f
        val endY = if (up) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.72f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val ok = dispatchGesture(gesture, null, null)
        return ok to if (ok) "स्वाइप किया गया।" else "स्वाइप नहीं हो सका।"
    }

    fun clickNodeByText(masterEnabled: Boolean, targetText: String): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation बंद है।"
        val clean = targetText.trim()
        if (clean.isEmpty()) return false to "बटन का नाम लिखें।"
        val root = rootInActiveWindow ?: return false to "कोई सक्रिय स्क्रीन नहीं मिली।"
        val nodes = root.findAccessibilityNodeInfosByText(clean)
        for (node in nodes) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable && !current.isPassword) {
                    val ok = current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    if (ok) return true to "\"$clean\" पर क्लिक किया गया।"
                }
                current = current.parent
            }
        }
        return false to "स्क्रीन पर \"$clean\" नाम का क्लिकेबल बटन नहीं मिला।"
    }

    fun fillFocusedOrEditableField(masterEnabled: Boolean, textToFill: String): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation बंद है।"
        val root = rootInActiveWindow ?: return false to "कोई सक्रिय स्क्रीन नहीं मिली।"
        val target = findEditableNode(root)
            ?: return false to "स्क्रीन पर कोई सुरक्षित टेक्स्ट बॉक्स नहीं मिला (पासवर्ड फ़ील्ड ब्लॉक रहते हैं)।"
        if (target.isPassword) {
            return false to "सुरक्षा नियम: पासवर्ड फ़ील्ड में ऑटो-फिल की अनुमति नहीं है।"
        }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textToFill)
        }
        val ok = target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return ok to if (ok) "टेक्स्ट बॉक्स में \"$textToFill\" भर दिया गया।" else "टेक्स्ट भरा नहीं जा सका।"
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            findFirstScrollable(node.getChild(i))?.let { return it }
        }
        return null
    }

    private fun findEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && !node.isPassword) return node
        for (i in 0 until node.childCount) {
            findEditableNode(node.getChild(i))?.let { return it }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: YesminAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isAccessibilityEnabledInSystem(context: Context): Boolean {
            val expectedComponent = ComponentName(context, YesminAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val componentName = ComponentName.unflattenFromString(splitter.next())
                if (componentName == expectedComponent) return true
            }
            return false
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
