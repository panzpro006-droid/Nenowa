package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Group
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.Conversation
import com.example.data.InternalRefData
import com.example.data.PlayingTrack
import com.example.data.Post
import com.example.data.PostComment
import com.example.data.REACTION_OPTIONS
import com.example.data.SocialRepository
import com.example.data.UiState
import com.example.data.formatCompactCount
import com.example.data.formatRelativeTime
import com.example.data.friendlyErrorMessage
import com.example.data.initialsOf
import com.example.ui.theme.AdminGradient
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaCtaGradient
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaHotGradient
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRingGradient
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaVerifiedBlue
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Composable
fun NenowaAvatar(
    name: String,
    photoUrl: String = "",
    size: Dp = 40.dp,
    online: Boolean = false,
    ringGradient: Brush? = null,
    fallbackGroupIcon: Boolean = false
) {
    val outerSize = if (ringGradient != null) size + 6.dp else size
    val cleanUrl = photoUrl.trim()
    val fallbackContent: @Composable () -> Unit = {
        if (fallbackGroupIcon) {
            Icon(
                imageVector = Icons.Filled.Group,
                contentDescription = "$name group icon",
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f)
            )
        } else {
            Text(
                text = initialsOf(name),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
    Box(
        modifier = Modifier.size(outerSize),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (ringGradient != null) {
                        Modifier
                            .border(2.dp, ringGradient, CircleShape)
                            .padding(3.dp)
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(NenowaHotGradient),
            contentAlignment = Alignment.Center
        ) {
            if (cleanUrl.isNotBlank() && isDisplayableMediaUri(cleanUrl)) {
                SubcomposeAsyncImage(
                    model = cleanUrl,
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { fallbackContent() },
                    error = { fallbackContent() }
                )
            } else {
                fallbackContent()
            }
        }
        if (online) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(LocalNenowaColors.current.bg)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(NenowaEmerald)
            )
        }
    }
}

