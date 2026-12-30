package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Conversation
import com.example.data.UserProfile
import com.example.data.formatRelativeTime
import com.example.data.isRecentlyOnline
import com.example.data.resolveConversationPhotoUrl
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.copyPickedImageToInternal
import com.example.ui.components.isLocalDeviceMediaUri
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.launch

@Composable
fun MessagingScreen(
    selectedConvId: String?,
    onSelectConv: (String?) -> Unit,
    state: NenowaMainState,
    vm: NenowaViewModel
) {
    val extras = LocalNenowaColors.current
    val activeConv = state.conversations.firstOrNull { it.id == selectedConvId }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(extras.bg)) {
        val isWide = maxWidth >= 840.dp
        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(348.dp)
                        .fillMaxHeight()
                ) {
                    ConversationsListScreen(
                        selectedConvId = selectedConvId,
                        state = state,
                        vm = vm,
                        onOpenConversation = { onSelectConv(it) }
                    )
                }
                VerticalDivider(color = extras.line)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    if (activeConv != null) {
                        ChatThreadScreen(
                            conversation = activeConv,
                            state = state,
                            vm = vm,
                            onBack = { onSelectConv(null) },
                            onOpenDirectChat = { user -> vm.startDirectChat(user) { onSelectConv(it) } },
                            onOpenConversation = { convId -> onSelectConv(convId) },
                            showBackButton = false
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(shape = CircleShape, color = extras.cardHover, modifier = Modifier.size(72.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null, tint = extras.accent, modifier = Modifier.size(34.dp))
                                    }
                                }
                                Text("NENOWA Messages", style = MaterialTheme.typography.titleLarge, color = extras.text, fontWeight = FontWeight.Bold)
                                Text(
                                    "Select a chat, message a creator from Contacts, or join a public group.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extras.dim
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (activeConv != null) {
                BackHandler { onSelectConv(null) }
                ChatThreadScreen(
                    conversation = activeConv,
                    state = state,
                    vm = vm,
                    onBack = { onSelectConv(null) },
                    onOpenDirectChat = { user -> vm.startDirectChat(user) { onSelectConv(it) } },
                    onOpenConversation = { convId -> onSelectConv(convId) },
                    showBackButton = true
                )
            } else {
                ConversationsListScreen(
                    selectedConvId = null,
                    state = state,
                    vm = vm,
                    onOpenConversation = { onSelectConv(it) }
                )
            }
        }
    }
}

