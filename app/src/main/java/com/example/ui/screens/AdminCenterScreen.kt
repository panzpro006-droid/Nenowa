package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.ADMIN_ASSIGNABLE_ROLES
import com.example.data.ADMIN_SECTIONS
import com.example.data.CONTROLLABLE_PAGES
import com.example.data.CloudStorageProvider
import com.example.data.computeDailyActivity
import com.example.data.computePostBreakdown
import com.example.data.computeReportBreakdown
import com.example.data.computeRoleBreakdown
import com.example.data.formatRelativeTime
import com.example.data.formatUGX
import com.example.data.roleDisplayLabel
import com.example.ui.components.MediaUploadProgressCard
import com.example.ui.components.NeonBarChartCard
import com.example.ui.components.NeonDonutBreakdownCard
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.copyPickedImageToInternal
import com.example.ui.components.isDisplayableMediaUri
import com.example.ui.components.isLocalDeviceMediaUri
import com.example.ui.theme.AdminAccent
import com.example.ui.theme.AdminHot
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.launch

@Composable
fun AdminCenterScreen(
    state: NenowaMainState,
    vm: NenowaViewModel,
    panzVm: com.example.ai.PanzChatViewModel? = null
) {
    val extras = LocalNenowaColors.current
    var activeSection by remember { mutableStateOf("overview") }

    if (!state.isAdmin) {
        NenowaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Admin privileges required.", style = MaterialTheme.typography.titleMedium, color = NenowaRose)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NenowaPillBadge("ADMIN CONTROL CENTER", AdminAccent)
                Text("Platform Management", style = MaterialTheme.typography.headlineSmall, color = extras.text)
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ADMIN_SECTIONS, key = { it.key }) { sec ->
                    FilterChip(
                        selected = activeSection == sec.key,
                        onClick = { activeSection = sec.key },
                        label = { Text(sec.label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_tab_${sec.key}")
                    )
                }
            }
        }

        when (activeSection) {
            "overview" -> {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdminKpi("Users", "${state.users.size}", Modifier.weight(1f))
                        AdminKpi("Posts", "${state.posts.size}", Modifier.weight(1f))
                        AdminKpi("Reports", "${state.reports.count { it.status == "pending" }}", Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdminKpi("Market", "${state.ecosystemItems.count { it.category == "marketplace" }}", Modifier.weight(1f))
                        AdminKpi("Agri", "${state.ecosystemItems.count { it.category == "agriculture" }}", Modifier.weight(1f))
                        AdminKpi("Jobs", "${state.ecosystemItems.count { it.category == "opportunities" }}", Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdminKpi("Groups", "${state.ecosystemItems.count { it.category == "communities" }}", Modifier.weight(1f))
                        AdminKpi("Orders", "${state.orders.size}", Modifier.weight(1f))
                        AdminKpi("Disabled", "${state.disabledPages.size}", Modifier.weight(1f))
                    }
                }
                item {
                    val daily = remember(state.posts) { computeDailyActivity(state.posts, days = 7) }
                    NeonBarChartCard(
                        title = "Platform Activity (7 Days)",
                        subtitle = "New posts published across NENOWA",
                        metrics = daily,
                        barBrush = Brush.verticalGradient(listOf(AdminAccent, AdminHot)),
                        showEngagement = false
                    )
                }
                item {
                    val roles = remember(state.users) { computeRoleBreakdown(state.users) }
                    NeonDonutBreakdownCard(
                        title = "User Roles",
                        subtitle = "Distribution of registered accounts",
                        slices = roles,
                        palette = listOf(AdminAccent, NenowaEmerald, NenowaSky, NenowaAmber, NenowaRose)
                    )
                }
                item {
                    val contentMix = remember(state.posts) { computePostBreakdown(state.posts) }
                    NeonDonutBreakdownCard(
                        title = "Platform Content Mix",
                        subtitle = "Public posts by format",
                        slices = contentMix
                    )
                }
                item {
                    val reportBreakdown = remember(state.reports) { computeReportBreakdown(state.reports) }
                    NeonDonutBreakdownCard(
                        title = "Moderation Reports",
                        subtitle = "Queue breakdown by status",
                        slices = reportBreakdown,
                        palette = listOf(NenowaAmber, NenowaEmerald, NenowaRose, AdminAccent)
                    )
                }
            }

            "panz-ai" -> {
                if (panzVm != null) {
                    item { PanzAdminSection(panzVm = panzVm) }
                } else {
                    item {
                        NenowaCard(modifier = Modifier.fillMaxWidth()) {
                            Text("PANZ AI controller unavailable.", color = extras.dim)
                        }
                    }
                }
            }

            "pages" -> {
                items(CONTROLLABLE_PAGES, key = { it.id }) { page ->
                    val enabled = page.id !in state.disabledPages
                    NenowaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(page.label, style = MaterialTheme.typography.titleSmall, color = extras.text)
                                Text(page.description, style = MaterialTheme.typography.bodySmall, color = extras.dim)
                            }
                            Switch(
                                checked = enabled,
                                enabled = !page.locked,
                                onCheckedChange = { vm.adminTogglePage(page.id, it) }
                            )
                        }
                    }
                }
            }

            "hero-banner" -> {
                item { HeroBannerEditorCard(state, vm) }
            }

            "cloud-storage" -> {
                item { CloudStorageAdminCard(state, vm) }
            }

            "users" -> {
                item {
                    AdminUsersHeaderCard(
                        totalUsers = state.users.size,
                        suspendedCount = state.users.count { it.suspended },
                        verifiedCount = state.users.count { it.verified }
                    )
                }
                items(state.users, key = { it.uid }) { user ->
                    AdminUserRoleCard(user = user, vm = vm)
                }
            }

            "content" -> {
                items(state.posts, key = { it.id }) { post ->
                    NenowaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${post.authorName} · ${post.type}", style = MaterialTheme.typography.titleSmall, color = extras.text)
                                Text(post.text.take(80), style = MaterialTheme.typography.bodySmall, color = extras.dim)
                            }
                            OutlinedButton(onClick = { vm.adminSetPostStatus(post, if (post.status == "published") "removed" else "published") }) {
                                Text(if (post.status == "published") "Remove" else "Restore")
                            }
                        }
                    }
                }
            }

            "messages-safety" -> {
                item { StickerPackPublisherCard(vm) }
                items(state.reports.filter { it.targetType == "message" }, key = { it.id }) { r ->
                    ReportAdminCard(r, vm)
                }
            }

            "reports" -> {
                if (state.reports.isEmpty()) {
                    item { NenowaCard(Modifier.fillMaxWidth()) { Text("No reports in queue.", color = extras.dim) } }
                }
                items(state.reports, key = { it.id }) { r -> ReportAdminCard(r, vm) }
            }

            "orders" -> {
                if (state.orders.isEmpty()) {
                    item { NenowaCard(Modifier.fillMaxWidth()) { Text("No orders yet.", color = extras.dim) } }
                }
                items(state.orders, key = { it.id }) { order ->
                    NenowaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(order.itemTitle, style = MaterialTheme.typography.titleSmall, color = extras.text)
                                Text("${formatUGX(order.amountUGX)} · ${order.status}", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                            }
                            OutlinedButton(onClick = { vm.adminUpdateOrderStatus(order.id, "completed") }) {
                                Text("Complete")
                            }
                        }
                    }
                }
            }

            "notifications" -> {
                item { BroadcastCard(state, vm) }
            }

            "settings" -> {
                item { PlatformSettingsCard(state, vm) }
            }

            "audit-logs" -> {
                items(state.auditLogs, key = { it.id }) { log ->
                    NenowaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${log.action} · ${log.targetType}", style = MaterialTheme.typography.titleSmall, color = extras.text)
                            Text("${log.actorName}: ${log.details}", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                            Text(formatRelativeTime(log.createdAt), style = MaterialTheme.typography.labelSmall, color = extras.dim)
                        }
                    }
                }
            }

            else -> {
                item { DynamicAdminToggleCard(activeSection, state, vm) }
            }
        }
    }
}

