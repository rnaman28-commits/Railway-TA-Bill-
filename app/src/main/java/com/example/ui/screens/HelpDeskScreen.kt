package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AiHelpUiState
import com.example.model.HELP_DESK_ADMIN_EMAIL
import com.example.model.HelpDeskConfig
import com.example.model.HelpDeskPrivateConfig
import com.example.model.HelpFeedbackCategory
import com.example.model.HelpFeedbackItem
import com.example.model.HelpFeedbackStatus
import com.example.ui.theme.BentoAmber
import com.example.ui.theme.BentoMint
import com.example.ui.theme.BentoSky
import com.example.ui.theme.railPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpRulesScreen(
    isAdminUser: Boolean,
    helpDeskConfig: HelpDeskConfig,
    helpDeskPrivateConfig: HelpDeskPrivateConfig,
    feedbackList: List<HelpFeedbackItem>,
    aiHelpState: AiHelpUiState,
    onSaveAdminConfig: (telegramUrl: String, telegramHandle: String, adminNotice: String) -> Unit,
    onSaveAdminPrivateMobile: (privateMobile: String) -> Unit,
    onSubmitFeedback: (category: String, message: String, onSuccess: () -> Unit) -> Unit,
    onUpdateFeedback: (feedbackId: String, status: HelpFeedbackStatus, adminReply: String) -> Unit,
    onDeleteFeedback: (feedbackId: String) -> Unit,
    onAskAi: (String) -> Unit,
    onSummarizeFeedbackWithAi: (List<HelpFeedbackItem>) -> Unit,
    onClearAi: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current

    // Admin Telegram Settings State
    var showAdminConfigEditor by remember { mutableStateOf(false) }
    var editTelegramUrl by remember(helpDeskConfig.telegramUrl) {
        mutableStateOf(helpDeskConfig.telegramUrl)
    }
    var editTelegramHandle by remember(helpDeskConfig.telegramHandle) {
        mutableStateOf(helpDeskConfig.telegramHandle)
    }
    var editAdminNotice by remember(helpDeskConfig.adminNotice) {
        mutableStateOf(helpDeskConfig.adminNotice)
    }

    // Admin-Only Private Mobile / WhatsApp Settings State
    var editPrivateMobile by remember(helpDeskPrivateConfig.privateMobile) {
        mutableStateOf(helpDeskPrivateConfig.privateMobile)
    }
    var revealPrivateMobile by remember { mutableStateOf(false) }
    val savedMobileDigits = remember(helpDeskPrivateConfig.privateMobile, isAdminUser) {
        if (isAdminUser) helpDeskPrivateConfig.privateMobile.filter { it.isDigit() } else ""
    }
    val maskedSavedMobile = remember(helpDeskPrivateConfig.privateMobile) {
        val raw = helpDeskPrivateConfig.privateMobile
        if (raw.length >= 4) "••••••${raw.takeLast(4)}" else ""
    }

    // AI Help Question State
    var aiQuestion by remember { mutableStateOf("") }

    // User Advice / Future Improvement Form State
    var selectedCategory by remember { mutableStateOf(HelpFeedbackCategory.FEATURE) }
    var adviceMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Official Telegram Help Desk (Admin-Only Link Control)
        val palette = MaterialTheme.railPalette
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = palette.brandPrimary)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SupportAgent,
                            contentDescription = "Telegram Help Desk",
                            tint = palette.brandAccent
                        )
                        Column {
                            Text(
                                text = "Telegram Help Desk",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.brandAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isAdminUser) {
                                    "Admin Active ($HELP_DESK_ADMIN_EMAIL)"
                                } else {
                                    "Admin: $HELP_DESK_ADMIN_EMAIL • Private Number Protected"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBFDBFE)
                            )
                        }
                    }

                    if (isAdminUser) {
                        OutlinedButton(
                            onClick = { showAdminConfigEditor = !showAdminConfigEditor },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.brandAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("admin_edit_telegram_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (showAdminConfigEditor) "Close" else "Admin Setup")
                        }
                    }
                }

                if (helpDeskConfig.adminNotice.isNotBlank()) {
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Campaign, contentDescription = null, tint = palette.brandAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = helpDeskConfig.adminNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }
                }

                val hasTelegramLink = helpDeskConfig.telegramUrl.isNotBlank()
                Button(
                    onClick = {
                        if (hasTelegramLink) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(helpDeskConfig.telegramUrl)))
                            }.onFailure {
                                onToast("Could not open Telegram app. Please install Telegram and try again.")
                            }
                        } else {
                            onToast("Telegram Group/Channel link is not published yet. Send advice below or email Admin.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0088CC),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("join_telegram_button")
                ) {
                    Text(
                        text = if (hasTelegramLink) {
                            val handle = helpDeskConfig.telegramHandle.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            "Join Telegram Help Desk$handle"
                        } else {
                            "Telegram Group / Channel Pending (Admin Setup)"
                        },
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                }

                OutlinedButton(
                    onClick = {
                        val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:$HELP_DESK_ADMIN_EMAIL")
                            putExtra(Intent.EXTRA_SUBJECT, "Railway TA Help Desk")
                        }
                        runCatching {
                            context.startActivity(mailIntent)
                        }.onFailure {
                            onToast("Admin Email: $HELP_DESK_ADMIN_EMAIL")
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("email_admin_button")
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.brandAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Email Admin ($HELP_DESK_ADMIN_EMAIL)", color = Color.White)
                }

                if (isAdminUser && showAdminConfigEditor) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Admin Only: Telegram Channel / Group Link",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Privacy Protected: Use a Telegram @username or Group/Channel Invite Link (https://t.me/+InviteCode) so your mobile number is never shared.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = editTelegramUrl,
                                onValueChange = { editTelegramUrl = it },
                                label = { Text("Telegram @username or Invite Link (https://t.me/...)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_telegram_url_input")
                            )
                            OutlinedTextField(
                                value = editTelegramHandle,
                                onValueChange = { editTelegramHandle = it },
                                label = { Text("Channel / Group Name (e.g. @RailwayTaHelp)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_telegram_handle_input")
                            )
                            OutlinedTextField(
                                value = editAdminNotice,
                                onValueChange = { editAdminNotice = it },
                                label = { Text("Help Desk Announcement / Notice") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_notice_input")
                            )
                            Button(
                                onClick = {
                                    onSaveAdminConfig(editTelegramUrl, editTelegramHandle, editAdminNotice)
                                    showAdminConfigEditor = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.brandPrimary, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_save_telegram_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Admin Help Desk Link")
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Admin Only Private Number",
                                    tint = palette.brandPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Admin Only: Private Mobile / WhatsApp Number",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = "Strict Zero-Trust Privacy: Only your verified Admin account ($HELP_DESK_ADMIN_EMAIL) can read or edit this number. Other app users never see it. User messages arrive live in your Admin Inbox below for 1-tap forwarding to your private WhatsApp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Surface(
                                color = if (maskedSavedMobile.isNotBlank()) BentoMint.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhoneAndroid,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (maskedSavedMobile.isNotBlank()) {
                                            "Saved Private Number (Admin Only): $maskedSavedMobile"
                                        } else {
                                            "No private WhatsApp/mobile number saved yet"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("admin_private_mobile_status")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = editPrivateMobile,
                                onValueChange = { editPrivateMobile = it },
                                label = { Text("Your Private Mobile / WhatsApp (e.g. 9876543210)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                visualTransformation = if (revealPrivateMobile) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { revealPrivateMobile = !revealPrivateMobile },
                                        modifier = Modifier.testTag("admin_toggle_private_mobile_visibility")
                                    ) {
                                        Icon(
                                            imageVector = if (revealPrivateMobile) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (revealPrivateMobile) "Hide mobile number" else "Show mobile number"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_private_mobile_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSaveAdminPrivateMobile(editPrivateMobile) },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.brandPrimary, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_save_private_mobile_button")
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Private Number")
                                }
                                if (editPrivateMobile.isNotBlank() || maskedSavedMobile.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            editPrivateMobile = ""
                                            onSaveAdminPrivateMobile("")
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_clear_private_mobile_button")
                                    ) {
                                        Text("Clear")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1b. 1-Tap WhatsApp App Share Card (Visible to All Users)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share Railway TA App",
                        tint = Color(0xFF15803D)
                    )
                    Column {
                        Text(
                            text = "Share App on WhatsApp",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ek click me kisi bhi staff dost ya WhatsApp group me app link share karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val shareMessage = remember(helpDeskConfig.telegramUrl) {
                    buildAppShareMessage(helpDeskConfig.telegramUrl)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { shareAppOnWhatsApp(context, shareMessage, onToast) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF15803D),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("share_app_whatsapp_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp Share", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { shareAppViaChooser(context, shareMessage, onToast) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("share_app_other_button")
                    ) {
                        Text("Other")
                    }
                }
            }
        }

        // 2. AI Help Desk Assistant (Firebase AI Logic)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Help Assistant", tint = Color(0xFF6D28D9))
                        Text(
                            text = "AI Railway TA Assistant",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (aiHelpState !is AiHelpUiState.Idle) {
                        TextButton(
                            onClick = onClearAi,
                            modifier = Modifier.testTag("clear_ai_help_button")
                        ) {
                            Text("Clear")
                        }
                    }
                }

                Text(
                    text = "Ask any question about Railway TA slabs, GA 31, Conveyance rules, or app features in Hindi, Hinglish, or English.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "70% vs 100% TA slab rule?" to "70% vs 100% Slab",
                        "8 KM rule kya hai aur Conveyance kab lagta hai?" to "8 KM Rule",
                        "GA 31 me Breakdown entry 100% kaise bhare?" to "Breakdown in GA 31",
                        "7th CPC Pay Level daily TA rate list batao" to "Pay Level Rates"
                    ).forEachIndexed { idx, (promptText, chipLabel) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                aiQuestion = promptText
                                onAskAi(promptText)
                            },
                            label = { Text(chipLabel) },
                            modifier = Modifier.testTag("ai_quick_chip_$idx")
                        )
                    }
                }

                OutlinedTextField(
                    value = aiQuestion,
                    onValueChange = { aiQuestion = it },
                    label = { Text("Ask AI Help (Hindi / Hinglish / English)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_help_question_input")
                )

                Button(
                    onClick = { onAskAi(aiQuestion) },
                    enabled = aiHelpState !is AiHelpUiState.Loading && aiHelpState !is AiHelpUiState.Streaming,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brandPrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ask_ai_help_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ask AI Help", fontWeight = FontWeight.Bold)
                }

                when (aiHelpState) {
                    AiHelpUiState.Idle -> Unit
                    AiHelpUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Thinking with Railway TA AI...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is AiHelpUiState.Streaming -> {
                        Surface(
                            color = BentoSky.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = aiHelpState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    is AiHelpUiState.Success -> {
                        Surface(
                            color = BentoSky.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_help_response_box")
                        ) {
                            Text(
                                text = aiHelpState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    is AiHelpUiState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = aiHelpState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Future Advice & Improvement Messages (Sudhar / Feedback Inbox)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Feedback, contentDescription = null, tint = Color(0xFFB45309))
                        Text(
                            text = "Future Advice & Sudhar (सुझाव भेजें)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                val newMessages = if (isAdminUser) {
                    feedbackList.filter { it.status == HelpFeedbackStatus.NEW.key }
                } else {
                    emptyList()
                }

                if (isAdminUser && newMessages.isNotEmpty()) {
                    Surface(
                        color = BentoAmber.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_new_messages_alert")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = "New User Messages",
                                    tint = Color(0xFF92400E)
                                )
                                Text(
                                    text = "${newMessages.size} New User Message(s) in Admin Inbox!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF0F172A),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (savedMobileDigits.isNotBlank()) {
                                Button(
                                    onClick = {
                                        val summaryLines = newMessages.take(5).mapIndexed { idx, msg ->
                                            val sender = msg.userName.ifBlank { msg.userEmail.ifBlank { "Staff" } }
                                            "${idx + 1}. $sender (${HelpFeedbackCategory.fromKey(msg.category).label}): ${msg.message.take(140)}"
                                        }.joinToString("\n")
                                        val fullText = "Railway TA Help Desk (${newMessages.size} New):\n$summaryLines"
                                        openWhatsAppForward(context, savedMobileDigits, fullText, onToast)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF15803D),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_forward_all_new_whatsapp_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Forward New Messages to My WhatsApp")
                                }
                            }
                        }
                    }
                }

                Text(
                    text = if (isAdminUser) {
                        "Users send advice & questions directly into your Admin Inbox below. Tap 'Forward to My WhatsApp' on any message to archive or notify yourself."
                    } else {
                        "Send suggestions, missing station rates, or questions directly to Admin's private Help Desk Inbox (no mobile number is shared publicly)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HelpFeedbackCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("advice_cat_${cat.key.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = adviceMessage,
                    onValueChange = { adviceMessage = it },
                    label = { Text("Write your advice / future feature idea") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advice_message_input")
                )

                Button(
                    onClick = {
                        if (adviceMessage.isBlank()) {
                            onToast("Please write your advice message first.")
                            return@Button
                        }
                        onSubmitFeedback(selectedCategory.key, adviceMessage) {
                            adviceMessage = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brandPrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("send_advice_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Advice to Admin", fontWeight = FontWeight.Bold)
                }

                if (isAdminUser && feedbackList.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { onSummarizeFeedbackWithAi(feedbackList) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_ai_summarize_advice_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI Summarize User Advice & Sudhar Plan")
                    }
                }

                if (feedbackList.isNotEmpty()) {
                    Text(
                        text = if (isAdminUser) "Admin Feedback Inbox (${feedbackList.size})" else "Your Sent Advice (${feedbackList.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    feedbackList.forEach { item ->
                        FeedbackCardItem(
                            item = item,
                            isAdminUser = isAdminUser,
                            adminPrivateDigits = savedMobileDigits,
                            onUpdateFeedback = onUpdateFeedback,
                            onDeleteFeedback = onDeleteFeedback,
                            onToast = onToast
                        )
                    }
                }
            }
        }

        // 4. Railway TA Rules & Official Portals
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("7th CPC TA Rules & Slabs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("• Daily TA Rates: L1–5 ₹625 | L6–8 ₹1000 | L9–11 ₹1125 | L12–13 ₹1250 | L14+ ₹1500", style = MaterialTheme.typography.bodySmall)
                Text("• Absence Slabs: <6h = 30% | 6–12h = 70% | >12h = 100% | Breakdown = 100%", style = MaterialTheme.typography.bodySmall)
                Text("• 8 KM Rule: TA applies outside 8 km from HQ; within 8 km use अनुषंगिक बिल (Conveyance).", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://hrms.indianrail.gov.in")))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brandPrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_hrms_button")
                    ) {
                        Text("HRMS Portal")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://enquiry.indianrail.gov.in/mntes/")))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_ntes_button")
                    ) {
                        Text("NTES Live")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedbackCardItem(
    item: HelpFeedbackItem,
    isAdminUser: Boolean,
    adminPrivateDigits: String,
    onUpdateFeedback: (feedbackId: String, status: HelpFeedbackStatus, adminReply: String) -> Unit,
    onDeleteFeedback: (feedbackId: String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val category = HelpFeedbackCategory.fromKey(item.category)
    val status = HelpFeedbackStatus.fromKey(item.status)
    var replyDraft by remember(item.id, item.adminReply) { mutableStateOf(item.adminReply) }
    var statusDraft by remember(item.id, item.status) { mutableStateOf(status) }

    val statusBg = when (status) {
        HelpFeedbackStatus.PLANNED -> BentoMint
        HelpFeedbackStatus.REVIEWED -> BentoSky
        HelpFeedbackStatus.NEW -> BentoAmber
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = statusBg, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = { onDeleteFeedback(item.id) },
                    modifier = Modifier.testTag("delete_advice_${item.id}")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete Advice", tint = MaterialTheme.colorScheme.error)
                }
            }

            if (isAdminUser) {
                Text(
                    text = "${item.userName.ifBlank { "Staff" }} • ${item.userEmail.ifBlank { item.userId }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(text = item.message, style = MaterialTheme.typography.bodyMedium)

            if (item.adminReply.isNotBlank() && !isAdminUser) {
                Surface(
                    color = BentoMint.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Admin Reply: ${item.adminReply}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (isAdminUser) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HelpFeedbackStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusDraft == st,
                            onClick = { statusDraft = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = replyDraft,
                    onValueChange = { replyDraft = it },
                    label = { Text("Admin Reply / Sudhar Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onUpdateFeedback(item.id, statusDraft, replyDraft) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.railPalette.brandPrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Save Status & Reply")
                }
                if (adminPrivateDigits.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val sender = item.userName.ifBlank { "Staff" }
                            val email = item.userEmail.ifBlank { item.userId }
                            val text = "Railway TA Help Desk (${category.label})\nFrom: $sender ($email)\nMessage: ${item.message}"
                            openWhatsAppForward(context, adminPrivateDigits, text, onToast)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("forward_whatsapp_${item.id}")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Forward to My WhatsApp")
                    }
                }
            }
        }
    }
}

private fun openWhatsAppForward(
    context: android.content.Context,
    digits: String,
    messageText: String,
    onToast: (String) -> Unit
) {
    val cleanDigits = digits.filter { it.isDigit() }
    if (cleanDigits.length < 10) {
        onToast("Please save a valid private WhatsApp number in Admin Setup first.")
        return
    }
    val uri = Uri.parse("https://wa.me/$cleanDigits?text=${Uri.encode(messageText)}")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }.onFailure {
        onToast("Could not open WhatsApp. Please ensure WhatsApp is installed.")
    }
}

private const val RAILWAY_TA_SHARE_URL =
    "https://ais-pre-x5obbjjcnn2iyjcop7ebns-866597014890.asia-northeast1.run.app"

private fun buildAppShareMessage(publicTelegramUrl: String): String = buildString {
    appendLine("🚆 *Railway TA & Conveyance Calculator*")
    appendLine("GA 31 SRC PDF Print, Breakdown 100%, अनुषंगिक बिल (Conveyance), Duty Diary aur Cloud Sync — sab ek app me!")
    appendLine()
    append("👉 App Link: $RAILWAY_TA_SHARE_URL")
    if (publicTelegramUrl.isNotBlank()) {
        appendLine()
        append("📢 Telegram Help Desk: $publicTelegramUrl")
    }
}

private fun shareAppOnWhatsApp(
    context: android.content.Context,
    shareText: String,
    onToast: (String) -> Unit
) {
    val packagesToTry = listOf("com.whatsapp", "com.whatsapp.w4b")
    for (pkg in packagesToTry) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            setPackage(pkg)
        }
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (launched) return
    }
    shareAppViaChooser(context, shareText, onToast)
}

private fun shareAppViaChooser(
    context: android.content.Context,
    shareText: String,
    onToast: (String) -> Unit
) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Railway TA & Conveyance Calculator")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, "Share Railway TA App"))
    }.onFailure {
        onToast("Unable to open share menu on this device.")
    }
}