@Composable
private fun ConversationsListScreen(
    selectedConvId: String?,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onOpenConversation: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    val myUid = state.profile?.uid.orEmpty()

    var activeTab by remember { mutableStateOf("chats") } // chats, contacts, groups
    var chatFilter by remember { mutableStateOf("all") } // all, groups, muted, archived
    var contactFilter by remember { mutableStateOf("all") } // all, following
    var searchQuery by remember { mutableStateOf("") }
    var showNewGroup by remember { mutableStateOf(false) }

    val q = searchQuery.trim().lowercase()

    val filteredChats = remember(state.conversations, chatFilter, q, myUid, state.users) {
        state.conversations.filter { conv ->
            val archived = myUid in conv.archivedBy
            val muted = myUid in conv.mutedBy
            val matchesFilter = when (chatFilter) {
                "archived" -> archived
                "muted" -> muted && !archived
                "groups" -> conv.type == "group" && !archived
                else -> !archived
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            val otherUid = conv.memberIds.firstOrNull { it != myUid } ?: myUid
            val otherName = state.users.firstOrNull { it.uid == otherUid }?.displayName ?: conv.metaName(otherUid)
            val title = if (conv.type == "group") conv.title else otherName
            title.lowercase().contains(q) || conv.lastMessageText.lowercase().contains(q)
        }
    }

    val filteredContacts = remember(state.users, contactFilter, state.followingIds, q, myUid) {
        state.users.filter { u ->
            if (u.uid == myUid) return@filter false
            val matchesFollowing = contactFilter == "all" || u.uid in state.followingIds
            val matchesSearch = q.isEmpty() ||
                u.displayName.lowercase().contains(q) ||
                u.username.lowercase().contains(q)
            matchesFollowing && matchesSearch
        }.sortedByDescending { isRecentlyOnline(it.lastSeen) }
    }

    val joinedGroups = remember(state.conversations, q) {
        state.conversations.filter {
            it.type == "group" && (q.isEmpty() || it.title.lowercase().contains(q) || it.description.lowercase().contains(q))
        }
    }

    val discoverGroups = remember(state.publicGroups, myUid, q) {
        state.publicGroups.filter {
            myUid !in it.memberIds && (q.isEmpty() || it.title.lowercase().contains(q) || it.description.lowercase().contains(q))
        }
    }

    val tabs = listOf("chats" to "Chats", "contacts" to "Contacts", "groups" to "Groups")
    val selectedTabIndex = tabs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0)

    Scaffold(
        containerColor = extras.bg,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { activeTab = "contacts" },
                containerColor = NenowaPinkHighlight,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_new_chat")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "Start new chat")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Messages",
                    style = MaterialTheme.typography.headlineSmall,
                    color = extras.text,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    IconButton(onClick = { activeTab = "groups" }) {
                        Icon(Icons.Filled.Explore, contentDescription = "Discover public groups", tint = extras.accent)
                    }
                    IconButton(
                        onClick = { showNewGroup = true },
                        modifier = Modifier.testTag("new_group_button")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = "Create group chat", tint = extras.accent)
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        when (activeTab) {
                            "contacts" -> "Search contacts..."
                            "groups" -> "Search groups..."
                            else -> "Search chats or messages..."
                        }
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = extras.dim) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = extras.dim)
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .testTag("messages_search_input")
            )

            Spacer(Modifier.height(8.dp))

            // Primary 3-tab selector
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = extras.bg,
                contentColor = NenowaPinkHighlight
            ) {
                tabs.forEach { (key, label) ->
                    Tab(
                        selected = activeTab == key,
                        onClick = { activeTab = key },
                        text = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("messages_tab_$key")
                    )
                }
            }

            // Tab content
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (activeTab) {
                    "chats" -> {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val filters = listOf("all" to "All", "groups" to "Groups", "muted" to "Muted", "archived" to "Archived")
                                items(filters) { (key, label) ->
                                    FilterChip(
                                        selected = chatFilter == key,
                                        onClick = { chatFilter = key },
                                        label = { Text(label) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }
                        }
                        if (filteredChats.isEmpty()) {
                            item {
                                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = when (chatFilter) {
                                            "archived" -> "No archived chats."
                                            "muted" -> "No muted chats."
                                            "groups" -> "No group chats yet. Create one or browse Groups!"
                                            else -> "No conversations yet. Tap the compose button to message a creator!"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extras.dim
                                    )
                                }
                            }
                        }
                        items(filteredChats, key = { it.id }) { conv ->
                            ConversationRowCard(
                                conv = conv,
                                myUid = myUid,
                                isSelected = conv.id == selectedConvId,
                                unreadCount = state.unreadCountFor(conv),
                                otherUser = conv.memberIds.firstOrNull { it != myUid }?.let { oid -> state.users.firstOrNull { it.uid == oid } },
                                onClick = { onOpenConversation(conv.id) }
                            )
                        }
                    }

                    "contacts" -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = contactFilter == "all",
                                    onClick = { contactFilter = "all" },
                                    label = { Text("All (${state.users.count { it.uid != myUid }})") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                                FilterChip(
                                    selected = contactFilter == "following",
                                    onClick = { contactFilter = "following" },
                                    label = { Text("Following") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                        item {
                            Surface(
                                onClick = { showNewGroup = true },
                                shape = RoundedCornerShape(16.dp),
                                color = extras.cardHover,
                                border = BorderStroke(1.dp, extras.accent.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(shape = CircleShape, color = extras.accent.copy(alpha = 0.2f), modifier = Modifier.size(42.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = extras.accent)
                                        }
                                    }
                                    Column {
                                        Text("New Group Chat", style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.SemiBold)
                                        Text("Invite creators to collaborate together", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                                    }
                                }
                            }
                        }
                        if (filteredContacts.isEmpty()) {
                            item {
                                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Filled.PersonSearch, contentDescription = null, tint = extras.dim)
                                        Text("No contacts match your filter yet.", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                                    }
                                }
                            }
                        }
                        items(filteredContacts, key = { it.uid }) { user ->
                            ContactRowCard(
                                user = user,
                                onMessageClick = { vm.startDirectChat(user) { onOpenConversation(it) } }
                            )
                        }
                    }

                    "groups" -> {
                        item {
                            Surface(
                                onClick = { showNewGroup = true },
                                shape = RoundedCornerShape(16.dp),
                                color = extras.cardHover,
                                border = BorderStroke(1.dp, NenowaPinkHighlight.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(shape = CircleShape, color = NenowaPinkHighlight.copy(alpha = 0.18f), modifier = Modifier.size(42.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = NenowaPinkHighlight)
                                        }
                                    }
                                    Column {
                                        Text("Create New Group", style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.SemiBold)
                                        Text("Start a private or public creator room", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                                    }
                                }
                            }
                        }
                        if (joinedGroups.isNotEmpty()) {
                            item {
                                Text("Your Groups", style = MaterialTheme.typography.labelLarge, color = extras.accent, modifier = Modifier.padding(top = 6.dp))
                            }
                            items(joinedGroups, key = { "jg_${it.id}" }) { g ->
                                ConversationRowCard(
                                    conv = g,
                                    myUid = myUid,
                                    isSelected = g.id == selectedConvId,
                                    unreadCount = state.unreadCountFor(g),
                                    otherUser = null,
                                    onClick = { onOpenConversation(g.id) }
                                )
                            }
                        }
                        item {
                            HorizontalDivider(color = extras.line, modifier = Modifier.padding(vertical = 4.dp))
                            Text("Discover Public Groups", style = MaterialTheme.typography.labelLarge, color = extras.accent)
                        }
                        if (discoverGroups.isEmpty()) {
                            item {
                                Text("No new public groups to join right now.", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                            }
                        }
                        items(discoverGroups, key = { "dg_${it.id}" }) { g ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = extras.card,
                                border = BorderStroke(1.dp, extras.line),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    NenowaAvatar(
                                        name = g.title.ifBlank { "Group" },
                                        photoUrl = g.photoURL,
                                        size = 44.dp,
                                        fallbackGroupIcon = true
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(g.title.ifBlank { "Group" }, style = MaterialTheme.typography.titleSmall, color = extras.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${g.memberIds.size} member${if (g.memberIds.size == 1) "" else "s"}" +
                                                if (g.description.isNotBlank()) " · ${g.description}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = extras.dim,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(onClick = { vm.joinPublicGroup(g) { onOpenConversation(it) } }) {
                                        Text("Join")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewGroup) {
        CreateGroupDialog(
            users = state.users.filter { it.uid != myUid },
            onDismiss = { showNewGroup = false },
            onError = { vm.showToast(it) },
            onCreate = { title, desc, vis, photoUrl, selected ->
                showNewGroup = false
                vm.createGroup(title, desc, vis, selected, photoUrl, context = context) { onOpenConversation(it) }
            }
        )
    }
}

@Composable
private fun ConversationRowCard(
    conv: Conversation,
    myUid: String,
    isSelected: Boolean,
    unreadCount: Int,
    otherUser: UserProfile?,
    onClick: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val isGroup = conv.type == "group"
    val otherUid = conv.memberIds.firstOrNull { it != myUid } ?: myUid
    val title = if (isGroup) conv.title.ifBlank { "Group chat" } else (otherUser?.displayName?.ifBlank { null } ?: conv.metaName(otherUid))
    val photo = resolveConversationPhotoUrl(
        conversationPhotoUrl = conv.photoURL,
        isGroup = isGroup,
        otherUserPhotoUrl = otherUser?.photoURL,
        metaPhotoUrl = conv.metaPhoto(otherUid)
    )
    val online = !isGroup && isRecentlyOnline(otherUser?.lastSeen)
    val isMuted = myUid in conv.mutedBy
    val isArchived = myUid in conv.archivedBy
    val outgoing = conv.lastMessageSenderId == myUid && conv.lastMessageText.isNotBlank()

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) extras.cardHover else extras.card,
        border = BorderStroke(1.dp, if (isSelected) NenowaPinkHighlight.copy(alpha = 0.65f) else extras.line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("conv_item_${conv.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NenowaAvatar(
                name = title,
                photoUrl = photo,
                size = 48.dp,
                online = online,
                fallbackGroupIcon = isGroup
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isGroup) {
                            Surface(shape = CircleShape, color = extras.accent.copy(alpha = 0.16f)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(Icons.Filled.Group, contentDescription = null, tint = extras.accent, modifier = Modifier.size(11.dp))
                                    Text("${conv.memberIds.size}", style = MaterialTheme.typography.labelSmall, color = extras.accent)
                                }
                            }
                        }
                    }
                    Text(
                        text = formatRelativeTime(conv.lastMessageAt ?: conv.updatedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (outgoing) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = "Sent",
                            tint = NenowaSky,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = conv.lastMessageText.ifBlank { "Tap to start chatting" },
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isMuted) {
                        Icon(Icons.Filled.NotificationsOff, contentDescription = "Muted", tint = extras.dim, modifier = Modifier.size(14.dp))
                    }
                    if (isArchived) {
                        Icon(Icons.Filled.Archive, contentDescription = "Archived", tint = extras.dim, modifier = Modifier.size(14.dp))
                    }
                    if (unreadCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = NenowaPinkHighlight,
                            modifier = Modifier.testTag("conv_unread_${conv.id}")
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else "$unreadCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactRowCard(
    user: UserProfile,
    onMessageClick: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val online = isRecentlyOnline(user.lastSeen)
    Surface(
        onClick = onMessageClick,
        shape = RoundedCornerShape(16.dp),
        color = extras.card,
        border = BorderStroke(1.dp, extras.line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contact_item_${user.uid}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NenowaAvatar(name = user.displayName, photoUrl = user.photoURL, size = 46.dp, online = online)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = user.displayName.ifBlank { "Creator" },
                        style = MaterialTheme.typography.titleSmall,
                        color = extras.text,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (user.verified) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = NenowaVerifiedBlue, modifier = Modifier.size(15.dp))
                    }
                }
                Text(
                    text = buildString {
                        if (user.username.isNotBlank()) append("@${user.username}")
                        if (online) {
                            if (isNotEmpty()) append(" · ")
                            append("Online")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (online) NenowaEmerald else extras.dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (user.bio.isNotBlank()) {
                    Text(
                        text = user.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            NenowaPillBadge("Message", extras.accent)
        }
    }
}

@Composable
private fun CreateGroupDialog(
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    onCreate: (String, String, String, String, List<UserProfile>) -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var photoUrl by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("private") }
    var isCopyingIcon by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }

    val iconPicker = rememberLauncherForActivityResult(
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
                    photoUrl = localUri
                }.onFailure {
                    onError("Could not load selected group icon.")
                }
                isCopyingIcon = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.card,
        title = { Text("Create Group Chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(enabled = !isCopyingIcon) {
                                iconPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        NenowaAvatar(
                            name = title.ifBlank { "Group" },
                            photoUrl = photoUrl,
                            size = 64.dp,
                            fallbackGroupIcon = true
                        )
                        Surface(
                            shape = CircleShape,
                            color = NenowaPinkHighlight,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Choose group icon",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                iconPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isCopyingIcon,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("create_group_pick_icon_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isCopyingIcon) "Loading..." else "Choose Icon")
                        }
                        if (photoUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = { photoUrl = "" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("create_group_remove_icon_button")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove icon", tint = NenowaRose, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Remove", color = NenowaRose)
                            }
                        }
                    }
                }
                if (isLocalDeviceMediaUri(photoUrl)) {
                    Text(
                        text = "Group icon is stored on this device. Paste an HTTPS URL for cross-device display.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim
                    )
                }
                OutlinedTextField(
                    value = photoUrl,
                    onValueChange = { if (it.length <= 500) photoUrl = it },
                    label = { Text("Group icon URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { if (it.length <= 300) desc = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visibility == "private",
                        onClick = { visibility = "private" },
                        label = { Text("Private") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = visibility == "public",
                        onClick = { visibility = "public" },
                        label = { Text("Public") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
                if (users.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.heightIn(max = 160.dp)) {
                        items(users, key = { it.uid }) { u ->
                            val checked = u.uid in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { if (checked) selected.remove(u.uid) else selected.add(u.uid) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { if (checked) selected.remove(u.uid) else selected.add(u.uid) }
                                )
                                NenowaAvatar(name = u.displayName, photoUrl = u.photoURL, size = 30.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(u.displayName, style = MaterialTheme.typography.bodyMedium, color = extras.text)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, desc, visibility, photoUrl.trim(), users.filter { it.uid in selected }) },
                enabled = title.isNotBlank() && !isCopyingIcon
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
