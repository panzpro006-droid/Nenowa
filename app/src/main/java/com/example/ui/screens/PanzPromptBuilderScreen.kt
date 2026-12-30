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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.PANZ_LANGUAGES
import com.example.ai.PANZ_PROMPT_TOOLS
import com.example.ai.PanzChatViewModel
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaRose

@Composable
fun PanzPromptBuilderScreen(
    vm: PanzChatViewModel,
    onBack: () -> Unit,
    onUseInImageStudio: (String) -> Unit,
    onUseInChat: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val state by vm.uiState.collectAsState()

    var ideaInput by remember { mutableStateOf("") }
    var selectedTool by remember { mutableStateOf("Improve") }
    var targetLanguage by remember { mutableStateOf("auto") }

    LaunchedEffect(state.snackbarMessage) {
        if (!state.snackbarMessage.isNullOrBlank()) {
            android.widget.Toast.makeText(context, state.snackbarMessage, android.widget.Toast.LENGTH_SHORT).show()
            vm.clearSnackbar()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
            .testTag("panz_prompt_builder_screen")
    ) {
        Surface(color = extras.card) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("panz_prompt_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.text)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PANZ Prompt Engineer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = extras.text
                        )
                        Text(
                            text = "Upgrade simple ideas into expert prompts",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim
                        )
                    }
                }
                HorizontalDivider(color = extras.line)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    color = extras.card,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Prompt Tool", style = MaterialTheme.typography.labelLarge, color = extras.text, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PANZ_PROMPT_TOOLS) { (toolKey, _) ->
                                FilterChip(
                                    selected = selectedTool == toolKey,
                                    onClick = { selectedTool = toolKey },
                                    label = { Text(toolKey) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        Text("Output Language", style = MaterialTheme.typography.labelLarge, color = extras.text, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PANZ_LANGUAGES) { (langId, label) ->
                                FilterChip(
                                    selected = targetLanguage == langId,
                                    onClick = { targetLanguage = langId },
                                    label = { Text(label) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        OutlinedTextField(
                            value = ideaInput,
                            onValueChange = { ideaInput = it },
                            label = { Text("Enter your idea or draft prompt") },
                            placeholder = { Text("e.g., Make a logo for my Kampala coffee brand") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("panz_prompt_idea_input")
                        )

                        Button(
                            onClick = { vm.improvePrompt(selectedTool, ideaInput, targetLanguage) },
                            enabled = !state.isImprovingPrompt && ideaInput.isNotBlank() && state.adminConfig.promptEngineerEnabled,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("panz_prompt_generate_button")
                        ) {
                            if (state.isImprovingPrompt) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(if (state.isImprovingPrompt) "Engineering prompt…" else "Upgrade Prompt")
                        }
                    }
                }
            }

            state.promptError?.let { err ->
                item {
                    Surface(
                        color = NenowaRose.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(err, color = NenowaRose, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            if (state.promptResult.isNotBlank()) {
                item {
                    Surface(
                        color = extras.card,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, extras.accent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Upgraded Prompt", style = MaterialTheme.typography.titleSmall, color = extras.accent, fontWeight = FontWeight.Bold)
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(state.promptResult))
                                    vm.showMessage("Prompt copied")
                                }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy upgraded prompt", tint = extras.text)
                                }
                            }
                            Text(
                                text = state.promptResult,
                                style = MaterialTheme.typography.bodyMedium,
                                color = extras.text
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onUseInImageStudio(state.promptResult) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Image Studio", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = { onUseInChat(state.promptResult) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Send to Chat", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            if (state.promptHistory.isNotEmpty()) {
                item {
                    Text(
                        text = "Prompt History (${state.promptHistory.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = extras.text
                    )
                }
                items(state.promptHistory, key = { it.id }) { rec ->
                    Surface(
                        color = extras.card,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extras.line),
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
                                Text(
                                    text = rec.tool.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Row {
                                    IconButton(onClick = {
                                        clipboard.setText(AnnotatedString(rec.improvedPrompt))
                                        vm.showMessage("Copied")
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = extras.dim, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(onClick = { vm.deletePromptRecord(rec.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = NenowaRose, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                            Text(rec.originalPrompt, style = MaterialTheme.typography.labelSmall, color = extras.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(rec.improvedPrompt, style = MaterialTheme.typography.bodySmall, color = extras.text, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onUseInImageStudio(rec.improvedPrompt) }) {
                                    Text("Use in Studio")
                                }
                                OutlinedButton(onClick = { onUseInChat(rec.improvedPrompt) }) {
                                    Text("Use in Chat")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
