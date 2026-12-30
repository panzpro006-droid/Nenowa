package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LIVE_CATEGORIES
import com.example.data.LiveStream
import com.example.data.formatViewerCount
import com.example.data.isValidLiveStreamUrl
import com.example.ui.components.LiveCameraPreview
import com.example.ui.components.LivePulsingDot
import com.example.ui.components.LiveStagePosterBackdrop
import com.example.ui.components.MediaUploadProgressCard
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.copyPickedImageToInternal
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
fun LiveScreen(
    state: NenowaMainState,
    onGoLiveClick: () -> Unit,
    onOpenStream: (String) -> Unit,
    onOpenProfile: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    var selectedCategory by remember { mutableStateOf("all") }

    val activeStreams = remember(state.liveStreams, selectedCategory) {
        state.liveStreams.filter {
            it.status == "live" && (selectedCategory == "all" || it.category == selectedCategory)
        }
    }
    val endedStreams = remember(state.liveStreams, selectedCategory) {
        state.liveStreams.filter {
            it.status != "live" && (selectedCategory == "all" || it.category == selectedCategory)
        }.take(10)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_nenowa_video),
                    contentDescription = "NENOWA Live Stage",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x3307060F), Color(0xBB07060F), Color(0xF007060F))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = NenowaRose.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LivePulsingDot(color = NenowaRose)
                                Text(
                                    text = if (state.activeLiveCount > 0) "${state.activeLiveCount} LIVE NOW" else "LIVE STAGE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = "Broadcast live & chat in real time",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    NenowaGradientButton(
                        text = "Go Live",
                        onClick = onGoLiveClick,
                        leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("go_live_cta_button")
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == "all",
                        onClick = { selectedCategory = "all" },
                        label = { Text("All") }
                    )
                }
                items(LIVE_CATEGORIES, key = { it.first }) { (key, label) ->
                    FilterChip(
                        selected = selectedCategory == key,
                        onClick = { selectedCategory = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LivePulsingDot(color = NenowaRose)
                Text(
                    text = "Live Now (${activeStreams.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.text,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (activeStreams.isEmpty()) {
            item {
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sensors,
                            contentDescription = null,
                            tint = NenowaPinkHighlight,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No creators are live right now",
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.text,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Start the first broadcast with live camera preview, Q&A, and instant chat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                        OutlinedButton(
                            onClick = onGoLiveClick,
                            shape = CircleShape
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start Broadcast")
                        }
                    }
                }
            }
        } else {
            items(activeStreams, key = { it.id }) { stream ->
                LiveStreamCard(
                    stream = stream,
                    isHost = stream.hostId == state.profile?.uid,
                    onOpen = { onOpenStream(stream.id) },
                    onOpenProfile = { onOpenProfile(stream.hostId) }
                )
            }
        }

        if (endedStreams.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Broadcasts",
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.text,
                    fontWeight = FontWeight.Bold
                )
            }
            items(endedStreams, key = { "ended_${it.id}" }) { stream ->
                LiveStreamCard(
                    stream = stream,
                    isHost = stream.hostId == state.profile?.uid,
                    onOpen = { onOpenStream(stream.id) },
                    onOpenProfile = { onOpenProfile(stream.hostId) }
                )
            }
        }
    }
}

