package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.InternalRefData
import com.example.data.LiveChatMessage
import com.example.data.LiveStream
import com.example.data.LiveViewer
import com.example.data.filterActiveViewers
import com.example.data.formatStreamDuration
import com.example.data.formatViewerCount
import com.example.data.isValidLiveStreamUrl
import com.example.ui.components.FloatingHeartEvent
import com.example.ui.components.FloatingHeartsOverlay
import com.example.ui.components.LiveCameraPreview
import com.example.ui.components.LiveChatMessageRow
import com.example.ui.components.LivePulsingDot
import com.example.ui.components.LiveStagePosterBackdrop
import com.example.ui.components.LiveStreamVideoPlayer
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaPillBadge
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlin.random.Random
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveRoomScreen(
    streamId: String,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit
) {
    val context = LocalContext.current
    val extras = LocalNenowaColors.current
    val scope = rememberCoroutineScope()
    val me = state.profile

    var stream by remember(streamId) {
        mutableStateOf<LiveStream?>(state.liveStreams.firstOrNull { it.id == streamId })
    }
    var streamLoaded by remember(streamId) { mutableStateOf(stream != null) }
    var messages by remember(streamId) { mutableStateOf<List<LiveChatMessage>>(emptyList()) }
    var viewers by remember(streamId) { mutableStateOf<List<LiveViewer>>(emptyList()) }

    var useFrontCamera by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var showEndDialog by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showViewersSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var draftMessage by remember { mutableStateOf("") }
    var askQuestionMode by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var pendingLikes by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    val floatingHearts = remember { mutableStateListOf<FloatingHeartEvent>() }
    var nextHeartId by remember { mutableLongStateOf(1L) }
    var lastObservedLikes by remember(streamId) { mutableLongStateOf(stream?.likesCount ?: 0L) }

    val hasCameraPerm = remember {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    // Real-time stream, messages, and viewers listeners
    LaunchedEffect(streamId) {
        launch {
            vm.liveRepo.observeStream(streamId)
                .catch { /* keep existing snapshot */ }
                .collect { s ->
                    if (s != null) {
                        val delta = (s.likesCount - lastObservedLikes).coerceIn(0L, 4L)
                        if (lastObservedLikes > 0L && delta > 0L) {
                            repeat(delta.toInt()) {
                                val id = nextHeartId++
                                floatingHearts.add(FloatingHeartEvent(id, "❤️", Random.nextFloat()))
                            }
                        }
                        lastObservedLikes = s.likesCount
                    }
                    stream = s
                    streamLoaded = true
                }
        }
        launch {
            vm.liveRepo.observeMessages(streamId)
                .catch { /* non-fatal */ }
                .collect { messages = it }
        }
        launch {
            vm.liveRepo.observeViewers(streamId)
                .catch { /* non-fatal */ }
                .collect { viewers = it }
        }
    }

    // Trim expired floating heart animations
    LaunchedEffect(floatingHearts.size) {
        if (floatingHearts.size > 24) {
            floatingHearts.removeRange(0, floatingHearts.size - 16)
        }
    }

    // Live elapsed timer
    LaunchedEffect(stream?.startedAt, stream?.status) {
        while (isActive) {
            val startMs = stream?.startedAt?.toDate()?.time
            if (startMs != null && stream?.status == "live") {
                elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
            }
            delay(1000L)
        }
    }

    // Batched likes flush to Firestore (max 25 per write per rules)
    LaunchedEffect(pendingLikes) {
        if (pendingLikes > 0L) {
            delay(600L)
            val batch = pendingLikes.coerceIn(1L, 25L)
            pendingLikes -= batch
            vm.sendLiveLikeBurst(streamId, batch)
        }
    }

    val currentStream = stream
    val isHost = currentStream != null && me?.uid == currentStream.hostId
    val isLive = currentStream?.status == "live"
    val canModerate = isHost || state.isAdmin

    // Viewer presence join / heartbeat / clean leave
    DisposableEffect(streamId, me?.uid, isHost, isLive) {
        var joined = false
        val pingJob = if (me != null && !isHost && isLive) {
            scope.launch {
                joined = true
                vm.liveRepo.joinAsViewer(streamId, me, incrementCounter = true)
                while (isActive) {
                    delay(45_000L)
                    vm.liveRepo.pingViewer(streamId, me)
                }
            }
        } else null

        onDispose {
            pingJob?.cancel()
            if (joined) {
                scope.launch {
                    withContext(NonCancellable) {
                        vm.liveRepo.leaveAsViewer(streamId, stream?.viewerCount ?: 0L)
                    }
                }
            }
        }
    }

    BackHandler {
        if (isHost && isLive) {
            showEndDialog = true
        } else {
            onBack()
        }
    }

    val spawnLocalHeart: (String) -> Unit = { emoji ->
        val id = nextHeartId++
        floatingHearts.add(FloatingHeartEvent(id, emoji, Random.nextFloat()))
        if (isLive) {
            pendingLikes = (pendingLikes + 1L).coerceAtMost(25L)
        }
    }

    if (!streamLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(extras.bg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = NenowaPinkHighlight)
        }
        return
    }

    if (currentStream == null) {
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
                Text("Broadcast not found", style = MaterialTheme.typography.titleMedium, color = extras.text)
                Text("This live session may have been removed.", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                Button(onClick = onBack) { Text("Back to Live Stage") }
            }
        }
        return
    }

    val activeViewers = remember(viewers) {
        filterActiveViewers(viewers, System.currentTimeMillis())
    }
    val hostProfile = state.users.firstOrNull { it.uid == currentStream.hostId }
    val isFollowingHost = currentStream.hostId in state.followingIds
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val stageContent: @Composable (Modifier) -> Unit = { stageMod ->
        Box(
            modifier = stageMod
                .background(Color(0xFF06040C))
        ) {
            when {
                isHost && isLive && hasCameraPerm -> {
                    LiveCameraPreview(
                        useFrontCamera = useFrontCamera,
                        torchEnabled = torchEnabled,
                        cameraMuted = currentStream.cameraMuted,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                currentStream.streamUrl.startsWith("https://") -> {
                    LiveStreamVideoPlayer(
                        streamUrl = currentStream.streamUrl,
                        posterImageUrl = currentStream.coverUrl,
                        hostName = currentStream.hostName,
                        hostPhotoUrl = currentStream.hostPhoto,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    LiveStageHostPlaceholder(
                        stream = currentStream,
                        isHost = isHost,
                        onAttachUrl = if (isHost && isLive) ({ showUrlDialog = true }) else null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Top readability scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color(0xCC06040C), Color.Transparent)))
            )

            // Bottom readability scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC06040C))))
            )

            // Floating hearts animation overlay
            FloatingHeartsOverlay(
                hearts = floatingHearts,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 54.dp)
                    .size(width = 110.dp, height = 260.dp)
            )

            // Top bar overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { if (isHost && isLive) showEndDialog = true else onBack() },
                    modifier = Modifier.testTag("live_room_back_button")
                ) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), modifier = Modifier.size(34.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Leave broadcast", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Host pill
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .minimumInteractiveComponentSize()
                        .clickable { onOpenProfile(currentStream.hostId) }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NenowaAvatar(name = currentStream.hostName, photoUrl = currentStream.hostPhoto, size = 28.dp)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = currentStream.hostName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (currentStream.hostVerified) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NenowaVerifiedBlue, modifier = Modifier.size(12.dp))
                                }
                            }
                            Text(
                                text = if (isLive) formatStreamDuration(elapsedSec) else "Ended",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                // Viewer count pill
                Surface(
                    onClick = { showViewersSheet = true },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("live_viewer_count_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Viewers", tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            text = formatViewerCount(maxOf(currentStream.viewerCount, activeViewers.size.toLong())),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // LIVE badge
                Surface(
                    shape = CircleShape,
                    color = if (isLive) NenowaRose else Color.DarkGray
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLive) LivePulsingDot(color = Color.White)
                        Text(
                            text = if (isLive) "LIVE" else "ENDED",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Bottom stage controls overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentStream.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "❤️ ${formatViewerCount(currentStream.likesCount + pendingLikes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        if (currentStream.micMuted) {
                            Text("Mic muted", style = MaterialTheme.typography.labelSmall, color = NenowaAmber)
                        }
                    }
                }

                if (isHost && isLive) {
                    IconButton(onClick = { vm.updateLiveControls(streamId, micMuted = !currentStream.micMuted) }) {
                        Icon(
                            imageVector = if (currentStream.micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = "Toggle mic",
                            tint = if (currentStream.micMuted) NenowaRose else Color.White
                        )
                    }
                    IconButton(onClick = { vm.updateLiveControls(streamId, cameraMuted = !currentStream.cameraMuted) }) {
                        Icon(
                            imageVector = if (currentStream.cameraMuted) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                            contentDescription = "Toggle camera",
                            tint = if (currentStream.cameraMuted) NenowaRose else Color.White
                        )
                    }
                    if (hasCameraPerm && !currentStream.cameraMuted) {
                        IconButton(onClick = { useFrontCamera = !useFrontCamera; if (useFrontCamera) torchEnabled = false }) {
                            Icon(Icons.Filled.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
                        }
                        if (!useFrontCamera) {
                            IconButton(onClick = { torchEnabled = !torchEnabled }) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                    contentDescription = "Toggle torch",
                                    tint = if (torchEnabled) NenowaAmber else Color.White
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showUrlDialog = true }) {
                        Icon(Icons.Filled.Link, contentDescription = "Stream URL", tint = NenowaEmerald)
                    }
                    IconButton(
                        onClick = { showEndDialog = true },
                        modifier = Modifier.testTag("end_broadcast_button")
                    ) {
                        Icon(Icons.Filled.StopCircle, contentDescription = "End live", tint = NenowaRose)
                    }
                } else {
                    if (hostProfile != null && !isHost) {
                        Surface(
                            onClick = { vm.toggleFollow(hostProfile) },
                            shape = CircleShape,
                            color = if (isFollowingHost) Color.Black.copy(alpha = 0.6f) else NenowaPinkHighlight,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = if (isFollowingHost) "Following" else "Follow",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFollowingHost) Color.White else Color.Black,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onShareToChat(
                                InternalRefData("live", currentStream.id, currentStream.title, "Live by ${currentStream.hostName}", "#live/${currentStream.id}")
                            )
                        }
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share live stream", tint = Color.White)
                    }
                    if (!isHost) {
                        IconButton(onClick = { showReportDialog = true }) {
                            Icon(Icons.Filled.Flag, contentDescription = "Report stream", tint = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
            }
        }
    }

    val chatContent: @Composable (Modifier) -> Unit = { chatMod ->
        Column(
            modifier = chatMod.background(extras.card)
        ) {
            // Pinned message banner
            if (currentStream.pinnedMessage.isNotBlank()) {
                Surface(
                    color = NenowaAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NenowaAmber.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, tint = NenowaAmber, modifier = Modifier.size(14.dp))
                        Text(
                            text = currentStream.pinnedMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.text,
                            modifier = Modifier.weight(1f)
                        )
                        if (isHost) {
                            IconButton(onClick = { vm.updateLiveControls(streamId, pinnedMessage = "") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Unpin", tint = extras.dim, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // Live chat messages
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Text(
                            text = "Welcome to live chat! Be kind and say hello.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
                items(messages, key = { it.id }) { msg ->
                    val isHostMsg = msg.senderId == currentStream.hostId
                    val canDel = canModerate || msg.senderId == me?.uid
                    LiveChatMessageRow(
                        msg = msg,
                        isHostMessage = isHostMsg,
                        canModerate = canModerate,
                        onSenderClick = onOpenProfile,
                        onPin = if (isHost && msg.type != "system") {
                            { vm.updateLiveControls(streamId, pinnedMessage = "${msg.senderName}: ${msg.text}") }
                        } else null,
                        onDelete = if (canDel) {
                            { vm.deleteLiveChatMessage(streamId, msg.id) }
                        } else null
                    )
                }
            }

            // Reaction quick strip + Chat composer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.bg)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FilterChip(
                        selected = askQuestionMode,
                        onClick = { askQuestionMode = !askQuestionMode },
                        leadingIcon = { Icon(Icons.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (askQuestionMode) "Q&A Question" else "Chat") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("❤️", "🔥", "👏", "🎉").forEach { emoji ->
                            Surface(
                                onClick = { spawnLocalHeart(emoji) },
                                shape = CircleShape,
                                color = extras.card,
                                border = BorderStroke(1.dp, extras.line),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("live_react_${emoji}")
                            ) {
                                Text(
                                    text = emoji,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draftMessage,
                        onValueChange = { draftMessage = it.take(300) },
                        placeholder = {
                            Text(
                                text = if (!isLive) "Chat on ended broadcast…" else if (askQuestionMode) "Ask the host a question…" else "Say something live…",
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_chat_input")
                    )
                    IconButton(
                        enabled = draftMessage.trim().isNotEmpty() && !sending,
                        onClick = {
                            val toSend = draftMessage.trim()
                            val msgType = if (askQuestionMode) "question" else "chat"
                            sending = true
                            draftMessage = ""
                            vm.sendLiveChatMessage(streamId, toSend, msgType) { ok ->
                                sending = false
                                if (!ok) draftMessage = toSend
                            }
                        },
                        modifier = Modifier.testTag("live_chat_send_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (draftMessage.trim().isNotEmpty()) NenowaPinkHighlight else extras.cardHover,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send live message",
                                    tint = if (draftMessage.trim().isNotEmpty()) Color.Black else extras.dim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= 720.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                stageContent(Modifier.weight(1.25f).fillMaxHeight())
                chatContent(Modifier.weight(0.9f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                stageContent(Modifier.fillMaxWidth().height(290.dp))
                chatContent(Modifier.fillMaxWidth().weight(1f))
            }
        }
    }

    if (showEndDialog) {
        AlertDialog(
            onDismissRequest = { showEndDialog = false },
            containerColor = extras.card,
            title = { Text("End live broadcast?") },
            text = { Text("Viewers will see that this stream has ended, and chat history will remain visible.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = NenowaRose),
                    onClick = {
                        showEndDialog = false
                        vm.endLiveBroadcast(streamId) { onBack() }
                    },
                    modifier = Modifier.testTag("confirm_end_broadcast_button")
                ) {
                    Text("End Live", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndDialog = false }) { Text("Keep Streaming") }
            }
        )
    }

    if (showUrlDialog) {
        var urlDraft by remember { mutableStateOf(currentStream.streamUrl) }
        val valid = isValidLiveStreamUrl(urlDraft)
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            containerColor = extras.card,
            title = { Text("Attach Live Video Stream URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste an HTTPS HLS (.m3u8) or MP4 stream URL so remote viewers can watch live video inside ExoPlayer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim
                    )
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it.take(600) },
                        label = { Text("HTTPS stream URL") },
                        placeholder = { Text("https://.../live.m3u8") },
                        isError = !valid,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = valid,
                    onClick = {
                        vm.updateLiveControls(streamId, streamUrl = urlDraft.trim()) {
                            showUrlDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = extras.card,
            title = { Text("Report Live Broadcast") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(400) },
                    label = { Text("Reason") },
                    placeholder = { Text("Describe the issue…") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = reason.trim().length >= 3,
                    onClick = {
                        vm.submitReport("live_stream", currentStream.id, reason.trim())
                        showReportDialog = false
                    }
                ) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showViewersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = extras.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Watching Now (${activeViewers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.text,
                    fontWeight = FontWeight.Bold
                )
                if (activeViewers.isEmpty()) {
                    Text(
                        text = "No active viewer heartbeats right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                } else {
                    activeViewers.forEach { viewer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showViewersSheet = false
                                    onOpenProfile(viewer.uid)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NenowaAvatar(name = viewer.displayName, photoUrl = viewer.photoURL, size = 34.dp)
                            Text(viewer.displayName, style = MaterialTheme.typography.bodyMedium, color = extras.text, modifier = Modifier.weight(1f))
                            LivePulsingDot(color = NenowaEmerald)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun LiveStageHostPlaceholder(
    stream: LiveStream,
    isHost: Boolean,
    onAttachUrl: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "stage_ring")
    val ringScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "stage_ring_scale"
    )
    Box(
        modifier = modifier.background(Color(0xFF140D28)),
        contentAlignment = Alignment.Center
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
                    Brush.radialGradient(
                        listOf(Color(0x882D164F), Color(0xCC0A0614))
                    )
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (stream.status == "live") {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(NenowaPinkHighlight.copy(alpha = 0.2f))
                    )
                }
                NenowaAvatar(name = stream.hostName, photoUrl = stream.hostPhoto, size = 76.dp)
            }
            NenowaPillBadge(
                label = if (stream.status == "live") "LIVE AUDIO & CHAT STAGE" else "BROADCAST ENDED",
                color = if (stream.status == "live") NenowaPinkHighlight else Color.Gray
            )
            Text(
                text = if (isHost) {
                    "Your broadcast room is live. Attach an HTTPS HLS/MP4 URL to stream video to remote viewers."
                } else {
                    "Live chat & reactions are active. Remote video appears when the host attaches an HTTPS HLS/MP4 stream URL."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (onAttachUrl != null) {
                Button(
                    onClick = onAttachUrl,
                    colors = ButtonDefaults.buttonColors(containerColor = NenowaPinkHighlight)
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Attach Video URL", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
