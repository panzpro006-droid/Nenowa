package com.example.ui.components

import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import android.view.LayoutInflater
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.LiveChatMessage
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

@Composable
fun LiveCameraPreview(
    useFrontCamera: Boolean,
    torchEnabled: Boolean,
    cameraMuted: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraError by remember { mutableStateOf<String?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(torchEnabled, useFrontCamera, boundCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        runCatching {
            if (cam.cameraInfo.hasFlashUnit() && !useFrontCamera) {
                cam.cameraControl.enableTorch(torchEnabled)
            }
        }
    }

    DisposableEffect(lifecycleOwner, useFrontCamera, cameraMuted) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        val executor = ContextCompat.getMainExecutor(context)

        if (!cameraMuted) {
            providerFuture.addListener({
                runCatching {
                    val p = providerFuture.get()
                    provider = p
                    p.unbindAll()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val fallbackSelector = if (p.hasCamera(selector)) {
                        selector
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    boundCamera = p.bindToLifecycle(lifecycleOwner, fallbackSelector, preview)
                    cameraError = null
                }.onFailure { err ->
                    cameraError = err.localizedMessage ?: "Camera preview unavailable on this device."
                }
            }, executor)
        } else {
            runCatching { providerFuture.get().unbindAll() }
            boundCamera = null
        }

        onDispose {
            runCatching { provider?.unbindAll() }
            boundCamera = null
        }
    }

    Box(modifier = modifier.background(Color(0xFF0A0816))) {
        if (!cameraMuted && cameraError == null) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.VideocamOff,
                            contentDescription = "Camera off",
                            tint = NenowaPinkHighlight,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = if (cameraMuted) "Camera paused" else cameraError.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun LiveStreamVideoPlayer(
    streamUrl: String,
    posterImageUrl: String = "",
    hostName: String = "",
    hostPhotoUrl: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isBuffering by remember(streamUrl) { mutableStateOf(true) }
    var hasRenderedFirstFrame by remember(streamUrl) { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }

    val exoPlayer = remember(context, streamUrl) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
            setMediaItem(MediaItem.fromUri(streamUrl))
            prepare()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                }
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
                playbackError = null
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                hasRenderedFirstFrame = false
                playbackError = "Live stream unavailable right now. Tap retry."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isMuted, exoPlayer) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    Box(modifier = modifier.background(Color(0xFF140D28))) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.view_texture_player, null, false) as PlayerView).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            update = { view ->
                view.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        // Show real poster/cover image (never a black screen) until first video frame renders or on error
        if (!hasRenderedFirstFrame || playbackError != null) {
            LiveStagePosterBackdrop(
                coverUrl = posterImageUrl,
                hostPhotoUrl = hostPhotoUrl,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x8807060F), Color(0x5507060F), Color(0xCC07060F))
                        )
                    )
            )
        }

        if (isBuffering && playbackError == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hostName.isNotBlank()) {
                    NenowaAvatar(name = hostName, photoUrl = hostPhotoUrl, size = 56.dp)
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, NenowaPinkHighlight.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = NenowaPinkHighlight,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Connecting to live stream...",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        playbackError?.let { msg ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, NenowaPinkHighlight.copy(alpha = 0.45f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hostName.isNotBlank()) {
                        NenowaAvatar(name = hostName, photoUrl = hostPhotoUrl, size = 48.dp)
                    }
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    TextButton(
                        onClick = {
                            playbackError = null
                            isBuffering = true
                            hasRenderedFirstFrame = false
                            exoPlayer.prepare()
                            exoPlayer.play()
                        }
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = NenowaPinkHighlight)
                        Text("Retry", color = NenowaPinkHighlight, modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }

        IconButton(
            onClick = { isMuted = !isMuted },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .testTag("live_player_mute_button")
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute stream" else "Mute stream",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

data class FloatingHeartEvent(
    val id: Long,
    val emoji: String = "❤️",
    val lane: Float = 0.5f
)

@Composable
fun FloatingHeartsOverlay(
    hearts: List<FloatingHeartEvent>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        hearts.forEach { heart ->
            val progress = remember(heart.id) { Animatable(0f) }
            LaunchedEffect(heart.id) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1900, easing = LinearEasing)
                )
            }
            val p = progress.value
            if (p < 0.99f) {
                val sway = sin(p * Math.PI * 2.5).toFloat() * 18f
                val riseDp = (-p * 240f)
                val xOffset = ((heart.lane - 0.5f) * 64f) + sway
                Text(
                    text = heart.emoji,
                    fontSize = (22f + (1f - p) * 6f).sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset {
                            IntOffset(
                                x = xOffset.dp.toPx().roundToInt(),
                                y = riseDp.dp.toPx().roundToInt()
                            )
                        }
                        .alpha((1f - p).coerceIn(0f, 1f))
                )
            }
        }
    }
}

