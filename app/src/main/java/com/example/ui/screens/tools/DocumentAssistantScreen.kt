package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.service.LoadedDocumentInfo
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiTaskState

@Composable
fun DocumentAssistantScreen(
    loadedDocument: LoadedDocumentInfo?,
    documentOutput: String,
    documentState: AiTaskState,
    onPickDocumentUri: (android.net.Uri) -> Unit,
    onSummarizeDocument: (String) -> Unit,
    onGenerateDraft: (String, String) -> Unit,
    onExportTxtUri: (android.net.Uri, String) -> Unit,
    onExportPdfUri: (android.net.Uri, String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedDocType by rememberSaveable { mutableStateOf("Application / Letter") }
    var draftPrompt by rememberSaveable { mutableStateOf("") }
    var editableResult by rememberSaveable(documentOutput) { mutableStateOf(documentOutput) }

    val docTypes = listOf("Application / Letter", "Resume / Bio-Data", "Work Report", "Table / List", "Official Email")

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onPickDocumentUri(it) }
    }

    val saveTxtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        uri?.let { onExportTxtUri(it, editableResult) }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { onExportPdfUri(it, selectedDocType, editableResult) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "Documents & File Assistant",
            subtitle = "Read PDF/TXT files, summarize, draft resumes/letters & export PDF",
            showBack = true,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Read & Summarize Existing PDF / TXT
            item {
                NebulaCard {
                    Text("1. Open & Understand PDF or Text File (SAF)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pick a file safely using Android's Storage Access Framework without extra broad storage permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { openDocLauncher.launch(arrayOf("application/pdf", "text/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_document_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, null, tint = ObsidianBlack)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose PDF / TXT File", color = ObsidianBlack)
                    }

                    if (loadedDocument != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Selected file: ${loadedDocument.displayName}" +
                                if (loadedDocument.isPdf) " (${loadedDocument.pageCount} pages)" else "",
                            style = MaterialTheme.typography.labelLarge,
                            color = LuminousCyan
                        )
                        loadedDocument.pdfPagePreview?.let { bmp ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF first page preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onSummarizeDocument("") },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.SmartToy, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Summarize with Yesmin")
                        }
                    }
                }
            }

            // Create New Resume / Letter / Report / Table
            item {
                NebulaCard {
                    Text("2. Create a New Document, Letter, Resume, or Report", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(docTypes) { type ->
                            FilterChip(
                                selected = selectedDocType == type,
                                onClick = { selectedDocType = type },
                                label = { Text(type) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draftPrompt,
                        onValueChange = { draftPrompt = it },
                        placeholder = {
                            Text("e.g. Write a formal application to Lucknow Municipal Corporation for water supply...", color = TextMuted)
                        },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (draftPrompt.isNotBlank()) {
                                onGenerateDraft(selectedDocType, draftPrompt)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Description, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate $selectedDocType")
                    }
                }
            }

            if (documentState is AiTaskState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(color = LuminousCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Preparing document...", color = TextSecondary)
                    }
                }
            } else if (documentState is AiTaskState.Error) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CoralError.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CoralError)
                    ) {
                        Text(documentState.message, color = TextPrimary, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            if (editableResult.isNotBlank()) {
                item {
                    NebulaCard(borderColor = LuminousCyan) {
                        Text("Generated Document (Edit & Save):", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = editableResult,
                            onValueChange = { editableResult = it },
                            minLines = 7,
                            maxLines = 16,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { savePdfLauncher.launch("yesmin_document.pdf") },
                                colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save PDF", color = ObsidianBlack)
                            }
                            OutlinedButton(
                                onClick = { saveTxtLauncher.launch("yesmin_document.txt") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.SaveAlt, null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save TXT", color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
