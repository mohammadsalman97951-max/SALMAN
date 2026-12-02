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
            subtitle = "Complete architecture overview & mobile build instructions",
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
                    Text("STEP 1: OPPO A7 Hardware Profile", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• OPPO A7 runs on Snapdragon 450, 3GB/4GB RAM, and ColorOS (Android 8.1).\n" +
                            "• YESMIN AI is optimized to stay lightweight: single Activity, local Room database, low-RAM CameraX RGB_565 sampling, and a fast Canvas pulse orb instead of heavy animations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }

            item {
                NebulaCard {
                    Text("STEP 2: Build APK with Termux Commands", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "1. Update packages and install required tools:\n" +
                            "pkg update && pkg upgrade -y\n" +
                            "pkg install openjdk-17 git wget unzip -y\n\n" +
                            "2. Set up Android SDK Command-Line Tools:\n" +
                            "mkdir -p ~/android-sdk/cmdline-tools\n" +
                            "sdkmanager \"platform-tools\" \"platforms;android-35\" \"build-tools;35.0.0\"\n" +
                            "export ANDROID_HOME=~/android-sdk\n\n" +
                            "3. Enter the project folder and build the Debug APK:\n" +
                            "cd ~/YesminAI\n" +
                            "gradle assembleDebug --no-daemon\n\n" +
                            "4. Low-RAM memory tip for OPPO A7 (gradle.properties):\n" +
                            "org.gradle.jvmargs=-Xmx1536m\n\n" +
                            "5. Save and install the APK on your phone:\n" +
                            "cp app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/YesminAI.apk\n" +
                            "Then open Download/YesminAI.apk in File Manager and tap Install.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = LuminousCyan
                    )
                }
            }

            item {
                NebulaCard {
                    Text("Alternative Cloud Build (If Termux Runs Low on RAM)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Due to OPPO A7's limited RAM, large Gradle builds on-device can sometimes be slow. You can export this project as a ZIP or push to GitHub to download the APK/AAB directly from AI Studio or build it in ~3 minutes using GitHub Actions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
