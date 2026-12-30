package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.EMOJI_CATEGORIES
import com.example.data.OnlineSound
import com.example.data.PlayingTrack
import com.example.data.extractHashtags
import com.example.data.extractMentions
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

val SUGGESTED_POST_HASHTAGS = listOf(
    "nenowa", "creators", "music", "video", "photography", "afrobeats", "tech", "art", "africa", "uganda"
)

data class AudienceOption(
    val id: String,
    val label: String,
    val description: String,
    val icon: ImageVector
)

val POST_AUDIENCE_OPTIONS = listOf(
    AudienceOption("public", "Public", "Visible to everyone on Nenowa", Icons.Filled.Public),
    AudienceOption("followers", "Followers", "Only people who follow you", Icons.Filled.Group),
    AudienceOption("private", "Only Me", "Visible only on your profile", Icons.Filled.Lock)
)

fun appendHashtagToText(current: String, rawTag: String, maxLen: Int = 2000): String {
    val cleanTag = rawTag.trim().removePrefix("#").lowercase()
    if (cleanTag.isEmpty()) return current
    val existing = extractHashtags(current)
    if (cleanTag in existing) return current
    val sep = if (current.isBlank() || current.endsWith(" ") || current.endsWith("\n")) "" else " "
    val candidate = "$current$sep#$cleanTag"
    return if (candidate.length <= maxLen) candidate else current
}

@Composable
fun AudienceSelector(
    selectedVisibility: String,
    onSelect: (String) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    val activeOption = POST_AUDIENCE_OPTIONS.firstOrNull { it.id == selectedVisibility } ?: POST_AUDIENCE_OPTIONS.first()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Audience", style = MaterialTheme.typography.labelLarge, color = extras.dim)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            POST_AUDIENCE_OPTIONS.forEach { option ->
                FilterChip(
                    selected = selectedVisibility == option.id,
                    onClick = { if (enabled) onSelect(option.id) },
                    enabled = enabled,
                    leadingIcon = {
                        Icon(option.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(option.label) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("audience_option_${option.id}")
                )
            }
        }
        Text(
            text = activeOption.description,
            style = MaterialTheme.typography.bodySmall,
            color = extras.dim
        )
    }
}

@Composable
fun SuggestedHashtagChips(
    currentText: String,
    onAddHashtag: (String) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    val activeTags = remember(currentText) { extractHashtags(currentText).toSet() }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Filled.Tag, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(15.dp))
            Text("Suggested hashtags", style = MaterialTheme.typography.labelMedium, color = extras.dim)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SUGGESTED_POST_HASHTAGS, key = { it }) { tag ->
                val isAdded = tag in activeTags
                FilterChip(
                    selected = isAdded,
                    onClick = { if (enabled && !isAdded) onAddHashtag(tag) },
                    enabled = enabled,
                    label = { Text("#$tag") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("suggested_hashtag_$tag")
                )
            }
        }
    }
}

