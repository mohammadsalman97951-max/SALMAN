package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.service.WebSearchResult
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiTaskState

@Composable
fun WebSearchScreen(
    searchResult: WebSearchResult?,
    searchState: AiTaskState,
    onRunSearch: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var query by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "Smart Web Search",
            subtitle = "समाचार, मौसम, सरकारी वेबसाइट और ताज़ा जानकारी लिंक सहित",
            showBack = true,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NebulaCard {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("उदा: Lucknow weather today, e-District UP portal...", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_search_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onRunSearch(query) },
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_search_button")
                    ) {
                        Icon(Icons.Filled.Search, null, tint = ObsidianBlack)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("वेब पर खोजें", color = ObsidianBlack)
                    }
                }
            }

            if (searchState is AiTaskState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(color = LuminousCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("ऑनलाइन खोज और सारांश तैयार हो रहा है...", color = TextSecondary)
                    }
                }
            } else if (searchState is AiTaskState.Error) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CoralError.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CoralError)
                    ) {
                        Text(searchState.message, color = TextPrimary, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            if (searchResult != null) {
                item {
                    NebulaCard(borderColor = ElectricViolet) {
                        Text("Yesmin Search Summary:", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(searchResult.summary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }

                if (searchResult.sources.isNotEmpty()) {
                    item {
                        Text("स्रोत और वेबसाइट लिंक (Sources):", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    items(searchResult.sources) { src ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NebulaElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(src.url) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(src.title, style = MaterialTheme.typography.labelLarge, color = LuminousCyan)
                                    Text(src.url, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    if (src.snippet.isNotBlank()) {
                                        Text(src.snippet, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                }
                                Icon(Icons.Filled.OpenInNew, "Open link", tint = LuminousCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}
