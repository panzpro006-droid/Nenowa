package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.InternalRefData
import com.example.data.Post
import com.example.data.UiState
import com.example.data.formatRelativeTime
import com.example.data.friendlyErrorMessage
import com.example.data.isRecentlyOnline
import com.example.data.safeHref
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.PostCard
import com.example.ui.components.ReportDialog
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaRose
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Composable
fun PublicProfileScreen(
    userId: String,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit,
    onHashtagClick: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    val me = state.profile
    val target = remember(state.users, userId, me) {
        if (userId == me?.uid) me else state.users.firstOrNull { it.uid == userId }
    }
    val isMe = userId == me?.uid
    val isFollowing = userId in state.followingIds

    val postsState by remember(userId) {
        vm.socialRepo.observeUserPosts(userId)
            .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(friendlyErrorMessage(it))) }
    }.collectAsState(initial = UiState.Loading)

    val liveFollowers by remember(userId) {
        vm.socialRepo.observeFollowerIds(userId).catch { emit(emptySet()) }
    }.collectAsState(initial = emptySet())

    var typeFilter by remember { mutableStateOf("all") }
    var showReportDialog by remember { mutableStateOf(false) }

    val loadedPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val filteredPosts = remember(loadedPosts, typeFilter) {
        if (typeFilter == "all") loadedPosts else loadedPosts.filter { it.type == typeFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
    ) {
        // Top contextual bar
        Surface(color = extras.card, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("public_profile_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.text)
                }
                Text(
                    text = target?.displayName?.ifBlank { "Creator" } ?: "Creator Profile",
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (target != null) {
                    IconButton(
                        onClick = {
                            onShareToChat(
                                InternalRefData(
                                    kind = "profile",
                                    id = target.uid,
                                    title = target.displayName,
                                    subtitle = "@${target.username}",
                                    path = "#user/${target.uid}"
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share profile", tint = extras.dim)
                    }
                    if (!isMe) {
                        IconButton(onClick = { showReportDialog = true }) {
                            Icon(Icons.Filled.Flag, contentDescription = "Report user", tint = extras.dim)
                        }
                    }
                }
            }
        }

        if (target == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "This creator profile could not be found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.dim
                    )
                }
            }
            return
        }

        val online = !isMe && isRecentlyOnline(target.lastSeen)
        val displayFollowers = maxOf(target.followersCount.toInt(), liveFollowers.size)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NenowaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("public_profile_card"),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp)
                        ) {
                            if (com.example.ui.components.isDisplayableMediaUri(target.coverURL)) {
                                AsyncImage(
                                    model = target.coverURL,
                                    contentDescription = "${target.displayName} cover",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.img_nenowa_hero),
                                    contentDescription = "Creator cover banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                NenowaAvatar(
                                    name = target.displayName,
                                    photoUrl = target.photoURL,
                                    size = 66.dp,
                                    online = online
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = target.displayName.ifBlank { "Creator" },
                                            style = MaterialTheme.typography.titleLarge,
                                            color = extras.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (target.verified) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = "Verified creator",
                                                tint = NenowaVerifiedBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            if (target.username.isNotBlank()) append("@${target.username}")
                                            if (online) append(" · Online")
                                            else if (target.lastSeen != null) append(" · Active ${formatRelativeTime(target.lastSeen)}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (online) NenowaEmerald else extras.dim
                                    )
                                }
                            }

                            if (target.bio.isNotBlank()) {
                                Text(target.bio, style = MaterialTheme.typography.bodyMedium, color = extras.text)
                            }

                            if (target.location.isNotBlank() || safeHref(target.website) != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (target.location.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = extras.dim, modifier = Modifier.size(15.dp))
                                            Text(target.location, style = MaterialTheme.typography.bodySmall, color = extras.dim)
                                        }
                                    }
                                    safeHref(target.website)?.let { url ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                    }
                                                }
                                        ) {
                                            Icon(Icons.Filled.Link, contentDescription = null, tint = extras.accent, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = url.removePrefix("https://").removePrefix("http://").take(28),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = extras.accent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ProfileMetric("${loadedPosts.size}", "Posts")
                                ProfileMetric("$displayFollowers", "Followers")
                                ProfileMetric("${target.followingCount}", "Following")
                            }

                            if (isMe) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onNavigate("studio") },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Creator Studio")
                                    }
                                    OutlinedButton(
                                        onClick = { onNavigate("settings") },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Edit Profile")
                                    }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (isFollowing) {
                                        OutlinedButton(
                                            onClick = { vm.toggleFollow(target) },
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("public_profile_follow_button")
                                        ) {
                                            Text("Following")
                                        }
                                    } else {
                                        NenowaGradientButton(
                                            text = "Follow",
                                            onClick = { vm.toggleFollow(target) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("public_profile_follow_button")
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { vm.startDirectChat(target) { convId -> onNavigate("messages/$convId") } },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("public_profile_message_button")
                                    ) {
                                        Text("Message")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("all", "text", "photo", "video", "music")) { t ->
                        FilterChip(
                            selected = typeFilter == t,
                            onClick = { typeFilter = t },
                            label = { Text(t.replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }

            when (val ui = postsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = extras.accent)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        NenowaCard(modifier = Modifier.fillMaxWidth()) {
                            Text(ui.message, style = MaterialTheme.typography.bodySmall, color = NenowaRose)
                        }
                    }
                }
                is UiState.Success -> {
                    if (filteredPosts.isEmpty()) {
                        item {
                            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (typeFilter == "all") "No public posts from this creator yet." else "No $typeFilter posts yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extras.dim
                                )
                            }
                        }
                    }
                    items(filteredPosts, key = { it.id }, contentType = { "post_card" }) { post ->
                        PostCard(
                            post = post,
                            currentUid = me?.uid.orEmpty(),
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
                            onHashtagClick = onHashtagClick
                        )
                    }
                }
            }
        }
    }

    if (showReportDialog && target != null) {
        ReportDialog(
            targetLabel = target.displayName,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason ->
                vm.submitReport("user", target.uid, reason)
                showReportDialog = false
            }
        )
    }
}

@Composable
private fun ProfileMetric(value: String, label: String) {
    val extras = LocalNenowaColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = extras.text, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = extras.dim)
    }
}