@Composable
fun SocialPostComposerCard(
    displayName: String,
    photoUrl: String,
    hasSavedDraft: Boolean = false,
    onOpenComposer: () -> Unit,
    onAddPhoto: () -> Unit,
    onAddVideo: () -> Unit,
    onAddEmoji: () -> Unit,
    onFullPost: () -> Unit
) {
    val extras = LocalNenowaColors.current
    Surface(
        color = extras.card,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_composer_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NenowaAvatar(name = displayName, photoUrl = photoUrl, size = 40.dp, online = true)
                Surface(
                    onClick = onOpenComposer,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (hasSavedDraft) "Continue your draft..." else "What's on your mind?",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = if (hasSavedDraft) extras.accent else extras.text.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onAddPhoto,
                    modifier = Modifier.testTag("composer_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = "Add photo",
                        tint = Color(0xFF45BD62),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            HorizontalDivider(color = extras.line.copy(alpha = 0.65f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ComposerActionPill(
                    icon = Icons.Filled.Videocam,
                    label = "Video",
                    tint = Color(0xFFF3425F),
                    onClick = onAddVideo,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("composer_video_button")
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(extras.line.copy(alpha = 0.65f))
                )
                ComposerActionPill(
                    icon = Icons.Filled.Image,
                    label = "Photo",
                    tint = Color(0xFF45BD62),
                    onClick = onAddPhoto,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(extras.line.copy(alpha = 0.65f))
                )
                ComposerActionPill(
                    icon = Icons.Filled.Mood,
                    label = "Feeling",
                    tint = Color(0xFFF7B928),
                    onClick = onAddEmoji,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("composer_emoji_button")
                )
            }
        }
    }
}

@Composable
private fun ComposerActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = extras.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialPostComposerSheet(
    displayName: String,
    photoUrl: String,
    initialType: String = "text",
    initialShowEmojis: Boolean = false,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onOpenFullComposer: () -> Unit,
    onDismiss: () -> Unit,
    onPublish: (
        type: String,
        text: String,
        mediaTitle: String,
        mediaUrl: String,
        linkUrl: String,
        visibility: String,
        sound: OnlineSound?,
        onClearDraft: () -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = LocalNenowaColors.current
    val prefs = remember(context) { context.getSharedPreferences("nenowa_prefs", Context.MODE_PRIVATE) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isSubmitting = state.isCreatingPost
    val isBusy = isSubmitting || state.isUploadingMedia
    val error = state.createPostError

    var type by remember(initialType) { mutableStateOf(initialType.ifBlank { "text" }) }
    var caption by remember { mutableStateOf(prefs.getString("draft_post_text", "").orEmpty()) }
    var mediaTitle by remember { mutableStateOf(prefs.getString("draft_post_title", "").orEmpty()) }
    var linkUrl by remember { mutableStateOf(prefs.getString("draft_post_link", "").orEmpty()) }
    var mediaUrl by remember { mutableStateOf("") }
    var localPickedUri by remember { mutableStateOf<Uri?>(null) }
    var visibility by remember {
        mutableStateOf(prefs.getString("draft_post_vis", "public").orEmpty().ifBlank { "public" })
    }
    var showSoundPicker by remember { mutableStateOf(false) }
    var showEmojis by remember(initialShowEmojis) { mutableStateOf(initialShowEmojis) }
    val draftSound = state.draftSound

    val hashtags = remember(caption, mediaTitle) { extractHashtags("$caption $mediaTitle") }
    val mentions = remember(caption) { extractMentions(caption) }

    val copyPickedMedia: (Uri, String, String) -> Unit = { uri, fallbackExt, targetType ->
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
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
                        dest.outputStream().use { out -> input.copyTo(out) }
                    }
                    Uri.fromFile(dest)
                }.getOrDefault(uri)
            }
            type = targetType
            localPickedUri = saved
            mediaUrl = saved.toString()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) copyPickedMedia(uri, "jpg", "photo") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) copyPickedMedia(uri, "mp4", "video") }

    val canPublish = !isBusy && (
        caption.isNotBlank() || mediaUrl.isNotBlank() || mediaTitle.isNotBlank() || linkUrl.isNotBlank()
    )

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NenowaAvatar(name = displayName, photoUrl = photoUrl, size = 38.dp)
                    Column {
                        Text("Create Post", style = MaterialTheme.typography.titleMedium, color = extras.text, fontWeight = FontWeight.Bold)
                        Text(displayName, style = MaterialTheme.typography.bodySmall, color = extras.dim)
                    }
                }
                TextButton(
                    onClick = onOpenFullComposer,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("quick_post_full_composer_button")
                ) {
                    Icon(Icons.Filled.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Full Editor")
                }
            }

            // Post type / media upload tabs
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        Triple("text", "Text", Icons.Filled.TextFields),
                        Triple("photo", "Photo", Icons.Filled.PhotoLibrary),
                        Triple("video", "Video", Icons.Filled.Videocam),
                        Triple("music", "Music", Icons.Filled.MusicNote),
                        Triple("link", "Link", Icons.Filled.Link)
                    )
                ) { (id, label, icon) ->
                    FilterChip(
                        selected = type == id,
                        onClick = {
                            if (!isBusy) {
                                type = id
                                if (id != "video") {
                                    showSoundPicker = false
                                    vm.selectDraftSound(null)
                                }
                            }
                        },
                        enabled = !isBusy,
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("composer_type_$id")
                    )
                }
            }

            if (type in listOf("photo", "video", "music")) {
                OutlinedTextField(
                    value = mediaTitle,
                    onValueChange = { if (it.length <= 120) mediaTitle = it },
                    label = { Text("Media title (optional)") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("composer_media_title_input")
                )
            }

            OutlinedTextField(
                value = caption,
                onValueChange = {
                    if (it.length <= 2000) {
                        caption = it
                        if (error != null) vm.clearCreatePostError()
                    }
                },
                placeholder = { Text("Write a caption... Add #hashtags or @mentions") },
                minLines = 3,
                maxLines = 7,
                enabled = !isBusy,
                supportingText = {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            text = "${caption.length} / 2000",
                            color = if (caption.length > 1800) NenowaAmber else extras.dim
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_post_text_input")
            )

            if (hashtags.isNotEmpty() || mentions.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("quick_post_hashtags_preview")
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
                currentText = caption,
                enabled = !isBusy,
                onAddHashtag = { tag -> caption = appendHashtagToText(caption, tag) }
            )

            // Media upload section for photo / video / music / link
            if (type == "link") {
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it },
                    label = { Text("Link URL (https://...)") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("composer_link_url_input")
                )
            }

            if (type in listOf("photo", "video", "music")) {
                if (type == "photo" || type == "video") {
                    OutlinedButton(
                        onClick = {
                            if (type == "photo") {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } else {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                        },
                        enabled = !isBusy,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(if (type == "photo") "quick_post_pick_photo_button" else "quick_post_pick_video_button")
                    ) {
                        Icon(
                            imageVector = if (type == "photo") Icons.Filled.PhotoLibrary else Icons.Filled.Videocam,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (type == "photo") "Upload Photo from Device" else "Upload Video from Device")
                    }
                }

                if (mediaUrl.isNotBlank() && (type == "photo" || type == "video")) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (type == "photo") {
                            SubcomposeAsyncImage(
                                model = localPickedUri ?: mediaUrl,
                                contentDescription = "Selected photo preview",
                                contentScale = ContentScale.Crop,
                                loading = {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(extras.cardHover),
                                        contentAlignment = Alignment.Center
                                    ) { CircularProgressIndicator(color = extras.accent, modifier = Modifier.size(24.dp)) }
                                },
                                error = {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(extras.cardHover),
                                        contentAlignment = Alignment.Center
                                    ) { Text("Preview unavailable", style = MaterialTheme.typography.bodySmall, color = extras.dim) }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            PostVideoPlayer(
                                videoUrl = mediaUrl,
                                title = mediaTitle.ifBlank { "Selected video" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        Surface(
                            onClick = {
                                if (!isBusy) {
                                    localPickedUri = null
                                    mediaUrl = ""
                                }
                            },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove media",
                                tint = Color.White,
                                modifier = Modifier.padding(8.dp).size(18.dp)
                            )
                        }
                    }
                }
            }

            // Emoji / Sound (video only) / Draft toolbar
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showEmojis = !showEmojis },
                    enabled = !isBusy,
                    shape = CircleShape,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(if (showEmojis) "Hide Emojis" else "😊 Emoji")
                }
                if (type == "video") {
                    OutlinedButton(
                        onClick = { showSoundPicker = true },
                        enabled = !isBusy,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_post_add_sound_button")
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sound")
                    }
                }
                OutlinedButton(
                    onClick = {
                        prefs.edit()
                            .putString("draft_post_text", caption)
                            .putString("draft_post_title", mediaTitle)
                            .putString("draft_post_link", linkUrl)
                            .putString("draft_post_vis", visibility)
                            .apply()
                        vm.showToast("Draft saved on this device")
                    },
                    enabled = !isBusy && (caption.isNotBlank() || mediaTitle.isNotBlank()),
                    shape = CircleShape,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_post_save_draft_button")
                ) {
                    Text("Draft")
                }
            }

            if (showEmojis) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EMOJI_CATEGORIES["Popular"].orEmpty()) { emoji ->
                        Surface(
                            onClick = { if (caption.length < 1998 && !isBusy) caption += emoji },
                            shape = CircleShape,
                            color = extras.cardHover,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(emoji, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }

            if (type == "video" && draftSound != null) {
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
            }

            AudienceSelector(
                selectedVisibility = visibility,
                onSelect = { visibility = it },
                enabled = !isBusy
            )

            if (!error.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NenowaRose.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_post_error_banner")
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = NenowaRose,
                        modifier = Modifier.padding(10.dp)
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
                    modifier = Modifier.testTag("quick_post_upload_progress")
                )
            }

            NenowaGradientButton(
                text = when {
                    state.isUploadingMedia -> "Uploading..."
                    isSubmitting -> "Publishing..."
                    else -> "Publish Post"
                },
                enabled = canPublish,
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
                    onPublish(
                        type,
                        caption.trim(),
                        mediaTitle.trim(),
                        mediaUrl.trim(),
                        linkUrl.trim(),
                        visibility,
                        if (type == "video") draftSound else null
                    ) {
                        prefs.edit()
                            .remove("draft_post_text")
                            .remove("draft_post_title")
                            .remove("draft_post_link")
                            .remove("draft_post_vis")
                            .apply()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_post_submit_button")
            )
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
