package com.example.ui.screens.tools

import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Sms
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.PendingConfirmation
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CommunicationScreen(
    onRequestConfirmation: (PendingConfirmation) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var contactName by rememberSaveable { mutableStateOf("") }
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var messageBody by rememberSaveable { mutableStateOf("") }

    // Zero-permission native contact picker
    val contactPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickContact()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.query(
                    it,
                    arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getString(0)
                        contactName = cursor.getString(1) ?: ""
                        context.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                            arrayOf(id),
                            null
                        )?.use { phoneCursor ->
                            if (phoneCursor.moveToFirst()) {
                                phoneNumber = phoneCursor.getString(0) ?: ""
                            }
                        }
                    }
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
            title = "Calls, SMS & WhatsApp",
            subtitle = "कन्फर्मेशन के बाद ही डायलर या ड्राफ़्ट खुलेगा",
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
                    Text(
                        text = "Yesmin कभी भी बिना आपकी अनुमति के कॉल या मैसेज नहीं भेजती। ड्राफ़्ट तैयार होने के बाद Send/Call बटन आप स्वयं दबाएंगे।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { contactPickerLauncher.launch(null) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Contacts, null, tint = LuminousCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("फोन से Contact चुनें", color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("नाम (Name)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text("फोन नंबर (Phone Number)") },
                        placeholder = { Text("+9198...", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("comm_phone_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = messageBody,
                        onValueChange = { messageBody = it },
                        label = { Text("संदेश ड्राफ़्ट (Message)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (phoneNumber.isNotBlank()) {
                                onRequestConfirmation(
                                    PendingConfirmation.OpenDialer(
                                        displayName = contactName.ifBlank { "Number" },
                                        phoneNumber = phoneNumber
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Call, null, tint = ObsidianBlack)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Phone Dialer खोलें", color = ObsidianBlack)
                    }

                    Button(
                        onClick = {
                            if (phoneNumber.isNotBlank()) {
                                onRequestConfirmation(
                                    PendingConfirmation.DraftSms(
                                        displayName = contactName.ifBlank { phoneNumber },
                                        phoneNumber = phoneNumber,
                                        body = messageBody
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Sms, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SMS ड्राफ़्ट तैयार करें")
                    }

                    Button(
                        onClick = {
                            if (messageBody.isNotBlank() || phoneNumber.isNotBlank()) {
                                onRequestConfirmation(
                                    PendingConfirmation.DraftWhatsApp(
                                        phoneNumber = phoneNumber.ifBlank { null },
                                        message = messageBody.ifBlank { "Namaste!" }
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Message, null, tint = ObsidianBlack)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("WhatsApp ड्राफ़्ट खोलें", color = ObsidianBlack)
                    }
                }
            }
        }
    }
}
