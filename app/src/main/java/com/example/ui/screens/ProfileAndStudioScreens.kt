package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import coil.compose.AsyncImage
import com.example.R
import com.example.data.InternalRefData
import com.example.data.Post
import com.example.data.computeDailyActivity
import com.example.data.computePostBreakdown
import com.example.data.formatRelativeTime
import com.example.notifications.NenowaNotifier
import com.example.ui.components.MediaUploadProgressCard
import com.example.ui.components.NeonBarChartCard
import com.example.ui.components.NeonDonutBreakdownCard
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.PostCard
import com.example.ui.components.copyPickedImageToInternal
import com.example.ui.components.isDisplayableMediaUri
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaRose
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit,
    onShareToChat: (InternalRefData) -> Unit,
    onHashtagClick: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me = state.profile ?: return
    val myPosts = state.myPosts

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                copyPickedImageToInternal(context, uri, "profile_media", "avatar")
                    .onSuccess { localUri -> vm.uploadAndSaveProfilePhoto(localUri, isCover = false, context = context) }
                    .onFailure { vm.showToast("Could not load selected profile photo.") }
            }
        }
    }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                copyPickedImageToInternal(context, uri, "profile_media", "cover")
                    .onSuccess { localUri -> vm.uploadAndSaveProfilePhoto(localUri, isCover = true, context = context) }
                    .onFailure { vm.showToast("Could not load selected cover image.") }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (state.isUploadingMedia) {
            item {
                MediaUploadProgressCard(
                    progress = state.mediaUploadProgress,
                    stageLabel = state.mediaUploadStatus.ifBlank { "Uploading photo..." },
                    bytesLabel = state.mediaUploadBytesLabel,
                    compressionNote = state.mediaUploadCompressionNote,
                    onCancel = { vm.cancelMediaUpload() }
                )
            }
        }
        item {
            NenowaCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp)
            ) {
                Column {
                    // Back cover banner with camera upload button (WhatsApp Business / TikTok style)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                    ) {
                        if (isDisplayableMediaUri(me.coverURL)) {
                            AsyncImage(
                                model = me.coverURL,
                                contentDescription = "Profile cover banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(R.drawable.img_nenowa_hero),
                                contentDescription = "Default profile cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        ) {
                            androidx.compose.material3.Surface(
                                onClick = {
                                    coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.62f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_edit_cover_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = "Edit cover banner", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Edit cover", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Profile avatar with camera edit badge
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clickable {
                                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    .testTag("profile_edit_avatar_button")
                            ) {
                                Box(modifier = Modifier.align(Alignment.Center)) {
                                    NenowaAvatar(
                                        name = me.displayName,
                                        photoUrl = me.photoURL,
                                        size = 68.dp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(NenowaPinkHighlight)
                                        .border(2.dp, extras.card, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = "Change profile photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(me.displayName, style = MaterialTheme.typography.titleLarge, color = extras.text)
                                    if (me.verified) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = NenowaVerifiedBlue, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text("@${me.username}", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                                if (me.location.isNotBlank()) {
                                    Text(me.location, style = MaterialTheme.typography.bodySmall, color = extras.dim)
                                }
                            }
                        }
                        if (me.bio.isNotBlank()) {
                            Text(me.bio, style = MaterialTheme.typography.bodyMedium, color = extras.text)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatBlock("${myPosts.size}", "Posts")
                            StatBlock("${me.followersCount}", "Followers")
                            StatBlock("${me.followingCount}", "Following")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onNavigate("studio") }, shape = CircleShape, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Studio")
                            }
                            OutlinedButton(onClick = { onNavigate("settings") }, shape = CircleShape, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Settings")
                            }
                        }
                        if (state.isAdmin) {
                            NenowaGradientButton(
                                text = "Open Admin Center",
                                onClick = { onNavigate("admin") },
                                useAdminGradient = true,
                                leadingIcon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_admin_button")
                            )
                        }
                    }
                }
            }
        }
        item {
            Text("Your Posts (${myPosts.size})", style = MaterialTheme.typography.titleMedium, color = extras.text)
        }
        if (myPosts.isEmpty()) {
            item {
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("You haven't published any posts yet.", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                }
            }
        }
        items(myPosts, key = { it.id }, contentType = { "post_card" }) { post ->
            PostCard(
                post = post,
                currentUid = me.uid,
                isAdmin = state.isAdmin,
                isSaved = post.id in state.savedIds,
                isReacting = post.id in state.reactingPostIds,
                playingTrack = state.playingTrack,
                socialRepo = vm.socialRepo,
                onReact = { vm.reactToPost(post, it) },
                onComment = { text, cb -> vm.addComment(post, text, cb) },
                onDeleteComment = { cid -> vm.deleteComment(post, cid) },
                onToggleSave = { vm.toggleSave(post.id) },
                onShareToChat = onShareToChat,
                onReport = { vm.submitReport("post", post.id, it) },
                showDeleteAction = false,
                onPlayTrack = { vm.playTrack(it) },
                onHashtagClick = onHashtagClick
            )
        }
    }
}

@Composable
private fun StatBlock(value: String, label: String) {
    val extras = LocalNenowaColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = extras.text, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = extras.dim)
    }
}

