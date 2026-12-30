package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.UserProfile
import com.example.data.formatClockTime
import com.example.data.formatRelativeTime
import com.example.data.friendlyErrorMessage
import com.example.data.isRecentlyOnline
import com.example.data.resolveConversationPhotoUrl
import com.example.ui.components.MediaUploadProgressCard
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.copyPickedImageToInternal
import com.example.ui.components.isLocalDeviceMediaUri
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaRose
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInfoSheet(
    conversation: Conversation,
    messages: List<ChatMessage>,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onOpenDirectChat: (UserProfile) -> Unit,
    onLeftGroup: () -> Unit,
    onDismiss: () -> Unit,
    onSearchInChat: () -> Unit = {},
    onOpenConversation: (String) -> Unit = {}
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val myUid = state.profile?.uid.orEmpty()
    val isGroup = conversation.type == "group"
    val isGroupAdmin = isGroup && myUid in conversation.adminIds
    val isMuted = myUid in conversation.mutedBy
    val isArchived = myUid in conversation.archivedBy

    val otherUid = conversation.memberIds.firstOrNull { it != myUid } ?: myUid
    val otherProfile = remember(state.users, otherUid) { state.users.firstOrNull { it.uid == otherUid } }
    val displayTitle = if (isGroup) conversation.title.ifBlank { "Group chat" } else (otherProfile?.displayName?.ifBlank { null } ?: conversation.metaName(otherUid))
    val displayPhoto = resolveConversationPhotoUrl(
        conversationPhotoUrl = conversation.photoURL,
        isGroup = isGroup,
        otherUserPhotoUrl = otherProfile?.photoURL,
        metaPhotoUrl = conversation.metaPhoto(otherUid)
    )
    val dmOnline = !isGroup && isRecentlyOnline(otherProfile?.lastSeen)

    var showEditGroup by remember { mutableStateOf(false) }
    var editTitle by remember(conversation.id, conversation.title) { mutableStateOf(conversation.title) }
    var editDesc by remember(conversation.id, conversation.description) { mutableStateOf(conversation.description) }
    var editPhotoUrl by remember(conversation.id, conversation.photoURL) { mutableStateOf(conversation.photoURL) }
    var editVisibility by remember(conversation.id, conversation.visibility) { mutableStateOf(conversation.visibility.ifBlank { "private" }) }
    var isCopyingIcon by remember { mutableStateOf(false) }
    var showAddMembers by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var highlightTab by remember { mutableStateOf("pinned") }

    val groupIconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isCopyingIcon = true
            scope.launch {
                copyPickedImageToInternal(
                    context = context,
                    sourceUri = uri,
                    folderName = "group_icons",
                    filePrefix = "group"
                ).onSuccess { localUri ->
                    editPhotoUrl = localUri
                    showEditGroup = true
                    vm.showToast("Group icon selected. Tap Save to apply.")
                }.onFailure {
                    vm.showToast("Could not load selected group icon.")
                }
                isCopyingIcon = false
            }
        }
    }

    val pinnedMsgs = remember(messages) { messages.filter { it.pinned && !it.deleted } }
    val starredMsgs = remember(messages, myUid) { messages.filter { myUid in it.starredBy && !it.deleted } }
    val commonGroups = remember(state.conversations, myUid, otherUid, isGroup) {
        if (isGroup || otherUid == myUid) emptyList()
        else state.conversations.filter { it.type == "group" && myUid in it.memberIds && otherUid in it.memberIds }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extras.card
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_info_sheet"),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // WhatsApp-style Hero header
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.then(
                            if (isGroupAdmin) {
                                Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(enabled = !isCopyingIcon) {
                                        groupIconPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("chat_info_group_icon_button")
                            } else Modifier
                        )
                    ) {
                        NenowaAvatar(
                            name = displayTitle,
                            photoUrl = if (showEditGroup && isGroup) editPhotoUrl else displayPhoto,
                            size = 88.dp,
                            online = dmOnline,
                            fallbackGroupIcon = isGroup
                        )
                        if (isGroupAdmin) {
                            Surface(
                                shape = CircleShape,
                                color = NenowaPinkHighlight,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = "Change group icon",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = extras.text,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isGroup && otherProfile?.verified == true) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Verified user",
                                tint = NenowaVerifiedBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (isGroup) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NenowaPillBadge(
                                label = if (conversation.visibility == "public") "Public group" else "Private group",
                                color = if (conversation.visibility == "public") NenowaEmerald else extras.accent
                            )
                            Text(
                                text = "Group · ${conversation.memberIds.size} member${if (conversation.memberIds.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.dim
                            )
                        }
                    } else {
                        val username = otherProfile?.username?.ifBlank { null } ?: conversation.metaUsername(otherUid)
                        val presence = when {
                            dmOnline -> "Online now"
                            otherProfile?.lastSeen != null -> "Last seen ${formatRelativeTime(otherProfile.lastSeen)}"
                            else -> "Direct message"
                        }
                        Text(
                            text = buildString {
                                if (username.isNotBlank()) append("@$username · ")
                                append(presence)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (dmOnline) NenowaEmerald else extras.dim
                        )
                    }
                }
            }

            // WhatsApp-style Quick Action Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InfoActionTile(
                        icon = Icons.Filled.Search,
                        label = "Search",
                        onClick = onSearchInChat,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_info_search_button")
                    )
                    InfoActionTile(
                        icon = if (isMuted) Icons.Filled.Notifications else Icons.Filled.NotificationsOff,
                        label = if (isMuted) "Unmute" else "Mute",
                        active = isMuted,
                        onClick = {
                            scope.launch {
                                vm.messagingRepo.toggleMute(conversation, myUid)
                                    .onSuccess { vm.showToast(if (isMuted) "Notifications unmuted" else "Chat muted") }
                                    .onFailure { vm.showToast(friendlyErrorMessage(it)) }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_info_mute_button")
                    )
                    InfoActionTile(
                        icon = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                        label = if (isArchived) "Unarchive" else "Archive",
                        active = isArchived,
                        onClick = {
                            scope.launch {
                                vm.messagingRepo.toggleArchive(conversation, myUid)
                                    .onSuccess { vm.showToast(if (isArchived) "Moved to inbox" else "Chat archived") }
                                    .onFailure { vm.showToast(friendlyErrorMessage(it)) }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_info_archive_button")
                    )
                    if (isGroupAdmin) {
                        InfoActionTile(
                            icon = Icons.Filled.GroupAdd,
                            label = "Add",
                            onClick = { showAddMembers = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_info_quick_add_button")
                        )
                    }
                }
            }

            // About / Description card
            val aboutText = if (isGroup) conversation.description else otherProfile?.bio.orEmpty()
            if (aboutText.isNotBlank() || isGroup) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extras.cardHover,
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isGroup) "Description" else "About",
                                style = MaterialTheme.typography.labelLarge,
                                color = extras.accent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = aboutText.ifBlank { "No description added yet." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (aboutText.isNotBlank()) extras.text else extras.dim
                            )
                        }
                    }
                }
            }

            // Media, Links & Docs gallery tabs
            item {
                ChatMediaLinksDocsSection(messages = messages)
            }

            // Security & Privacy info card
            item {
                ChatSecurityBadgeRow()
            }

            // Group admin edit panel (with cancellable icon upload progress)
            if (isGroupAdmin) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extras.cardHover,
                        border = BorderStroke(1.dp, extras.line),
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, tint = extras.accent, modifier = Modifier.size(18.dp))
                                    Text("Group Settings", style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { showEditGroup = !showEditGroup }) {
                                    Text(if (showEditGroup) "Hide" else "Edit")
                                }
                            }
                            if (state.isUploadingMedia) {
                                MediaUploadProgressCard(
                                    progress = state.mediaUploadProgress,
                                    stageLabel = state.mediaUploadStatus.ifBlank { "Uploading group icon..." },
                                    bytesLabel = state.mediaUploadBytesLabel,
                                    compressionNote = state.mediaUploadCompressionNote,
                                    onCancel = { vm.cancelMediaUpload() }
                                )
                            }
                            if (showEditGroup) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    NenowaAvatar(
                                        name = editTitle.ifBlank { displayTitle },
                                        photoUrl = editPhotoUrl,
                                        size = 60.dp,
                                        fallbackGroupIcon = true
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                groupIconPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            enabled = !isCopyingIcon && !state.isUploadingMedia,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .testTag("group_icon_upload_button")
                                        ) {
                                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isCopyingIcon) "Loading..." else "Upload Group Icon")
                                        }
                                        if (editPhotoUrl.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = { editPhotoUrl = "" },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("group_icon_remove_button")
                                            ) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove group icon", tint = NenowaRose, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Remove Icon", color = NenowaRose)
                                            }
                                        }
                                    }
                                }
                                if (isLocalDeviceMediaUri(editPhotoUrl)) {
                                    Text(
                                        text = "Group icon will compress & upload automatically when you tap Save (when cloud storage keys are configured).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.dim
                                    )
                                }
                                OutlinedTextField(
                                    value = editPhotoUrl,
                                    onValueChange = { if (it.length <= 500) editPhotoUrl = it },
                                    label = { Text("Group icon URL (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = editTitle,
                                    onValueChange = { if (it.length <= 80) editTitle = it },
                                    label = { Text("Group name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = editDesc,
                                    onValueChange = { if (it.length <= 300) editDesc = it },
                                    label = { Text("Description") },
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = editVisibility == "private",
                                        onClick = { editVisibility = "private" },
                                        label = { Text("Private") },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                    FilterChip(
                                        selected = editVisibility == "public",
                                        onClick = { editVisibility = "public" },
                                        label = { Text("Public") },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Button(
                                        onClick = {
                                            vm.updateGroupInfo(
                                                conv = conversation,
                                                title = editTitle,
                                                desc = editDesc,
                                                visibility = editVisibility,
                                                photoURL = editPhotoUrl.trim(),
                                                context = context
                                            )
                                            showEditGroup = false
                                        },
                                        enabled = editTitle.isNotBlank() && !isCopyingIcon && !state.isUploadingMedia,
                                        modifier = Modifier.testTag("group_settings_save_button")
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Group Invite Link card
            if (isGroup) {
                item {
                    GroupInviteLinkCard(
                        groupId = conversation.id,
                        groupTitle = displayTitle,
                        onCopied = { vm.showToast("Invite link copied") }
                    )
                }
            }

            // Members section with admin action menu
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Group, contentDescription = null, tint = extras.accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isGroup) "${conversation.memberIds.size} member${if (conversation.memberIds.size == 1) "" else "s"}" else "Participants",
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.text,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (isGroupAdmin) {
                        TextButton(
                            onClick = { showAddMembers = true },
                            modifier = Modifier.testTag("chat_info_add_members")
                        ) {
                            Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
            }

            items(conversation.memberIds, key = { "member_$it" }) { memberUid ->
                val user = state.users.firstOrNull { it.uid == memberUid }
                val memberName = when {
                    memberUid == myUid -> "You (${state.profile?.displayName ?: "Me"})"
                    user != null -> user.displayName.ifBlank { conversation.metaName(memberUid) }
                    else -> conversation.metaName(memberUid)
                }
                val memberPhoto = user?.photoURL?.ifBlank { null } ?: conversation.metaPhoto(memberUid)
                val memberUsername = user?.username?.ifBlank { null } ?: conversation.metaUsername(memberUid)
                val memberIsAdmin = isGroup && memberUid in conversation.adminIds
                val memberOnline = memberUid != myUid && isRecentlyOnline(user?.lastSeen)
                var showMemberMenu by remember { mutableStateOf(false) }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extras.cardHover,
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NenowaAvatar(name = memberName, photoUrl = memberPhoto, size = 40.dp, online = memberOnline)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = memberName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extras.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (memberIsAdmin) {
                                    NenowaPillBadge("Group Admin", NenowaEmerald)
                                }
                            }
                            if (memberUsername.isNotBlank()) {
                                Text(
                                    text = "@$memberUsername",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.dim
                                )
                            }
                        }
                        if (memberUid != myUid && (user != null || isGroupAdmin)) {
                            Box {
                                IconButton(
                                    onClick = { showMemberMenu = true },
                                    modifier = Modifier.testTag("member_actions_$memberUid")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "Member actions", tint = extras.dim)
                                }
                                DropdownMenu(
                                    expanded = showMemberMenu,
                                    onDismissRequest = { showMemberMenu = false }
                                ) {
                                    if (isGroup && user != null) {
                                        DropdownMenuItem(
                                            text = { Text("Message $memberName") },
                                            leadingIcon = { Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null) },
                                            onClick = {
                                                showMemberMenu = false
                                                onOpenDirectChat(user)
                                            }
                                        )
                                    }
                                    if (isGroupAdmin) {
                                        DropdownMenuItem(
                                            text = { Text(if (memberIsAdmin) "Dismiss as Admin" else "Make Group Admin") },
                                            leadingIcon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = NenowaEmerald) },
                                            onClick = {
                                                showMemberMenu = false
                                                vm.toggleGroupAdmin(conversation, memberUid)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Remove from group", color = NenowaRose) },
                                            leadingIcon = { Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = NenowaRose) },
                                            onClick = {
                                                showMemberMenu = false
                                                vm.removeGroupMember(conversation, memberUid)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Groups in Common (for direct messages)
            if (commonGroups.isNotEmpty()) {
                item {
                    CommonGroupsSection(
                        commonGroups = commonGroups,
                        onOpenGroup = onOpenConversation
                    )
                }
            }

            // Pinned & Starred messages section
            item {
                HorizontalDivider(color = extras.line, modifier = Modifier.padding(vertical = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = highlightTab == "pinned",
                        onClick = { highlightTab = "pinned" },
                        leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Pinned (${pinnedMsgs.size})") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = highlightTab == "starred",
                        onClick = { highlightTab = "starred" },
                        leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Starred (${starredMsgs.size})") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            val previewList = if (highlightTab == "pinned") pinnedMsgs else starredMsgs
            if (previewList.isEmpty()) {
                item {
                    Text(
                        text = if (highlightTab == "pinned") "No pinned messages in this chat yet." else "Star important messages to find them quickly here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            } else {
                items(previewList.take(20), key = { "${highlightTab}_${it.id}" }) { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extras.cardHover,
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(msg.senderName.ifBlank { "Member" }, style = MaterialTheme.typography.labelMedium, color = NenowaPinkHighlight)
                                Text(formatClockTime(msg.createdAt), style = MaterialTheme.typography.labelSmall, color = extras.dim)
                            }
                            Text(
                                text = when {
                                    msg.viewOnce -> "View-once message"
                                    msg.type == "sticker" -> "${msg.text} ${msg.stickerLabel}"
                                    else -> msg.text.ifBlank { msg.type }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.text,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Danger Zone (Report & Leave Group)
            item {
                HorizontalDivider(color = extras.line, modifier = Modifier.padding(vertical = 4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { showReportDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = extras.cardHover,
                        border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_info_report_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = NenowaRose, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (isGroup) "Report $displayTitle" else "Report ${displayTitle}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NenowaRose,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (isGroup) {
                        Surface(
                            onClick = { showLeaveConfirm = true },
                            shape = RoundedCornerShape(14.dp),
                            color = NenowaRose.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_info_leave_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = NenowaRose, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Exit group",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NenowaRose,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMembers) {
        val candidates = state.users.filter { it.uid !in conversation.memberIds }
        val selectedIds = remember { mutableStateListOf<String>() }
        AlertDialog(
            onDismissRequest = { showAddMembers = false },
            containerColor = extras.card,
            title = { Text("Add Members") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                    if (candidates.isEmpty()) {
                        item {
                            Text("All available creators are already in this group.", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                        }
                    }
                    items(candidates, key = { it.uid }) { u ->
                        val checked = u.uid in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { if (checked) selectedIds.remove(u.uid) else selectedIds.add(u.uid) }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (checked) selectedIds.remove(u.uid) else selectedIds.add(u.uid) }
                            )
                            NenowaAvatar(name = u.displayName, photoUrl = u.photoURL, size = 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(u.displayName, style = MaterialTheme.typography.bodyMedium, color = extras.text)
                                Text("@${u.username}", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.addGroupMembers(conversation, candidates.filter { it.uid in selectedIds })
                        showAddMembers = false
                    },
                    enabled = selectedIds.isNotEmpty()
                ) {
                    Text("Add (${selectedIds.size})")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddMembers = false }) { Text("Cancel") }
            }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = extras.card,
            title = { Text("Report $displayTitle") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(400) },
                    label = { Text("Reason") },
                    placeholder = { Text("Describe the issue...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = reason.trim().length >= 3,
                    onClick = {
                        val targetType = if (isGroup) "message" else "user"
                        val targetId = if (isGroup) conversation.id else otherUid
                        vm.submitReport(targetType, targetId, reason.trim())
                        showReportDialog = false
                    }
                ) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            containerColor = extras.card,
            title = { Text("Exit group?") },
            text = {
                Text(
                    "You will stop receiving messages from ${displayTitle}. If you are the only admin, another member will be promoted automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extras.dim
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirm = false
                        vm.leaveGroup(conversation) { onLeftGroup() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NenowaRose)
                ) {
                    Text("Exit")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showLeaveConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InfoActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    destructive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    val tint = when {
        destructive -> NenowaRose
        active -> NenowaPinkHighlight
        else -> extras.text
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) NenowaPinkHighlight.copy(alpha = 0.14f) else extras.cardHover,
        border = BorderStroke(1.dp, if (destructive) NenowaRose.copy(alpha = 0.4f) else extras.line),
        modifier = modifier.height(64.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
        }
    }
}
