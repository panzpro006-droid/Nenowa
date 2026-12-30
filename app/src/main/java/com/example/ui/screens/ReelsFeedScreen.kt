package com.example.ui.screens

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.InternalRefData
import com.example.data.Post
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.SpinningVinylDisc
import com.example.ui.components.isDisplayableMediaUri
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.delay

@Composable
fun ReelsFeedScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    onCreateVideo: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit,
    onHashtagClick: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    val reels = remember(state.posts) {
        state.posts.filter {
            it.type == "video" || it.hashtags.any { tag -> tag.equals("reel", true) || tag.equals("reels", true) }
        }
    }
    var commentTarget by remember { mutableStateOf<Post?>(null) }
    var isMuted by remember { mutableStateOf(false) }

    if (reels.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(extras.bg)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = extras.cardHover,
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.VideocamOff,
                            contentDescription = null,
                            tint = NenowaPinkHighlight,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Text(
                    text = "No reels yet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = extras.text
                )
                Text(
                    text = "Upload a video post to start the vertical feed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extras.dim
                )
                NenowaGradientButton(
                    text = "Create Video",
                    onClick = onCreateVideo,
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    modifier = Modifier.testTag("reels_empty_create_button")
                )
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { reels.size })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("reels_vertical_pager")
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val post = reels[page]
            val isActivePage = pagerState.settledPage == page
            val authorProfile = remember(state.users, post.authorId) {
                state.users.firstOrNull { it.uid == post.authorId }
            }
            val isFollowing = post.authorId in state.followingIds
            val isMine = post.authorId == state.profile?.uid
            val myReaction by remember(post.id, state.profile?.uid) {
                vm.socialRepo.observeMyReaction(post.id, state.profile?.uid.orEmpty())
            }.collectAsState(initial = null)

            ReelPageItem(
                post = post,
                isActive = isActivePage,
                isMuted = isMuted,
                isLiked = myReaction != null,
                isSaved = post.id in state.savedIds,
                isFollowing = isFollowing,
                isMine = isMine,
                onToggleMute = { isMuted = !isMuted },
                onReact = { vm.reactToPost(post, "like") },
                onOpenComments = { commentTarget = post },
                onToggleSave = { vm.toggleSave(post.id) },
                onFollow = {
                    authorProfile?.let { vm.toggleFollow(it) }
                },
                onAuthorClick = { onAuthorClick(post.authorId) },
                onShare = {
                    onShareToChat(
                        InternalRefData(
                            kind = "post",
                            id = post.id,
                            title = post.mediaTitle.ifBlank { post.authorName },
                            subtitle = post.text.take(80),
                            path = "#watch"
                        )
                    )
                },
                onHashtagClick = onHashtagClick
            )
        }

        // Minimal top Watch header pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f)
            ) {
                Text(
                    text = "Watch · Reels",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Surface(
                onClick = { isMuted = !isMuted },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reels_global_mute_button")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute reels" else "Mute reels",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    commentTarget?.let { targetPost ->
        CommentsBottomSheet(
            post = targetPost,
            currentUid = state.profile?.uid.orEmpty(),
            isAdmin = state.isAdmin,
            socialRepo = vm.socialRepo,
            onDismiss = { commentTarget = null },
            onSend = { text, replyToId, cb -> vm.addComment(targetPost, text, replyToId, cb) },
            onDeleteComment = { cid -> vm.deleteComment(targetPost, cid) }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ReelPageItem(
    post: Post,
    isActive: Boolean,
    isMuted: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    isMine: Boolean,
    onToggleMute: () -> Unit,
    onReact: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleSave: () -> Unit,
    onFollow: () -> Unit,
    onAuthorClick: () -> Unit,
    onShare: () -> Unit,
    onHashtagClick: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasValidVideo = isDisplayableMediaUri(post.mediaUrl)
    var isBuffering by remember(post.id) { mutableStateOf(hasValidVideo) }
    var isPlaying by remember(post.id) { mutableStateOf(isActive) }
    var userPaused by remember(post.id) { mutableStateOf(false) }
    var showOverlay by remember(post.id) { mutableStateOf(true) }
    var playbackError by remember(post.id) { mutableStateOf<String?>(null) }

    val exoPlayer = if (hasValidVideo) {
        remember(context, post.mediaUrl) {
            ExoPlayer.Builder(context).build().apply {
                repeatMode = Player.REPEAT_MODE_ONE
                setMediaItem(MediaItem.fromUri(post.mediaUrl))
                prepare()
            }
        }
    } else null

    LaunchedEffect(isActive, userPaused, exoPlayer) {
        if (exoPlayer != null) {
            if (isActive && !userPaused) {
                exoPlayer.playWhenReady = true
                exoPlayer.play()
                showOverlay = true
            } else {
                exoPlayer.pause()
            }
        }
    }

    LaunchedEffect(isMuted, exoPlayer) {
        exoPlayer?.volume = if (isMuted) 0f else 1f
    }

    // Auto-hide sound & playback overlay while playing (TikTok-style)
    LaunchedEffect(showOverlay, isPlaying, isActive) {
        if (showOverlay && isPlaying && isActive) {
            delay(2_600L)
            showOverlay = false
        }
    }

    if (exoPlayer != null) {
        DisposableEffect(exoPlayer, lifecycleOwner) {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) playbackError = null
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    playbackError = if (post.mediaUrl.startsWith("file://")) {
                        "Local video unavailable on this device."
                    } else {
                        "Unable to play video."
                    }
                }
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                    Lifecycle.Event.ON_RESUME -> if (isActive && !userPaused) exoPlayer.play()
                    else -> Unit
                }
            }
            exoPlayer.addListener(listener)
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                exoPlayer.removeListener(listener)
                exoPlayer.release()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (exoPlayer != null) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_texture_player, null, false) as PlayerView).apply {
                        player = exoPlayer
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                },
                update = { it.player = exoPlayer },
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        if (exoPlayer.isPlaying) {
                            userPaused = true
                            exoPlayer.pause()
                        } else {
                            userPaused = false
                            exoPlayer.play()
                        }
                        showOverlay = true
                    }
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.VideocamOff, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(44.dp))
                Text("Video file unavailable", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f))
            }
        }

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        if (isBuffering && playbackError == null && exoPlayer != null) {
            CircularProgressIndicator(
                color = NenowaPinkHighlight,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
            )
        }

        playbackError?.let { msg ->
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(msg, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                TextButton(
                    onClick = {
                        playbackError = null
                        isBuffering = true
                        userPaused = false
                        exoPlayer?.prepare()
                        exoPlayer?.play()
                    }
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = NenowaPinkHighlight)
                    Spacer(Modifier.width(4.dp))
                    Text("Retry", color = NenowaPinkHighlight)
                }
            }
        }

        // Auto-hiding play/pause indicator
        AnimatedVisibility(
            visible = exoPlayer != null && (!isPlaying || showOverlay) && !isBuffering && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        // Right-side TikTok engagement action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(contentAlignment = Alignment.BottomCenter) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onAuthorClick() }
                ) {
                    NenowaAvatar(
                        name = post.authorName.ifBlank { "Creator" },
                        photoUrl = post.authorPhoto,
                        size = 46.dp
                    )
                }
                if (!isMine && !isFollowing) {
                    Surface(
                        onClick = onFollow,
                        shape = CircleShape,
                        color = NenowaPinkHighlight,
                        modifier = Modifier
                            .size(20.dp)
                            .testTag("reel_follow_${post.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Add, contentDescription = "Follow creator", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                } else if (!isMine && isFollowing) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF22C55E),
                        modifier = Modifier.size(18.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Check, contentDescription = "Following", tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }

            ReelActionIcon(
                icon = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                label = "${post.likesCount}",
                tint = if (isLiked) NenowaRose else Color.White,
                onClick = onReact,
                testTag = "reel_like_${post.id}"
            )
            ReelActionIcon(
                icon = Icons.Filled.ChatBubbleOutline,
                label = "${post.commentsCount}",
                tint = Color.White,
                onClick = onOpenComments,
                testTag = "reel_comment_${post.id}"
            )
            ReelActionIcon(
                icon = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                label = if (isSaved) "Saved" else "Save",
                tint = if (isSaved) NenowaPinkHighlight else Color.White,
                onClick = onToggleSave,
                testTag = "reel_save_${post.id}"
            )
            ReelActionIcon(
                icon = Icons.Filled.Share,
                label = "Share",
                tint = Color.White,
                onClick = onShare,
                testTag = "reel_share_${post.id}"
            )

            // Auto-hiding spinning sound disc on video
            AnimatedVisibility(
                visible = showOverlay || !isPlaying,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onToggleMute() }
                ) {
                    SpinningVinylDisc(isSpinning = isPlaying && !isMuted)
                }
            }
        }

        // Bottom-left creator info & caption + auto-hiding sound pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 82.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "@${post.authorUsername.ifBlank { post.authorName.lowercase().replace(" ", "") }}",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onAuthorClick() }
            )
            if (post.mediaTitle.isNotBlank()) {
                Text(
                    text = post.mediaTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (post.text.isNotBlank()) {
                Text(
                    text = post.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (post.hashtags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    post.hashtags.take(3).forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = NenowaPinkHighlight,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { onHashtagClick(tag) }
                        )
                    }
                }
            }

            // Auto-hiding sound bar exclusively for videos
            AnimatedVisibility(
                visible = post.soundTitle.isNotBlank() && (showOverlay || !isPlaying),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    onClick = onToggleMute,
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = NenowaPinkHighlight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = post.soundTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold
        )
    }
}
