package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppTab
import com.example.model.PendingConfirmation
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaBorder
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.NebulaSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun YesminAnimatedOrb(
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    size: Dp = 144.dp,
    onClick: () -> Unit
) {
    // Lightweight single-value infinite transition suited for OPPO A7 low RAM
    val transition = rememberInfiniteTransition(label = "orb_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = if (isListening || isSpeaking || isThinking) 1.08f else 0.97f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isSpeaking) 750 else 1800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val ringColor = when {
        isListening -> LuminousCyan
        isSpeaking -> ElectricViolet
        isThinking -> AmberWarning
        else -> ElectricViolet
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size + 28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("yesmin_orb_button")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = (this.size.minDimension / 2f) * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.34f),
                        LuminousCyan.copy(alpha = 0.14f),
                        Color.Transparent
                    )
                ),
                radius = radius
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.65f),
                radius = radius * 0.84f,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }

        Image(
            painter = painterResource(id = R.drawable.img_yesmin_orb),
            contentDescription = "YESMIN AI Interactive Voice Orb",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(ElectricViolet, LuminousCyan)),
                    shape = CircleShape
                )
        )
    }
}

@Composable
fun NebulaCard(
    modifier: Modifier = Modifier,
    borderColor: Color = NebulaBorder,
    containerColor: Color = NebulaSurface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Card(
        modifier = cardModifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun YesminStatusPill(
    isOnline: Boolean,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    val dotColor = if (isOnline) EmeraldOnline else CoralError
    val text = label ?: if (isOnline) "Online • Gemini Active" else "Offline • Network Off"
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = NebulaElevated,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun YesminHeaderBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
    trailingContent: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("header_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Go back",
                    tint = LuminousCyan
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
fun YesminBottomNav(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    NavigationBar(
        containerColor = NebulaSurface,
        contentColor = TextPrimary,
        tonalElevation = 4.dp,
        modifier = Modifier
            .border(
                width = 1.dp,
                color = NebulaBorder.copy(alpha = 0.55f),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            )
            .navigationBarsPadding()
    ) {
        AppTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = when (tab) {
                AppTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                AppTab.CHAT -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
                AppTab.TOOLS -> if (selected) Icons.Filled.Build else Icons.Outlined.Build
                AppTab.ONLINE_KAAM -> if (selected) Icons.Filled.Public else Icons.Outlined.Public
                AppTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.title
                    )
                },
                label = {
                    Text(
                        text = tab.hindiLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = LuminousCyan,
                    selectedTextColor = LuminousCyan,
                    indicatorColor = ElectricViolet.copy(alpha = 0.25f),
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                )
            )
        }
    }
}

@Composable
fun PendingConfirmationModal(
    confirmation: PendingConfirmation?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (confirmation == null) return

    val (title, body, confirmLabel) = when (confirmation) {
        is PendingConfirmation.OpenDialer -> Triple(
            "कॉल की पुष्टि करें",
            "क्या आप ${confirmation.displayName} (${confirmation.phoneNumber}) के लिए फोन डायलर खोलना चाहते हैं? कॉल केवल आपके टैप करने पर ही लगेगा।",
            "Dialer खोलें"
        )
        is PendingConfirmation.DraftSms -> Triple(
            "SMS ड्राफ़्ट की पुष्टि",
            "${confirmation.displayName} (${confirmation.phoneNumber}) को यह SMS Messages ऐप में तैयार किया जाएगा:\n\n\"${confirmation.body}\"\n\nYesmin अपने आप SMS नहीं भेजती।",
            "SMS तैयार करें"
        )
        is PendingConfirmation.DraftWhatsApp -> Triple(
            "WhatsApp ड्राफ़्ट की पुष्टि",
            "यह संदेश WhatsApp में तैयार किया जाएगा (Send बटन आप स्वयं दबाएंगे):\n\n\"${confirmation.message}\"",
            "WhatsApp खोलें"
        )
        is PendingConfirmation.AutomationAction -> Triple(
            confirmation.title,
            confirmation.description,
            "अनुमति दें"
        )
        is PendingConfirmation.SensitiveCodeWarning -> Triple(
            "संवेदनशील कमांड चेतावनी",
            "आपके कमांड में सिस्टम या फाइल बदलने वाले शब्द हैं:\n\"${confirmation.commandPreview}\"\n\nक्या आप Yesmin से इसकी सुरक्षित व्याख्या और कोड चाहते हैं?",
            "हाँ, समझाएं"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NebulaElevated,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Safety confirmation",
                tint = LuminousCyan
            )
        },
        title = {
            Text(text = title, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Text(text = body, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier.testTag("confirm_action_button")
            ) {
                Text(confirmLabel, color = TextPrimary)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_action_button")
            ) {
                Text("रद्द करें", color = TextSecondary)
            }
        }
    )
}
