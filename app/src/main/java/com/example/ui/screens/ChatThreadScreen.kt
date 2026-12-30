package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.EMOJI_CATEGORIES
import com.example.data.QUICK_CHAT_REACTIONS
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.extractFirstUrl
import com.example.data.formatChatDateHeader
import com.example.data.formatClockTime
import com.example.data.formatRelativeTime
import com.example.data.friendlyErrorMessage
import com.example.data.isRecentlyOnline
import com.example.data.parseHexColor
import com.example.data.resolveConversationPhotoUrl
import com.example.data.resolveSenderPhotoUrl
import com.example.data.safeHref
import com.example.data.urlDomainLabel
import com.example.ui.components.FileMessageBubbleContent
import com.example.ui.components.MediaUploadProgressCard
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.VoiceMessageBubbleContent
import com.example.ui.components.VoiceNoteRecorder
import com.example.ui.components.VoiceRecordingBar
import com.example.ui.components.copyPickedFileToInternal
import java.io.File
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaHotGradient
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun ChatThreadScreen(
    conversation: Conversation,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onBack: () -> Unit,
    onOpenDirectChat: (UserProfile) -> Unit,
    onOpenConversation: (String) -> Unit = { onBack() },
    showBackButton: Boolean = true
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myUid = state.profile?.uid.orEmpty()
    var retryKey by remember(conversation.id) { mutableIntStateOf(0) }

    val messagesState by remember(conversation.id, retryKey) {
        vm.messagingRepo.observeMessages(conversation.id)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(friendlyErrorMessage(it))) }
    }.collectAsState(initial = UiState.Loading)

    val allMessages = (messagesState as? UiState.Success)?.data ?: emptyList()

    var draft by remember(conversation.id) { mutableStateOf("") }
    var viewOnce by remember(conversation.id) { mutableStateOf(false) }
    var isSending by remember(conversation.id) { mutableStateOf(false) }
    var replyTo by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var editingMsg by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var selectedMsg by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var showPicker by remember(conversation.id) { mutableStateOf(false) }
    var pickerTab by remember { mutableStateOf("emoji") }
    var emojiCategory by remember { mutableStateOf(EMOJI_CATEGORIES.keys.first()) }
    var showSearch by remember(conversation.id) { mutableStateOf(false) }
    var searchQuery by remember(conversation.id) { mutableStateOf("") }
    var showInfoSheet by remember(conversation.id) { mutableStateOf(false) }
    var showAttachDialog by remember(conversation.id) { mutableStateOf(false) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var pendingLocalImageUri by remember(conversation.id) { mutableStateOf<String?>(null) }
    var revealedText by remember { mutableStateOf<String?>(null) }

    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    var isRecordingVoice by remember(conversation.id) { mutableStateOf(false) }
    var recordingSeconds by remember(conversation.id) { mutableLongStateOf(0L) }

    DisposableEffect(voiceRecorder) {
        onDispose { voiceRecorder.cancel() }
    }

    LaunchedEffect(isRecordingVoice) {
        recordingSeconds = 0L
        while (isRecordingVoice) {
            kotlinx.coroutines.delay(1_000L)
            recordingSeconds += 1L
        }
    }

    val startVoiceRecording: () -> Unit = {
        voiceRecorder.start()
            .onSuccess { isRecordingVoice = true }
            .onFailure { vm.showToast("Could not start microphone recording.") }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            vm.showToast("Microphone permission is required to record voice messages.")
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                copyPickedFileToInternal(context, uri)
                    .onSuccess { meta ->
                        vm.sendMediaMessage(
                            convId = conversation.id,
                            type = meta.messageType,
                            mediaUrl = meta.localUri,
                            mediaName = meta.displayName,
                            mediaMime = meta.mimeType,
                            mediaSize = meta.sizeBytes,
                            replyTo = replyTo,
                            context = context
                        )
                        replyTo = null
                    }
                    .onFailure {
                        vm.showToast("Could not read selected file.")
                    }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val dir = File(context.filesDir, "chat_media").apply { mkdirs() }
                        val dest = File(dir, "img_${System.currentTimeMillis()}.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            dest.outputStream().use { output -> input.copyTo(output) }
                        }
                        Uri.fromFile(dest).toString()
                    }
                }
                res.onSuccess { localPath ->
                    pendingLocalImageUri = localPath
                    showAttachDialog = true
                }.onFailure {
                    vm.showToast("Could not load selected photo.")
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val otherUid = conversation.memberIds.firstOrNull { it != myUid } ?: myUid
    val otherProfile = remember(state.users, otherUid) { state.users.firstOrNull { it.uid == otherUid } }
    val isGroup = conversation.type == "group"
    val headerTitle = if (isGroup) conversation.title.ifBlank { "Group chat" } else (otherProfile?.displayName?.ifBlank { null } ?: conversation.metaName(otherUid))
    val headerPhoto = resolveConversationPhotoUrl(
        conversationPhotoUrl = conversation.photoURL,
        isGroup = isGroup,
        otherUserPhotoUrl = otherProfile?.photoURL,
        metaPhotoUrl = conversation.metaPhoto(otherUid)
    )
    val isOnline = !isGroup && isRecentlyOnline(otherProfile?.lastSeen)
    val subtitle = when {
        isGroup -> "${conversation.memberIds.size} member${if (conversation.memberIds.size == 1) "" else "s"}"
        isOnline -> "Online"
        otherProfile?.lastSeen != null -> "Last seen ${formatRelativeTime(otherProfile.lastSeen)}"
        else -> "Direct chat"
    }

    val pinnedMsgs = remember(allMessages) { allMessages.filter { it.pinned && !it.deleted } }
    val filteredMessages = remember(allMessages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allMessages else allMessages.filter {
            !it.deleted && (it.text.lowercase().contains(q) || it.senderName.lowercase().contains(q))
        }
    }

    // Mark conversation and incoming messages as read automatically
    LaunchedEffect(conversation.id, allMessages.size, myUid) {
        if (myUid.isBlank()) return@LaunchedEffect
        vm.markConversationRead(conversation.id)
        val unreadIds = allMessages
            .filter { it.senderId != myUid && it.status != "read" && !it.deleted && !it.viewOnce }
            .map { it.id }
        if (unreadIds.isNotEmpty()) {
            vm.markMessagesRead(conversation.id, unreadIds)
        }
    }

    // Auto-scroll to latest message
    LaunchedEffect(allMessages.size, searchQuery) {
        if (searchQuery.isBlank() && allMessages.isNotEmpty()) {
            listState.animateScrollToItem(allMessages.lastIndex)
        }
    }

    val submitMessage: () -> Unit = {
        val clean = draft.trim()
        if (clean.isNotEmpty() && !isSending) {
            isSending = true
            val currentEdit = editingMsg
            if (currentEdit != null) {
                vm.editMessage(conversation.id, currentEdit.id, clean) { ok ->
                    isSending = false
                    if (ok) {
                        editingMsg = null
                        draft = ""
                    }
                }
            } else {
                val replySnapshot = replyTo
                val viewOnceSnapshot = viewOnce
                vm.sendTextMessage(conversation.id, clean, viewOnceSnapshot, replySnapshot) { ok ->
                    isSending = false
                    if (ok) {
                        replyTo = null
                        viewOnce = false
                        draft = ""
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
            .imePadding()
    ) {
        // WhatsApp-style Header
        Surface(color = extras.card, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chats", tint = extras.text)
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showInfoSheet = true }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("chat_header_info"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NenowaAvatar(
                        name = headerTitle,
                        photoUrl = headerPhoto,
                        size = 38.dp,
                        online = isOnline,
                        fallbackGroupIcon = isGroup
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isOnline) NenowaEmerald else extras.dim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    },
                    modifier = Modifier.testTag("chat_search_toggle")
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = if (showSearch) "Close search" else "Search messages",
                        tint = if (showSearch) NenowaPinkHighlight else extras.dim
                    )
                }
                IconButton(onClick = { scope.launch { vm.messagingRepo.toggleMute(conversation, myUid) } }) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsOff,
                        contentDescription = "Toggle mute",
                        tint = if (myUid in conversation.mutedBy) NenowaPinkHighlight else extras.dim
                    )
                }
                IconButton(
                    onClick = { showInfoSheet = true },
                    modifier = Modifier.testTag("chat_info_button")
                ) {
                    Icon(Icons.Filled.Info, contentDescription = "Chat info", tint = extras.dim)
                }
            }
        }

        // Collapsible in-chat search
        AnimatedVisibility(visible = showSearch) {
            Surface(color = extras.cardHover, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search in conversation...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = extras.dim) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = extras.dim)
                            }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("chat_search_input")
                )
            }
        }

        // Pinned message banner
        if (pinnedMsgs.isNotEmpty()) {
            val latestPin = pinnedMsgs.last()
            Surface(
                onClick = { showInfoSheet = true },
                color = extras.cardHover,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(16.dp))
                    Text(
                        text = latestPin.text.ifBlank { latestPin.type },
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (pinnedMsgs.size > 1) {
                        NenowaPillBadge("${pinnedMsgs.size}", extras.accent)
                    }
                }
            }
        }

        HorizontalDivider(color = extras.line)

        // Messages area with UiState
        when (val uiState = messagesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = extras.accent)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(uiState.message, style = MaterialTheme.typography.bodyMedium, color = NenowaRose)
                        OutlinedButton(onClick = { retryKey++ }) { Text("Retry") }
                    }
                }
            }
            is UiState.Success -> {
                if (filteredMessages.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (searchQuery.isNotBlank()) "No messages match \"$searchQuery\"." else "Say hi to start the conversation!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extras.dim
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(filteredMessages, key = { _, m -> m.id }) { index, msg ->
                            val dateLabel = formatChatDateHeader(msg.createdAt)
                            val prevDateLabel = if (index > 0) formatChatDateHeader(filteredMessages[index - 1].createdAt) else null
                            if (dateLabel != prevDateLabel) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = extras.cardHover,
                                        border = BorderStroke(1.dp, extras.line)
                                    ) {
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extras.dim,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            val liveSenderPhoto = remember(state.users, msg.senderId, msg.senderPhoto, conversation.memberMeta) {
                                val userPhoto = state.users.firstOrNull { it.uid == msg.senderId }?.photoURL
                                resolveSenderPhotoUrl(
                                    liveUserPhotoUrl = userPhoto?.ifBlank { null } ?: conversation.metaPhoto(msg.senderId),
                                    messageSenderPhotoUrl = msg.senderPhoto
                                )
                            }
                            MessageBubbleItem(
                                msg = msg,
                                mine = msg.senderId == myUid,
                                isGroup = isGroup,
                                senderPhotoUrl = liveSenderPhoto,
                                isSelected = selectedMsg?.id == msg.id,
                                starred = myUid in msg.starredBy,
                                onBubbleClick = {
                                    if (msg.viewOnce && !msg.consumed && msg.senderId != myUid && !msg.deleted) {
                                        scope.launch {
                                            vm.messagingRepo.consumeViewOnceText(conversation.id, msg.id, myUid)
                                                .onSuccess { revealedText = it }
                                                .onFailure { vm.showToast(friendlyErrorMessage(it)) }
                                        }
                                    } else if (!msg.deleted) {
                                        selectedMsg = if (selectedMsg?.id == msg.id) null else msg
                                    }
                                },
                                onReactionClick = { emoji ->
                                    scope.launch { vm.messagingRepo.toggleMessageReaction(conversation.id, msg, myUid, emoji) }
                                    selectedMsg = null
                                },
                                onReply = { replyTo = msg; editingMsg = null; selectedMsg = null },
                                onCopy = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Message", msg.text))
                                    vm.showToast("Copied message")
                                    selectedMsg = null
                                },
                                onPin = {
                                    scope.launch { vm.messagingRepo.togglePinMessage(conversation.id, msg) }
                                    selectedMsg = null
                                },
                                onStar = {
                                    scope.launch { vm.messagingRepo.toggleStarMessage(conversation.id, msg, myUid) }
                                    selectedMsg = null
                                },
                                onEdit = {
                                    editingMsg = msg
                                    replyTo = null
                                    draft = msg.text
                                    selectedMsg = null
                                },
                                onDelete = {
                                    vm.deleteMessage(conversation.id, msg.id)
                                    selectedMsg = null
                                },
                                onReport = {
                                    vm.submitReport("message", msg.id, "Reported message in ${conversation.id}")
                                    selectedMsg = null
                                },
                                onImageClick = { url -> previewImageUrl = url },
                                onOpenLink = { url ->
                                    safeHref(url)?.let { valid ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(valid)))
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Live media upload progress indicator with cancel
        if (state.isUploadingMedia) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                MediaUploadProgressCard(
                    progress = state.mediaUploadProgress,
                    stageLabel = state.mediaUploadStatus.ifBlank { "Uploading photo..." },
                    bytesLabel = state.mediaUploadBytesLabel,
                    compressionNote = state.mediaUploadCompressionNote,
                    onCancel = { vm.cancelMediaUpload() }
                )
            }
        }

        // Reply / Edit / View-Once disclosure bar
        if (replyTo != null || editingMsg != null || viewOnce) {
            Surface(color = extras.cardHover, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(if (viewOnce) NenowaPinkHighlight else extras.accent)
                    )
                    Text(
                        text = when {
                            editingMsg != null -> "Editing: ${editingMsg?.text}"
                            replyTo != null -> "Replying to ${replyTo?.senderName}: ${replyTo?.text?.ifBlank { replyTo?.type.orEmpty() }}"
                            else -> stringResource(R.string.view_once_notice)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (viewOnce) NenowaPinkHighlight else extras.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        when {
                            editingMsg != null -> { editingMsg = null; draft = "" }
                            replyTo != null -> replyTo = null
                            else -> viewOnce = false
                        }
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel action", tint = extras.dim)
                    }
                }
            }
        }

        // Expandable Emoji & Sticker picker drawer
        AnimatedVisibility(visible = showPicker) {
            Surface(color = extras.card, modifier = Modifier.fillMaxWidth().height(210.dp)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = pickerTab == "emoji",
                            onClick = { pickerTab = "emoji" },
                            label = { Text("Emoji") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        FilterChip(
                            selected = pickerTab == "sticker",
                            onClick = { pickerTab = "sticker" },
                            label = { Text("Stickers") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { showPicker = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close picker", tint = extras.dim)
                        }
                    }
                    if (pickerTab == "emoji") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(EMOJI_CATEGORIES.keys.toList()) { cat ->
                                FilterChip(
                                    selected = emojiCategory == cat,
                                    onClick = { emojiCategory = cat },
                                    label = { Text(cat) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(EMOJI_CATEGORIES[emojiCategory].orEmpty()) { em ->
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draft += em },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(em, style = MaterialTheme.typography.headlineSmall)
                                }
                            }
                        }
                    } else {
                        val allStickers = remember(state.stickerPacks) { state.stickerPacks.flatMap { it.stickers } }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(allStickers) { s ->
                                val sid = s["id"] as? String ?: "s"
                                val emoji = s["emoji"] as? String ?: "✨"
                                val label = s["label"] as? String ?: "Vibe"
                                val bg = s["bg"] as? String ?: "#7b22f5"
                                Surface(
                                    onClick = {
                                        vm.sendSticker(conversation.id, sid, emoji, label, bg)
                                        showPicker = false
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = parseHexColor(bg)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(emoji, style = MaterialTheme.typography.headlineSmall)
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer bar (or live voice recording bar)
        if (isRecordingVoice) {
            VoiceRecordingBar(
                elapsedSeconds = recordingSeconds,
                onCancel = {
                    voiceRecorder.cancel()
                    isRecordingVoice = false
                },
                onSend = {
                    isRecordingVoice = false
                    voiceRecorder.stopAndBuild()
                        .onSuccess { (file, durationSec) ->
                            vm.sendMediaMessage(
                                convId = conversation.id,
                                type = "voice",
                                mediaUrl = Uri.fromFile(file).toString(),
                                mediaName = "Voice message",
                                mediaMime = "audio/mp4",
                                mediaSize = file.length(),
                                mediaDuration = durationSec,
                                replyTo = replyTo,
                                context = context
                            )
                            replyTo = null
                        }
                        .onFailure { vm.showToast("Voice message could not be saved.") }
                }
            )
        } else {
            Surface(color = extras.card, tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = { showPicker = !showPicker }) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEmotions,
                            contentDescription = "Emoji and stickers",
                            tint = if (showPicker) NenowaPinkHighlight else extras.dim
                        )
                    }
                    IconButton(
                        onClick = {
                            filePicker.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.testTag("chat_attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = "Attach document, video, or audio",
                            tint = extras.dim
                        )
                    }
                    IconButton(
                        onClick = {
                            pendingLocalImageUri = null
                            showAttachDialog = true
                        },
                        modifier = Modifier.testTag("chat_attach_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = "Attach photo",
                            tint = extras.dim
                        )
                    }
                    Surface(
                        onClick = { if (editingMsg == null) viewOnce = !viewOnce },
                        shape = CircleShape,
                        color = if (viewOnce) NenowaPinkHighlight else extras.cardHover,
                        border = BorderStroke(1.dp, if (viewOnce) NenowaPinkHighlight else extras.line),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_view_once_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(32.dp)) {
                            Text(
                                text = "1",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (viewOnce) Color.White else extras.dim,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 4000) draft = it },
                        placeholder = {
                            Text(
                                when {
                                    editingMsg != null -> "Edit message..."
                                    viewOnce -> "View-once..."
                                    else -> "Message..."
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = CircleShape,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitMessage() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    if (draft.isBlank() && editingMsg == null) {
                        IconButton(
                            onClick = {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    startVoiceRecording()
                                } else {
                                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.testTag("chat_voice_record_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Record voice message",
                                tint = NenowaPinkHighlight
                            )
                        }
                    } else {
                        IconButton(
                            onClick = submitMessage,
                            enabled = draft.isNotBlank() && !isSending,
                            modifier = Modifier.testTag("chat_send_button")
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    color = NenowaPinkHighlight,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = if (draft.isNotBlank()) NenowaPinkHighlight else extras.dim
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfoSheet) {
        ChatInfoSheet(
            conversation = conversation,
            messages = allMessages,
            state = state,
            vm = vm,
            onSearchInChat = {
                showInfoSheet = false
                showSearch = true
            },
            onOpenConversation = { convId ->
                showInfoSheet = false
                onOpenConversation(convId)
            },
            onOpenDirectChat = { target ->
                showInfoSheet = false
                onOpenDirectChat(target)
            },
            onLeftGroup = {
                showInfoSheet = false
                onBack()
            },
            onDismiss = { showInfoSheet = false }
        )
    }

    revealedText?.let { secret ->
        AlertDialog(
            onDismissRequest = { revealedText = null },
            containerColor = extras.card,
            title = { Text("View-once message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(secret, style = MaterialTheme.typography.bodyLarge, color = extras.text)
                    Text(
                        "This message has been marked as opened and removed from storage. Once closed it cannot be reopened.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim
                    )
                }
            },
            confirmButton = {
                Button(onClick = { revealedText = null }) { Text("Close & expire") }
            }
        )
    }

    if (showAttachDialog) {
        var imageUrlInput by remember(pendingLocalImageUri) { mutableStateOf(pendingLocalImageUri.orEmpty()) }
        var captionInput by remember { mutableStateOf("") }
        val isLocal = imageUrlInput.startsWith("file://")
        AlertDialog(
            onDismissRequest = {
                showAttachDialog = false
                pendingLocalImageUri = null
            },
            containerColor = extras.card,
            title = { Text("Send Photo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick from gallery")
                    }
                    if (imageUrlInput.isNotBlank()) {
                        AsyncImage(
                            model = imageUrlInput,
                            contentDescription = "Photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(extras.bg)
                        )
                    }
                    if (!isLocal) {
                        OutlinedTextField(
                            value = imageUrlInput,
                            onValueChange = { if (it.length <= 600) imageUrlInput = it },
                            label = { Text("Image URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = captionInput,
                        onValueChange = { if (it.length <= 1000) captionInput = it },
                        label = { Text("Caption (optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val validUrl = imageUrlInput.trim()
                        if (validUrl.startsWith("https://") || validUrl.startsWith("http://") || validUrl.startsWith("file://")) {
                            vm.sendImageMessage(
                                convId = conversation.id,
                                mediaUrl = validUrl,
                                caption = captionInput.trim(),
                                mediaName = if (isLocal) "Gallery photo" else "Web photo",
                                replyTo = replyTo,
                                context = context
                            )
                            replyTo = null
                            showAttachDialog = false
                            pendingLocalImageUri = null
                        } else {
                            vm.showToast("Enter a valid HTTPS image URL or pick a photo.")
                        }
                    },
                    enabled = imageUrlInput.isNotBlank()
                ) {
                    Text("Send")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    showAttachDialog = false
                    pendingLocalImageUri = null
                }) { Text("Cancel") }
            }
        )
    }

    previewImageUrl?.let { url ->
        Dialog(
            onDismissRequest = { previewImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { previewImageUrl = null }
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = "Full-screen photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { previewImageUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close photo", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleItem(
    msg: ChatMessage,
    mine: Boolean,
    isGroup: Boolean,
    senderPhotoUrl: String = "",
    isSelected: Boolean,
    starred: Boolean,
    onBubbleClick: () -> Unit,
    onReactionClick: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onPin: () -> Unit,
    onStar: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onImageClick: (String) -> Unit = {},
    onOpenLink: (String) -> Unit = {}
) {
    val extras = LocalNenowaColors.current
    val metaTint = if (mine) Color.White.copy(alpha = 0.78f) else extras.dim
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (mine) 18.dp else 4.dp,
        bottomEnd = if (mine) 4.dp else 18.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!mine && isGroup) {
                NenowaAvatar(
                    name = msg.senderName.ifBlank { "Member" },
                    photoUrl = senderPhotoUrl,
                    size = 28.dp
                )
            }
            Surface(
                onClick = onBubbleClick,
                shape = bubbleShape,
                color = if (mine) Color.Transparent else extras.card,
                border = if (mine) null else BorderStroke(1.dp, extras.line),
                modifier = Modifier
                    .widthIn(max = if (!mine && isGroup) 272.dp else 300.dp)
                    .then(
                        if (mine) Modifier
                            .clip(bubbleShape)
                            .background(NenowaHotGradient) else Modifier
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (!mine && isGroup) {
                    Text(
                        text = msg.senderName.ifBlank { "Member" },
                        style = MaterialTheme.typography.labelSmall,
                        color = NenowaPinkHighlight,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                }
                if (msg.replyToPreview.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = if (mine) 0.25f else 0.18f))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(22.dp)
                                .clip(CircleShape)
                                .background(if (mine) Color.White else NenowaPinkHighlight)
                        )
                        Text(
                            text = "${msg.replyToSender}: ${msg.replyToPreview}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (mine) Color.White.copy(alpha = 0.9f) else extras.text.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                when {
                    msg.deleted -> Text(
                        text = "This message was deleted",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = metaTint
                    )
                    msg.viewOnce -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = if (mine) Color.White else NenowaPinkHighlight, modifier = Modifier.size(16.dp))
                            Text(
                                text = when {
                                    msg.consumed -> "Opened & expired"
                                    mine -> "View-once message sent"
                                    else -> "Tap to view once"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (mine) Color.White else extras.text,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    msg.type == "sticker" -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = parseHexColor(msg.stickerColor)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(msg.text, style = MaterialTheme.typography.displaySmall)
                                if (msg.stickerLabel.isNotBlank()) {
                                    Text(msg.stickerLabel, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }
                    msg.type == "image" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (msg.mediaUrl.isNotBlank()) {
                                AsyncImage(
                                    model = msg.mediaUrl,
                                    contentDescription = msg.text.ifBlank { msg.mediaName.ifBlank { "Shared photo" } },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .widthIn(min = 180.dp, max = 264.dp)
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black.copy(alpha = 0.2f))
                                        .clickable { onImageClick(msg.mediaUrl) }
                                )
                            }
                            if (msg.text.isNotBlank()) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (mine) Color.White else extras.text
                                )
                            }
                        }
                    }
                    msg.type == "voice" -> {
                        VoiceMessageBubbleContent(
                            mediaUrl = msg.mediaUrl,
                            mediaName = msg.mediaName,
                            durationSeconds = msg.mediaDuration,
                            mine = mine
                        )
                    }
                    msg.type == "video" || msg.type == "file" -> {
                        FileMessageBubbleContent(
                            mediaName = msg.mediaName,
                            mediaSize = msg.mediaSize,
                            mediaMime = msg.mediaMime,
                            isVideo = msg.type == "video",
                            mine = mine,
                            onOpen = {
                                if (msg.mediaUrl.isNotBlank()) {
                                    onOpenLink(msg.mediaUrl)
                                }
                            }
                        )
                    }
                    msg.type == "internal_ref" -> {
                        val refTitle = (msg.internalRef?.get("title") as? String) ?: msg.text
                        val refKind = (msg.internalRef?.get("kind") as? String) ?: "post"
                        Column {
                            NenowaPillBadge("Shared $refKind", if (mine) Color.White else extras.accent)
                            Spacer(Modifier.height(4.dp))
                            Text(refTitle, style = MaterialTheme.typography.titleSmall, color = if (mine) Color.White else extras.text)
                        }
                    }
                    else -> {
                        val detectedUrl = remember(msg.text, msg.linkPreview) {
                            (msg.linkPreview?.get("url") as? String)?.takeIf { it.isNotBlank() }
                                ?: extractFirstUrl(msg.text)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (mine) Color.White else extras.text
                            )
                            if (detectedUrl != null) {
                                val domain = (msg.linkPreview?.get("domain") as? String)?.takeIf { it.isNotBlank() }
                                    ?: urlDomainLabel(detectedUrl)
                                Surface(
                                    onClick = { onOpenLink(detectedUrl) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = if (mine) 0.24f else 0.35f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Link, contentDescription = null, tint = if (mine) Color.White else extras.accent, modifier = Modifier.size(16.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = domain,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (mine) Color.White else extras.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = detectedUrl,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = metaTint,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(Icons.Filled.OpenInNew, contentDescription = "Open link", tint = metaTint, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Meta row: pin, star, edited, clock, WhatsApp read receipts
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (msg.pinned) Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = metaTint, modifier = Modifier.size(11.dp))
                    if (starred) Icon(Icons.Filled.Star, contentDescription = "Starred", tint = metaTint, modifier = Modifier.size(11.dp))
                    if (msg.edited) Text("edited", style = MaterialTheme.typography.labelSmall, color = metaTint)
                    Text(formatClockTime(msg.createdAt), style = MaterialTheme.typography.labelSmall, color = metaTint)
                    if (mine && !msg.deleted) {
                        val isRead = msg.status == "read"
                        Icon(
                            imageVector = if (isRead) Icons.Filled.DoneAll else Icons.Filled.Done,
                            contentDescription = if (isRead) "Read" else "Sent",
                            tint = if (isRead) NenowaSky else metaTint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        }

        // Reaction chips
        if (msg.reactions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                msg.reactions.forEach { (emoji, uids) ->
                    Surface(
                        onClick = { onReactionClick(emoji) },
                        shape = CircleShape,
                        color = extras.cardHover,
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "$emoji ${uids.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.text,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Selection reaction & action bar
        AnimatedVisibility(visible = isSelected) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extras.cardHover,
                border = BorderStroke(1.dp, extras.line),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        QUICK_CHAT_REACTIONS.forEach { emoji ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable { onReactionClick(emoji) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onReply) { Icon(Icons.Filled.Reply, contentDescription = "Reply", tint = extras.text) }
                        if (msg.type == "text" && !msg.viewOnce) {
                            IconButton(onClick = onCopy) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = extras.text) }
                        }
                        IconButton(onClick = onPin) { Icon(Icons.Filled.PushPin, contentDescription = "Pin", tint = extras.text) }
                        IconButton(onClick = onStar) { Icon(Icons.Filled.Star, contentDescription = "Star", tint = extras.text) }
                        if (mine && !msg.viewOnce && msg.type == "text") {
                            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = extras.text) }
                        }
                        if (mine) {
                            IconButton(onClick = onDelete) { Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = NenowaRose) }
                        } else {
                            IconButton(onClick = onReport) { Icon(Icons.Filled.Flag, contentDescription = "Report", tint = NenowaRose) }
                        }
                    }
                }
            }
        }
    }
}