@Composable
fun SettingsScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    isDarkMode: Boolean = true,
    onToggleDarkMode: () -> Unit = {},
    linkedProviders: List<String> = emptyList(),
    onLinkGoogle: ((Boolean, String?) -> Unit) -> Unit = { _ -> },
    onDeleteAccount: ((Boolean, String?) -> Unit) -> Unit = { _ -> },
    onSignOut: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val me = state.profile ?: return
    val priv = state.userPrivate

    var displayName by remember(me.uid) { mutableStateOf(me.displayName) }
    var username by remember(me.uid) { mutableStateOf(me.username) }
    var bio by remember(me.uid) { mutableStateOf(me.bio) }
    var location by remember(me.uid) { mutableStateOf(me.location) }
    var website by remember(me.uid) { mutableStateOf(me.website) }
    var role by remember(me.uid) { mutableStateOf(me.role) }
    var isPrivate by remember(me.uid) { mutableStateOf(me.isPrivate) }

    var msgPrivacy by remember(priv?.uid) { mutableStateOf(priv?.messagingPrivacy ?: "everyone") }
    var groupPrivacy by remember(priv?.uid) { mutableStateOf(priv?.groupInvitePrivacy ?: "everyone") }
    var showOnline by remember(priv?.uid) { mutableStateOf(priv?.showOnlineStatus ?: true) }
    var showLastSeen by remember(priv?.uid) { mutableStateOf(priv?.showLastSeen ?: true) }
    var showReadReceipts by remember(priv?.uid) { mutableStateOf(priv?.showReadReceipts ?: true) }

    val context = LocalContext.current
    var notifEnabled by remember { mutableStateOf(NenowaNotifier.hasNotificationPermission(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifEnabled = granted || NenowaNotifier.hasNotificationPermission(context)
    }
    var accountActionBusy by remember { mutableStateOf(false) }
    var accountStatusMessage by remember { mutableStateOf<String?>(null) }
    var accountStatusIsError by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    val googleLinked = linkedProviders.contains("google.com")
    val phoneLinked = linkedProviders.contains("phone")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineSmall, color = extras.text) }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                            contentDescription = null,
                            tint = extras.accent
                        )
                        Column {
                            Text(
                                text = "Dark Mode",
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.text
                            )
                            Text(
                                text = if (isDarkMode) "Easier on the eyes at night" else "Bright daytime appearance",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.dim
                            )
                        }
                    }
                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = { onToggleDarkMode() },
                        modifier = Modifier.testTag("settings_dark_mode_switch")
                    )
                }
            }
        }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = NenowaPinkHighlight
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.notif_enable_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.text
                            )
                            Text(
                                text = if (notifEnabled) "Alerts appear on screen for likes, comments, chats & live" else "Allow OS alerts for messages and activity",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.dim
                            )
                        }
                    }
                    if (notifEnabled) {
                        NenowaPillBadge(stringResource(R.string.notif_enabled_label), NenowaPinkHighlight)
                    } else {
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            }
                                        )
                                    }
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_enable_notifications_button")
                        ) {
                            Text(stringResource(R.string.notif_enable_action))
                        }
                    }
                }
            }
        }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Profile Details", style = MaterialTheme.typography.titleMedium, color = extras.text)
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Website") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Private account", style = MaterialTheme.typography.bodyMedium, color = extras.text)
                        Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                    }
                    NenowaGradientButton(
                        text = "Save Profile",
                        onClick = { vm.updateProfile(displayName, username, bio, location, website, role, isPrivate) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Messaging & Privacy", style = MaterialTheme.typography.titleMedium, color = extras.text)
                    Text("Who can message you", style = MaterialTheme.typography.labelLarge, color = extras.dim)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("everyone", "followers", "nobody").forEach { opt ->
                            FilterChip(selected = msgPrivacy == opt, onClick = { msgPrivacy = opt }, label = { Text(opt.replaceFirstChar { it.uppercase() }) }, modifier = Modifier.minimumInteractiveComponentSize())
                        }
                    }
                    Text("Who can add you to groups", style = MaterialTheme.typography.labelLarge, color = extras.dim)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("everyone", "followers", "nobody").forEach { opt ->
                            FilterChip(selected = groupPrivacy == opt, onClick = { groupPrivacy = opt }, label = { Text(opt.replaceFirstChar { it.uppercase() }) }, modifier = Modifier.minimumInteractiveComponentSize())
                        }
                    }
                    SwitchRow("Show online status", showOnline) { showOnline = it }
                    SwitchRow("Show last seen", showLastSeen) { showLastSeen = it }
                    SwitchRow("Send read receipts", showReadReceipts) { showReadReceipts = it }
                    NenowaGradientButton(
                        text = "Save Privacy",
                        onClick = { vm.updatePrivacy(msgPrivacy, groupPrivacy, showOnline, showLastSeen, showReadReceipts) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = extras.accent)
                        Text("Account & Security", style = MaterialTheme.typography.titleMedium, color = extras.text)
                    }
                    if (!priv?.email.isNullOrBlank() && !priv!!.email.endsWith("@users.nenowa.app")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = NenowaEmerald, modifier = Modifier.size(16.dp))
                            Text(priv.email, style = MaterialTheme.typography.bodySmall, color = extras.text)
                        }
                    }
                    Text(
                        text = "Nenowa ID: ${me.uid}",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.dim
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (googleLinked) {
                            NenowaPillBadge("Google linked", NenowaEmerald)
                        }
                        if (phoneLinked) {
                            NenowaPillBadge("Phone linked", NenowaPinkHighlight)
                        }
                        if (!googleLinked && !phoneLinked) {
                            NenowaPillBadge("Session active", extras.accent)
                        }
                    }
                    if (!accountStatusMessage.isNullOrBlank()) {
                        Text(
                            text = accountStatusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (accountStatusIsError) NenowaRose else NenowaEmerald
                        )
                    }
                    if (!googleLinked) {
                        OutlinedButton(
                            onClick = {
                                if (accountActionBusy) return@OutlinedButton
                                accountActionBusy = true
                                accountStatusMessage = null
                                onLinkGoogle { ok, msg ->
                                    accountActionBusy = false
                                    accountStatusIsError = !ok
                                    accountStatusMessage = msg
                                }
                            },
                            enabled = !accountActionBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_link_google_button")
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.auth_link_google))
                        }
                    }
                    OutlinedButton(
                        onClick = { showDeleteAccountDialog = true },
                        enabled = !accountActionBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NenowaRose),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_delete_account_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.auth_delete_account))
                    }
                }
            }
        }
        item {
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, tint = extras.accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Language & Region", style = MaterialTheme.typography.titleSmall, color = extras.text)
                        Text("English · Uganda · UGX (Ugandan Shilling)", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NenowaRose),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out))
            }
        }
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete Nenowa account?") },
            text = {
                Text(
                    "This permanently deletes your Nenowa profile and removes your sign-in account. " +
                        "You'll be asked to confirm your Google account first. Signing out alone keeps your account safe."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        accountActionBusy = true
                        accountStatusMessage = null
                        onDeleteAccount { ok, msg ->
                            accountActionBusy = false
                            if (!ok) {
                                accountStatusIsError = true
                                accountStatusMessage = msg
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NenowaRose),
                    modifier = Modifier.testTag("settings_confirm_delete_account_button")
                ) {
                    Text("Delete permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val extras = LocalNenowaColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = extras.text)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun CreatorStudioScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    onNavigate: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    val myPosts = state.myPosts
    var typeFilter by remember { mutableStateOf("all") }
    var pendingDeletePost by remember { mutableStateOf<Post?>(null) }
    val filtered = remember(myPosts, typeFilter) {
        if (typeFilter == "all") myPosts else myPosts.filter { it.type == typeFilter }
    }
    val totalReactions = remember(myPosts) { myPosts.sumOf { it.likesCount } }
    val totalComments = remember(myPosts) { myPosts.sumOf { it.commentsCount } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_nenowa_creator_hub),
                    contentDescription = "Creator Studio",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Creator Studio", style = MaterialTheme.typography.headlineSmall, color = extras.text)
                    Text(
                        text = stringResource(R.string.studio_manage_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim
                    )
                }
                Spacer(Modifier.width(8.dp))
                NenowaGradientButton(text = "New Post", onClick = { onNavigate("create") })
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Published", "${myPosts.size}", Modifier.weight(1f))
                KpiCard("Reactions", "$totalReactions", Modifier.weight(1f))
                KpiCard("Comments", "$totalComments", Modifier.weight(1f))
            }
        }
        item {
            val daily = remember(myPosts) { computeDailyActivity(myPosts, days = 7) }
            NeonBarChartCard(
                title = "7-Day Engagement",
                subtitle = "Reactions, comments & shares per day",
                metrics = daily,
                showEngagement = true
            )
        }
        item {
            val mix = remember(myPosts) { computePostBreakdown(myPosts) }
            NeonDonutBreakdownCard(
                title = "Content Mix",
                subtitle = "Published posts by format",
                slices = mix
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("all", "text", "photo", "video", "music")) { t ->
                    FilterChip(selected = typeFilter == t, onClick = { typeFilter = t }, label = { Text(t.replaceFirstChar { it.uppercase() }) }, modifier = Modifier.minimumInteractiveComponentSize())
                }
            }
        }
        items(filtered, key = { it.id }, contentType = { "studio_post_row" }) { post ->
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(post.mediaTitle.ifBlank { post.text.take(48) }, style = MaterialTheme.typography.titleSmall, color = extras.text, maxLines = 1)
                        Text(
                            text = "${post.type.uppercase()} · ${formatRelativeTime(post.createdAt)} · ${post.likesCount} likes · ${post.commentsCount} comments",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    }
                    IconButton(
                        onClick = { pendingDeletePost = post },
                        modifier = Modifier.testTag("studio_delete_post_${post.id}")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete post", tint = NenowaRose)
                    }
                }
            }
        }
    }

    pendingDeletePost?.let { post ->
        AlertDialog(
            onDismissRequest = { pendingDeletePost = null },
            containerColor = extras.card,
            title = { Text(stringResource(R.string.studio_delete_title), color = extras.text) },
            text = {
                Text(
                    text = buildString {
                        append(stringResource(R.string.studio_delete_body))
                        val preview = post.mediaTitle.ifBlank { post.text.take(60) }
                        if (preview.isNotBlank()) append("\n\n\"$preview\"")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = extras.dim
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deletePost(post)
                        pendingDeletePost = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NenowaRose),
                    modifier = Modifier.testTag("studio_confirm_delete_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePost = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    val extras = LocalNenowaColors.current
    NenowaCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Column {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = extras.text, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = extras.dim)
        }
    }
}
