package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Badge
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InternalRefData
import com.example.data.UserProfile
import com.example.data.formatCompactCount
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.PostCard
import com.example.ui.theme.AdminAccent
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaBadgeRed
import com.example.ui.theme.NenowaCtaGradient
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaIndigo
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRingGradient
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaViolet
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel

private data class MenuShortcutItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val badgeCount: Int = 0
)

@Composable
fun MenuHubScreen(
    state: NenowaMainState,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    val me = state.profile

    val ecosystemItems = remember(state.totalUnreadMessages, state.activeLiveCount, state.savedIds.size) {
        listOf(
            MenuShortcutItem("media", "Media", "Videos, Reels & Photos", Icons.Filled.PhotoLibrary, NenowaPinkHighlight),
            MenuShortcutItem("watch", "Short Videos", "Immersive Reels Feed", Icons.Filled.PlayArrow, NenowaViolet),
            MenuShortcutItem("discover", "Discover", "Trends & Creators", Icons.Filled.Explore, NenowaSky),
            MenuShortcutItem("marketplace", "Marketplace", "Buy & Sell (UGX)", Icons.Filled.Storefront, NenowaAmber),
            MenuShortcutItem("opportunities", "Jobs", "Gigs & Opportunities", Icons.Filled.Work, NenowaIndigo),
            MenuShortcutItem("agriculture", "Agriculture", "Produce & Farm Hub", Icons.Filled.Agriculture, NenowaEmerald),
            MenuShortcutItem("communities", "Communities", "Groups & Circles", Icons.Filled.Groups, NenowaViolet),
            MenuShortcutItem("music", "Music", "Tracks & Beats", Icons.Filled.MusicNote, NenowaPinkHighlight),
            MenuShortcutItem("live", "Live", "Broadcasts & Rooms", Icons.Filled.Sensors, NenowaRose, state.activeLiveCount),
            MenuShortcutItem("learning", "Learning", "Guides & Workshops", Icons.Filled.School, NenowaSky),
            MenuShortcutItem("events", "Events", "Meetups & Shows", Icons.Filled.Event, NenowaAmber),
            MenuShortcutItem("messages", "Messages", "Chats & Voice Notes", Icons.Filled.ChatBubble, NenowaEmerald, state.totalUnreadMessages),
            MenuShortcutItem("saved", "Saved", "${state.savedIds.size} bookmarked", Icons.Filled.Bookmark, NenowaViolet),
            MenuShortcutItem("wallet", "Wallet", "UGX & MobiPay", Icons.Filled.AccountBalanceWallet, NenowaEmerald),
            MenuShortcutItem("studio", "Creator Studio", "Analytics & Posts", Icons.Filled.Analytics, NenowaIndigo)
        )
    }.filter { state.isPageEnabled(it.route) || state.isAdmin }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("menu_hub_screen"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Menu",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = extras.text
                )
                IconButton(
                    onClick = { onNavigate("explore") },
                    modifier = Modifier.testTag("menu_search_button")
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Search Nenowa", tint = extras.text)
                }
            }
        }

        // Profile shortcut card
        item {
            Surface(
                onClick = { onNavigate("profile") },
                shape = RoundedCornerShape(18.dp),
                color = extras.card,
                border = BorderStroke(1.dp, extras.line),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("menu_profile_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NenowaAvatar(
                        name = me?.displayName ?: "You",
                        photoUrl = me?.photoURL.orEmpty(),
                        size = 48.dp,
                        online = true,
                        ringGradient = NenowaRingGradient
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = me?.displayName?.ifBlank { "Creator" } ?: "Creator",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = extras.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (me?.verified == true) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Verified",
                                    tint = NenowaVerifiedBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = "@${me?.username?.ifBlank { "nenowa" } ?: "nenowa"} · View profile",
                            style = MaterialTheme.typography.bodySmall,
                            color = NenowaPinkHighlight
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = extras.dim)
                }
            }
        }

        // PANZ AI Featured Assistant Card
        if (state.isPageEnabled("panz") || state.isAdmin) {
            item {
                Surface(
                    onClick = { onNavigate("panz") },
                    shape = RoundedCornerShape(18.dp),
                    color = extras.card,
                    border = BorderStroke(1.dp, extras.accent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_panz_ai_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = extras.accent.copy(alpha = 0.14f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = "PANZ AI",
                                        tint = extras.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PANZ AI",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = extras.text
                                )
                                Text(
                                    text = "Think. Create. Discover. · Chat, Images & Prompts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.dim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = extras.accent)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onNavigate("panz") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) {
                                Text("Chat", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onNavigate("panz/images") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Images", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onNavigate("panz/prompts") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Prompts", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // 2-column ecosystem shortcuts grid
        item {
            Text(
                text = "Explore Ecosystem",
                style = MaterialTheme.typography.titleSmall,
                color = extras.dim,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        items(ecosystemItems.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { item ->
                    Surface(
                        onClick = { onNavigate(item.route) },
                        shape = RoundedCornerShape(16.dp),
                        color = extras.card,
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("menu_shortcut_${item.route}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = item.accent.copy(alpha = 0.16f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = item.accent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                if (item.badgeCount > 0) {
                                    Badge(containerColor = NenowaBadgeRed, contentColor = Color.White) {
                                        Text(if (item.badgeCount > 99) "99+" else "${item.badgeCount}", fontSize = 10.sp)
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = extras.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.dim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Display & preferences section
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Settings & Support",
                style = MaterialTheme.typography.titleSmall,
                color = extras.dim,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                            contentDescription = null,
                            tint = if (isDarkMode) NenowaAmber else NenowaViolet
                        )
                        Column {
                            Text("Dark Mode", style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.SemiBold)
                            Text(if (isDarkMode) "Night obsidian theme active" else "Light theme active", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                        }
                    }
                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = { onToggleDarkMode() },
                        modifier = Modifier.testTag("menu_theme_toggle")
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { onNavigate("settings") },
                    shape = RoundedCornerShape(16.dp),
                    color = extras.card,
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("menu_settings_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = extras.text)
                        Text("Settings", style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    onClick = { onNavigate("help") },
                    shape = RoundedCornerShape(16.dp),
                    color = extras.card,
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("menu_help_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = extras.text)
                        Text("Help", style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (state.isAdmin) {
            item {
                Surface(
                    onClick = { onNavigate("admin") },
                    shape = RoundedCornerShape(16.dp),
                    color = AdminAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AdminAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("menu_admin_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = AdminAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin Control Center", style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.Bold)
                            Text("Manage users, services, moderation & reports", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = AdminAccent)
                    }
                }
            }
        }
    }
}

@Composable
fun FriendsScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit
) {
    val extras = LocalNenowaColors.current
    val myUid = state.profile?.uid.orEmpty()
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("suggestions") }
    val needle = query.trim().lowercase()

    val people = remember(state.users, state.followingIds, myUid, tab, needle) {
        state.users
            .filter { it.uid != myUid && !it.suspended }
            .filter {
                when (tab) {
                    "following" -> it.uid in state.followingIds
                    "suggestions" -> it.uid !in state.followingIds
                    else -> true
                }
            }
            .filter {
                needle.isEmpty() ||
                    it.displayName.lowercase().contains(needle) ||
                    it.username.lowercase().contains(needle) ||
                    it.bio.lowercase().contains(needle)
            }
            .sortedByDescending { it.followersCount }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("friends_screen"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Friends & Creators", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = extras.text)
                Text("${state.followingIds.size} following · ${state.users.count { it.uid != myUid }} people on Nenowa", style = MaterialTheme.typography.bodySmall, color = extras.dim)
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search people by name or @username...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("friends_search_input")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("suggestions" to "Suggestions", "following" to "Following", "all" to "All People")) { (id, label) ->
                    FilterChip(
                        selected = tab == id,
                        onClick = { tab = id },
                        label = { Text(label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("friends_tab_$id")
                    )
                }
            }
        }
        if (people.isEmpty()) {
            item {
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = when (tab) {
                            "following" -> "You aren't following anyone matching this yet. Check Suggestions!"
                            else -> "No people found matching your search."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.dim
                    )
                }
            }
        } else {
            items(people, key = { it.uid }) { user: UserProfile ->
                FriendPersonCard(
                    user = user,
                    isFollowing = user.uid in state.followingIds,
                    onFollow = { vm.toggleFollow(user) },
                    onMessage = { vm.startDirectChat(user) { convId -> onNavigate("messages/$convId") } },
                    onOpenProfile = { onNavigate("user/${user.uid}") },
                    onShare = {
                        onShareToChat(InternalRefData("profile", user.uid, user.displayName, "@${user.username}", "#user/${user.uid}"))
                    }
                )
            }
        }
    }
}

@Composable
private fun FriendPersonCard(
    user: UserProfile,
    isFollowing: Boolean,
    onFollow: () -> Unit,
    onMessage: () -> Unit,
    onOpenProfile: () -> Unit,
    onShare: () -> Unit
) {
    val extras = LocalNenowaColors.current
    NenowaCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenProfile() }
                    .testTag("friend_card_${user.uid}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NenowaAvatar(
                    name = user.displayName,
                    photoUrl = user.photoURL,
                    size = 48.dp,
                    ringGradient = NenowaRingGradient
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = extras.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (user.verified) {
                            Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = NenowaVerifiedBlue, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = "@${user.username} · ${formatCompactCount(user.followersCount)} followers",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (user.bio.isNotBlank()) {
                Text(user.bio, style = MaterialTheme.typography.bodySmall, color = extras.dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isFollowing) {
                    OutlinedButton(onClick = onFollow, shape = CircleShape, modifier = Modifier.weight(1f)) {
                        Text("Following")
                    }
                } else {
                    NenowaGradientButton(text = "Follow", onClick = onFollow, modifier = Modifier.weight(1f))
                }
                OutlinedButton(onClick = onMessage, shape = CircleShape, modifier = Modifier.weight(1f)) {
                    Text("Message")
                }
            }
        }
    }
}

@Composable
fun MediaHubScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit,
    onHashtagClick: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    var activeTab by remember { mutableStateOf("all") }

    val mediaPosts = remember(state.posts, activeTab) {
        when (activeTab) {
            "videos" -> state.posts.filter { it.type == "video" }
            "photos" -> state.posts.filter { it.type == "photo" }
            "music" -> state.posts.filter { it.type == "music" }
            else -> state.posts.filter { it.type in setOf("video", "photo", "music") }
        }
    }
    val liveNow = remember(state.liveStreams) { state.liveStreams.filter { it.status == "live" } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("media_hub_screen"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Media Hub", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = extras.text)
                    Text("Videos, short reels, photos, music & live streams.", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                }
                NenowaGradientButton(
                    text = "Reels",
                    leadingIcon = { Icon(Icons.Filled.PlayCircleFilled, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = { onNavigate("watch") },
                    modifier = Modifier.testTag("media_open_reels_button")
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "all" to "All",
                        "videos" to "Videos",
                        "photos" to "Photos",
                        "music" to "Music",
                        "live" to "Live (${liveNow.size})"
                    )
                ) { (id, label) ->
                    FilterChip(
                        selected = activeTab == id,
                        onClick = { activeTab = id },
                        label = { Text(label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("media_tab_$id")
                    )
                }
            }
        }

        if (activeTab == "live") {
            item {
                NenowaGradientButton(
                    text = "Go Live Now",
                    onClick = { onNavigate("live/go") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (liveNow.isEmpty()) {
                item {
                    NenowaCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No active live broadcasts right now. Start the first live session!", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                    }
                }
            } else {
                items(liveNow, key = { it.id }) { stream ->
                    Surface(
                        onClick = { onNavigate("live/${stream.id}") },
                        shape = RoundedCornerShape(16.dp),
                        color = extras.card,
                        border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NenowaAvatar(name = stream.hostName, photoUrl = stream.hostPhoto, size = 44.dp, online = true)
                            Column(modifier = Modifier.weight(1f)) {
                                NenowaPillBadge("LIVE", NenowaRose)
                                Text(stream.title.ifBlank { "${stream.hostName} is live" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = extras.text)
                                Text("${stream.hostName} · ${stream.viewerCount} watching", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = NenowaRose)
                        }
                    }
                }
            }
        } else {
            if (activeTab == "videos" || activeTab == "all") {
                item {
                    Surface(
                        onClick = { onNavigate("watch") },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(NenowaCtaGradient)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Watch Short Videos & Reels", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("Full-screen vertical swipe feed with sound controls", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
                            }
                            Icon(Icons.Filled.PlayCircleFilled, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
            if (mediaPosts.isEmpty()) {
                item {
                    NenowaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("No media posts here yet.", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                            OutlinedButton(onClick = { onNavigate("create/video") }, shape = CircleShape) {
                                Text("Upload a video")
                            }
                        }
                    }
                }
            } else {
                items(mediaPosts, key = { it.id }, contentType = { "post_card" }) { post ->
                    PostCard(
                        post = post,
                        currentUid = state.profile?.uid.orEmpty(),
                        isAdmin = state.isAdmin,
                        isSaved = post.id in state.savedIds,
                        isReacting = post.id in state.reactingPostIds,
                        playingTrack = state.playingTrack,
                        socialRepo = vm.socialRepo,
                        onReact = { vm.reactToPost(post, it) },
                        onComment = { text, cb -> vm.addComment(post, text, cb) },
                        onDeleteComment = { cid -> vm.deleteComment(post, cid) },
                        onToggleSave = { vm.toggleSave(post.id) },
                        onShareToChat = onShareToChat,
                        onReport = { vm.submitReport("post", post.id, it) },
                        showDeleteAction = false,
                        onPlayTrack = { vm.playTrack(it) },
                        onHashtagClick = onHashtagClick,
                        onAuthorClick = { uid -> onNavigate("user/$uid") }
                    )
                }
            }
        }
    }
}
