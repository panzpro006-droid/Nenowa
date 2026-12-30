package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import coil.compose.SubcomposeAsyncImage
import com.example.data.PlayingTrack
import com.example.data.Post
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaSky

fun isDisplayableMediaUri(raw: String): Boolean {
    val clean = raw.trim()
    if (clean.isEmpty()) return false
    return clean.startsWith("https://", ignoreCase = true) ||
        clean.startsWith("http://", ignoreCase = true) ||
        clean.startsWith("content://", ignoreCase = true) ||
        clean.startsWith("file://", ignoreCase = true)
}

fun isPlayableAudioUrl(raw: String): Boolean {
    val clean = raw.trim()
    return clean.startsWith("https://", ignoreCase = true) ||
        clean.startsWith("http://", ignoreCase = true)
}

fun shouldShowReadMoreFallback(text: String, collapsedMaxChars: Int = 110, collapsedMaxLines: Int = 2): Boolean {
    if (text.length > collapsedMaxChars) return true
    return text.count { it == '\n' } >= collapsedMaxLines
}

fun isLocalDeviceMediaUri(raw: String): Boolean {
    val clean = raw.trim()
    return clean.startsWith("file://", ignoreCase = true) ||
        clean.startsWith("content://", ignoreCase = true)
}

suspend fun copyPickedImageToInternal(
    context: Context,
    sourceUri: Uri,
    folderName: String,
    filePrefix: String
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.filesDir, folderName).apply { mkdirs() }
        val mime = context.contentResolver.getType(sourceUri).orEmpty()
        val ext = when {
            mime.contains("png", ignoreCase = true) -> "png"
            mime.contains("webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }
        val dest = File(dir, "${filePrefix}_${System.currentTimeMillis()}.$ext")
        val input = context.contentResolver.openInputStream(sourceUri)
            ?: error("Unable to read selected image")
        input.use { stream ->
            dest.outputStream().use { out -> stream.copyTo(out) }
        }
        Uri.fromFile(dest).toString()
    }
}

