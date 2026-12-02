package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ToolRoute
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.CompanionRose
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaBorder
import com.example.ui.theme.NebulaSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class ToolCardSpec(
    val route: ToolRoute,
    val icon: ImageVector,
    val accent: Color,
    val detail: String
)

@Composable
fun ToolsHubScreen(
    onOpenTool: (ToolRoute) -> Unit
) {
    val tools = listOf(
        ToolCardSpec(ToolRoute.CAMERA_VISION, Icons.Filled.CameraAlt, CompanionRose, "CameraX live preview, OCR, number plates, RC/insurance & photo Q&A"),
        ToolCardSpec(ToolRoute.CODING_STUDIO, Icons.Filled.Code, LuminousCyan, "HTML, CSS, JS, Python, Java, Kotlin, Android & Termux code studio"),
        ToolCardSpec(ToolRoute.DOCUMENTS, Icons.Filled.Description, ElectricViolet, "Read PDF/TXT, create summaries, write resumes/letters & export PDF"),
        ToolCardSpec(ToolRoute.REMINDERS, Icons.Filled.Alarm, EmeraldOnline, "Set reminders, notes, to-dos, expenses, shopping lists & alarms"),
        ToolCardSpec(ToolRoute.APP_LAUNCHER, Icons.Filled.Apps, LuminousCyan, "Open YouTube, WhatsApp, Chrome, Maps, Settings & other apps fast"),
        ToolCardSpec(ToolRoute.PHONE_CONTROL, Icons.Filled.TouchApp, ElectricViolet, "Optional Accessibility service — read screen text clearly & safe controls"),
        ToolCardSpec(ToolRoute.YOUTUBE_MUSIC, Icons.Filled.MusicNote, CompanionRose, "Official YouTube search by singer, lyrics, movie, or 90s hits"),
        ToolCardSpec(ToolRoute.WEB_SEARCH, Icons.Filled.Search, LuminousCyan, "News, weather, prices, and official information with live source links"),
        ToolCardSpec(ToolRoute.COMMUNICATION, Icons.Filled.Call, EmeraldOnline, "Pick contacts, open dialer, draft SMS & WhatsApp messages with confirmation"),
        ToolCardSpec(ToolRoute.TERMUX_GUIDE, Icons.Filled.Terminal, ElectricViolet, "OPPO A7 analysis, project structure & step-by-step Termux APK build guide")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "YESMIN Tools Studio",
            subtitle = "All smart tools for camera, coding, documents & phone control"
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tools, key = { it.route.name }) { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NebulaSurface,
                    border = BorderStroke(1.dp, NebulaBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenTool(item.route) }
                        .testTag("tool_card_${item.route.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(item.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.route.title,
                                tint = item.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.route.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = item.route.hindiSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = item.accent
                            )
                            Text(
                                text = item.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open ${item.route.title}",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }
    }
}