@Composable
private fun AdminKpi(label: String, value: String, modifier: Modifier = Modifier) {
    val extras = LocalNenowaColors.current
    NenowaCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Column {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = AdminAccent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = extras.dim)
        }
    }
}

@Composable
private fun HeroBannerEditorCard(state: NenowaMainState, vm: NenowaViewModel) {
    val cur = state.heroBanner
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var badge by remember(cur) { mutableStateOf(cur.badge) }
    var title by remember(cur) { mutableStateOf(cur.title) }
    var subtitle by remember(cur) { mutableStateOf(cur.subtitle) }
    var imageUrl by remember(cur) { mutableStateOf(cur.imageUrl) }
    var enabled by remember(cur) { mutableStateOf(cur.enabled) }
    var isCopying by remember { mutableStateOf(false) }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isCopying = true
            scope.launch {
                copyPickedImageToInternal(
                    context = context,
                    sourceUri = uri,
                    folderName = "hero_banners",
                    filePrefix = "hero"
                ).onSuccess { localUri ->
                    imageUrl = localUri
                    vm.showToast("Banner image selected. Tap Save to publish.")
                }.onFailure {
                    vm.showToast("Could not load selected banner image.")
                }
                isCopying = false
            }
        }
    }

    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Hero Banner Editor", style = MaterialTheme.typography.titleMedium, color = extras.text)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Show banner on Home", color = extras.text)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            // Live hero banner preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, extras.line, RoundedCornerShape(18.dp))
                    .testTag("admin_hero_preview")
            ) {
                if (isDisplayableMediaUri(imageUrl)) {
                    SubcomposeAsyncImage(
                        model = imageUrl.trim(),
                        contentDescription = "Hero banner preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            Image(
                                painter = painterResource(R.drawable.img_nenowa_hero),
                                contentDescription = "Default hero banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        error = {
                            Image(
                                painter = painterResource(R.drawable.img_nenowa_hero),
                                contentDescription = "Default hero banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.img_nenowa_hero),
                        contentDescription = "Default hero banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xEE07060F),
                                    Color(0xBB07060F),
                                    Color(0x5507060F)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (badge.isNotBlank()) {
                        NenowaPillBadge(label = badge, color = NenowaPinkHighlight)
                    }
                    Text(
                        text = title.ifBlank { "Hero Headline" },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE0DAF7),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        bannerPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isCopying,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("admin_hero_upload_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isCopying) "Loading..." else "Upload Image")
                }
                if (imageUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { imageUrl = "" },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_hero_reset_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Reset banner image", tint = NenowaRose, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", color = NenowaRose)
                    }
                }
            }

            if (isLocalDeviceMediaUri(imageUrl)) {
                Text(
                    text = "Tap Save Hero Banner to upload this image.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.dim
                )
            }

            if (state.isUploadingMedia) {
                MediaUploadProgressCard(
                    progress = state.mediaUploadProgress,
                    stageLabel = state.mediaUploadStatus.ifBlank { "Uploading banner..." },
                    bytesLabel = state.mediaUploadBytesLabel,
                    compressionNote = state.mediaUploadCompressionNote,
                    onCancel = { vm.cancelMediaUpload() }
                )
            }

            OutlinedTextField(value = badge, onValueChange = { badge = it }, label = { Text("Badge") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Subtitle") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = imageUrl,
                onValueChange = { imageUrl = it },
                label = { Text("Custom Image URL (HTTPS or uploaded photo)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            NenowaGradientButton(
                text = if (state.isUploadingMedia) "Uploading..." else "Save Hero Banner",
                useAdminGradient = true,
                enabled = !isCopying && !state.isUploadingMedia,
                onClick = {
                    vm.adminSaveHeroBanner(
                        config = cur.copy(
                            badge = badge.trim(),
                            title = title.trim(),
                            subtitle = subtitle.trim(),
                            imageUrl = imageUrl.trim(),
                            enabled = enabled
                        ),
                        context = context
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_hero_save_button")
            )
        }
    }
}

@Composable
private fun CloudStorageAdminCard(state: NenowaMainState, vm: NenowaViewModel) {
    val extras = LocalNenowaColors.current
    val cfg = state.storageConfig
    val active = state.activeStorageProvider

    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Cloud Media Storage", style = MaterialTheme.typography.titleMedium, color = extras.text)
                    Text(
                        text = "Direct uploads for post images, videos, hero banners, chat photos, and group icons.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.dim
                    )
                }
                NenowaPillBadge(
                    label = if (active != null) active.label else "Local Preview",
                    color = if (active != null) NenowaEmerald else NenowaAmber
                )
            }

            HorizontalDivider(color = extras.line)

            StorageProviderStatusRow(
                name = "Cloudinary",
                detail = if (cfg.isCloudinaryConfigured) "Connected" else "Not configured",
                connected = cfg.isCloudinaryConfigured
            )

            StorageProviderStatusRow(
                name = "Backblaze B2",
                detail = if (cfg.isBackblazeConfigured) "Connected" else "Not configured",
                connected = cfg.isBackblazeConfigured
            )

            HorizontalDivider(color = extras.line)

            Text("Default Upload Provider", style = MaterialTheme.typography.labelLarge, color = extras.text)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CloudStorageProvider.entries, key = { it.key }) { provider ->
                    FilterChip(
                        selected = state.preferredStorageProvider == provider,
                        onClick = { vm.adminSetStorageProvider(provider) },
                        label = { Text(provider.label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_storage_provider_${provider.key}")
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageProviderStatusRow(
    name: String,
    detail: String,
    connected: Boolean
) {
    val extras = LocalNenowaColors.current
    val tint = if (connected) NenowaEmerald else NenowaAmber
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (connected) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
            contentDescription = if (connected) "$name connected" else "$name not configured",
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = extras.text)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = extras.dim)
        }
        NenowaPillBadge(
            label = if (connected) "Ready" else "Unset",
            color = tint
        )
    }
}

@Composable
private fun StickerPackPublisherCard(vm: NenowaViewModel) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("✨") }
    var label by remember { mutableStateOf("") }
    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Publish Sticker Pack", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Pack name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = emoji, onValueChange = { emoji = it }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Sticker label") }, singleLine = true, modifier = Modifier.weight(2f))
            }
            NenowaGradientButton(
                text = "Publish Pack",
                enabled = name.isNotBlank(),
                useAdminGradient = true,
                onClick = {
                    vm.adminPublishStickerPack(name, emoji, label)
                    name = ""; label = ""
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ReportAdminCard(r: com.example.data.ReportRecord, vm: NenowaViewModel) {
    val extras = LocalNenowaColors.current
    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${r.targetType.uppercase()} · ${r.status}", style = MaterialTheme.typography.titleSmall, color = if (r.status == "pending") NenowaAmber else NenowaEmerald)
                Text(r.reason, style = MaterialTheme.typography.bodySmall, color = extras.dim)
            }
            if (r.status == "pending") {
                IconButton(onClick = { vm.adminUpdateReportStatus(r.id, "resolved") }) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Resolve", tint = NenowaEmerald)
                }
            }
        }
    }
}

