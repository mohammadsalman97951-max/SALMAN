package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings

data class LaunchableApp(
    val displayName: String,
    val hindiLabel: String,
    val packageNames: List<String>,
    val isInstalled: Boolean
)

class AppLauncherService(private val context: Context) {

    private val knownApps = listOf(
        Triple("YouTube", "Video & Music", listOf("com.google.android.youtube")),
        Triple("WhatsApp", "Messaging & Calls", listOf("com.whatsapp", "com.whatsapp.w4b")),
        Triple("Facebook", "Social Network", listOf("com.facebook.katana", "com.facebook.lite")),
        Triple("Instagram", "Photos & Reels", listOf("com.instagram.android")),
        Triple("Chrome", "Web Browser", listOf("com.android.chrome")),
        Triple("Google Maps", "Navigation & Maps", listOf("com.google.android.apps.maps")),
        Triple("Camera", "Photo & Video", emptyList()),
        Triple("Gallery", "Photos & Albums", emptyList()),
        Triple("Settings", "Phone Settings", emptyList()),
        Triple("Wi-Fi Settings", "Network & Wi-Fi", emptyList()),
        Triple("Phone", "Dialer & Calls", emptyList()),
        Triple("Messages", "SMS & Texts", emptyList())
    )

    fun getAppInventory(): List<LaunchableApp> {
        val pm = context.packageManager
        return knownApps.map { (name, hindi, pkgs) ->
            val installed = if (pkgs.isEmpty()) {
                true
            } else {
                pkgs.any { pkg -> isPackageInstalled(pm, pkg) }
            }
            LaunchableApp(
                displayName = name,
                hindiLabel = hindi,
                packageNames = pkgs,
                isInstalled = installed
            )
        }
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            pm.getPackageInfo(packageName, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppByName(name: String): Pair<Boolean, String> {
        val key = name.lowercase().trim()
        return when {
            key.contains("wi-fi") || key.contains("wifi") ->
                launchSafeIntent(Intent(Settings.ACTION_WIFI_SETTINGS), "Wi-Fi Settings")

            key.contains("setting") ->
                launchSafeIntent(Intent(Settings.ACTION_SETTINGS), "Settings")

            key.contains("camera") ->
                launchSafeIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Camera")

            key.contains("gallery") || key.contains("photo") ->
                launchSafeIntent(
                    Intent(Intent.ACTION_VIEW).apply { type = "image/*" },
                    "Gallery"
                )

            key.contains("phone") || key.contains("dial") ->
                launchSafeIntent(Intent(Intent.ACTION_DIAL), "Phone Dialer")

            key.contains("message") || key.contains("sms") ->
                launchSafeIntent(
                    Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                    "Messages"
                )

            key.contains("chrome") || key.contains("google") -> {
                val chromeResult = launchPackageList(listOf("com.android.chrome"), "Chrome")
                if (chromeResult.first) chromeResult
                else openWebUrl("https://www.google.com")
            }

            key.contains("youtube") ->
                launchPackageList(listOf("com.google.android.youtube"), "YouTube")

            key.contains("whatsapp") ->
                launchPackageList(listOf("com.whatsapp", "com.whatsapp.w4b"), "WhatsApp")

            key.contains("facebook") ->
                launchPackageList(listOf("com.facebook.katana", "com.facebook.lite"), "Facebook")

            key.contains("instagram") ->
                launchPackageList(listOf("com.instagram.android"), "Instagram")

            key.contains("map") ->
                launchPackageList(listOf("com.google.android.apps.maps"), "Google Maps")

            else -> false to "No matching app found for $name."
        }
    }

    private fun launchPackageList(packages: List<String>, label: String): Pair<Boolean, String> {
        val pm = context.packageManager
        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                return try {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    true to "Opened $label."
                } catch (e: Exception) {
                    false to "Failed to open $label: ${e.localizedMessage}"
                }
            }
        }
        return false to "$label is not installed on this device."
    }

    private fun launchSafeIntent(intent: Intent, label: String): Pair<Boolean, String> {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true to "Opened $label."
        } catch (_: Exception) {
            false to "Could not open $label on this device."
        }
    }

    fun openYouTubeSearch(query: String): Pair<Boolean, String> {
        val encoded = Uri.encode(query.trim())
        val searchUri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        return try {
            val appIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (appIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(appIntent)
                true to "Opened YouTube search results for \"$query\"."
            } else {
                openWebUrl(searchUri.toString())
            }
        } catch (_: Exception) {
            openWebUrl(searchUri.toString())
        }
    }

    fun openWebUrl(url: String): Pair<Boolean, String> {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true to "Opened link in browser."
        } catch (_: Exception) {
            false to "Could not open this link."
        }
    }

    fun prepareDialer(phoneNumber: String): Pair<Boolean, String> {
        val clean = phoneNumber.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
        return launchSafeIntent(intent, "Phone Dialer ($clean)")
    }

    fun prepareSmsDraft(phoneNumber: String, message: String): Pair<Boolean, String> {
        val clean = phoneNumber.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
            putExtra("sms_body", message)
        }
        return launchSafeIntent(intent, "SMS Draft (ready in Messages)")
    }

    fun prepareWhatsAppDraft(phoneNumber: String?, message: String): Pair<Boolean, String> {
        return try {
            val cleanPhone = phoneNumber?.filter { it.isDigit() }.orEmpty()
            val url = if (cleanPhone.isNotEmpty()) {
                "https://wa.me/$cleanPhone?text=${Uri.encode(message)}"
            } else {
                null
            }
            if (url != null) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true to "Opened WhatsApp message draft (tap Send to send)."
            } else {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true to "WhatsApp message draft is ready."
            }
        } catch (_: Exception) {
            false to "WhatsApp is unavailable or message could not be drafted."
        }
    }
}
