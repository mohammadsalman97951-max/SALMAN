package com.example.ui.screens.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiTaskState

@Composable
fun CodingStudioScreen(
    selectedLanguage: String,
    codingOutput: String,
    codingState: AiTaskState,
    onSelectLanguage: (String) -> Unit,
    onUpdateOutput: (String) -> Unit,
    onRunCodingTask: (String, String) -> Unit,
    onSaveCodeToUri: (android.net.Uri, String) -> Unit,
    onShareCode: (String) -> Intent,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var promptOrCode by rememberSaveable { mutableStateOf("") }

    val languages = listOf("Kotlin", "Android", "Python", "HTML", "CSS", "JavaScript", "Java", "Termux Script")

    val saveFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        uri?.let { onSaveCodeToUri(it, codingOutput.ifBlank { promptOrCode }) }
    }

    val readFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r ->
                    promptOrCode = r.readText().take(18_000)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "Coding Studio & Termux",
            subtitle = "कोड लिखें, हिंदी में समझें, डिबग करें और सेव/शेयर करें",
            showBack = true,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(languages) { lang ->
                        FilterChip(
                            selected = selectedLanguage == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                                selectedLabelColor = LuminousCyan
                            )
                        )
                    }
                }
            }

            item {
                NebulaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("प्रॉम्प्ट या अपना कोड पेस्ट करें:", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        OutlinedButton(onClick = { readFileLauncher.launch(arrayOf("text/*", "*/*")) }) {
                            Text("फाइल खोलें", color = LuminousCyan)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = promptOrCode,
                        onValueChange = { promptOrCode = it },
                        placeholder = {
                            Text(
                                "उदा: Termux mein Python Flask server banane ka script likho...",
                                color = TextMuted
                            )
                        },
                        minLines = 4,
                        maxLines = 8,
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 13.sp, color = TextPrimary),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuminousCyan,
                            unfocusedBorderColor = NebulaBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coding_prompt_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRunCodingTask("GENERATE", promptOrCode) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Code, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate")
                        }
                        Button(
                            onClick = { onRunCodingTask("EXPLAIN", promptOrCode) },
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("हिंदी में समझें", color = ObsidianBlack)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onRunCodingTask("DEBUG", promptOrCode) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.BugReport, null, tint = LuminousCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Debug / Fix", color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = { onRunCodingTask("TERMUX", promptOrCode) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Terminal, null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Termux Help", color = TextPrimary)
                        }
                    }
                }
            }

            if (codingState is AiTaskState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(color = LuminousCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("कोड तैयार किया जा रहा है...", color = TextSecondary)
                    }
                }
            } else if (codingState is AiTaskState.Error) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CoralError.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CoralError)
                    ) {
                        Text(codingState.message, color = TextPrimary, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            if (codingOutput.isNotBlank()) {
                item {
                    NebulaCard(borderColor = LuminousCyan) {
                        Text("Code Output & Editor", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = codingOutput,
                            onValueChange = onUpdateOutput,
                            minLines = 8,
                            maxLines = 18,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.5.sp,
                                color = LuminousCyan
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Yesmin Code", codingOutput))
                                    onShowMessage("कोड क्लिपबोर्ड पर कॉपी हो गया।")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.ContentCopy, null, tint = LuminousCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy", color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = { saveFileLauncher.launch("yesmin_code.txt") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Save, null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save", color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent.createChooser(onShareCode(codingOutput), "Share Code")
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, null, tint = LuminousCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Share", color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
