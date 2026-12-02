package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.CompanionRose
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubeMusicScreen(
    onSearchYouTube: (String) -> Unit,
    onVoiceSongRequest: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var songQuery by rememberSaveable { mutableStateOf("") }

    val presets = listOf(
        "Kishore Kumar evergreen songs",
        "Arijit Singh romantic songs",
        "1990s Bollywood romantic hits",
        "Lata Mangeshkar classic songs",
        "Acoustic chill hits",
        "Aashiqui 2 full songs"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "YouTube & Music",
            subtitle = "Official YouTube search by singer, lyrics, or movie",
            showBack = true,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NebulaCard(borderColor = CompanionRose) {
                    Text("Search Song or Video", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Opens official search results directly in the YouTube app or website (never bypasses DRM or Premium).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = songQuery,
                        onValueChange = { songQuery = it },
                        placeholder = { Text("e.g. Kishore Kumar classic hits...", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("youtube_query_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (songQuery.isNotBlank()) onSearchYouTube(songQuery) },
                            colors = ButtonDefaults.buttonColors(containerColor = CompanionRose),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, tint = ObsidianBlack)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open on YouTube", color = ObsidianBlack)
                        }
                        OutlinedButton(
                            onClick = onVoiceSongRequest,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Mic, null, tint = LuminousCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Speak Song", color = TextPrimary)
                        }
                    }
                }
            }

            item {
                NebulaCard {
                    Text("Popular Music Collections", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    songQuery = preset
                                    onSearchYouTube(preset)
                                },
                                label = { Text(preset) },
                                leadingIcon = { Icon(Icons.Filled.MusicNote, null, tint = ElectricViolet) }
                            )
                        }
                    }
                }
            }
        }
    }
}
