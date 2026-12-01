package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TermuxGuideScreen(onBack: () -> Unit) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "OPPO A7 & Termux APK Guide",
            subtitle = "आसान हिंदी में पूरा आर्किटेक्चर और मोबाइल बिल्ड निर्देश",
            showBack = true,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NebulaCard(borderColor = LuminousCyan) {
                    Text("STEP 1: OPPO A7 हार्डवेयर विश्लेषण", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• OPPO A7 में Snapdragon 450, 3GB/4GB RAM और ColorOS (Android 8.1) होता है।\n" +
                            "• इसी वजह से YESMIN AI को हल्का रखा गया है: सिंगल Activity, Room लोकल डेटाबेस, CameraX RGB_565 कम RAM इमेज सैंपलिंग, और भारी एनीमेशन की जगह हल्का Canvas पल्स ऑर्ब।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }

            item {
                NebulaCard {
                    Text("STEP 2: Termux से APK बनाने के कमांड्स (सरल हिंदी में)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "1. पैकेज अपडेट और ज़रूरी टूल इंस्टॉल करें:\n" +
                            "pkg update && pkg upgrade -y\n" +
                            "pkg install openjdk-17 git wget unzip -y\n\n" +
                            "2. Android SDK Command-Line Tools सेट करें:\n" +
                            "mkdir -p ~/android-sdk/cmdline-tools\n" +
                            "sdkmanager \"platform-tools\" \"platforms;android-35\" \"build-tools;35.0.0\"\n" +
                            "export ANDROID_HOME=~/android-sdk\n\n" +
                            "3. प्रोजेक्ट फोल्डर में जाकर Debug APK बनाएं:\n" +
                            "cd ~/YesminAI\n" +
                            "gradle assembleDebug --no-daemon\n\n" +
                            "4. कम RAM वाले OPPO A7 के लिए मेमोरी टिप (gradle.properties):\n" +
                            "org.gradle.jvmargs=-Xmx1536m\n\n" +
                            "5. APK फ़ोन में सेव/इंस्टॉल करें:\n" +
                            "cp app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/YesminAI.apk\n" +
                            "फिर File Manager से Download/YesminAI.apk खोलकर Install दबाएं।",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = LuminousCyan
                    )
                }
            }

            item {
                NebulaCard {
                    Text("वैकल्पिक आसान तरीका (यदि Termux में RAM कम पड़े)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "OPPO A7 की सीमित RAM के कारण बड़ा Gradle बिल्ड कभी-कभी धीमा हो सकता है। आप इस प्रोजेक्ट को ZIP एक्सपोर्ट या GitHub पर पुश करके AI Studio से सीधे APK/AAB डाउनलोड कर सकते हैं या GitHub Actions (मुफ़्त क्लाउड बिल्डर) से 3 मिनट में APK बना सकते हैं।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
