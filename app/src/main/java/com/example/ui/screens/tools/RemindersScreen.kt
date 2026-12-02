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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AssistantItemCategory
import com.example.data.AssistantItemEntity
import com.example.data.ReminderService
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RemindersScreen(
    reminderService: ReminderService,
    items: List<AssistantItemEntity>,
    onAddItem: (AssistantItemCategory, String, String, String, String) -> Unit,
    onToggleDone: (AssistantItemEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var selectedCategory by rememberSaveable { mutableStateOf(AssistantItemCategory.REMINDER) }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var extraInput by rememberSaveable { mutableStateOf("") }
    var alarmHour by rememberSaveable { mutableStateOf("8") }
    var alarmMin by rememberSaveable { mutableStateOf("0") }

    val filtered = items.filter { it.category == selectedCategory.name }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "Daily Personal Assistant",
            subtitle = "Reminders, notes, to-dos, expenses, shopping & alarms",
            showBack = true,
            onBack = onBack
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AssistantItemCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.hindiTitle) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NebulaCard {
                    Text("Add ${selectedCategory.hindiTitle}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        placeholder = { Text("Enter title / description...", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assistant_title_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = extraInput,
                        onValueChange = { extraInput = it },
                        placeholder = {
                            Text(
                                if (selectedCategory == AssistantItemCategory.EXPENSE) "Amount (e.g., ₹250)"
                                else "Time / extra note (optional)",
                                color = TextMuted
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (titleInput.isNotBlank()) {
                                val due = if (selectedCategory != AssistantItemCategory.EXPENSE) extraInput else ""
                                val amt = if (selectedCategory == AssistantItemCategory.EXPENSE) extraInput else ""
                                onAddItem(selectedCategory, titleInput, "", due, amt)
                                titleInput = ""
                                extraInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assistant_add_button")
                    ) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            }

            // Native Alarm & Calendar Integration Card
            item {
                NebulaCard(borderColor = LuminousCyan) {
                    Text("Phone Alarm & Calendar (Native Android)", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = alarmHour,
                            onValueChange = { alarmHour = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Hour (0-23)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = alarmMin,
                            onValueChange = { alarmMin = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Min (0-59)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val h = alarmHour.toIntOrNull() ?: 8
                                val m = alarmMin.toIntOrNull() ?: 0
                                val ok = reminderService.launchSetAlarmIntent(
                                    context,
                                    h,
                                    m,
                                    titleInput.ifBlank { "Yesmin AI Reminder" }
                                )
                                if (!ok) onShowMessage("Alarm app could not be opened.")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AlarmAdd, null, tint = ObsidianBlack)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Set Alarm", color = ObsidianBlack)
                        }
                        OutlinedButton(
                            onClick = {
                                val ok = reminderService.launchAddCalendarEventIntent(
                                    context,
                                    titleInput.ifBlank { "Yesmin AI Schedule" },
                                    extraInput
                                )
                                if (!ok) onShowMessage("Calendar app is unavailable.")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CalendarMonth, null, tint = ElectricViolet)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Calendar", color = TextPrimary)
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Text(
                        text = "No items in this section yet. Add a new item above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    NebulaCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = item.isDone,
                                onCheckedChange = { onToggleDone(item) },
                                colors = CheckboxDefaults.colors(checkedColor = LuminousCyan)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (item.isDone) TextMuted else TextPrimary
                                )
                                val sub = listOf(item.dueText, item.amountText).filter { it.isNotBlank() }.joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = LuminousCyan)
                                }
                            }
                            IconButton(onClick = { onDeleteItem(item.id) }) {
                                Icon(Icons.Filled.Delete, "Delete item", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