@Composable
private fun BroadcastCard(state: NenowaMainState, vm: NenowaViewModel) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Broadcast Notification (${state.users.size} users)", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message body") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            NenowaGradientButton(
                text = "Send Broadcast",
                enabled = title.isNotBlank(),
                useAdminGradient = true,
                onClick = {
                    vm.adminBroadcast(title, body)
                    title = ""; body = ""
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PlatformSettingsCard(state: NenowaMainState, vm: NenowaViewModel) {
    var announcement by remember(state.announcement) { mutableStateOf(state.announcement) }
    var maintenance by remember(state.maintenanceMode) { mutableStateOf(state.maintenanceMode) }
    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Platform Settings", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Global announcement banner") }, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Maintenance mode")
                Switch(checked = maintenance, onCheckedChange = {
                    maintenance = it
                    vm.adminSaveSetting("maintenance_mode", it.toString())
                })
            }
            NenowaGradientButton(
                text = "Save Announcement",
                useAdminGradient = true,
                onClick = { vm.adminSaveSetting("announcement", announcement) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DynamicAdminToggleCard(sectionKey: String, state: NenowaMainState, vm: NenowaViewModel) {
    val settingKey = "ctrl_${sectionKey}_enabled"
    val enabled = state.platformSettings[settingKey] != "false"
    val extras = LocalNenowaColors.current
    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(sectionKey.replace("-", " ").uppercase(), style = MaterialTheme.typography.titleMedium, color = extras.text)
            Text("Toggle module status and persist configuration in Firestore platformSettings.", style = MaterialTheme.typography.bodySmall, color = extras.dim)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Module enabled")
                Switch(checked = enabled, onCheckedChange = { vm.adminSaveSetting(settingKey, it.toString()) })
            }
            Button(onClick = { vm.showToast("Saved $sectionKey configuration") }) {
                Text("Apply changes")
            }
        }
    }
}