@Composable
fun NenowaGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useAdminGradient: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val brush = if (useAdminGradient) AdminGradient else NenowaCtaGradient
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (enabled) brush else Brush.linearGradient(listOf(Color.Gray, Color.DarkGray)))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NenowaCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    val extras = LocalNenowaColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = extras.card,
        border = BorderStroke(1.dp, extras.line)
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun NenowaPillBadge(
    label: String,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PostCard(
    post: Post,
    currentUid: String,
    isAdmin: Boolean,
    isSaved: Boolean,
    isReacting: Boolean = false,
    playingTrack: PlayingTrack?,
    socialRepo: SocialRepository,
    onReact: (String) -> Unit,
    onComment: (String, (Boolean, String?) -> Unit) -> Unit,
    onReplyComment: ((String, String, (Boolean, String?) -> Unit) -> Unit)? = null,
    onDeleteComment: (String) -> Unit = {},
    onToggleSave: () -> Unit,
    onShareToChat: (InternalRefData) -> Unit,
    onReport: (String) -> Unit,
    onEdit: ((String, String, (Boolean, String?) -> Unit) -> Unit)? = null,
    onDelete: () -> Unit = {},
    isFollowingAuthor: Boolean = false,
    onToggleFollowAuthor: (() -> Unit)? = null,
    showDeleteAction: Boolean = false,
    onPlayTrack: (PlayingTrack?) -> Unit,
    onHashtagClick: (String) -> Unit,
    onAuthorClick: (String) -> Unit = {}
) {
    val extras = LocalNenowaColors.current
    var showReactions by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val myReaction by remember(post.id, currentUid) {
        if (currentUid.isNotBlank()) {
            socialRepo.observeMyReaction(post.id, currentUid).catch { emit(null) }
        } else {
            kotlinx.coroutines.flow.flowOf(null)
        }
    }.collectAsState(initial = null)
    val likeScale by animateFloatAsState(
        targetValue = if (isReacting) 1.25f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "like_scale"
    )
    val activeEmoji = REACTION_OPTIONS.firstOrNull { it.first == myReaction }?.second
    val isMine = post.authorId == currentUid
    val isPlaying = playingTrack != null && playingTrack.url == post.mediaUrl && post.mediaUrl.isNotBlank()

    Surface(
        color = extras.card,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("post_card_${post.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row: avatar (no neon ring), name + verified + inline Follow, timestamp + privacy, MoreHoriz
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = post.authorId.isNotBlank()) { onAuthorClick(post.authorId) }
                        .padding(vertical = 2.dp)
                        .testTag("post_author_${post.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NenowaAvatar(
                        name = post.authorName,
                        photoUrl = post.authorPhoto,
                        size = 40.dp,
                        ringGradient = null
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = post.authorName,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 18.sp),
                                color = extras.text,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (post.authorVerified) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Verified publisher",
                                    tint = NenowaVerifiedBlue,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (!isMine && !isFollowingAuthor && onToggleFollowAuthor != null) {
                                Text(
                                    text = "·",
                                    color = extras.dim,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Follow",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                                    color = extras.accent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onToggleFollowAuthor() }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("post_inline_follow_${post.id}")
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${formatRelativeTime(post.createdAt)} ·",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                color = extras.dim,
                                maxLines = 1
                            )
                            val (privacyIcon, privacyLabel) = when (post.visibility) {
                                "followers" -> Icons.Filled.Group to "Followers"
                                "private" -> Icons.Filled.Lock to "Only me"
                                else -> Icons.Filled.Public to "Public"
                            }
                            Icon(
                                imageVector = privacyIcon,
                                contentDescription = "Visibility: $privacyLabel",
                                tint = extras.dim,
                                modifier = Modifier.size(13.dp)
                            )
                            val typeTag = when (post.type) {
                                "video" -> " · Video"
                                "music" -> " · Audio"
                                "link" -> " · Link"
                                else -> ""
                            }
                            if (typeTag.isNotEmpty()) {
                                Text(
                                    text = typeTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                    color = extras.dim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("post_more_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More options",
                            tint = extras.dim
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        if (!isMine && onToggleFollowAuthor != null) {
                            DropdownMenuItem(
                                text = { Text(if (isFollowingAuthor) "Unfollow ${post.authorName.substringBefore(" ")}" else "Follow ${post.authorName.substringBefore(" ")}") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isFollowingAuthor) Icons.Filled.PersonRemove else Icons.Filled.PersonAdd,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onToggleFollowAuthor()
                                }
                            )
                        }
                        if (isMine && onEdit != null) {
                            DropdownMenuItem(
                                text = { Text("Edit post") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showEditDialog = true
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (isSaved) "Remove bookmark" else "Save post") },
                            leadingIcon = { Icon(if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onToggleSave()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share to chat") },
                            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onShareToChat(
                                    InternalRefData(
                                        kind = "post",
                                        id = post.id,
                                        title = post.mediaTitle.ifBlank { post.authorName },
                                        subtitle = post.text.take(90),
                                        path = "#home"
                                    )
                                )
                            }
                        )
                        if ((isMine || isAdmin) && showDeleteAction) {
                            DropdownMenuItem(
                                text = { Text("Delete post", color = NenowaRose) },
                                leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = NenowaRose) },
                                onClick = {
                                    showMoreMenu = false
                                    showDeleteConfirm = true
                                }
                            )
                        }
                        if (!isMine) {
                            DropdownMenuItem(
                                text = { Text("Report post", color = NenowaRose) },
                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = NenowaRose) },
                                onClick = {
                                    showMoreMenu = false
                                    showReportDialog = true
                                }
                            )
                        }
                    }
                }
            }

            // Caption & clickable brand-blue hashtags
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CollapsiblePostDescription(
                    title = post.mediaTitle,
                    text = post.text,
                    postId = post.id,
                    collapsedMaxLines = 3
                )
                if (post.hashtags.isNotEmpty()) {
                    val accentColor = extras.accent
                    val hashtagAnnotated = remember(post.hashtags, accentColor) {
                        buildAnnotatedString {
                            post.hashtags.forEach { rawTag ->
                                val cleanTag = rawTag.trim().removePrefix("#")
                                if (cleanTag.isNotEmpty()) {
                                    if (length > 0) append("  ")
                                    withLink(
                                        LinkAnnotation.Clickable(
                                            tag = cleanTag,
                                            styles = TextLinkStyles(
                                                style = SpanStyle(
                                                    color = accentColor,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            ),
                                            linkInteractionListener = { onHashtagClick(cleanTag) }
                                        )
                                    ) {
                                        append("#$cleanTag")
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = hashtagAnnotated,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 19.sp
                        )
                    )
                }
            }

            // Media attachment
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                PostMediaCard(
                    post = post,
                    isPlayingAudio = isPlaying,
                    onPlayTrack = onPlayTrack
                )
            }

            // TikTok-style attached sound bar (video posts only)
            if (post.type == "video" && (post.soundTitle.isNotBlank() || post.soundUrl.startsWith("https://"))) {
                val isSoundPlaying = playingTrack != null && post.soundUrl.isNotBlank() && playingTrack.url == post.soundUrl
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    TikTokSoundBar(
                        soundTitle = post.soundTitle.ifBlank { "Original sound · ${post.authorName}" },
                        soundUrl = post.soundUrl,
                        isPlaying = isSoundPlaying,
                        onTogglePlay = {
                            if (isSoundPlaying) {
                                onPlayTrack(null)
                            } else if (post.soundUrl.startsWith("https://")) {
                                onPlayTrack(
                                    PlayingTrack(
                                        url = post.soundUrl,
                                        title = post.soundTitle.substringBefore(" — ").ifBlank { "Sound" },
                                        artist = post.soundTitle.substringAfter(" — ", post.authorName)
                                    )
                                )
                            }
                        },
                        modifier = Modifier.testTag("post_sound_bar_${post.id}")
                    )
                }
            }

            // Reaction counts summary row (Facebook-style above divider)
            if (post.likesCount > 0L || post.commentsCount > 0L || post.sharesCount > 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (post.likesCount > 0L || myReaction != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.width(34.dp).height(20.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1877F2))
                                        .border(1.5.dp, extras.card, CircleShape)
                                        .align(Alignment.CenterStart),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ThumbUp,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .offset(x = 13.dp)
                                        .size(19.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFF3425F))
                                        .border(1.5.dp, extras.card, CircleShape)
                                        .align(Alignment.CenterStart),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                            Text(
                                text = formatCompactCount(post.likesCount),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = extras.dim
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (post.commentsCount > 0L) {
                            Text(
                                text = "${formatCompactCount(post.commentsCount)} ${if (post.commentsCount == 1L) "comment" else "comments"}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = extras.dim,
                                modifier = Modifier.clickable { showComments = true }
                            )
                        }
                        if (post.sharesCount > 0L) {
                            Text(
                                text = "${formatCompactCount(post.sharesCount)} ${if (post.sharesCount == 1L) "share" else "shares"}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = extras.dim
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
            }

            // Emoji reaction picker popup row (on long-press Like)
            if (showReactions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(CircleShape)
                        .background(extras.cardHover)
                        .border(1.dp, extras.line, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    REACTION_OPTIONS.forEach { (key, emoji) ->
                        val selected = myReaction == key
                        IconButton(
                            onClick = {
                                onReact(key)
                                showReactions = false
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) extras.accent.copy(alpha = 0.2f) else Color.Transparent)
                        ) {
                            Text(text = emoji, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }

            HorizontalDivider(
                color = extras.line.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            // Equal-width Facebook-style Action Row: Like · Comment · Share · Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .combinedClickable(
                            enabled = !isReacting,
                            onClick = {
                                if (myReaction != null) onReact(myReaction!!) else onReact("like")
                            },
                            onLongClick = { showReactions = !showReactions }
                        )
                        .padding(vertical = 10.dp)
                        .scale(likeScale)
                        .testTag("like_post_${post.id}")
                ) {
                    if (activeEmoji != null && myReaction != "like") {
                        Text(text = activeEmoji, style = MaterialTheme.typography.titleMedium)
                    } else {
                        Icon(
                            imageVector = if (myReaction == "like") Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = if (myReaction != null) "Remove reaction" else "Like post",
                            tint = if (myReaction != null) extras.accent else extras.dim,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (myReaction != null) myReaction!!.replaceFirstChar { it.uppercase() } else "Like",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = if (myReaction != null) extras.accent else extras.dim,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showComments = true }
                        .padding(vertical = 10.dp)
                        .testTag("comment_post_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = extras.dim,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Comment",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = extras.dim,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            onShareToChat(
                                InternalRefData(
                                    kind = "post",
                                    id = post.id,
                                    title = post.mediaTitle.ifBlank { post.authorName },
                                    subtitle = post.text.take(90),
                                    path = "#home"
                                )
                            )
                        }
                        .padding(vertical = 10.dp)
                        .testTag("share_post_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = "Share to chat",
                        tint = extras.dim,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { scaleX = -1f }
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Share",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = extras.dim,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("save_post_${post.id}")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove bookmark" else "Save post",
                        tint = if (isSaved) extras.accent else extras.dim,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showComments) {
        CommentsBottomSheet(
            post = post,
            currentUid = currentUid,
            isAdmin = isAdmin,
            socialRepo = socialRepo,
            onDismiss = { showComments = false },
            onSend = { text, replyToId, cb ->
                if (onReplyComment != null && replyToId.isNotBlank()) {
                    onReplyComment(text, replyToId, cb)
                } else {
                    onComment(text, cb)
                }
            },
            onDeleteComment = onDeleteComment
        )
    }

    if (showEditDialog && onEdit != null) {
        EditPostDialog(
            initialText = post.text,
            initialVisibility = post.visibility,
            onDismiss = { showEditDialog = false },
            onSave = { newText, newVis ->
                onEdit(newText, newVis) { ok, _ ->
                    if (ok) showEditDialog = false
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = extras.card,
            title = { Text("Delete post?") },
            text = { Text("This permanently removes the post from Nenowa.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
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
            targetLabel = "post by ${post.authorName}",
            onDismiss = { showReportDialog = false },
            onSubmit = { reason ->
                onReport(reason)
                showReportDialog = false
            }
        )
    }
}

@Composable
private fun EditPostDialog(
    initialText: String,
    initialVisibility: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val extras = LocalNenowaColors.current
    var draftText by remember { mutableStateOf(initialText) }
    var draftVis by remember { mutableStateOf(initialVisibility) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.card,
        title = { Text("Edit post") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { if (it.length <= 2000) draftText = it },
                    label = { Text("Caption") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("public", "followers", "private").forEach { vis ->
                        Surface(
                            onClick = { draftVis = vis },
                            shape = CircleShape,
                            color = if (draftVis == vis) NenowaPinkHighlight.copy(alpha = 0.22f) else extras.cardHover,
                            border = BorderStroke(1.dp, if (draftVis == vis) NenowaPinkHighlight else extras.line),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = vis.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (draftVis == vis) NenowaPinkHighlight else extras.dim,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draftText.trim(), draftVis) },
                enabled = draftText.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    post: Post,
    currentUid: String,
    isAdmin: Boolean,
    socialRepo: SocialRepository,
    onDismiss: () -> Unit,
    onSend: (text: String, replyToId: String, (Boolean, String?) -> Unit) -> Unit,
    onDeleteComment: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val commentsState by remember(post.id) {
        socialRepo.observeComments(post.id)
            .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
            .catch { err -> emit(UiState.Error(friendlyErrorMessage(err))) }
    }.collectAsState(initial = UiState.Loading)

    var draft by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<PostComment?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val extras = LocalNenowaColors.current

    val commentsList = (commentsState as? UiState.Success)?.data ?: emptyList()
    LaunchedEffect(commentsList.size) {
        if (commentsList.isNotEmpty()) {
            listState.animateScrollToItem(commentsList.lastIndex)
        }
    }

    val submitComment: () -> Unit = {
        val clean = draft.trim()
        if (clean.isNotEmpty() && !isSubmitting) {
            isSubmitting = true
            submitError = null
            onSend(clean, replyingTo?.id.orEmpty()) { success, err ->
                isSubmitting = false
                if (success) {
                    draft = ""
                    replyingTo = null
                } else {
                    submitError = err ?: "Could not post comment."
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extras.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comments (${if (commentsState is UiState.Success) commentsList.size else post.commentsCount})",
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.text
                )
                if (draft.length > 650) {
                    Text(
                        text = "${draft.length}/800",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (draft.length >= 780) NenowaRose else extras.dim
                    )
                }
            }

            when (val state = commentsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = extras.accent, modifier = Modifier.size(28.dp))
                    }
                }
                is UiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NenowaRose.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = NenowaRose,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.data.isEmpty()) {
                            item {
                                Text(
                                    text = "No comments yet. Start the conversation!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extras.dim,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            }
                        }
                        items(state.data, key = { it.id }) { c: PostComment ->
                            val parentComment = if (c.replyToId.isNotBlank()) state.data.firstOrNull { it.id == c.replyToId } else null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = if (c.replyToId.isNotBlank()) 24.dp else 0.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                NenowaAvatar(name = c.authorName, photoUrl = c.authorPhoto, size = if (c.replyToId.isNotBlank()) 26.dp else 32.dp)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(extras.cardHover)
                                        .padding(10.dp)
                                ) {
                                    if (parentComment != null) {
                                        Text(
                                            text = "Replying to ${parentComment.authorName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NenowaPinkHighlight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = c.authorName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = extras.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatRelativeTime(c.createdAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = extras.dim
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(c.text, style = MaterialTheme.typography.bodyMedium, color = extras.text)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Reply",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.accent,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { replyingTo = c }
                                            .padding(vertical = 2.dp)
                                            .testTag("reply_comment_${c.id}")
                                    )
                                }
                                if (c.authorId == currentUid || isAdmin) {
                                    IconButton(
                                        onClick = { onDeleteComment(c.id) },
                                        modifier = Modifier.testTag("delete_comment_${c.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete comment",
                                            tint = extras.dim,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!submitError.isNullOrBlank()) {
                Text(
                    text = submitError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = NenowaRose
                )
            }

            replyingTo?.let { target ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NenowaPinkHighlight.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Replying to ${target.authorName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyingTo = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = extras.dim, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 800) draft = it },
                    placeholder = { Text(if (replyingTo != null) "Write a reply..." else "Write a comment...") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitComment() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input_${post.id}")
                )
                IconButton(
                    onClick = submitComment,
                    enabled = draft.isNotBlank() && !isSubmitting,
                    modifier = Modifier.testTag("comment_send_${post.id}")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = NenowaPinkHighlight,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send comment",
                            tint = if (draft.isNotBlank()) NenowaPinkHighlight else extras.dim
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShareToChatDialog(
    refData: InternalRefData,
    conversations: List<Conversation>,
    currentUid: String,
    onDismiss: () -> Unit,
    onSelectConversation: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.card,
        title = { Text("Share to chat", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = refData.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.dim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (conversations.isEmpty()) {
                    Text(
                        text = "No conversations yet. Start a chat from Messages first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.dim
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(conversations, key = { it.id }) { conv ->
                            val otherUid = conv.memberIds.firstOrNull { it != currentUid } ?: currentUid
                            val label = if (conv.type == "group") conv.title.ifBlank { "Group chat" } else conv.metaName(otherUid)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(extras.cardHover)
                                    .clickable { onSelectConversation(conv.id) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NenowaAvatar(name = label, photoUrl = conv.photoURL.ifBlank { conv.metaPhoto(otherUid) }, size = 34.dp)
                                Text(label, style = MaterialTheme.typography.titleSmall, color = extras.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ReportDialog(
    targetLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.card,
        title = { Text("Report $targetLabel", style = MaterialTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                placeholder = { Text("Describe the safety issue...") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason.ifBlank { "Flagged for moderation review" }) },
                colors = ButtonDefaults.buttonColors(containerColor = NenowaRose)
            ) {
                Text("Submit")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