@Composable
private fun LiveStreamCard(
    stream: LiveStream,
    isHost: Boolean,
    onOpen: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val isLive = stream.status == "live"
    val categoryLabel = LIVE_CATEGORIES.firstOrNull { it.first == stream.category }?.second ?: "Live"

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        color = extras.card,
        border = BorderStroke(
            width = 1.dp,
            color = if (isLive) NenowaRose.copy(alpha = 0.45f) else extras.line
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_stream_card_${stream.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(154.dp)
                    .background(Color(0xFF1A1230))
            ) {
                LiveStagePosterBackdrop(
                    coverUrl = stream.coverUrl,
                    hostPhotoUrl = stream.hostPhoto,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x4407060F), Color(0xBB07060F))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isLive) NenowaRose else Color.Black.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isLive) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                            Text(
                                text = if (isLive) "LIVE" else "ENDED",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (stream.streamUrl.startsWith("https://")) {
                            NenowaPillBadge("HD STREAM", NenowaEmerald)
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.6f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Text(
                                    text = formatViewerCount(stream.viewerCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Open broadcast",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NenowaPillBadge(categoryLabel, NenowaSky)
                    if (isHost) {
                        NenowaPillBadge("Your Stream", NenowaPinkHighlight)
                    }
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stream.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.text,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenProfile() }
                    ) {
                        NenowaAvatar(name = stream.hostName, photoUrl = stream.hostPhoto, size = 28.dp)
                        Text(
                            text = stream.hostName,
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (stream.hostVerified) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = NenowaVerifiedBlue, modifier = Modifier.size(14.dp))
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = NenowaRose, modifier = Modifier.size(14.dp))
                        Text(
                            text = formatViewerCount(stream.likesCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GoLiveSetupScreen(
    vm: NenowaViewModel,
    onBack: () -> Unit,
    onStreamStarted: (String) -> Unit
) {
    val context = LocalContext.current
    val extras = LocalNenowaColors.current
    val state by vm.state.collectAsState()
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasCameraPermission || !hasAudioPermission) {
            permissionDeniedOnce = true
        }
    }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("talk") }
    var streamUrl by remember { mutableStateOf("") }
    var coverUri by remember { mutableStateOf("") }
    var isCopyingCover by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var cameraMuted by remember { mutableStateOf(false) }
    var micMuted by remember { mutableStateOf(false) }
    var isStarting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isCopyingCover = true
            scope.launch {
                copyPickedImageToInternal(
                    context = context,
                    sourceUri = uri,
                    folderName = "live_covers",
                    filePrefix = "live_cover"
                ).onSuccess { saved ->
                    coverUri = saved
                }.onFailure { err ->
                    errorMsg = err.message ?: "Failed to load cover image."
                }
                isCopyingCover = false
            }
        }
    }

    val urlValid = isValidLiveStreamUrl(streamUrl)
    val canStart = title.trim().length in 2..100 && urlValid && !isStarting && !isCopyingCover

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("go_live_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.text)
                }
                Column {
                    Text("Go Live Studio", style = MaterialTheme.typography.titleLarge, color = extras.text, fontWeight = FontWeight.Bold)
                    Text("Configure your broadcast before going on air", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF0E0B1D))
            ) {
                if (hasCameraPermission) {
                    LiveCameraPreview(
                        useFrontCamera = useFrontCamera,
                        torchEnabled = false,
                        cameraMuted = cameraMuted,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(38.dp))
                        Text(
                            text = if (permissionDeniedOnce) {
                                "Camera access denied. You can still go live with chat or attach an HTTPS stream URL."
                            } else {
                                stringResource(R.string.live_camera_permission_rationale)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NenowaPinkHighlight),
                            modifier = Modifier.testTag("grant_camera_permission_button")
                        ) {
                            Text("Enable Camera & Mic", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Studio preview controls
                if (hasCameraPermission) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioToggleIcon(
                            icon = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            label = if (micMuted) "Unmute mic" else "Mute mic",
                            active = !micMuted,
                            onClick = { micMuted = !micMuted }
                        )
                        StudioToggleIcon(
                            icon = if (cameraMuted) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                            label = if (cameraMuted) "Enable camera" else "Pause camera",
                            active = !cameraMuted,
                            onClick = { cameraMuted = !cameraMuted }
                        )
                        StudioToggleIcon(
                            icon = Icons.Filled.Cameraswitch,
                            label = "Flip camera",
                            active = true,
                            onClick = { useFrontCamera = !useFrontCamera }
                        )
                    }
                }
            }
        }

        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(100); errorMsg = null },
                        label = { Text("Broadcast title *") },
                        placeholder = { Text("e.g. Friday Acoustic Session") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("go_live_title_input")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(400) },
                        label = { Text("Description (optional)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Category", style = MaterialTheme.typography.labelLarge, color = extras.text)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LIVE_CATEGORIES, key = { it.first }) { (key, label) ->
                            FilterChip(
                                selected = selectedCategory == key,
                                onClick = { selectedCategory = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it.take(600); errorMsg = null },
                        label = { Text("HLS (.m3u8) / MP4 Stream URL (optional)") },
                        placeholder = { Text("https://...") },
                        leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                        isError = !urlValid,
                        supportingText = {
                            Text(
                                text = if (!urlValid) {
                                    "Must start with https://"
                                } else {
                                    "Optional: lets remote viewers watch live HD video via ExoPlayer."
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("go_live_stream_url_input")
                    )

                    OutlinedButton(
                        onClick = {
                            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isStarting && !isCopyingCover,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("go_live_cover_picker_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isCopyingCover -> "Preparing cover image..."
                                coverUri.isNotBlank() -> "Cover photo selected (tap to change)"
                                else -> "Upload Stream Cover Photo (recommended)"
                            }
                        )
                    }

                    if (state.isUploadingMedia) {
                        MediaUploadProgressCard(
                            progress = state.mediaUploadProgress,
                            stageLabel = state.mediaUploadStatus.ifBlank { "Uploading cover..." },
                            bytesLabel = state.mediaUploadBytesLabel,
                            compressionNote = state.mediaUploadCompressionNote,
                            onCancel = {
                                isStarting = false
                                vm.cancelMediaUpload()
                            }
                        )
                    }

                    errorMsg?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = NenowaRose)
                    }

                    NenowaGradientButton(
                        text = if (isStarting) "Starting…" else "Start Live Broadcast",
                        enabled = canStart,
                        onClick = {
                            isStarting = true
                            errorMsg = null
                            vm.startLiveBroadcast(
                                title = title,
                                description = description,
                                category = selectedCategory,
                                streamUrl = streamUrl,
                                coverUrl = coverUri,
                                context = context,
                                onStarted = { created ->
                                    isStarting = false
                                    if (cameraMuted || micMuted) {
                                        vm.updateLiveControls(
                                            streamId = created.id,
                                            cameraMuted = cameraMuted,
                                            micMuted = micMuted
                                        )
                                    }
                                    onStreamStarted(created.id)
                                },
                                onError = { msg ->
                                    isStarting = false
                                    errorMsg = msg
                                }
                            )
                        },
                        leadingIcon = {
                            if (isStarting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(Icons.Filled.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_broadcast_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioToggleIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) {
        Surface(
            shape = CircleShape,
            color = if (active) Color.Black.copy(alpha = 0.62f) else NenowaRose.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}
