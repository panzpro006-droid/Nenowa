package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.formatClockTime
import com.example.data.safeHref
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.isDisplayableMediaUri
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaSky

private val URL_REGEX = Regex("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+", RegexOption.IGNORE_CASE)

fun extractUrlsFromMessages(messages: List<ChatMessage>): List<Pair<ChatMessage, String>> {
    val results = mutableListOf<Pair<ChatMessage, String>>()
    messages.asReversed().forEach { msg ->
        if (msg.deleted || msg.viewOnce) return@forEach
        val raw = buildString {
            if (msg.text.isNotBlank()) append(msg.text)
            (msg.linkPreview?.get("url") as? String)?.takeIf { it.isNotBlank() }?.let { append(" ").append(it) }
        }
        URL_REGEX.findAll(raw).map { it.value.trimEnd('.', ',', ')') }.distinct().forEach { url ->
            if (safeHref(url) != null) results.add(msg to url)
        }
    }
    return results.take(30)
}

@Composable
fun ChatMediaLinksDocsSection(
    messages: List<ChatMessage>,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("media") }
    var fullScreenPhotoUrl by remember { mutableStateOf<String?>(null) }

    val mediaMessages = remember(messages) {
        messages.filter {
            !it.deleted && !it.viewOnce &&
                (it.type == "image" || it.type == "video") &&
                isDisplayableMediaUri(it.mediaUrl)
        }.reversed()
    }
    val linkEntries = remember(messages) { extractUrlsFromMessages(messages) }
    val docMessages = remember(messages) {
        messages.filter {
            !it.deleted && !it.viewOnce &&
                (it.type == "file" || it.type == "internal_ref")
        }.reversed()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extras.cardHover,
        border = BorderStroke(1.dp, extras.line),
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_info_media_section")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Media, Links & Docs",
                style = MaterialTheme.typography.titleSmall,
                color = extras.text,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeTab == "media",
                    onClick = { activeTab = "media" },
                    leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Media (${mediaMessages.size})") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = activeTab == "links",
                    onClick = { activeTab = "links" },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Links (${linkEntries.size})") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = activeTab == "docs",
                    onClick = { activeTab = "docs" },
                    leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Docs (${docMessages.size})") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }

            when (activeTab) {
                "media" -> {
                    if (mediaMessages.isEmpty()) {
                        Text(
                            text = "No shared photos or videos yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    } else {
                        val rows = mediaMessages.take(12).chunked(3)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEach { msg ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(extras.bg)
                                                .clickable { fullScreenPhotoUrl = msg.mediaUrl }
                                        ) {
                                            SubcomposeAsyncImage(
                                                model = msg.mediaUrl,
                                                contentDescription = msg.mediaName.ifBlank { "Shared media" },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                "links" -> {
                    if (linkEntries.isEmpty()) {
                        Text(
                            text = "No shared links in this conversation yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            linkEntries.take(12).forEach { (msg, url) ->
                                Surface(
                                    onClick = {
                                        safeHref(url)?.let { valid ->
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(valid)))
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = extras.bg,
                                    border = BorderStroke(1.dp, extras.line),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(NenowaSky.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Link, contentDescription = null, tint = NenowaSky, modifier = Modifier.size(18.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = url,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NenowaSky,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${msg.senderName.ifBlank { "Member" }} · ${formatClockTime(msg.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extras.dim
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (docMessages.isEmpty()) {
                        Text(
                            text = "No documents or shared cards yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            docMessages.take(12).forEach { msg ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = extras.bg,
                                    border = BorderStroke(1.dp, extras.line),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(NenowaPinkHighlight.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Description, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(18.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            val refTitle = msg.internalRef?.get("title") as? String
                                            Text(
                                                text = refTitle?.takeIf { it.isNotBlank() }
                                                    ?: msg.mediaName.ifBlank { msg.text.ifBlank { "Shared item" } },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = extras.text,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${msg.senderName.ifBlank { "Member" }} · ${formatClockTime(msg.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extras.dim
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

    fullScreenPhotoUrl?.let { photoUrl ->
        Dialog(
            onDismissRequest = { fullScreenPhotoUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { fullScreenPhotoUrl = null }
            ) {
                SubcomposeAsyncImage(
                    model = photoUrl,
                    contentDescription = "Full-size photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { fullScreenPhotoUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.6f), modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, contentDescription = "Close preview", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GroupInviteLinkCard(
    groupId: String,
    groupTitle: String,
    onCopied: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    val inviteLink = "nenowa://group/$groupId"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extras.cardHover,
        border = BorderStroke(1.dp, extras.line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("group_invite_link_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Link, contentDescription = null, tint = NenowaEmerald, modifier = Modifier.size(18.dp))
                Text("Invite via link", style = MaterialTheme.typography.titleSmall, color = extras.text, fontWeight = FontWeight.Bold)
            }
            Text(
                text = inviteLink,
                style = MaterialTheme.typography.bodySmall,
                color = NenowaSky,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Group Invite", inviteLink))
                        onCopied()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_group_invite_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Link")
                }
                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Join \"$groupTitle\" on NENOWA: $inviteLink")
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share group link")) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_group_invite_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}

@Composable
fun ChatSecurityBadgeRow() {
    val extras = LocalNenowaColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = extras.cardHover,
        border = BorderStroke(1.dp, extras.line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(NenowaEmerald.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = NenowaEmerald, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Privacy & Security",
                    style = MaterialTheme.typography.titleSmall,
                    color = extras.text,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Messages are restricted to chat members by Cloud Firestore rules. View-once messages expire immediately after opening.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.dim
                )
            }
        }
    }
}

@Composable
fun CommonGroupsSection(
    commonGroups: List<Conversation>,
    onOpenGroup: (String) -> Unit
) {
    if (commonGroups.isEmpty()) return
    val extras = LocalNenowaColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extras.cardHover,
        border = BorderStroke(1.dp, extras.line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("common_groups_section")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "${commonGroups.size} group${if (commonGroups.size == 1) "" else "s"} in common",
                style = MaterialTheme.typography.titleSmall,
                color = extras.text,
                fontWeight = FontWeight.Bold
            )
            commonGroups.forEach { grp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenGroup(grp.id) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NenowaAvatar(
                        name = grp.title.ifBlank { "Group" },
                        photoUrl = grp.photoURL,
                        size = 38.dp,
                        fallbackGroupIcon = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = grp.title.ifBlank { "Group chat" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = extras.text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${grp.memberIds.size} members",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    }
                }
            }
        }
    }
}
