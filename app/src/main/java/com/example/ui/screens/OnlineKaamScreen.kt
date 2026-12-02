package com.example.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.service.OfficialPortalItem
import com.example.service.OnlineCategory
import com.example.service.OnlineServicesModule
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaBorder
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OnlineKaamScreen(
    onOpenUrl: (String) -> Unit,
    onAskYesminAboutPortal: (String, String) -> Unit,
    onExplainBankSms: (String) -> Unit
) {
    var selectedCategory by rememberSaveable { mutableStateOf(OnlineCategory.UP_LUCKNOW) }
    var bankSmsInput by rememberSaveable { mutableStateOf("") }

    val filteredPortals = OnlineServicesModule.portals.filter { it.category == selectedCategory }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "Online Services — India & UP",
            subtitle = "Official government portals, vehicles, documents & banking help"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(OnlineCategory.entries) { category ->
                val selected = category == selectedCategory
                FilterChip(
                    selected = selected,
                    onClick = { selectedCategory = category },
                    label = { Text(category.title) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                        selectedLabelColor = LuminousCyan
                    ),
                    modifier = Modifier.testTag("online_cat_${category.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Security & OTP Banner
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Security notice",
                            tint = AmberWarning
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Security Rule: Always enter OTP, password, ATM PIN, CVV, UPI PIN, and fee payments yourself on official websites. Yesmin never asks for your OTP or PIN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Banking SMS Safe Explainer when BANKING_HELP selected
            if (selectedCategory == OnlineCategory.BANKING_HELP) {
                item {
                    NebulaCard(borderColor = LuminousCyan) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AccountBalance, null, tint = LuminousCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Understand Bank SMS / Passbook Entry",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Paste a debit/credit SMS or ask an IFSC question (remove OTP or full card numbers):",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = bankSmsInput,
                            onValueChange = { bankSmsInput = it },
                            placeholder = { Text("e.g., A/c XX1234 debited by Rs. 500 via IMPS...", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LuminousCyan,
                                unfocusedBorderColor = NebulaBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (bankSmsInput.isNotBlank()) {
                                    onExplainBankSms(bankSmsInput)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.SmartToy, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Explain Simply with Yesmin")
                        }
                    }
                }
            }

            items(filteredPortals, key = { it.id }) { portal ->
                PortalCard(
                    portal = portal,
                    onOpenUrl = { onOpenUrl(portal.officialUrl) },
                    onAskYesmin = { onAskYesminAboutPortal(portal.hindiTitle, portal.officialUrl) }
                )
            }
        }
    }
}

@Composable
private fun PortalCard(
    portal: OfficialPortalItem,
    onOpenUrl: () -> Unit,
    onAskYesmin: () -> Unit
) {
    NebulaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = when (portal.category) {
                    OnlineCategory.VEHICLE_SERVICES -> Icons.Filled.DirectionsCar
                    OnlineCategory.BANKING_HELP -> Icons.Filled.AccountBalance
                    else -> Icons.Filled.Gavel
                },
                contentDescription = null,
                tint = LuminousCyan,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = portal.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = portal.hindiTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = LuminousCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = NebulaElevated,
            border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.VerifiedUser, null, tint = EmeraldOnline, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Official: ${portal.domainBadge}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldOnline
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = portal.summaryHindi,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onOpenUrl,
                colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_portal_${portal.id}")
            ) {
                Icon(Icons.Filled.OpenInNew, null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Portal", color = ObsidianBlack)
            }
            OutlinedButton(
                onClick = onAskYesmin,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.SmartToy, null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ask Guide", color = TextPrimary)
            }
        }
    }
}
