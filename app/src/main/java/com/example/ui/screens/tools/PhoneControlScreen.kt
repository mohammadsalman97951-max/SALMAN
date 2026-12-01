package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsAccessibility
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.PendingConfirmation
import com.example.service.YesminAccessibilityService
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PhoneControlScreen(
    masterAutomationEnabled: Boolean,
    isAccessibilityConnected: Boolean,
    screenReadoutResult: String,
    onToggleMasterAutomation: (Boolean) -> Unit,
    onExplainScreenInHindi: () -> Unit,
    onRunAction: (String, (YesminAccessibilityService, Boolean) -> Pair<Boolean, String>) -> Unit,
    onRequestConfirmation: (PendingConfirmation) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var buttonTextToClick by rememberSaveable { mutableStateOf("") }
    var textToFill by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "Phone Control (Accessibility)",
            subtitle = "वैकल्पिक व पारदर्शी स्क्रीन सहायता — केवल आपकी अनुमति से",
            showBack = true,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NebulaCard(borderColor = if (isAccessibilityConnected && masterAutomationEnabled) EmeraldOnline else AmberWarning) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Master Phone Automation", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Accessibility Service: ${if (isAccessibilityConnected) "Connected (चालू)" else "Not enabled (बंद)"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isAccessibilityConnected) EmeraldOnline else AmberWarning
                            )
                        }
                        Switch(
                            checked = masterAutomationEnabled,
                            onCheckedChange = onToggleMasterAutomation,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBlack,
                                checkedTrackColor = LuminousCyan,
                                uncheckedTrackColor = NebulaElevated
                            ),
                            modifier = Modifier.testTag("master_automation_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { YesminAccessibilityService.openAccessibilitySettings(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.SettingsAccessibility, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Android Accessibility Settings खोलें")
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f))
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, null, tint = AmberWarning)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "सुरक्षा सीमाएं: Yesmin कभी Phone Lock, OTP, PIN, पासवर्ड, CAPTCHA, बैंकिंग सुरक्षा या सरकारी ऑथेंटिकेशन बायपास नहीं करती।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }

            item {
                NebulaCard {
                    Text("सुरक्षित स्क्रीन क्रियाएं (Supported Actions)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onExplainScreenInHindi,
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Visibility, null, tint = ObsidianBlack)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("स्क्रीन पर लिखा टेक्स्ट हिंदी में समझाएं", color = ObsidianBlack)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onRunAction("Back") { s, m -> s.performBackAction(m) } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = LuminousCyan)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Back", color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = { onRunAction("Home") { s, m -> s.performHomeAction(m) } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Home, null, tint = ElectricViolet)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Home", color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = { onRunAction("Screenshot") { s, m -> s.takeScreenshotAction(m) } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Screenshot, null, tint = LuminousCyan)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Snap", color = TextPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onRunAction("Scroll Down") { s, m -> s.performScroll(m, true) } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ArrowDownward, null, tint = LuminousCyan)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Scroll Down", color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = { onRunAction("Scroll Up") { s, m -> s.performScroll(m, false) } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ArrowUpward, null, tint = ElectricViolet)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Scroll Up", color = TextPrimary)
                        }
                    }
                }
            }

            item {
                NebulaCard {
                    Text("बटन क्लिक या फॉर्म भरें (पुष्टि के साथ)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = buttonTextToClick,
                            onValueChange = { buttonTextToClick = it },
                            placeholder = { Text("बटन का नाम लिखें...", color = TextMuted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (buttonTextToClick.isNotBlank()) {
                                    val target = buttonTextToClick
                                    onRequestConfirmation(
                                        PendingConfirmation.AutomationAction(
                                            title = "बटन क्लिक की पुष्टि",
                                            description = "क्या आप वर्तमान स्क्रीन पर \"$target\" बटन पर क्लिक करवाना चाहते हैं?",
                                            onConfirm = {
                                                onRunAction("Click $target") { s, m -> s.clickNodeByText(m, target) }
                                            }
                                        )
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                        ) {
                            Text("Click")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = textToFill,
                            onValueChange = { textToFill = it },
                            placeholder = { Text("फॉर्म में भरने के लिए टेक्स्ट...", color = TextMuted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (textToFill.isNotBlank()) {
                                    val payload = textToFill
                                    onRequestConfirmation(
                                        PendingConfirmation.AutomationAction(
                                            title = "टेक्स्ट भरने की पुष्टि",
                                            description = "क्या आप सक्रिय गैर-पासवर्ड फ़ील्ड में \"$payload\" भरवाना चाहते हैं?",
                                            onConfirm = {
                                                onRunAction("Fill Text") { s, m -> s.fillFocusedOrEditableField(m, payload) }
                                            }
                                        )
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan)
                        ) {
                            Text("Fill", color = ObsidianBlack)
                        }
                    }
                }
            }

            if (screenReadoutResult.isNotBlank()) {
                item {
                    NebulaCard(borderColor = LuminousCyan) {
                        Text("परिणाम:", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(screenReadoutResult, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }
        }
    }
}
