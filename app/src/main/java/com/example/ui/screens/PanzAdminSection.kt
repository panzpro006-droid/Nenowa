package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ai.PanzAdminConfig
import com.example.ai.PanzChatViewModel
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaPillBadge
import com.example.ui.theme.AdminAccent
import com.example.ui.theme.LocalNenowaColors

@Composable
fun PanzAdminSection(panzVm: PanzChatViewModel) {
    val extras = LocalNenowaColors.current
    val state by panzVm.uiState.collectAsState()
    val cfg = state.adminConfig

    var enabled by remember(cfg) { mutableStateOf(cfg.enabled) }
    var chatEnabled by remember(cfg) { mutableStateOf(cfg.chatEnabled) }
    var imageEnabled by remember(cfg) { mutableStateOf(cfg.imageGenEnabled) }
    var promptEnabled by remember(cfg) { mutableStateOf(cfg.promptEngineerEnabled) }
    var voiceEnabled by remember(cfg) { mutableStateOf(cfg.voiceEnabled) }
    var multimodalEnabled by remember(cfg) { mutableStateOf(cfg.multimodalEnabled) }
    var primaryModel by remember(cfg) { mutableStateOf(cfg.primaryChatModel) }
    var fallbackModel by remember(cfg) { mutableStateOf(cfg.fallbackChatModel) }
    var imageModel by remember(cfg) { mutableStateOf(cfg.imageModel) }
    var dailyChatLimit by remember(cfg) { mutableStateOf(cfg.dailyChatLimit.toString()) }
    var dailyImageLimit by remember(cfg) { mutableStateOf(cfg.dailyImageLimit.toString()) }
    var safetyNotice by remember(cfg) { mutableStateOf(cfg.safetyNotice) }

    val totalChats = remember(state.adminAggregateUsage) { state.adminAggregateUsage.sumOf { it.chatTurns } }
    val totalImages = remember(state.adminAggregateUsage) { state.adminAggregateUsage.sumOf { it.imageGenerations } }
    val totalPrompts = remember(state.adminAggregateUsage) { state.adminAggregateUsage.sumOf { it.promptImprovements } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NenowaCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NenowaPillBadge("PANZ AI CONTROL", AdminAccent)
                Text("Aggregate Usage & Privacy", style = MaterialTheme.typography.titleMedium, color = extras.text)
                Text(
                    "Private user conversation contents are strictly protected by owner-only Firestore security rules. Admins can view aggregate counters and manage models & limits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.dim
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("$totalChats", style = MaterialTheme.typography.titleLarge, color = AdminAccent, fontWeight = FontWeight.Bold)
                        Text("Chat turns", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                    }
                    Column {
                        Text("$totalImages", style = MaterialTheme.typography.titleLarge, color = AdminAccent, fontWeight = FontWeight.Bold)
                        Text("Images", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                    }
                    Column {
                        Text("$totalPrompts", style = MaterialTheme.typography.titleLarge, color = AdminAccent, fontWeight = FontWeight.Bold)
                        Text("Prompts", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                    }
                }
            }
        }

        NenowaCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Feature Toggles", style = MaterialTheme.typography.titleMedium, color = extras.text)
                AdminToggleRow("PANZ AI Enabled (Master)", enabled) { enabled = it }
                AdminToggleRow("Conversational Chat", chatEnabled) { chatEnabled = it }
                AdminToggleRow("Image Generation Studio", imageEnabled) { imageEnabled = it }
                AdminToggleRow("Prompt Engineer", promptEnabled) { promptEnabled = it }
                AdminToggleRow("Voice Input & TTS", voiceEnabled) { voiceEnabled = it }
                AdminToggleRow("Multimodal Attachments", multimodalEnabled) { multimodalEnabled = it }

                HorizontalDivider(color = extras.line, modifier = Modifier.padding(vertical = 4.dp))

                Text("Models & Quotas", style = MaterialTheme.typography.titleMedium, color = extras.text)
                OutlinedTextField(
                    value = primaryModel,
                    onValueChange = { primaryModel = it },
                    label = { Text("Primary Chat Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fallbackModel,
                    onValueChange = { fallbackModel = it },
                    label = { Text("Fallback Chat Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = imageModel,
                    onValueChange = { imageModel = it },
                    label = { Text("Image Generation Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = dailyChatLimit,
                        onValueChange = { dailyChatLimit = it.filter(Char::isDigit) },
                        label = { Text("Daily chat limit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dailyImageLimit,
                        onValueChange = { dailyImageLimit = it.filter(Char::isDigit) },
                        label = { Text("Daily image limit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = safetyNotice,
                    onValueChange = { safetyNotice = it },
                    label = { Text("User safety notice") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        panzVm.saveAdminConfig(
                            PanzAdminConfig(
                                enabled = enabled,
                                chatEnabled = chatEnabled,
                                imageGenEnabled = imageEnabled,
                                promptEngineerEnabled = promptEnabled,
                                voiceEnabled = voiceEnabled,
                                multimodalEnabled = multimodalEnabled,
                                primaryChatModel = primaryModel,
                                fallbackChatModel = fallbackModel,
                                imageModel = imageModel,
                                dailyChatLimit = dailyChatLimit.toIntOrNull()?.coerceIn(5, 1000) ?: 100,
                                dailyImageLimit = dailyImageLimit.toIntOrNull()?.coerceIn(1, 200) ?: 20,
                                safetyNotice = safetyNotice
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_panz_save_button")
                ) {
                    Text("Save PANZ AI Settings")
                }
            }
        }
    }
}

@Composable
private fun AdminToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val extras = LocalNenowaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = extras.text, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
