package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ai.PANZ_LANGUAGES
import com.example.ai.PANZ_RESPONSE_STYLES
import com.example.ai.PanzChatViewModel
import com.example.ai.PanzConversation
import com.example.ai.PanzMarkdownText
import com.example.ai.PanzMessage
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaRose
import java.util.Locale

private val PANZ_STARTER_PROMPTS = listOf(
    "Plan my week & goals",
    "Write a caption for my Nenowa post",
    "Explain a coding concept simply",
    "Brainstorm African business ideas",
    "Summarize a document or photo",
    "Translate a message to Swahili"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanzChatScreen(
    vm: PanzChatViewModel,
    onBack: () -> Unit,
    onOpenImageStudio: () -> Unit,
    onOpenPromptBuilder: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val state by vm.uiState.collectAsState()
    val voiceState by vm.voiceState.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var usedVoiceForDraft by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showPrefsSheet by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<PanzMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var renamingConv by remember { mutableStateOf<PanzConversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val listState = rememberLazyListState()

    // Consume draft prompt handed over from Prompt Engineer
    LaunchedEffect(state.draftPromptForChat) {
        val draft = vm.consumeDraftPromptForChat()
        if (draft.isNotBlank()) {
            inputText = draft
        }
    }

    LaunchedEffect(state.messages.size, state.streamingText.length, state.isGenerating) {
        val totalItems = state.messages.size + if (state.isGenerating) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        if (!state.snackbarMessage.isNullOrBlank()) {
            android.widget.Toast.makeText(context, state.snackbarMessage, android.widget.Toast.LENGTH_SHORT).show()
            vm.clearSnackbar()
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) vm.attachUri(uri)
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.attachUri(uri)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            usedVoiceForDraft = true
            vm.voiceManager.startListening(state.preferences.language) { transcript ->
                inputText = transcript
            }
        } else {
            vm.showMessage("Microphone permission is needed for voice input.")
        }
    }

    val activeConversation = remember(state.conversations, state.activeConversationId) {
        state.conversations.firstOrNull { it.id == state.activeConversationId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
            .imePadding()
            .testTag("panz_chat_screen")
    ) {
        // Header Bar
        Surface(
            color = extras.card,
            shadowElevation = 0.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("panz_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = extras.text
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = extras.accent.copy(alpha = 0.14f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "PANZ AI",
                                tint = extras.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeConversation?.title?.ifBlank { "PANZ AI" } ?: "PANZ AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = extras.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.isGenerating) "Thinking…" else "Think. Create. Discover.",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isGenerating) extras.accent else extras.dim,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { vm.newConversation() },
                        modifier = Modifier.testTag("panz_new_chat_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "New conversation", tint = extras.text)
                    }
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("panz_history_button")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = "Conversation history", tint = extras.text)
                    }
                    Box {
                        IconButton(
                            onClick = { showToolsMenu = true },
                            modifier = Modifier.testTag("panz_tools_menu_button")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "PANZ AI tools", tint = extras.text)
                        }
                        DropdownMenu(
                            expanded = showToolsMenu,
                            onDismissRequest = { showToolsMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Image Studio") },
                                leadingIcon = { Icon(Icons.Filled.Brush, contentDescription = null) },
                                onClick = { showToolsMenu = false; onOpenImageStudio() }
                            )
                            DropdownMenuItem(
                                text = { Text("Prompt Engineer") },
                                leadingIcon = { Icon(Icons.Filled.AutoFixHigh, contentDescription = null) },
                                onClick = { showToolsMenu = false; onOpenPromptBuilder() }
                            )
                            DropdownMenuItem(
                                text = { Text("Style & Voice") },
                                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                                onClick = { showToolsMenu = false; showPrefsSheet = true }
                            )
                            if (state.messages.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Share conversation") },
                                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                    onClick = {
                                        showToolsMenu = false
                                        vm.repository.shareText(
                                            context,
                                            activeConversation?.title ?: "PANZ AI Conversation",
                                            vm.buildConversationTranscript()
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = extras.line)
            }
        }

        // Disabled banner
        if (!state.adminConfig.enabled || !state.adminConfig.chatEnabled) {
            Surface(color = NenowaRose.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "PANZ AI chat is currently paused by the administrator.",
                    color = NenowaRose,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Error banner
        state.chatError?.let { err ->
            Surface(
                color = NenowaRose.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = err,
                        color = NenowaRose,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { vm.clearChatError() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = NenowaRose, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Voice error banner
        voiceState.error?.let { vErr ->
            Surface(
                color = extras.accent.copy(alpha = 0.10f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(vErr, color = extras.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.voiceManager.clearError() }) { Text("OK") }
                }
            }
        }

        // Messages List or Empty Welcome
        if (state.messages.isEmpty() && !state.isGenerating) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = extras.card,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = extras.accent.copy(alpha = 0.12f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = "PANZ AI logo",
                                        tint = extras.accent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Text(
                                text = "PANZ AI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = extras.text
                            )
                            Text(
                                text = "Think. Create. Discover.",
                                style = MaterialTheme.typography.labelLarge,
                                color = extras.accent
                            )
                            Text(
                                text = "Ask anything, analyze photos or PDFs, generate artwork, or engineer better prompts — right inside Nenowa.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.dim
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenImageStudio,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("panz_open_image_studio_card")
                                ) {
                                    Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Image Studio", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onOpenPromptBuilder,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("panz_open_prompt_builder_card")
                                ) {
                                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Prompts", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = "Try asking",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = extras.dim,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                    )
                }
                items(PANZ_STARTER_PROMPTS.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { starter ->
                            Surface(
                                onClick = {
                                    vm.sendMessage(starter)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = extras.card,
                                border = BorderStroke(1.dp, extras.line),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = starter,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.text,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(12.dp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item {
                    Text(
                        text = state.adminConfig.safetyNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.dim,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    val isLastModel = msg.id == state.messages.lastOrNull()?.id && msg.role != "user"
                    PanzMessageBubble(
                        message = msg,
                        isSpeakingThis = voiceState.isSpeaking && voiceState.speakingMessageId == msg.id,
                        showRegenerate = isLastModel && !state.isGenerating,
                        onCopy = {
                            clipboard.setText(AnnotatedString(msg.text))
                            vm.showMessage("Copied to clipboard")
                        },
                        onToggleFavorite = { vm.toggleFavoriteMessage(msg) },
                        onSpeakToggle = {
                            vm.voiceManager.speak(
                                messageId = msg.id,
                                text = msg.text,
                                speed = state.preferences.ttsSpeed.toFloat(),
                                voiceName = state.preferences.ttsVoice
                            )
                        },
                        onRegenerate = { vm.regenerateLastResponse() },
                        onEdit = {
                            editingMessage = msg
                            editDraft = msg.text
                        },
                        onShare = { vm.repository.shareText(context, "PANZ AI", msg.text) }
                    )
                }
                if (state.isGenerating) {
                    item(key = "streaming_bubble") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                                color = extras.card,
                                border = BorderStroke(1.dp, extras.line),
                                modifier = Modifier.widthIn(max = 330.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = extras.accent
                                        )
                                        Text(
                                            text = if (state.streamingText.isBlank()) "PANZ AI is thinking…" else "PANZ AI",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extras.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (state.streamingText.isNotBlank()) {
                                        PanzMarkdownText(
                                            markdown = state.streamingText,
                                            textColor = extras.text,
                                            linkColor = extras.accent,
                                            codeBgColor = extras.cardHover
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pending attachment chip
        if (state.isAttaching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = extras.accent)
        }
        state.pendingAttachment?.let { att ->
            Surface(
                color = extras.cardHover,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, tint = extras.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${att.kind.uppercase()}: ${att.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { vm.clearAttachment() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove attachment", tint = extras.dim, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Quick Shortcut Chips Row
        Surface(color = extras.card) {
            Column {
                HorizontalDivider(color = extras.line)
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        QuickPillChip(
                            label = "Image",
                            icon = Icons.Filled.Brush,
                            onClick = onOpenImageStudio,
                            testTag = "panz_chip_image_studio"
                        )
                    }
                    item {
                        QuickPillChip(
                            label = "Prompt",
                            icon = Icons.Filled.AutoFixHigh,
                            onClick = onOpenPromptBuilder,
                            testTag = "panz_chip_prompt_builder"
                        )
                    }
                    item {
                        QuickPillChip(
                            label = state.preferences.responseStyle.replaceFirstChar { it.titlecase(Locale.getDefault()) },
                            icon = Icons.Filled.Tune,
                            onClick = { showPrefsSheet = true },
                            testTag = "panz_chip_style"
                        )
                    }
                }

                // Composer Input Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 6.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box {
                        IconButton(
                            onClick = { showAttachMenu = true },
                            enabled = !state.isGenerating,
                            modifier = Modifier.testTag("panz_attach_button")
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = "Attach file or photo", tint = extras.dim)
                        }
                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Photo from gallery") },
                                onClick = {
                                    showAttachMenu = false
                                    mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Short video (MP4)") },
                                onClick = {
                                    showAttachMenu = false
                                    mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("PDF, TXT, CSV, Audio") },
                                onClick = {
                                    showAttachMenu = false
                                    docPicker.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "text/*",
                                            "application/json",
                                            "audio/*"
                                        )
                                    )
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Ask PANZ AI anything…", maxLines = 1) },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = extras.accent,
                            unfocusedBorderColor = extras.line,
                            focusedContainerColor = extras.cardHover,
                            unfocusedContainerColor = extras.cardHover,
                            focusedTextColor = extras.text,
                            unfocusedTextColor = extras.text
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("panz_input_field")
                    )

                    if (state.adminConfig.voiceEnabled) {
                        IconButton(
                            onClick = {
                                if (voiceState.isListening) {
                                    vm.voiceManager.stopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        usedVoiceForDraft = true
                                        vm.voiceManager.startListening(state.preferences.language) { transcript ->
                                            inputText = transcript
                                        }
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("panz_voice_button")
                        ) {
                            Icon(
                                imageVector = if (voiceState.isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = if (voiceState.isListening) "Stop listening" else "Voice input",
                                tint = if (voiceState.isListening) NenowaRose else extras.dim
                            )
                        }
                    }

                    if (state.isGenerating) {
                        IconButton(
                            onClick = { vm.stopGenerating() },
                            modifier = Modifier.testTag("panz_stop_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(NenowaRose),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = "Stop generating", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    } else {
                        val canSend = inputText.isNotBlank() || state.pendingAttachment != null
                        IconButton(
                            onClick = {
                                if (canSend) {
                                    val toSend = inputText
                                    val voice = usedVoiceForDraft
                                    inputText = ""
                                    usedVoiceForDraft = false
                                    vm.sendMessage(toSend, usedVoice = voice)
                                }
                            },
                            enabled = canSend,
                            modifier = Modifier.testTag("panz_send_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (canSend) extras.accent else extras.cardHover),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = if (canSend) Color.White else extras.dim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit user prompt dialog
    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit prompt") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val draft = editDraft
                    editingMessage = null
                    vm.editAndResendPrompt(msg, draft)
                }) {
                    Text("Update & Resend")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
            }
        )
    }

    // Rename conversation dialog
    renamingConv?.let { conv ->
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            title = { Text("Rename conversation") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.renameConversation(conv.id, renameDraft)
                    renamingConv = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text("Cancel") }
            }
        )
    }

    // Conversation History Sheet
    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var searchQuery by remember { mutableStateOf("") }
        var showArchived by remember { mutableStateOf(false) }
        val filtered = remember(state.conversations, searchQuery, showArchived) {
            state.conversations.filter { conv ->
                conv.archived == showArchived &&
                    (searchQuery.isBlank() ||
                        conv.title.contains(searchQuery, ignoreCase = true) ||
                        conv.lastMessagePreview.contains(searchQuery, ignoreCase = true))
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = extras.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Conversations", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = extras.text)
                    TextButton(onClick = {
                        vm.newConversation()
                        showHistorySheet = false
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search chats…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showArchived,
                        onClick = { showArchived = false },
                        label = { Text("Active") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("Archived") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
                if (filtered.isEmpty()) {
                    Text(
                        text = if (showArchived) "No archived conversations." else "No conversations yet. Start chatting with PANZ AI!",
                        color = extras.dim,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { conv ->
                            Surface(
                                onClick = {
                                    vm.selectConversation(conv.id)
                                    showHistorySheet = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (conv.id == state.activeConversationId) extras.accent.copy(alpha = 0.12f) else extras.cardHover,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (conv.pinned) {
                                                Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = extras.accent, modifier = Modifier.size(14.dp))
                                            }
                                            Text(
                                                text = conv.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = extras.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (conv.lastMessagePreview.isNotBlank()) {
                                            Text(
                                                text = conv.lastMessagePreview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = extras.dim,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(onClick = { vm.togglePinConversation(conv) }) {
                                        Icon(
                                            Icons.Filled.PushPin,
                                            contentDescription = if (conv.pinned) "Unpin" else "Pin",
                                            tint = if (conv.pinned) extras.accent else extras.dim,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = {
                                        renameDraft = conv.title
                                        renamingConv = conv
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Rename", tint = extras.dim, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { vm.toggleArchiveConversation(conv) }) {
                                        Icon(
                                            if (conv.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                            contentDescription = if (conv.archived) "Unarchive" else "Archive",
                                            tint = extras.dim,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { vm.deleteConversation(conv) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = NenowaRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Preferences & Usage Sheet
    if (showPrefsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var selectedStyle by remember(state.preferences) { mutableStateOf(state.preferences.responseStyle) }
        var selectedLang by remember(state.preferences) { mutableStateOf(state.preferences.language) }
        var ttsSpeed by remember(state.preferences) { mutableFloatStateOf(state.preferences.ttsSpeed.toFloat().coerceIn(0.6f, 2.0f)) }
        var autoSpeak by remember(state.preferences) { mutableStateOf(state.preferences.autoSpeak) }
        var selectedVoice by remember(state.preferences) { mutableStateOf(state.preferences.ttsVoice) }

        ModalBottomSheet(
            onDismissRequest = { showPrefsSheet = false },
            sheetState = sheetState,
            containerColor = extras.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("PANZ AI Preferences", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = extras.text)

                // Today's Usage
                Surface(
                    color = extras.cardHover,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Chats today", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                            Text(
                                "${state.todayUsage.chatTurns} / ${state.adminConfig.dailyChatLimit}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = extras.text
                            )
                        }
                        Column {
                            Text("Images today", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                            Text(
                                "${state.todayUsage.imageGenerations} / ${state.adminConfig.dailyImageLimit}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = extras.text
                            )
                        }
                        Column {
                            Text("Prompts today", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                            Text(
                                "${state.todayUsage.promptImprovements}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = extras.text
                            )
                        }
                    }
                }

                Text("Response Personality", style = MaterialTheme.typography.labelLarge, color = extras.text, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PANZ_RESPONSE_STYLES) { (id, label) ->
                        FilterChip(
                            selected = selectedStyle == id,
                            onClick = { selectedStyle = id },
                            label = { Text(label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Text("Language", style = MaterialTheme.typography.labelLarge, color = extras.text, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PANZ_LANGUAGES) { (id, label) ->
                        FilterChip(
                            selected = selectedLang == id,
                            onClick = { selectedLang = id },
                            label = { Text(label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-read replies aloud", color = extras.text)
                    Switch(checked = autoSpeak, onCheckedChange = { autoSpeak = it })
                }

                Column {
                    Text("Speech speed: ${String.format(Locale.US, "%.1fx", ttsSpeed)}", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                    Slider(value = ttsSpeed, onValueChange = { ttsSpeed = it }, valueRange = 0.6f..2.0f)
                }

                if (voiceState.availableVoices.isNotEmpty()) {
                    Text("TTS Voice", style = MaterialTheme.typography.labelLarge, color = extras.text, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(voiceState.availableVoices.take(6)) { vName ->
                            FilterChip(
                                selected = selectedVoice == vName,
                                onClick = { selectedVoice = vName },
                                label = { Text(vName.substringAfterLast("-").take(14)) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        vm.updatePreferences(
                            state.preferences.copy(
                                responseStyle = selectedStyle,
                                language = selectedLang,
                                ttsSpeed = ttsSpeed.toDouble(),
                                autoSpeak = autoSpeak,
                                ttsVoice = selectedVoice
                            )
                        )
                        showPrefsSheet = false
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Preferences")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun QuickPillChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    val extras = LocalNenowaColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = extras.cardHover,
        border = BorderStroke(1.dp, extras.line),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = extras.accent, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = extras.text, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PanzMessageBubble(
    message: PanzMessage,
    isSpeakingThis: Boolean,
    showRegenerate: Boolean,
    onCopy: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSpeakToggle: () -> Unit,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val isUser = message.role == "user"

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = if (isUser) {
                RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
            } else {
                RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)
            },
            color = when {
                message.isError -> NenowaRose.copy(alpha = 0.14f)
                isUser -> extras.accent
                else -> extras.card
            },
            border = if (isUser) null else BorderStroke(1.dp, if (message.isError) NenowaRose.copy(alpha = 0.45f) else extras.line),
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (message.attachmentName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = null,
                            tint = if (isUser) Color.White.copy(alpha = 0.9f) else extras.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${message.attachmentType.uppercase()} · ${message.attachmentName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) Color.White.copy(alpha = 0.9f) else extras.dim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isUser) {
                    Text(
                        text = message.text,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp)
                    )
                } else if (message.isError) {
                    Text(
                        text = message.text,
                        color = NenowaRose,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    PanzMarkdownText(
                        markdown = message.text,
                        textColor = extras.text,
                        linkColor = extras.accent,
                        codeBgColor = extras.cardHover
                    )
                    if (message.modelUsed.isNotBlank() && message.modelUsed != "stopped") {
                        Text(
                            text = message.modelUsed,
                            fontSize = 10.sp,
                            color = extras.dim
                        )
                    }
                }
            }
        }

        // Action row
        Row(
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isUser) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit prompt", tint = extras.dim, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy prompt", tint = extras.dim, modifier = Modifier.size(16.dp))
                }
            } else {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy reply", tint = extras.dim, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onSpeakToggle) {
                    Icon(
                        imageVector = if (isSpeakingThis) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = if (isSpeakingThis) "Stop speaking" else "Read aloud",
                        tint = if (isSpeakingThis) NenowaEmerald else extras.dim,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (message.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite response",
                        tint = if (message.favorite) NenowaRose else extras.dim,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (showRegenerate) {
                    IconButton(onClick = onRegenerate) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Regenerate response", tint = extras.dim, modifier = Modifier.size(17.dp))
                    }
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Filled.Share, contentDescription = "Share response", tint = extras.dim, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
