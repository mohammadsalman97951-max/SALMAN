package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.service.LaunchableApp
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary

@Composable
fun AppLauncherScreen(
    apps: List<LaunchableApp>,
    onLaunchApp: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "App Launcher",
            subtitle = "Open essential phone apps instantly via safe Android Intents",
            showBack = true,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(apps, key = { it.displayName }) { app ->
                NebulaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "${app.hindiLabel} • ${if (app.isInstalled) "Installed" else "Not installed / System"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (app.isInstalled) EmeraldOnline else AmberWarning
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onLaunchApp(app.displayName) },
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                            modifier = Modifier.testTag("launch_app_${app.displayName.lowercase().replace(" ", "_")}")
                        ) {
                            Icon(Icons.Filled.OpenInNew, null, tint = ObsidianBlack)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open", color = ObsidianBlack)
                        }
                    }
                }
            }
        }
    }
}
