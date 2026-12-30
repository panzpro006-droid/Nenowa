package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.PostVideoPlayer
import java.io.File
import java.util.UUID
import com.example.R
import com.example.data.InternalRefData
import com.example.data.PlayingTrack
import com.example.data.Post
import com.example.data.UserProfile
import com.example.data.EMOJI_CATEGORIES
import com.example.data.extractHashtags
import com.example.data.extractMentions
import com.example.data.formatRelativeTime
import com.example.data.formatUGX
import com.example.ui.components.AudienceSelector
import com.example.ui.components.MediaUploadProgressCard
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.PostCard
import com.example.ui.components.SoundPickerSheet
import com.example.ui.components.SuggestedHashtagChips
import com.example.data.OrderRecord
import com.example.ui.components.MobiPayCheckoutSheet
import com.example.ui.components.MobiPayTestCheckoutDialog
import com.example.ui.components.TikTokSoundBar
import com.example.ui.components.appendHashtagToText
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel

@Composable
fun ExploreScreen(
    initialQuery: String,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit
) {
    val context = LocalContext.current
    val extras = LocalNenowaColors.current
    val prefs = remember(context) { context.getSharedPreferences("nenowa_prefs", android.content.Context.MODE_PRIVATE) }
    var recentSearches by remember {
        mutableStateOf(
            prefs.getString("recent_searches", "").orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        )
    }
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selectedTab by remember { mutableStateOf("all") }
    val needle = query.trim().lowercase()
    fun matches(v: String) = needle.isEmpty() || v.lowercase().contains(needle)
    fun recordSearch(raw: String) {
        val clean = raw.trim().take(60)
        if (clean.length < 2) return
        val updated = (listOf(clean) + recentSearches.filterNot { it.equals(clean, ignoreCase = true) }).take(8)
        recentSearches = updated
        prefs.edit().putString("recent_searches", updated.joinToString("|")).apply()
    }

    val trendingTags = remember(state.posts) {
        state.posts.flatMap { it.hashtags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(10)
    }

    val matchedUsers = remember(state.users, needle) {
        state.users.filter { matches(it.displayName) || matches(it.username) || matches(it.bio) }
    }
    val matchedPosts = remember(state.posts, needle) {
        state.posts.filter { matches(it.text) || matches(it.authorName) || matches(it.mediaTitle) || it.hashtags.any { t -> matches(t) } }
    }
    val matchedVideos = remember(matchedPosts) {
        matchedPosts.filter { it.type == "video" }
    }
    val matchedEcosystem = remember(state.ecosystemItems, needle) {
        state.ecosystemItems.filter {
            it.status == "active" && (matches(it.title) || matches(it.subtitle) || matches(it.description) || matches(it.category))
        }
    }
    val searchTabs = listOf(
        "all" to "All",
        "people" to "People",
        "posts" to "Posts",
        "videos" to "Videos",
        "marketplace" to "Market",
        "agriculture" to "Agri",
        "opportunities" to "Jobs",
        "communities" to "Groups"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = if (needle.isNotBlank()) "Results for \"$needle\"" else "Explore NENOWA",
                style = MaterialTheme.typography.headlineSmall,
                color = extras.text
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search people, posts, jobs, market, agri...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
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
                    .testTag("explore_search_input")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(searchTabs, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = selectedTab == key,
                            onClick = {
                                selectedTab = key
                                if (query.isNotBlank()) recordSearch(query)
                            },
                            label = { Text(label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("explore_tab_$key")
                        )
                    }
                }
            }
            if (recentSearches.isNotEmpty() && needle.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent Searches", style = MaterialTheme.typography.titleSmall, color = extras.dim)
                            TextButton(
                                onClick = {
                                    recentSearches = emptyList()
                                    prefs.edit().remove("recent_searches").apply()
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Clear")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentSearches, key = { "rec_$it" }) { term ->
                                FilterChip(
                                    selected = false,
                                    onClick = { query = term },
                                    label = { Text(term) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                }
            }
            if (trendingTags.isNotEmpty() && selectedTab in setOf("all", "posts", "videos")) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trending Hashtags", style = MaterialTheme.typography.titleSmall, color = extras.dim)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(trendingTags, key = { it.key }) { entry ->
                            FilterChip(
                                selected = needle == entry.key,
                                onClick = { query = if (needle == entry.key) "" else entry.key },
                                label = { Text("#${entry.key} (${entry.value})") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }
            }
        }
        if (selectedTab in setOf("all", "people")) {
            item {
                Text("People (${matchedUsers.size})", style = MaterialTheme.typography.titleMedium, color = extras.text)
            }
            items(if (selectedTab == "all") matchedUsers.take(5) else matchedUsers, key = { "u_${it.uid}" }) { user ->
                PersonRowCard(
                    user = user,
                    isMe = user.uid == state.profile?.uid,
                    isFollowing = user.uid in state.followingIds,
                    onFollow = { vm.toggleFollow(user) },
                    onMessage = {
                        vm.startDirectChat(user) { convId -> onNavigate("messages/$convId") }
                    },
                    onShare = {
                        onShareToChat(InternalRefData("profile", user.uid, user.displayName, "@${user.username}", "#user/${user.uid}"))
                    },
                    onOpenProfile = { onNavigate("user/${user.uid}") }
                )
            }
        }
        if (selectedTab in setOf("all", "marketplace", "agriculture", "opportunities", "communities")) {
            val ecoList = if (selectedTab == "all") matchedEcosystem else matchedEcosystem.filter { it.category == selectedTab }
            if (ecoList.isNotEmpty() || selectedTab != "all") {
                item {
                    val label = if (selectedTab == "all") "Listings & Communities" else searchTabs.firstOrNull { it.first == selectedTab }?.second.orEmpty()
                    Text("$label (${ecoList.size})", style = MaterialTheme.typography.titleMedium, color = extras.text)
                }
                if (ecoList.isEmpty()) {
                    item {
                        NenowaCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No matching listings yet.", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                        }
                    }
                } else {
                    items(if (selectedTab == "all") ecoList.take(6) else ecoList, key = { "eco_${it.id}" }) { item ->
                        NenowaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(item.category) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    NenowaPillBadge(item.category.replaceFirstChar { it.uppercase() }, NenowaPinkHighlight)
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, color = extras.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (item.subtitle.isNotBlank()) {
                                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = extras.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if ((item.priceUGX ?: 0L) > 0L) {
                                    Text(formatUGX(item.priceUGX ?: 0L), style = MaterialTheme.typography.labelLarge, color = NenowaEmerald)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (selectedTab in setOf("all", "posts", "videos")) {
            val postList = if (selectedTab == "videos") matchedVideos else matchedPosts
            item {
                Text(
                    text = if (selectedTab == "videos") "Videos (${postList.size})" else "Posts (${postList.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.text
                )
            }
            items(postList, key = { it.id }, contentType = { "post_card" }) { post ->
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
                    onHashtagClick = { query = it },
                    onAuthorClick = { uid -> onNavigate("user/$uid") }
                )
            }
        }
    }
}

@Composable
fun DiscoverScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit
) {
    val extras = LocalNenowaColors.current
    val myUid = state.profile?.uid.orEmpty()
    val trendingTags = remember(state.posts) {
        state.posts.flatMap { it.hashtags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(10)
    }
    val popularCreators = remember(state.users, myUid) {
        state.users
            .filter { it.uid != myUid && !it.suspended }
            .sortedByDescending { it.followersCount }
            .take(12)
    }
    val trendingPosts = remember(state.posts) {
        state.posts
            .sortedByDescending { it.likesCount + it.commentsCount + it.sharesCount }
            .take(5)
    }
    val communities = remember(state.ecosystemItems) {
        state.ecosystemItems.filter { it.category == "communities" && it.status == "active" }.take(6)
    }
    val opportunities = remember(state.ecosystemItems) {
        state.ecosystemItems.filter { it.category in setOf("opportunities", "marketplace", "agriculture") && it.status == "active" }.take(6)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("discover_screen"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Discover", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = extras.text)
                    Text("Trending creators, hashtags, communities & opportunities.", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                }
                IconButton(onClick = { onNavigate("explore") }) {
                    Icon(Icons.Filled.Search, contentDescription = "Search", tint = extras.text)
                }
            }
        }
        if (trendingTags.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trending Hashtags", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = extras.text)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(trendingTags, key = { it.key }) { entry ->
                            FilterChip(
                                selected = false,
                                onClick = { onNavigate("explore/${entry.key}") },
                                label = { Text("#${entry.key} · ${entry.value}") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }
            }
        }
        if (popularCreators.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Popular Creators", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = extras.text)
                    TextButton(onClick = { onNavigate("friends") }) {
                        Text("See all")
                    }
                }
            }
            items(popularCreators.take(6), key = { it.uid }) { user ->
                PersonRowCard(
                    user = user,
                    isMe = user.uid == myUid,
                    isFollowing = user.uid in state.followingIds,
                    onOpenProfile = { onNavigate("user/${user.uid}") },
                    onFollow = { vm.toggleFollow(user) },
                    onMessage = { vm.startDirectChat(user) { convId -> onNavigate("messages/$convId") } },
                    onShare = { onShareToChat(InternalRefData("profile", user.uid, user.displayName, "@${user.username}", "#user/${user.uid}")) }
                )
            }
        }
        if (communities.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recommended Communities", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = extras.text)
                    TextButton(onClick = { onNavigate("communities") }) {
                        Text("Explore")
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(communities, key = { it.id }) { comm ->
                        Surface(
                            onClick = { onNavigate("communities") },
                            shape = RoundedCornerShape(16.dp),
                            color = extras.card,
                            border = BorderStroke(1.dp, extras.line),
                            modifier = Modifier.width(210.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NenowaPillBadge("Community", NenowaPinkHighlight)
                                Text(comm.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = extras.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${comm.membersCount} members", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                            }
                        }
                    }
                }
            }
        }
        if (opportunities.isNotEmpty()) {
            item {
                Text("Marketplace, Jobs & Agriculture", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = extras.text)
            }
            items(opportunities, key = { "opp_${it.id}" }) { item ->
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate(item.category) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            NenowaPillBadge(item.category.replaceFirstChar { it.uppercase() }, NenowaEmerald)
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = extras.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (item.subtitle.isNotBlank()) {
                                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = extras.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if ((item.priceUGX ?: 0L) > 0L) {
                            Text(formatUGX(item.priceUGX ?: 0L), style = MaterialTheme.typography.labelLarge, color = NenowaEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (trendingPosts.isNotEmpty()) {
            item {
                Text("Trending Posts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = extras.text)
            }
            items(trendingPosts, key = { "trend_${it.id}" }, contentType = { "post_card" }) { post ->
                PostCard(
                    post = post,
                    currentUid = myUid,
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
                    onHashtagClick = { onNavigate("explore/$it") },
                    onAuthorClick = { uid -> onNavigate("user/$uid") }
                )
            }
        }
    }
}

@Composable
private fun PersonRowCard(
    user: UserProfile,
    isMe: Boolean,
    isFollowing: Boolean,
    onOpenProfile: () -> Unit,
    onFollow: () -> Unit,
    onMessage: () -> Unit,
    onShare: () -> Unit
) {
    val extras = LocalNenowaColors.current
    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenProfile() }
                    .padding(vertical = 2.dp)
                    .testTag("discover_user_${user.uid}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NenowaAvatar(name = user.displayName, photoUrl = user.photoURL, size = 46.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(user.displayName, style = MaterialTheme.typography.titleSmall, color = extras.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (user.verified) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = NenowaVerifiedBlue, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = "@${user.username} · ${user.followersCount} followers",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Filled.Share, contentDescription = "Share profile", tint = extras.dim)
                }
            }
            if (user.bio.isNotBlank()) {
                Text(user.bio, style = MaterialTheme.typography.bodySmall, color = extras.dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (!isMe) {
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
}

@Composable
fun FilteredFeedScreen(
    title: String,
    subtitle: String,
    posts: List<Post>,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onShareToChat: (InternalRefData) -> Unit,
    onHashtagClick: (String) -> Unit,
    onAuthorClick: (String) -> Unit = {}
) {
    val extras = LocalNenowaColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = extras.text)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = extras.dim)
        }
        if (posts.isEmpty()) {
            item {
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Nothing here yet. Check back soon or create a post!", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                }
            }
        }
        items(posts, key = { it.id }, contentType = { "post_card" }) { post ->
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
                onAuthorClick = onAuthorClick
            )
        }
    }
}

@Composable
fun CreateScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    initialType: String = "text",
    onCreated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = LocalNenowaColors.current
    val prefs = remember(context) { context.getSharedPreferences("nenowa_prefs", android.content.Context.MODE_PRIVATE) }
    var type by remember(initialType) { mutableStateOf(initialType.ifBlank { "text" }) }
    var title by remember { mutableStateOf(prefs.getString("draft_post_title", "").orEmpty()) }
    var text by remember { mutableStateOf(prefs.getString("draft_post_text", "").orEmpty()) }
    var linkUrl by remember { mutableStateOf(prefs.getString("draft_post_link", "").orEmpty()) }
    var mediaUrl by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf(prefs.getString("draft_post_vis", "public").orEmpty().ifBlank { "public" }) }
    var localPickedUri by remember { mutableStateOf<Uri?>(null) }
    var showSoundPicker by remember { mutableStateOf(false) }
    var showEmojis by remember { mutableStateOf(false) }
    val draftSound = state.draftSound
    val hashtags = remember(text, title) { extractHashtags("$text $title") }
    val mentions = remember(text) { extractMentions(text) }
    val isSubmitting = state.isCreatingPost

    val copyPickedMedia: (Uri, String) -> Unit = { uri, fallbackExt ->
        scope.launch {
            val resultUri = withContext(Dispatchers.IO) {
                runCatching {
                    val mime = context.contentResolver.getType(uri).orEmpty()
                    val ext = when {
                        mime.contains("png") -> "png"
                        mime.contains("webp") -> "webp"
                        mime.contains("gif") -> "gif"
                        mime.contains("mp4") -> "mp4"
                        mime.contains("webm") -> "webm"
                        mime.contains("quicktime") || mime.contains("mov") -> "mov"
                        else -> fallbackExt
                    }
                    val dir = File(context.filesDir, "post_media").apply { mkdirs() }
                    val dest = File(dir, "post_${UUID.randomUUID()}.$ext")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    Uri.fromFile(dest)
                }.getOrDefault(uri)
            }
            localPickedUri = resultUri
            mediaUrl = resultUri.toString()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            copyPickedMedia(uri, "jpg")
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            copyPickedMedia(uri, "mp4")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Create Post", style = MaterialTheme.typography.headlineSmall, color = extras.text)
            Text("Publish stories, tracks, videos, photos, or links to NENOWA.", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
        }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("text", "photo", "video", "music", "link")) { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = {
                                    type = t
                                    if (t != "video") {
                                        showSoundPicker = false
                                        vm.selectDraftSound(null)
                                    }
                                },
                                label = { Text(t.replaceFirstChar { it.uppercase() }) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }

                    if (type in listOf("photo", "video", "music")) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { if (it.length <= 120) title = it },
                            label = { Text("Title (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = text,
                        onValueChange = {
                            if (it.length <= 2000) {
                                text = it
                                if (state.createPostError != null) vm.clearCreatePostError()
                            }
                        },
                        label = { Text("What are you creating? Use #hashtags") },
                        enabled = !isSubmitting,
                        minLines = 4,
                        maxLines = 8,
                        supportingText = {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Text(
                                    text = "${text.length} / 2000",
                                    color = if (text.length > 1800) NenowaAmber else extras.dim
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_post_text_input")
                    )

                    if (hashtags.isNotEmpty() || mentions.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("create_post_hashtags_preview")
                        ) {
                            items(hashtags, key = { "h_$it" }) { tag ->
                                NenowaPillBadge("#$tag", NenowaPinkHighlight)
                            }
                            items(mentions, key = { "m_$it" }) { handle ->
                                NenowaPillBadge("@$handle", NenowaSky)
                            }
                        }
                    }

                    SuggestedHashtagChips(
                        currentText = text,
                        enabled = !isSubmitting,
                        onAddHashtag = { tag -> text = appendHashtagToText(text, tag) }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showEmojis = !showEmojis },
                            shape = CircleShape,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(if (showEmojis) "Hide Emojis" else "😊 Add Emoji")
                        }
                        OutlinedButton(
                            onClick = {
                                prefs.edit()
                                    .putString("draft_post_text", text)
                                    .putString("draft_post_title", title)
                                    .putString("draft_post_link", linkUrl)
                                    .putString("draft_post_vis", visibility)
                                    .apply()
                                vm.showToast("Draft saved on this device")
                            },
                            enabled = text.isNotBlank() || title.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("create_save_draft_button")
                        ) {
                            Text("Save Draft")
                        }
                    }

                    if (showEmojis) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(EMOJI_CATEGORIES["Popular"].orEmpty()) { emoji ->
                                Surface(
                                    onClick = { if (text.length < 1998) text += emoji },
                                    shape = CircleShape,
                                    color = extras.cardHover,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(emoji, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                                }
                            }
                        }
                    }

                    if (type == "link") {
                        OutlinedTextField(
                            value = linkUrl,
                            onValueChange = { linkUrl = it },
                            label = { Text("Link URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (type == "photo") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = CircleShape,
                                modifier = Modifier.testTag("create_pick_photo_button")
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pick photo from device")
                            }
                            if (mediaUrl.isNotBlank() && !isSubmitting) {
                                IconButton(
                                    onClick = {
                                        localPickedUri = null
                                        mediaUrl = ""
                                    }
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove photo")
                                }
                            }
                        }
                        if (mediaUrl.isNotBlank()) {
                            AsyncImage(
                                model = localPickedUri ?: mediaUrl,
                                contentDescription = "Selected photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    } else if (type == "video") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                shape = CircleShape,
                                modifier = Modifier.testTag("create_pick_video_button")
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pick video from device")
                            }
                            if (mediaUrl.isNotBlank() && !isSubmitting) {
                                IconButton(
                                    onClick = {
                                        localPickedUri = null
                                        mediaUrl = ""
                                    }
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove video")
                                }
                            }
                        }
                        if (mediaUrl.isNotBlank()) {
                            PostVideoPlayer(
                                videoUrl = mediaUrl,
                                title = title.ifBlank { "Selected video" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }

                        if (draftSound != null) {
                            val isPlaying = state.playingTrack?.url == draftSound.previewUrl
                            TikTokSoundBar(
                                soundTitle = draftSound.displayTitle,
                                soundUrl = draftSound.previewUrl,
                                isPlaying = isPlaying,
                                onTogglePlay = {
                                    if (isPlaying) vm.playTrack(null)
                                    else vm.playTrack(PlayingTrack(draftSound.previewUrl, draftSound.title, draftSound.artist, draftSound.artworkUrl))
                                },
                                onRemove = { vm.selectDraftSound(null) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            OutlinedButton(
                                onClick = { showSoundPicker = true },
                                enabled = !isSubmitting,
                                shape = CircleShape,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("create_post_add_sound_button")
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Add Sound")
                            }
                        }
                    }

                    AudienceSelector(
                        selectedVisibility = visibility,
                        onSelect = { visibility = it },
                        enabled = !isSubmitting
                    )

                    if (!state.createPostError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NenowaRose.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_post_error_banner")
                        ) {
                            Text(
                                text = state.createPostError,
                                style = MaterialTheme.typography.bodySmall,
                                color = NenowaRose,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (state.isUploadingMedia) {
                        MediaUploadProgressCard(
                            progress = state.mediaUploadProgress,
                            stageLabel = state.mediaUploadStatus.ifBlank { "Uploading media..." },
                            bytesLabel = state.mediaUploadBytesLabel,
                            compressionNote = state.mediaUploadCompressionNote,
                            onCancel = { vm.cancelMediaUpload() },
                            modifier = Modifier.testTag("create_post_upload_progress")
                        )
                    }

                    NenowaGradientButton(
                        text = when {
                            state.isUploadingMedia -> "Uploading..."
                            isSubmitting -> "Publishing..."
                            else -> "Publish to NENOWA"
                        },
                        enabled = !isSubmitting && (text.isNotBlank() || mediaUrl.isNotBlank() || title.isNotBlank()),
                        leadingIcon = if (isSubmitting) {
                            {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            vm.createPost(
                                type = type,
                                text = text,
                                mediaTitle = title,
                                mediaUrl = mediaUrl,
                                linkUrl = linkUrl,
                                visibility = visibility,
                                soundUrl = if (type == "video") draftSound?.previewUrl.orEmpty() else "",
                                soundTitle = if (type == "video") draftSound?.displayTitle.orEmpty() else "",
                                context = context,
                                onSuccess = {
                                    prefs.edit()
                                        .remove("draft_post_text")
                                        .remove("draft_post_title")
                                        .remove("draft_post_link")
                                        .remove("draft_post_vis")
                                        .apply()
                                    text = ""
                                    title = ""
                                    linkUrl = ""
                                    mediaUrl = ""
                                    localPickedUri = null
                                    onCreated()
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("publish_post_button")
                    )
                }
            }
        }
    }

    if (showSoundPicker) {
        SoundPickerSheet(
            sounds = state.sounds,
            isLoading = state.soundsLoading,
            error = state.soundsError,
            selectedCategory = state.selectedSoundCategory,
            searchQuery = state.soundSearchQuery,
            playingTrack = state.playingTrack,
            selectedSoundId = draftSound?.id,
            onEnsureLoaded = { vm.ensureSoundsLoaded() },
            onCategorySelected = { vm.loadSoundsForCategory(it) },
            onSearchQueryChange = { vm.searchSounds(it) },
            onPreviewTrack = { vm.playTrack(it) },
            onUseSound = { vm.selectDraftSound(it) },
            onDismiss = { showSoundPicker = false }
        )
    }
}

@Composable
fun WalletScreen(state: NenowaMainState, vm: NenowaViewModel) {
    val extras = LocalNenowaColors.current
    val balance = state.userPrivate?.walletBalanceUGX ?: 0L
    var showDepositSheet by remember { mutableStateOf(false) }
    var showTestSimulator by remember { mutableStateOf(false) }
    var activeOrderToPay by remember { mutableStateOf<OrderRecord?>(null) }

    val pendingTotal = remember(state.orders) {
        state.orders.filter { it.status == "pending_provider" }.sumOf { it.amountUGX }
    }
    val completedTotal = remember(state.orders) {
        state.orders.filter { it.status == "completed" }.sumOf { it.amountUGX }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text("Wallet", style = MaterialTheme.typography.headlineSmall, color = extras.text)
                    Text("Currency: Ugandan Shilling (UGX)", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                }
                NenowaPillBadge(
                    label = if (state.mobiPayConfig.isConfigured) "MobiPay Connected" else "MobiPay Setup",
                    color = if (state.mobiPayConfig.isConfigured) NenowaEmerald else NenowaAmber
                )
            }
        }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = NenowaPinkHighlight)
                        Text("Available Balance", style = MaterialTheme.typography.labelLarge, color = extras.dim)
                    }
                    Text(
                        text = formatUGX(balance),
                        style = MaterialTheme.typography.displaySmall,
                        color = extras.text,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Balance updates require verified server-side settlement from MobiPay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim
                    )
                    NenowaGradientButton(
                        text = "Deposit with MobiPay",
                        onClick = {
                            vm.clearMobiPayResult()
                            showDepositSheet = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallet_mobipay_deposit_button")
                    )
                    OutlinedButton(
                        onClick = { showTestSimulator = true },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("wallet_test_checkout_button")
                    ) {
                        Text("Test Payment Simulator")
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NenowaCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Pending Orders", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                        Text(formatUGX(pendingTotal), style = MaterialTheme.typography.titleSmall, color = NenowaAmber, fontWeight = FontWeight.Bold)
                    }
                }
                NenowaCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Completed", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                        Text(formatUGX(completedTotal), style = MaterialTheme.typography.titleSmall, color = NenowaEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = (if (state.mobiPayConfig.isConfigured) NenowaEmerald else NenowaAmber).copy(alpha = 0.12f),
                border = BorderStroke(
                    1.dp,
                    (if (state.mobiPayConfig.isConfigured) NenowaEmerald else NenowaAmber).copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (state.mobiPayConfig.isConfigured) {
                        "MobiPay Mobile Money is ready for Uganda MTN MoMo and Airtel Money prompts. Completed payments settle server-side."
                    } else {
                        stringResource(R.string.payment_notice)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = extras.text,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        item {
            Text("Transactions & Orders (${state.orders.size})", style = MaterialTheme.typography.titleMedium, color = extras.text)
        }
        if (state.orders.isEmpty()) {
            item {
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No marketplace orders or transactions recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.dim
                    )
                }
            }
        } else {
            items(state.orders, key = { it.id }) { order ->
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(order.itemTitle, style = MaterialTheme.typography.titleSmall, color = extras.text)
                                Text(formatRelativeTime(order.createdAt), style = MaterialTheme.typography.bodySmall, color = extras.dim)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatUGX(order.amountUGX), style = MaterialTheme.typography.labelLarge, color = extras.text)
                                NenowaPillBadge(
                                    label = order.status.replace("_", " "),
                                    color = if (order.status == "completed") NenowaEmerald else NenowaAmber
                                )
                            }
                        }
                        if (order.status == "pending_provider" && order.amountUGX > 0L) {
                            OutlinedButton(
                                onClick = {
                                    vm.clearMobiPayResult()
                                    activeOrderToPay = order
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("wallet_pay_order_${order.id}")
                            ) {
                                Text("Pay with MobiPay")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDepositSheet) {
        MobiPayCheckoutSheet(
            title = "Deposit to Wallet",
            subtitle = "MTN MoMo & Airtel Money via MobiPay",
            fixedAmountUGX = null,
            mobiPayConfig = state.mobiPayConfig,
            isSubmitting = state.isProcessingPayment,
            result = state.mobiPayResult,
            onSubmit = { phone, amount ->
                vm.initiateMobiPayPayment(
                    itemId = "wallet_deposit",
                    itemTitle = "MobiPay Wallet Deposit",
                    amountUGX = amount,
                    phoneRaw = phone,
                    createOrderRecord = true
                )
            },
            onCheckStatus = { ref -> vm.checkMobiPayStatus(ref) },
            onRecordPendingOnly = { amount ->
                vm.recordPendingMobiPayOrder(
                    itemId = "wallet_deposit",
                    itemTitle = "MobiPay Wallet Deposit",
                    amountUGX = amount,
                    onRecorded = { showDepositSheet = false }
                )
            },
            onDismiss = {
                vm.clearMobiPayResult()
                showDepositSheet = false
            }
        )
    }

    activeOrderToPay?.let { order ->
        MobiPayCheckoutSheet(
            title = order.itemTitle,
            subtitle = "Complete pending order via MobiPay",
            fixedAmountUGX = order.amountUGX,
            mobiPayConfig = state.mobiPayConfig,
            isSubmitting = state.isProcessingPayment,
            result = state.mobiPayResult,
            onSubmit = { phone, amount ->
                vm.initiateMobiPayPayment(
                    itemId = order.itemId,
                    itemTitle = order.itemTitle,
                    amountUGX = amount,
                    phoneRaw = phone,
                    createOrderRecord = false
                )
            },
            onCheckStatus = { ref -> vm.checkMobiPayStatus(ref) },
            onDismiss = {
                vm.clearMobiPayResult()
                activeOrderToPay = null
            }
        )
    }

    if (showTestSimulator) {
        MobiPayTestCheckoutDialog(
            currentWalletBalanceUGX = balance,
            mobiPayConfig = state.mobiPayConfig,
            onDismiss = { showTestSimulator = false }
        )
    }
}

@Composable
fun NotificationsScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit = {}
) {
    val extras = LocalNenowaColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Notifications", style = MaterialTheme.typography.headlineSmall, color = extras.text)
                if (state.unreadNotifications > 0) {
                    TextButton(onClick = { vm.markAllNotificationsRead() }) {
                        Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mark all read")
                    }
                }
            }
        }
        if (state.notifications.isEmpty()) {
            item {
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = extras.dim, modifier = Modifier.size(32.dp))
                        Text("You're all caught up!", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                    }
                }
            }
        }
        items(state.notifications, key = { it.id }) { ntf ->
            Surface(
                onClick = {
                    if (!ntf.read) vm.markNotificationRead(ntf.id)
                    val target = ntf.href.removePrefix("#").trim()
                    when {
                        target.startsWith("user/") -> onNavigate(target)
                        target.startsWith("messages/") -> onNavigate(target)
                        ntf.type == "follow" && ntf.actorId.isNotBlank() -> onNavigate("user/${ntf.actorId}")
                        target.isNotBlank() -> onNavigate(target)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                color = if (ntf.read) extras.card else extras.cardHover,
                border = BorderStroke(1.dp, if (ntf.read) extras.line else extras.accent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notification_item_${ntf.id}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NenowaAvatar(name = ntf.actorName, size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ntf.title, style = MaterialTheme.typography.titleSmall, color = extras.text)
                        if (ntf.body.isNotBlank()) {
                            Text(ntf.body, style = MaterialTheme.typography.bodySmall, color = extras.dim, maxLines = 2)
                        }
                        Text(formatRelativeTime(ntf.createdAt), style = MaterialTheme.typography.bodySmall, color = extras.dim)
                    }
                }
            }
        }
    }
}