@Composable
fun PostMediaCard(
    post: Post,
    isPlayingAudio: Boolean,
    onPlayTrack: (PlayingTrack?) -> Unit
) {
    val extras = LocalNenowaColors.current
    val uriHandler = LocalUriHandler.current
    var showFullImage by remember { mutableStateOf(false) }

    when (post.type) {
        "photo" -> {
            if (isDisplayableMediaUri(post.mediaUrl)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 380.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(extras.bg)
                        .clickable { showFullImage = true }
                        .testTag("post_photo_${post.id}")
                ) {
                    SubcomposeAsyncImage(
                        model = post.mediaUrl,
                        contentDescription = post.mediaTitle.ifBlank { "Post photo by ${post.authorName}" },
                        contentScale = ContentScale.Crop,
                        loading = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = NenowaPinkHighlight,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        },
                        error = {
                            EmptyMediaNotice(
                                icon = Icons.Filled.BrokenImage,
                                label = "Image could not be loaded",
                                hint = if (post.mediaUrl.startsWith("file://")) {
                                    "This local device image is only available on the device that posted it."
                                } else {
                                    "Check that the image URL is reachable."
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    )
                    if (post.mediaUrl.startsWith("file://")) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Local photo",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                EmptyMediaNotice(
                    icon = Icons.Filled.Image,
                    label = "No image attached",
                    hint = "This photo post doesn't have an image file linked yet."
                )
            }

            if (showFullImage) {
                Dialog(
                    onDismissRequest = { showFullImage = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.96f))
                            .clickable { showFullImage = false }
                    ) {
                        SubcomposeAsyncImage(
                            model = post.mediaUrl,
                            contentDescription = post.mediaTitle.ifBlank { "Full image" },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                        )
                        IconButton(
                            onClick = { showFullImage = false },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close image", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        "video" -> {
            if (isDisplayableMediaUri(post.mediaUrl)) {
                PostVideoPlayer(
                    videoUrl = post.mediaUrl,
                    title = post.mediaTitle.ifBlank { "Video by ${post.authorName}" },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("post_video_${post.id}")
                )
            } else {
                EmptyMediaNotice(
                    icon = Icons.Filled.VideocamOff,
                    label = "No video attached",
                    hint = "This video post doesn't have a playable video file linked yet."
                )
            }
        }

        "music" -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(extras.cardHover)
                    .border(1.dp, extras.line, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NenowaPinkHighlight.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, NenowaPinkHighlight.copy(alpha = 0.38f)),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        SpinningVinylDisc(isSpinning = isPlayingAudio)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.mediaTitle.ifBlank { "Creator Track" },
                        style = MaterialTheme.typography.titleSmall,
                        color = extras.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val playable = isPlayableAudioUrl(post.mediaUrl)
                IconButton(
                    onClick = {
                        if (isPlayingAudio) {
                            onPlayTrack(null)
                        } else if (playable) {
                            onPlayTrack(
                                PlayingTrack(
                                    url = post.mediaUrl,
                                    title = post.mediaTitle.ifBlank { "Track" },
                                    artist = post.authorName
                                )
                            )
                        }
                    },
                    enabled = playable
                ) {
                    Icon(
                        imageVector = if (isPlayingAudio) Icons.Filled.Stop else if (playable) Icons.Filled.PlayArrow else Icons.Filled.MusicNote,
                        contentDescription = if (isPlayingAudio) "Stop track" else "Play track",
                        tint = if (playable) NenowaPinkHighlight else extras.dim
                    )
                }
            }
        }

        "link" -> {
            if (post.linkUrl.isNotBlank()) {
                val safeLink = post.linkUrl.trim()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(extras.cardHover)
                        .border(1.dp, extras.line, RoundedCornerShape(12.dp))
                        .clickable(enabled = safeLink.startsWith("https://", ignoreCase = true) || safeLink.startsWith("http://", ignoreCase = true)) {
                            runCatching { uriHandler.openUri(safeLink) }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Link, contentDescription = "Link", tint = NenowaSky, modifier = Modifier.size(18.dp))
                    Text(
                        text = safeLink,
                        style = MaterialTheme.typography.bodySmall,
                        color = NenowaSky,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyMediaNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    hint: String
) {
    val extras = LocalNenowaColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = extras.bg,
        border = BorderStroke(1.dp, extras.line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = extras.dim, modifier = Modifier.size(28.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = extras.text)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = extras.dim)
        }
    }
}

@Composable
fun PostVideoPlayer(
    videoUrl: String,
    title: String,
    modifier: Modifier = Modifier
) {
    var fullscreen by remember(videoUrl) { mutableStateOf(false) }

    Box(modifier = modifier.background(Color.Black)) {
        if (!fullscreen) {
            InlineExoVideoSurface(
                videoUrl = videoUrl,
                title = title,
                startMuted = true,
                onFullscreen = { fullscreen = true },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (fullscreen) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                InlineExoVideoSurface(
                    videoUrl = videoUrl,
                    title = title,
                    startMuted = false,
                    onFullscreen = null,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { fullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.65f), modifier = Modifier.size(38.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, contentDescription = "Close fullscreen video", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun InlineExoVideoSurface(
    videoUrl: String,
    title: String,
    startMuted: Boolean,
    onFullscreen: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isBuffering by remember(videoUrl) { mutableStateOf(true) }
    var isPlaying by remember(videoUrl) { mutableStateOf(true) }
    var userPaused by remember(videoUrl) { mutableStateOf(false) }
    var isMuted by remember(videoUrl, startMuted) { mutableStateOf(startMuted) }
    var showControls by remember(videoUrl) { mutableStateOf(false) }
    var playbackError by remember(videoUrl) { mutableStateOf<String?>(null) }

    val exoPlayer = remember(context, videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            setMediaItem(MediaItem.fromUri(videoUrl))
            prepare()
        }
    }

    // Auto-hide TikTok-style controls while video is actively playing
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(2_400L)
            showControls = false
        }
    }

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
                playbackError = if (videoUrl.startsWith("file://")) {
                    "Video unavailable on this device."
                } else {
                    "Video could not be played. Tap retry."
                }
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> if (!userPaused) exoPlayer.play()
                else -> Unit
            }
        }
        exoPlayer.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isMuted, exoPlayer) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.view_texture_player, null, false) as PlayerView).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = if (onFullscreen == null) {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                }
            },
            update = { it.player = exoPlayer },
            modifier = Modifier
                .fillMaxSize()
                .clickable {
                    if (exoPlayer.isPlaying) {
                        userPaused = true
                        exoPlayer.pause()
                        showControls = true
                    } else {
                        userPaused = false
                        exoPlayer.play()
                        showControls = true
                    }
                }
        )

        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = NenowaPinkHighlight,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(32.dp)
            )
        }

        // Subtle center play icon only when paused or briefly after tap
        AnimatedVisibility(
            visible = (!isPlaying || showControls) && !isBuffering && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        playbackError?.let { msg ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(msg, style = MaterialTheme.typography.bodySmall, color = Color.White)
                TextButton(
                    onClick = {
                        playbackError = null
                        isBuffering = true
                        userPaused = false
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = NenowaPinkHighlight)
                    Text("Retry", color = NenowaPinkHighlight, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }

        // Auto-hiding TikTok-style minimal bottom bar (mute & fullscreen)
        AnimatedVisibility(
            visible = showControls || !isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        showControls = true
                    }
                ) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), modifier = Modifier.size(32.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (onFullscreen != null) {
                    IconButton(onClick = onFullscreen) {
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), modifier = Modifier.size(32.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Fullscreen,
                                    contentDescription = "Open fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tiny persistent mute indicator in bottom-end when controls auto-hide
        AnimatedVisibility(
            visible = !showControls && isPlaying && isMuted && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Surface(
                onClick = {
                    isMuted = false
                    showControls = true
                },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.VolumeOff,
                    contentDescription = "Tap to unmute video",
                    tint = Color.White,
                    modifier = Modifier.padding(6.dp).size(16.dp)
                )
            }
        }
    }
}

@Composable
fun CollapsiblePostDescription(
    title: String,
    text: String,
    postId: String,
    collapsedMaxLines: Int = 2
) {
    val extras = LocalNenowaColors.current
    var expanded by remember(postId) { mutableStateOf(false) }
    var overflowDetected by remember(postId, text) { mutableStateOf(false) }
    val showToggle = expanded || overflowDetected || shouldShowReadMoreFallback(text, collapsedMaxLines = collapsedMaxLines)

    if (title.isBlank() && text.isBlank()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 20.sp,
                    letterSpacing = (-0.2).sp
                ),
                color = extras.text,
                fontWeight = FontWeight.Bold,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (text.isNotBlank()) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    lineHeight = 20.5.sp
                ),
                color = extras.text,
                maxLines = if (expanded) Int.MAX_VALUE else collapsedMaxLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layoutResult ->
                    if (!expanded && layoutResult.hasVisualOverflow) {
                        overflowDetected = true
                    }
                }
            )
            if (showToggle) {
                Text(
                    text = if (expanded) "Show less" else "See more",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                    color = extras.dim,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { expanded = !expanded }
                        .padding(vertical = 2.dp)
                        .testTag("post_read_more_$postId")
                )
            }
        }
    }
}
