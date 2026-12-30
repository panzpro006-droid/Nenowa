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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.data.InternalRefData
import com.example.data.Post
import com.example.data.Story
import com.example.data.UserProfile
import com.example.data.canViewStory
import com.example.data.formatCompactCount
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.PostCard
import com.example.ui.components.SocialPostComposerCard
import com.example.ui.components.SocialPostComposerSheet
import com.example.ui.components.isDisplayableMediaUri
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit,
    onHashtagClick: (String) -> Unit
) {
    val context = LocalContext.current
    val extras = LocalNenowaColors.current
    val me = state.profile
    var filter by remember { mutableStateOf("For You") }
    var showCreateStory by remember { mutableStateOf(false) }
    var showAllStatuses by remember { mutableStateOf(false) }
    var showQuickComposer by remember { mutableStateOf(false) }
    var quickComposerInitialType by remember { mutableStateOf("text") }
    var quickComposerShowEmojis by remember { mutableStateOf(false) }
    var viewingStoryList by remember { mutableStateOf<Pair<List<Story>, Int>?>(null) }
    val prefs = remember(context) { context.getSharedPreferences("nenowa_prefs", android.content.Context.MODE_PRIVATE) }
    val hasSavedDraft = remember(showQuickComposer) {
        prefs.getString("draft_post_text", "").orEmpty().isNotBlank() ||
            prefs.getString("draft_post_title", "").orEmpty().isNotBlank()
    }

    // Strictly enforce followers-only / owner visibility & respect muted authors
    val allowedStories = remember(state.stories, state.followingIds, me?.uid) {
        val viewerUid = me?.uid.orEmpty()
        state.stories.filter { story ->
            canViewStory(
                storyAuthorId = story.authorId,
                storyPrivacy = story.privacy,
                viewerUid = viewerUid,
                followingIds = state.followingIds
            )
        }
    }
    val visibleStories = remember(allowedStories, state.mutedStoryAuthorIds, me?.uid) {
        allowedStories.filter { story ->
            val isMine = story.authorId == me?.uid
            isMine || story.authorId !in state.mutedStoryAuthorIds
        }
    }

    val filteredPosts = remember(state.posts, state.myPosts, state.followingIds, filter, me?.uid) {
        when (filter) {
            "Following" -> state.posts.filter { it.authorId in state.followingIds || it.authorId == me?.uid }
            "Latest" -> state.posts.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            "My Posts" -> state.myPosts
            "Videos" -> state.posts.filter { it.type == "video" }
            "Music" -> state.posts.filter { it.type == "music" }
            else -> state.posts
        }
    }

    val suggestedCreators = remember(state.users, me?.uid) {
        state.users.filter { it.uid != me?.uid && !it.suspended }.take(12)
    }

    val listState = rememberLazyListState()

    PullToRefreshBox(
        isRefreshing = state.isRefreshingFeed,
        onRefresh = { vm.refreshFeed() },
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(extras.bg)
                .testTag("home_feed_list"),
            contentPadding = PaddingValues(top = 0.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Optional platform announcement strip
            if (state.announcement.isNotBlank()) {
                item {
                    Surface(
                        color = extras.card,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(extras.accent.copy(alpha = 0.1f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = "Announcement",
                                tint = extras.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = state.announcement,
                                style = MaterialTheme.typography.bodyMedium,
                                color = extras.text
                            )
                        }
                    }
                }
            }

            // 1. Edge-to-edge Facebook-style Post Composer
            item {
                SocialPostComposerCard(
                    displayName = me?.displayName ?: "You",
                    photoUrl = me?.photoURL.orEmpty(),
                    hasSavedDraft = hasSavedDraft,
                    onOpenComposer = {
                        quickComposerInitialType = "text"
                        quickComposerShowEmojis = false
                        vm.clearCreatePostError()
                        showQuickComposer = true
                    },
                    onAddPhoto = {
                        quickComposerInitialType = "photo"
                        quickComposerShowEmojis = false
                        vm.clearCreatePostError()
                        showQuickComposer = true
                    },
                    onAddVideo = {
                        quickComposerInitialType = "video"
                        quickComposerShowEmojis = false
                        vm.clearCreatePostError()
                        showQuickComposer = true
                    },
                    onAddEmoji = {
                        quickComposerInitialType = "text"
                        quickComposerShowEmojis = true
                        vm.clearCreatePostError()
                        showQuickComposer = true
                    },
                    onFullPost = { onNavigate("create") }
                )
            }

            // 2. Tall vertical Facebook Stories Carousel
            item {
                StatusSectionRow(
                    visibleStories = visibleStories,
                    myName = me?.displayName ?: "You",
                    myPhotoUrl = me?.photoURL.orEmpty(),
                    onAddStatus = { showCreateStory = true },
                    onOpenStatus = { idx -> viewingStoryList = visibleStories to idx },
                    onSeeAll = { showAllStatuses = true },
                    onDiscover = { onNavigate("discover") }
                )
            }

            // 3. Clean single-row Feed Filter Pills on flat surface
            item {
                Surface(
                    color = extras.card,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(listOf("For You", "Following", "Latest", "Videos", "Music", "My Posts")) { tab ->
                            val selected = filter == tab
                            Surface(
                                onClick = { filter = tab },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else extras.cardHover,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("feed_filter_$tab")
                            ) {
                                Text(
                                    text = tab,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                                    color = if (selected) extras.accent else extras.text,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Loading / Error / Empty states
            if (state.postsLoading && filteredPosts.isEmpty()) {
                item {
                    Surface(color = extras.card, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp)
                                .testTag("feed_loading_state")
                        ) {
                            CircularProgressIndicator(color = extras.accent)
                            Text("Loading feed...", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                        }
                    }
                }
            } else if (state.postsError != null && state.posts.isEmpty() && filter != "My Posts") {
                item {
                    Surface(color = extras.card, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 24.dp)
                                .testTag("feed_error_state")
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = "Feed error", tint = NenowaRose, modifier = Modifier.size(32.dp))
                            Text("Couldn't load the feed", style = MaterialTheme.typography.titleMedium, color = extras.text, fontWeight = FontWeight.SemiBold)
                            Text(state.postsError, style = MaterialTheme.typography.bodySmall, color = extras.dim, textAlign = TextAlign.Center)
                            Button(
                                onClick = { vm.retryLoadPosts() },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.accent, contentColor = Color.White),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("retry_feed_button")
                            ) {
                                Text("Retry", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else if (filteredPosts.isEmpty()) {
                item {
                    Surface(color = extras.card, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(extras.cardHover),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.DynamicFeed, contentDescription = null, tint = extras.accent, modifier = Modifier.size(26.dp))
                            }
                            Text(
                                text = when {
                                    filter == "My Posts" -> "You haven't posted yet"
                                    state.posts.isEmpty() -> "No posts yet"
                                    else -> "No posts match this filter"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = extras.text,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Share your first update with friends or discover people below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.dim,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    quickComposerShowEmojis = false
                                    vm.clearCreatePostError()
                                    showQuickComposer = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.accent, contentColor = Color.White),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Create post", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // 4. Edge-to-edge Social Feed Posts
            items(
                items = filteredPosts,
                key = { it.id },
                contentType = { "post_card" }
            ) { post: Post ->
                val authorProfile = remember(state.users, post.authorId) {
                    state.users.firstOrNull { it.uid == post.authorId }
                }
                PostCard(
                    post = post,
                    currentUid = me?.uid.orEmpty(),
                    isAdmin = state.isAdmin,
                    isSaved = post.id in state.savedIds,
                    isReacting = post.id in state.reactingPostIds,
                    playingTrack = state.playingTrack,
                    socialRepo = vm.socialRepo,
                    onReact = { r -> vm.reactToPost(post, r) },
                    onComment = { text, cb -> vm.addComment(post, text, cb) },
                    onReplyComment = { text, replyToId, cb -> vm.addComment(post, text, replyToId, cb) },
                    onDeleteComment = { cid -> vm.deleteComment(post, cid) },
                    onToggleSave = { vm.toggleSave(post.id) },
                    onShareToChat = onShareToChat,
                    onReport = { reason -> vm.submitReport("post", post.id, reason) },
                    onEdit = { newText, newVis, cb -> vm.updatePost(post.id, newText, newVis, cb) },
                    onDelete = { vm.deletePost(post) },
                    isFollowingAuthor = post.authorId in state.followingIds,
                    onToggleFollowAuthor = authorProfile?.let { target -> { vm.toggleFollow(target) } },
                    showDeleteAction = false,
                    onPlayTrack = { vm.playTrack(it) },
                    onHashtagClick = onHashtagClick,
                    onAuthorClick = { uid -> onNavigate("user/$uid") }
                )
            }

            // 5. People You May Know (rectangular Facebook card carousel)
            if (suggestedCreators.isNotEmpty()) {
                item {
                    PeopleYouMayKnowSection(
                        creators = suggestedCreators,
                        followingIds = state.followingIds,
                        onFollow = { vm.toggleFollow(it) },
                        onOpenProfile = { uid -> onNavigate("user/$uid") },
                        onSeeAll = { onNavigate("friends") }
                    )
                }
            }
        }
    }

    if (showQuickComposer) {
        SocialPostComposerSheet(
            displayName = me?.displayName ?: "You",
            photoUrl = me?.photoURL.orEmpty(),
            initialType = quickComposerInitialType,
            initialShowEmojis = quickComposerShowEmojis,
            state = state,
            vm = vm,
            onOpenFullComposer = {
                showQuickComposer = false
                onNavigate("create/$quickComposerInitialType")
            },
            onDismiss = { showQuickComposer = false },
            onPublish = { type, text, mediaTitle, mediaUrl, linkUrl, visibility, sound, onClearDraft ->
                vm.createPost(
                    type = type,
                    text = text,
                    mediaTitle = mediaTitle,
                    mediaUrl = mediaUrl,
                    linkUrl = linkUrl,
                    visibility = visibility,
                    soundUrl = sound?.previewUrl.orEmpty(),
                    soundTitle = sound?.displayTitle.orEmpty(),
                    context = context,
                    onSuccess = {
                        onClearDraft()
                        showQuickComposer = false
                    }
                )
            }
        )
    }

    if (showCreateStory) {
        CreateStatusBottomSheet(
            state = state,
            onCancelUpload = { vm.cancelMediaUpload() },
            onClearError = { vm.clearStoryError() },
            onDismiss = {
                vm.clearStoryError()
                showCreateStory = false
            },
            onPublish = { text, gradient, type, mediaUrl, privacy ->
                vm.createStory(
                    text = text,
                    gradientKey = gradient,
                    type = type,
                    mediaUrl = mediaUrl,
                    privacy = privacy,
                    context = context,
                    onSuccess = { showCreateStory = false }
                )
            }
        )
    }

    if (showAllStatuses) {
        AllStatusesSheet(
            allStories = allowedStories,
            mutedAuthorIds = state.mutedStoryAuthorIds,
            onOpenStatus = { story ->
                showAllStatuses = false
                val idx = allowedStories.indexOfFirst { it.id == story.id }.coerceAtLeast(0)
                if (allowedStories.isNotEmpty()) viewingStoryList = allowedStories to idx
            },
            onToggleMuteAuthor = { aid, name -> vm.toggleMuteStoryAuthor(aid, name, context) },
            onDismiss = { showAllStatuses = false }
        )
    }

    viewingStoryList?.let { (list, startIndex) ->
        if (list.isNotEmpty()) {
            StatusViewerDialog(
                stories = list,
                liveStories = state.stories,
                initialIndex = startIndex.coerceIn(0, list.lastIndex),
                currentUid = me?.uid.orEmpty(),
                socialRepo = vm.socialRepo,
                onViewed = { vm.recordStoryView(it) },
                onEdit = { id, text, privacy, gradient, cb -> vm.updateStory(id, text, privacy, gradient, cb) },
                onDelete = { id -> vm.deleteStory(id) },
                onReport = { story, reason -> vm.submitReport("story", story.id, reason) },
                onMuteAuthor = { aid, name -> vm.toggleMuteStoryAuthor(aid, name, context) },
                onDismiss = { viewingStoryList = null }
            )
        } else {
            viewingStoryList = null
        }
    }
}

@Composable
private fun PeopleYouMayKnowSection(
    creators: List<UserProfile>,
    followingIds: Set<String>,
    onFollow: (UserProfile) -> Unit,
    onOpenProfile: (String) -> Unit,
    onSeeAll: () -> Unit
) {
    val extras = LocalNenowaColors.current
    Surface(
        color = extras.card,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("suggested_creators_section")
    ) {
        Column(
            modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "People you may know",
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.text,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSeeAll() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("suggested_see_all_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "See all",
                        style = MaterialTheme.typography.labelLarge,
                        color = extras.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = extras.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(creators, key = { it.uid }) { user ->
                    val isFollowing = user.uid in followingIds
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extras.card,
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier
                            .width(164.dp)
                            .clickable { onOpenProfile(user.uid) }
                            .testTag("suggested_creator_${user.uid}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp)
                                    .background(extras.cardHover),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDisplayableMediaUri(user.photoURL)) {
                                    SubcomposeAsyncImage(
                                        model = user.photoURL.trim(),
                                        contentDescription = user.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        error = {
                                            NenowaAvatar(name = user.displayName, photoUrl = "", size = 72.dp)
                                        }
                                    )
                                } else {
                                    NenowaAvatar(name = user.displayName, photoUrl = "", size = 72.dp)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = user.displayName.ifBlank { "Member" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                                        color = extras.text,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (user.verified) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = "Verified",
                                            tint = NenowaVerifiedBlue,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (user.followersCount > 0L) {
                                        "${formatCompactCount(user.followersCount)} followers"
                                    } else if (user.username.isNotBlank()) {
                                        "@${user.username}"
                                    } else {
                                        "On Nenowa"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = extras.dim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    onClick = { onFollow(user) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isFollowing) extras.cardHover else extras.accent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = if (isFollowing) "Following" else "Follow",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                            color = if (isFollowing) extras.text else Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { onOpenProfile(user.uid) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = extras.cardHover,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "View profile",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                            color = extras.text,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