@Composable
fun LiveChatMessageRow(
    msg: LiveChatMessage,
    isHostMessage: Boolean,
    canModerate: Boolean,
    onSenderClick: (String) -> Unit,
    onPin: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val extras = LocalNenowaColors.current

    if (msg.type == "system") {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = NenowaPinkHighlight.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, NenowaPinkHighlight.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = msg.text,
                style = MaterialTheme.typography.labelSmall,
                color = NenowaPinkHighlight,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        return
    }

    val isQuestion = msg.type == "question"
    val bubbleBg = when {
        isQuestion -> NenowaSky.copy(alpha = 0.14f)
        isHostMessage -> NenowaPinkHighlight.copy(alpha = 0.14f)
        else -> extras.bg.copy(alpha = 0.65f)
    }
    val bubbleBorder = when {
        isQuestion -> NenowaSky.copy(alpha = 0.45f)
        isHostMessage -> NenowaPinkHighlight.copy(alpha = 0.45f)
        else -> extras.line.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bubbleBg,
        border = BorderStroke(1.dp, bubbleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onSenderClick(msg.senderId) }
            ) {
                NenowaAvatar(name = msg.senderName, photoUrl = msg.senderPhoto, size = 28.dp)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isHostMessage) NenowaPinkHighlight else extras.text,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onSenderClick(msg.senderId) }
                    )
                    if (msg.senderVerified) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Verified",
                            tint = NenowaVerifiedBlue,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (isHostMessage) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = NenowaRose.copy(alpha = 0.25f)
                        ) {
                            Text(
                                text = "HOST",
                                style = MaterialTheme.typography.labelSmall,
                                color = NenowaRose,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (isQuestion) {
                        Icon(
                            imageVector = Icons.Filled.HelpOutline,
                            contentDescription = "Question",
                            tint = NenowaSky,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Q&A",
                            style = MaterialTheme.typography.labelSmall,
                            color = NenowaSky,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.text
                )
            }
            if (canModerate || onDelete != null || onPin != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onPin != null) {
                        IconButton(onClick = onPin) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pin message",
                                tint = NenowaAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete message",
                                tint = extras.dim,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveStagePosterBackdrop(
    coverUrl: String,
    hostPhotoUrl: String = "",
    modifier: Modifier = Modifier
) {
    val bestUrl = coverUrl.trim().takeIf { isDisplayableMediaUri(it) }
        ?: hostPhotoUrl.trim().takeIf { isDisplayableMediaUri(it) }

    if (bestUrl != null) {
        SubcomposeAsyncImage(
            model = bestUrl,
            contentDescription = "Live stream cover",
            contentScale = ContentScale.Crop,
            modifier = modifier,
            error = {
                Image(
                    painter = painterResource(R.drawable.img_nenowa_video),
                    contentDescription = "Live stage backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    } else {
        Image(
            painter = painterResource(R.drawable.img_nenowa_video),
            contentDescription = "Live stage backdrop",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}
