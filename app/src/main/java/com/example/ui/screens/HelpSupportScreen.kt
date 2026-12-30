package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaGradientButton
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaSky
import com.example.viewmodel.NenowaViewModel

private data class HelpFaqItem(
    val title: String,
    val body: String,
    val icon: ImageVector
)

@Composable
fun HelpSupportScreen(
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    var showSupportDialog by remember { mutableStateOf(false) }

    val faqs = remember {
        listOf(
            HelpFaqItem(
                title = "Status & 24-hour expiration",
                body = "Statuses support text, photos, and videos with privacy controls (Public, Followers, or Only Me). Every status automatically expires after 24 hours. Owners can view their viewer list and delete any status anytime.",
                icon = Icons.Filled.QuestionAnswer
            ),
            HelpFaqItem(
                title = "Posts, media uploads & drafts",
                body = "Tap 'What's on your mind?' to post text, photos, videos, sounds, or links. Media is compressed automatically before uploading to cloud storage, and unfinished posts can be saved as drafts.",
                icon = Icons.Filled.HelpOutline
            ),
            HelpFaqItem(
                title = "Privacy & account security",
                body = "Manage online status, read receipts, group invite permissions, and private account mode from Settings. Always report suspicious posts, statuses, or messages using the safety menu.",
                icon = Icons.Filled.Lock
            ),
            HelpFaqItem(
                title = "Safety & moderation",
                body = "Our safety team reviews all submitted reports. You can mute statuses from specific accounts, leave groups, edit or delete your own content, and submit feedback directly below.",
                icon = Icons.Filled.Security
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("help_support_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(NenowaPinkHighlight.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(26.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Help and Support",
                                style = MaterialTheme.typography.headlineSmall,
                                color = extras.text,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Nenowa • Connect • Create • Grow",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.dim
                            )
                        }
                    }
                    Text(
                        text = "Find quick answers below, review safety tools, or send a support ticket straight to the Nenowa moderation team.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.dim
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NenowaGradientButton(
                            text = "Report an issue",
                            onClick = { showSupportDialog = true },
                            leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("help_submit_issue_button")
                        )
                        OutlinedButton(
                            onClick = { onNavigate("settings") },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Settings")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Frequently Asked Questions",
                style = MaterialTheme.typography.titleMedium,
                color = extras.text,
                fontWeight = FontWeight.Bold
            )
        }

        items(faqs, key = { it.title }) { faq ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = extras.card,
                border = BorderStroke(1.dp, extras.line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NenowaSky.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(faq.icon, contentDescription = null, tint = NenowaSky, modifier = Modifier.size(20.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        Text(faq.title, style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.SemiBold)
                        Text(faq.body, style = MaterialTheme.typography.bodySmall, color = extras.dim)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NenowaEmerald.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, NenowaEmerald.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Account & Safety Tip", style = MaterialTheme.typography.labelLarge, color = NenowaEmerald, fontWeight = FontWeight.Bold)
                    Text(
                        "Nenowa never asks for your password, OTP codes, or wallet PIN in chat messages. Report impersonation immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.text
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showSupportDialog) {
        var description by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            containerColor = extras.card,
            title = { Text("Send Support Request") },
            text = {
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 380) description = it },
                    placeholder = { Text("Describe what happened or what you need help with...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("help_issue_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.submitReport(
                            targetType = "user",
                            targetId = vm.state.value.profile?.uid.orEmpty().ifBlank { "support" },
                            reason = "SUPPORT: ${description.trim()}"
                        )
                        showSupportDialog = false
                    },
                    enabled = description.trim().length >= 5,
                    modifier = Modifier.testTag("help_send_button")
                ) {
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSupportDialog = false }) { Text("Cancel") }
            }
        )
    }
}
