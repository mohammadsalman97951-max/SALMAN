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
        Triple("YouTube", "यूट्यूब", listOf("com.google.android.youtube")),
        Triple("WhatsApp", "व्हाट्सएप", listOf("com.whatsapp", "com.whatsapp.w4b")),
        Triple("Facebook", "फेसबुक", listOf("com.facebook.katana", "com.facebook.lite")),
        Triple("Instagram", "इंस्टाग्राम", listOf("com.instagram.android")),
        Triple("Chrome", "क्रोम ब्राउज़र", listOf("com.android.chrome")),
        Triple("Google Maps", "गूगल मैप्स", listOf("com.google.android.apps.maps")),
        Triple("Camera", "कैमरा", emptyList()),
        Triple("Gallery", "गैलरी", emptyList()),
        Triple("Settings", "फोन सेटिंग्स", emptyList()),
        Triple("Wi-Fi Settings", "वाई-फाई सेटिंग्स", emptyList()),
        Triple("Phone", "डायलर / कॉल", emptyList()),
        Triple("Messages", "मैसेज / SMS", emptyList())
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

            else -> false to "$name के लिए कोई ऐप नहीं मिला।"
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
                    true to "$label खोल दिया गया है।"
                } catch (e: Exception) {
                    false to "$label खोलने में समस्या आई: ${e.localizedMessage}"
                }
            }
        }
        return false to "$label आपके फोन में इंस्टॉल नहीं मिला।"
    }

    private fun launchSafeIntent(intent: Intent, label: String): Pair<Boolean, String> {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true to "$label खोल दिया गया है।"
        } catch (_: Exception) {
            false to "$label इस डिवाइस पर नहीं खोला जा सका।"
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
                true to "YouTube पर \"$query\" के परिणाम खोले गए हैं।"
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
            true to "ब्राउज़र में लिंक खोला गया है।"
        } catch (_: Exception) {
            false to "यह लिंक नहीं खोला जा सका।"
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
        return launchSafeIntent(intent, "SMS ड्राफ़्ट (Messages ऐप में तैयार)")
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
                true to "WhatsApp में संदेश ड्राफ़्ट खोल दिया गया है (भेजने के लिए Send दबाएं)।"
            } else {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true to "WhatsApp में संदेश ड्राफ़्ट तैयार है।"
            }
        } catch (_: Exception) {
            false to "WhatsApp उपलब्ध नहीं है या संदेश तैयार नहीं हो सका।"
        }
    }
}
