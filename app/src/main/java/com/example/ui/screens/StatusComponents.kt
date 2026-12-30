package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.example.data.EMOJI_CATEGORIES
import com.example.data.STORY_GRADIENTS
import com.example.data.STORY_VIEW_DURATION_MS
import com.example.data.SocialRepository
import com.example.data.Story
import com.example.data.StoryViewer
import com.example.data.computeStoryRemainingMs
import com.example.data.formatRelativeTime
import com.example.data.formatStoryBadge
import com.example.data.formatStoryCountdown
import com.example.data.normalizeStoryPrivacy
import com.example.ui.components.MediaUploadProgressCard
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.PostVideoPlayer
import com.example.ui.components.ReportDialog
import com.example.ui.components.isDisplayableMediaUri
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaCtaGradient
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaIndigo
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRingGradient
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.ui.theme.NenowaViolet
import com.example.viewmodel.NenowaMainState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.ceil

private val STATUS_RING_GRADIENT = NenowaRingGradient

@Composable
fun StatusSectionRow(
    visibleStories: List<Story>,
    myName: String,
    myPhotoUrl: String,
    onAddStatus: () -> Unit,
    onOpenStatus: (Int) -> Unit,
    onSeeAll: () -> Unit,
    onDiscover: () -> Unit = {}
) {
    val extras = LocalNenowaColors.current
    Surface(
        color = extras.card,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Stories",
                        style = MaterialTheme.typography.titleMedium,
                        color = extras.text,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = "Followers only",
                        tint = extras.dim,
                        modifier = Modifier
                            .size(14.dp)
                            .testTag("status_followers_only_badge")
                    )
                }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSeeAll() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("status_see_all_button"),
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
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Card 1: Create story card (Facebook tall vertical card with overlapping blue + button)
                item {
                    Surface(
                        onClick = onAddStatus,
                        shape = RoundedCornerShape(14.dp),
                        color = extras.card,
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier
                            .width(108.dp)
                            .height(184.dp)
                            .testTag("create_story_button")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.66f)
                                        .background(extras.cardHover),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isDisplayableMediaUri(myPhotoUrl)) {
                                        SubcomposeAsyncImage(
                                            model = myPhotoUrl.trim(),
                                            contentDescription = myName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                            error = {
                                                NenowaAvatar(name = myName, photoUrl = "", size = 56.dp)
                                            }
                                        )
                                    } else {
                                        NenowaAvatar(name = myName, photoUrl = "", size = 56.dp)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.34f)
                                        .background(extras.card)
                                        .padding(top = 18.dp, bottom = 8.dp, start = 6.dp, end = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Create story",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extras.text,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            // Overlapping solid blue + circle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(top = 56.dp)
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(extras.card)
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1877F2)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Add status",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                // Friend story cards (tall vertical photo / gradient cards)
                items(visibleStories.size, key = { visibleStories[it].id }) { index ->
                    val story = visibleStories[index]
                    val remainingMs = computeStoryRemainingMs(
                        expiresAtMs = story.expiresAt?.toDate()?.time,
                        createdAtMs = story.createdAt?.toDate()?.time
                    )
                    val isPrivate = story.privacy == "private"
                    val cardBrush = STORY_GRADIENTS[story.bgGradient] ?: Brush.verticalGradient(listOf(Color(0xFF1877F2), Color(0xFF0A66C2)))
                    val previewUrl = if (story.type == "photo" && isDisplayableMediaUri(story.mediaUrl)) {
                        story.mediaUrl
                    } else {
                        ""
                    }

                    Surface(
                        onClick = { onOpenStatus(index) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1F2937),
                        modifier = Modifier
                            .width(108.dp)
                            .height(184.dp)
                            .testTag("story_ring_$index")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(cardBrush)
                        ) {
                            if (previewUrl.isNotBlank()) {
                                SubcomposeAsyncImage(
                                    model = previewUrl.trim(),
                                    contentDescription = story.authorName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (story.text.isNotBlank()) {
                                Text(
                                    text = story.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 8.dp)
                                )
                            }
                            // Bottom dark legibility scrim
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.25f),
                                                Color.Transparent,
                                                Color.Black.copy(alpha = 0.72f)
                                            )
                                        )
                                    )
                            )
                            // Top-left blue ringed avatar
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                            ) {
                                NenowaAvatar(
                                    name = story.authorName,
                                    photoUrl = story.authorPhoto,
                                    size = 34.dp,
                                    ringGradient = Brush.linearGradient(listOf(Color(0xFF1877F2), Color(0xFF2D88FF)))
                                )
                            }
                            // Top-right private lock or remaining hours badge
                            if (isPrivate) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = "Only Me",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = formatStoryBadge(remainingMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            // Bottom author name
                            Text(
                                text = story.authorName,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            )
                        }
                    }
                }

                if (visibleStories.isEmpty()) {
                    item {
                        Surface(
                            onClick = onDiscover,
                            shape = RoundedCornerShape(14.dp),
                            color = extras.cardHover,
                            border = BorderStroke(1.dp, extras.line),
                            modifier = Modifier
                                .width(108.dp)
                                .height(184.dp)
                                .testTag("story_follow_prompt_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(extras.accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonAdd,
                                        contentDescription = "Follow creators",
                                        tint = extras.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Find friends\nfor stories",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.text,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateStatusBottomSheet(
    state: NenowaMainState,
    onCancelUpload: () -> Unit,
    onClearError: () -> Unit = {},
    onDismiss: () -> Unit,
    onPublish: (text: String, gradient: String, type: String, mediaUrl: String, privacy: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = LocalNenowaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var statusType by remember { mutableStateOf("text") }
    var caption by remember { mutableStateOf("") }
    var selectedGradient by remember { mutableStateOf("violet") }
    var privacy by remember { mutableStateOf("followers") }
    var localMediaUri by remember { mutableStateOf<Uri?>(null) }
    var localMediaString by remember { mutableStateOf("") }
    var showEmojis by remember { mutableStateOf(false) }

    val copyPickedStatusMedia: (Uri, String) -> Unit = { uri, fallbackExt ->
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val mime = context.contentResolver.getType(uri).orEmpty()
                    val ext = when {
                        mime.contains("png") -> "png"
                        mime.contains("webp") -> "webp"
                        mime.contains("mp4") -> "mp4"
                        mime.contains("webm") -> "webm"
                        mime.contains("quicktime") || mime.contains("mov") -> "mov"
                        else -> fallbackExt
                    }
                    val dir = File(context.filesDir, "status_media").apply { mkdirs() }
                    val dest = File(dir, "status_${UUID.randomUUID()}.$ext")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                    }
                    Uri.fromFile(dest)
                }.getOrDefault(uri)
            }
            localMediaUri = saved
            localMediaString = saved.toString()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) copyPickedStatusMedia(uri, "jpg") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) copyPickedStatusMedia(uri, "mp4") }

    val isBusy = state.isUploadingMedia || state.isPublishingStory
    val canPost = when (statusType) {
        "text" -> caption.isNotBlank()
        else -> localMediaString.isNotBlank()
    } && !isBusy

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        containerColor = extras.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Create Status (24h)",
                style = MaterialTheme.typography.titleLarge,
                color = extras.text,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("text", "Text", Icons.Filled.TextFields),
                    Triple("photo", "Photo", Icons.Filled.PhotoLibrary),
                    Triple("video", "Video", Icons.Filled.Videocam)
                ).forEach { (id, label, icon) ->
                    FilterChip(
                        selected = statusType == id,
                        onClick = {
                            if (!isBusy) {
                                statusType = id
                                onClearError()
                                if (id == "text") {
                                    localMediaUri = null
                                    localMediaString = ""
                                }
                            }
                        },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("status_type_$id")
                    )
                }
            }

            if (statusType == "text") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(STORY_GRADIENTS[selectedGradient] ?: STATUS_RING_GRADIENT)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = caption.ifBlank { "Your status preview..." },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    STORY_GRADIENTS.keys.forEach { key ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(STORY_GRADIENTS[key] ?: STATUS_RING_GRADIENT)
                                .then(if (selectedGradient == key) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                                .clickable { selectedGradient = key }
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        onClearError()
                        if (statusType == "photo") {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } else {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                    },
                    enabled = !isBusy,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_pick_media_button")
                ) {
                    Icon(
                        imageVector = if (statusType == "photo") Icons.Filled.PhotoLibrary else Icons.Filled.Videocam,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (statusType == "photo") "Pick Photo from Device" else "Pick Video from Device")
                }

                OutlinedTextField(
                    value = localMediaString,
                    onValueChange = {
                        localMediaUri = null
                        localMediaString = it
                        onClearError()
                    },
                    label = { Text("Or paste HTTPS ${statusType} URL") },
                    singleLine = true,
                    enabled = !isBusy,
                    trailingIcon = {
                        if (localMediaString.isNotBlank() && !isBusy) {
                            IconButton(
                                onClick = {
                                    localMediaUri = null
                                    localMediaString = ""
                                }
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear media")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_media_url_input")
                )

                if (localMediaString.isNotBlank()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (statusType == "photo") {
                            SubcomposeAsyncImage(
                                model = localMediaUri ?: localMediaString,
                                contentDescription = "Selected status photo",
                                contentScale = ContentScale.Crop,
                                loading = {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(extras.cardHover),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = extras.accent, modifier = Modifier.size(24.dp))
                                    }
                                },
                                error = {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(extras.cardHover),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Preview unavailable", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            PostVideoPlayer(
                                videoUrl = localMediaString,
                                title = "Status video preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                        Surface(
                            onClick = {
                                if (!isBusy) {
                                    localMediaUri = null
                                    localMediaString = ""
                                }
                            },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("status_remove_media_button")
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove selected media",
                                tint = Color.White,
                                modifier = Modifier.padding(8.dp).size(18.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = {
                    if (it.length <= 280) {
                        caption = it
                        onClearError()
                    }
                },
                enabled = !isBusy,
                placeholder = {
                    Text(if (statusType == "text") "Share a quick update..." else "Add a caption (optional)...")
                },
                supportingText = {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            text = "${caption.length} / 280",
                            color = if (caption.length > 250) NenowaAmber else extras.dim
                        )
                    }
                },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_caption_input")
            )

            TextButton(onClick = { showEmojis = !showEmojis }, enabled = !isBusy) {
                Text(if (showEmojis) "Hide Emojis" else "😊 Add Emoji", color = NenowaPinkHighlight)
            }
            if (showEmojis) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EMOJI_CATEGORIES["Popular"].orEmpty()) { emoji ->
                        Surface(
                            onClick = { if (caption.length < 278 && !isBusy) caption += emoji },
                            shape = CircleShape,
                            color = extras.cardHover,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(emoji, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }

            Text("Status privacy (no public statuses)", style = MaterialTheme.typography.labelLarge, color = extras.dim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("followers", "Followers Only", Icons.Filled.Group),
                    Triple("private", "Only Me", Icons.Filled.Lock)
                ).forEach { (id, label, icon) ->
                    FilterChip(
                        selected = privacy == id,
                        onClick = { if (!isBusy) privacy = id },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("status_privacy_$id")
                    )
                }
            }
            Text(
                text = "Only people who follow you can view your status. Public statuses are disabled.",
                style = MaterialTheme.typography.bodySmall,
                color = extras.dim
            )

            if (!state.storyError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NenowaRose.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_error_banner")
                ) {
                    Text(
                        text = state.storyError,
                        style = MaterialTheme.typography.bodySmall,
                        color = NenowaRose,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (state.isUploadingMedia) {
                MediaUploadProgressCard(
                    progress = state.mediaUploadProgress,
                    stageLabel = state.mediaUploadStatus.ifBlank { "Uploading status..." },
                    bytesLabel = state.mediaUploadBytesLabel,
                    compressionNote = state.mediaUploadCompressionNote,
                    onCancel = onCancelUpload
                )
            }

            NenowaGradientButton(
                text = when {
                    state.isUploadingMedia -> "Uploading..."
                    state.isPublishingStory -> "Posting..."
                    else -> "Post Status"
                },
                enabled = canPost,
                leadingIcon = if (isBusy) {
                    {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null,
                onClick = {
                    onPublish(caption.trim(), selectedGradient, statusType, localMediaString.trim(), privacy)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_submit_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllStatusesSheet(
    allStories: List<Story>,
    mutedAuthorIds: Set<String>,
    onOpenStatus: (Story) -> Unit,
    onToggleMuteAuthor: (authorId: String, authorName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extras.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "All Statuses (${allStories.size})",
                style = MaterialTheme.typography.titleLarge,
                color = extras.text,
                fontWeight = FontWeight.Bold
            )
            if (allStories.isEmpty()) {
                Text(
                    text = "No active statuses from people you follow right now. Follow creators or share your own 24-hour update!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extras.dim,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(allStories, key = { it.id }) { story ->
                        val isMuted = story.authorId in mutedAuthorIds
                        val remainingMs = computeStoryRemainingMs(
                            expiresAtMs = story.expiresAt?.toDate()?.time,
                            createdAtMs = story.createdAt?.toDate()?.time
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = extras.cardHover,
                            border = BorderStroke(1.dp, extras.line),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenStatus(story) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                NenowaAvatar(
                                    name = story.authorName,
                                    photoUrl = story.authorPhoto,
                                    size = 46.dp,
                                    ringGradient = STORY_GRADIENTS[story.bgGradient] ?: STATUS_RING_GRADIENT
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(story.authorName, style = MaterialTheme.typography.titleSmall, color = extras.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${story.type.replaceFirstChar { it.uppercase() }} • ${formatStoryBadge(remainingMs)} left • ${story.viewsCount} views",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.dim
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleMuteAuthor(story.authorId, story.authorName) }
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                        contentDescription = if (isMuted) "Unmute statuses" else "Mute statuses",
                                        tint = if (isMuted) NenowaPinkHighlight else extras.dim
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusViewerDialog(
    stories: List<Story>,
    liveStories: List<Story> = stories,
    initialIndex: Int,
    currentUid: String,
    socialRepo: SocialRepository,
    onViewed: (Story) -> Unit,
    onEdit: ((storyId: String, text: String, privacy: String, gradient: String, cb: (Boolean, String?) -> Unit) -> Unit)? = null,
    onDelete: (String) -> Unit,
    onReport: (Story, String) -> Unit,
    onMuteAuthor: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeStories = remember(stories, liveStories) {
        val byId = liveStories.associateBy { it.id }
        stories.mapNotNull { original -> byId[original.id] }
    }
    var currentIndex by remember(stories) { mutableIntStateOf(initialIndex.coerceIn(0, (activeStories.size - 1).coerceAtLeast(0))) }
    var progress by remember(currentIndex) { mutableFloatStateOf(0f) }
    var isPaused by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showViewersSheet by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val story = activeStories.getOrNull(currentIndex.coerceIn(0, (activeStories.size - 1).coerceAtLeast(0))) ?: run {
        onDismiss()
        return
    }
    val isMine = story.authorId == currentUid

    LaunchedEffect(story.id) {
        onViewed(story)
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    LaunchedEffect(currentIndex, isPaused, showMenu, showViewersSheet, showEditDialog, showReportDialog, showDeleteConfirm, activeStories.size) {
        val tickMs = 50L
        val duration = if (story.type == "video") 15_000L else STORY_VIEW_DURATION_MS
        val step = tickMs.toFloat() / duration.toFloat()
        while (isActive && !isPaused && !showMenu && !showViewersSheet && !showEditDialog && !showReportDialog && !showDeleteConfirm) {
            delay(tickMs)
            val next = progress + step
            if (next >= 1f) {
                if (currentIndex < activeStories.lastIndex) {
                    currentIndex += 1
                    progress = 0f
                } else {
                    onDismiss()
                    break
                }
            } else {
                progress = next
            }
        }
    }

    val remainingMs = computeStoryRemainingMs(
        expiresAtMs = story.expiresAt?.toDate()?.time,
        createdAtMs = story.createdAt?.toDate()?.time,
        nowMs = nowMs
    )
    val durationSec = if (story.type == "video") 15f else (STORY_VIEW_DURATION_MS / 1000f)
    val viewSecondsLeft = ceil(((1f - progress).coerceIn(0f, 1f) * durationSec)).toInt()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(STORY_GRADIENTS[story.bgGradient] ?: STATUS_RING_GRADIENT)
                .pointerInput(currentIndex, activeStories.size) {
                    detectTapGestures(
                        onPress = {
                            isPaused = true
                            tryAwaitRelease()
                            isPaused = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.32f) {
                                if (currentIndex > 0) {
                                    currentIndex -= 1
                                    progress = 0f
                                } else {
                                    progress = 0f
                                }
                            } else {
                                if (currentIndex < activeStories.lastIndex) {
                                    currentIndex += 1
                                    progress = 0f
                                } else {
                                    onDismiss()
                                }
                            }
                        }
                    )
                }
        ) {
            if (story.type == "video" && isDisplayableMediaUri(story.mediaUrl)) {
                PostVideoPlayer(
                    videoUrl = story.mediaUrl,
                    title = story.text.ifBlank { "${story.authorName} status" },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (isDisplayableMediaUri(story.mediaUrl)) {
                SubcomposeAsyncImage(
                    model = story.mediaUrl,
                    contentDescription = story.text.ifBlank { "${story.authorName} status" },
                    contentScale = ContentScale.Crop,
                    loading = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    },
                    error = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Unable to load status image", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xAA07060F), Color(0x2207060F), Color(0xCC07060F))
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_progress_bars"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    activeStories.forEachIndexed { idx, _ ->
                        val segFill = when {
                            idx < currentIndex -> 1f
                            idx == currentIndex -> progress.coerceIn(0f, 1f)
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.32f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(segFill)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        NenowaAvatar(name = story.authorName, photoUrl = story.authorPhoto, size = 40.dp)
                        Column {
                            Text(
                                text = story.authorName,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatRelativeTime(story.createdAt)} • ${story.privacy.replaceFirstChar { it.uppercase() }} • ${if (isPaused) "Paused" else "${viewSecondsLeft}s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = formatStoryCountdown(remainingMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("story_expiry_countdown")
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Status options", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            if (isMine) {
                                if (onEdit != null) {
                                    DropdownMenuItem(
                                        text = { Text("Edit status") },
                                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            showEditDialog = true
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Delete status", color = NenowaRose) },
                                    leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = NenowaRose) },
                                    onClick = {
                                        showMenu = false
                                        showDeleteConfirm = true
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Mute ${story.authorName.substringBefore(" ")}'s status") },
                                    leadingIcon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onMuteAuthor(story.authorId, story.authorName)
                                        onDismiss()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Report status", color = NenowaRose) },
                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = NenowaRose) },
                                    onClick = {
                                        showMenu = false
                                        showReportDialog = true
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close status", tint = Color.White)
                    }
                }
            }

            if (story.text.isNotBlank()) {
                val alignMod = if (story.type == "text") Modifier.align(Alignment.Center) else Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)
                Text(
                    text = story.text,
                    style = if (story.type == "text") MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = alignMod
                        .padding(horizontal = 24.dp)
                        .then(
                            if (story.type != "text") {
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            } else Modifier
                        )
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { if (isMine) showViewersSheet = true },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("story_views_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Views", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isMine) "${story.viewsCount} views • Tap to see viewers" else "${story.viewsCount} views",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
                Text(
                    text = "Tap sides to navigate • Hold to pause (${currentIndex + 1}/${activeStories.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        }
    }

    if (showViewersSheet && isMine) {
        val viewers by remember(story.id) {
            socialRepo.observeStoryViewers(story.id).catch { emit(emptyList()) }
        }.collectAsState(initial = emptyList())
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            sheetState = sheetState,
            containerColor = LocalNenowaColors.current.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Viewed by (${viewers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (viewers.isEmpty()) {
                    Text(
                        text = "No viewers yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalNenowaColors.current.dim
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(viewers, key = { it.uid }) { v: StoryViewer ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                NenowaAvatar(name = v.displayName, photoUrl = v.photoURL, size = 38.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(v.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = formatRelativeTime(v.viewedAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LocalNenowaColors.current.dim
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && isMine && onEdit != null) {
        EditStatusDialog(
            story = story,
            onDismiss = { showEditDialog = false },
            onSave = { newText, newPrivacy, newGradient, cb ->
                onEdit(story.id, newText, newPrivacy, newGradient) { ok, err ->
                    if (ok) showEditDialog = false
                    cb(ok, err)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = LocalNenowaColors.current.card,
            title = { Text("Delete status?") },
            text = { Text("This status will be permanently removed.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(story.id)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NenowaRose)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showReportDialog) {
        ReportDialog(
            targetLabel = "status by ${story.authorName}",
            onDismiss = { showReportDialog = false },
            onSubmit = { reason ->
                onReport(story, reason)
                showReportDialog = false
            }
        )
    }
}

@Composable
private fun EditStatusDialog(
    story: Story,
    onDismiss: () -> Unit,
    onSave: (text: String, privacy: String, gradient: String, cb: (Boolean, String?) -> Unit) -> Unit
) {
    var caption by remember(story.id) { mutableStateOf(story.text) }
    var privacy by remember(story.id) { mutableStateOf(normalizeStoryPrivacy(story.privacy)) }
    var gradient by remember(story.id) { mutableStateOf(story.bgGradient.ifBlank { "violet" }) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = LocalNenowaColors.current.card,
        title = { Text("Edit Status") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 280) caption = it },
                    label = { Text("Caption") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().testTag("edit_status_caption_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("followers", "Followers Only", Icons.Filled.Group),
                        Triple("private", "Only Me", Icons.Filled.Lock)
                    ).forEach { (id, label, icon) ->
                        FilterChip(
                            selected = privacy == id,
                            onClick = { if (!saving) privacy = id },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_status_privacy_$id")
                        )
                    }
                }
                if (story.type == "text") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        STORY_GRADIENTS.keys.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(STORY_GRADIENTS[key] ?: STATUS_RING_GRADIENT)
                                    .then(if (gradient == key) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                                    .clickable { if (!saving) gradient = key }
                            )
                        }
                    }
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = NenowaRose)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && (story.type != "text" || caption.isNotBlank()),
                onClick = {
                    saving = true
                    errorMsg = null
                    onSave(caption.trim(), privacy, gradient) { ok, err ->
                        saving = false
                        if (!ok) errorMsg = err ?: "Could not update status"
                    }
                },
                modifier = Modifier.testTag("edit_status_save_button")
            ) {
                Text(if (saving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        }
    )
}
