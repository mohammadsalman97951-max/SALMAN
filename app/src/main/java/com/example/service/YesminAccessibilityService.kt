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
            return false to "Phone Automation master switch is off. Enable it first in Phone Control or Settings."
        }
        val root = rootInActiveWindow
            ?: return false to "Could not read screen text right now. Switch to another app screen and try again."

        val packageName = root.packageName?.toString().orEmpty().lowercase()
        val sensitivePackages = listOf("paytm", "phonepe", "gpay", "tez", "bhim", "sbi", "hdfc", "icici", "axis", "kotak", "uidai")
        if (sensitivePackages.any { packageName.contains(it) }) {
            return false to "Blocked for security: banking, UPI, and government authentication screens cannot be read."
        }

        val collected = mutableListOf<String>()
        collectSafeText(root, collected, maxItems = 60)
        if (collected.isEmpty()) {
            return false to "No readable non-sensitive text found on this screen."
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
        if (!masterEnabled) return false to "Phone Automation is turned off."
        val ok = performGlobalAction(GLOBAL_ACTION_BACK)
        return ok to if (ok) "Navigated Back." else "Could not perform Back action."
    }

    fun performHomeAction(masterEnabled: Boolean): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation is turned off."
        val ok = performGlobalAction(GLOBAL_ACTION_HOME)
        return ok to if (ok) "Returned to Home screen." else "Could not go to Home screen."
    }

    fun takeScreenshotAction(masterEnabled: Boolean): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation is turned off."
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            ok to if (ok) "Screenshot command sent." else "Screenshot could not be captured on this device."
        } else {
            false to "Direct Accessibility screenshots require Android 9+; on Android 8/OPPO A7 press Power + Volume Down."
        }
    }

    fun performScroll(masterEnabled: Boolean, forward: Boolean): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation is turned off."
        val root = rootInActiveWindow ?: return false to "No active screen found."
        val scrollable = findFirstScrollable(root)
        if (scrollable != null) {
            val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            if (scrollable.performAction(action)) {
                return true to if (forward) "Scrolled down." else "Scrolled up."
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
        return ok to if (ok) "Swiped." else "Swipe gesture failed."
    }

    fun clickNodeByText(masterEnabled: Boolean, targetText: String): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation is turned off."
        val clean = targetText.trim()
        if (clean.isEmpty()) return false to "Enter a button label."
        val root = rootInActiveWindow ?: return false to "No active screen found."
        val nodes = root.findAccessibilityNodeInfosByText(clean)
        for (node in nodes) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable && !current.isPassword) {
                    val ok = current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    if (ok) return true to "Clicked \"$clean\"."
                }
                current = current.parent
            }
        }
        return false to "No clickable button labeled \"$clean\" found on screen."
    }

    fun fillFocusedOrEditableField(masterEnabled: Boolean, textToFill: String): Pair<Boolean, String> {
        if (!masterEnabled) return false to "Phone Automation is turned off."
        val root = rootInActiveWindow ?: return false to "No active screen found."
        val target = findEditableNode(root)
            ?: return false to "No safe editable text field found on screen (password fields stay blocked)."
        if (target.isPassword) {
            return false to "Security rule: auto-filling password fields is not allowed."
        }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textToFill)
        }
        val ok = target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return ok to if (ok) "Filled \"$textToFill\" into the text field." else "Could not fill the text field."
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
