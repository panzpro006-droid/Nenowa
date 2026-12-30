package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AGRICULTURE_PRICE_UNITS
import com.example.data.AGRICULTURE_SUBCATEGORIES
import com.example.data.EcosystemItem
import com.example.data.InternalRefData
import com.example.data.JOB_TYPES
import com.example.data.MARKETPLACE_SUBCATEGORIES
import com.example.data.formatPriceWithUnit
import com.example.ui.components.MediaUploadProgressCard
import com.example.ui.components.MobiPayCheckoutSheet
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.NenowaPillBadge
import com.example.ui.components.isDisplayableMediaUri
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.viewmodel.NenowaMainState
import com.example.viewmodel.NenowaViewModel

@Composable
fun EcosystemScreen(
    category: String,
    state: NenowaMainState,
    vm: NenowaViewModel,
    onShareToChat: (InternalRefData) -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    var showCreate by remember { mutableStateOf(false) }
    var searchQuery by remember(category) { mutableStateOf("") }
    var selectedFilter by remember(category) { mutableStateOf("All") }
    var pendingDelete by remember { mutableStateOf<EcosystemItem?>(null) }
    var checkoutItem by remember { mutableStateOf<EcosystemItem?>(null) }

    val filterOptions = remember(category) {
        when (category) {
            "marketplace" -> MARKETPLACE_SUBCATEGORIES
            "agriculture" -> AGRICULTURE_SUBCATEGORIES
            "opportunities" -> listOf("All") + JOB_TYPES
            else -> emptyList()
        }
    }

    val items = remember(state.ecosystemItems, category, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        state.ecosystemItems.filter { item ->
            if (item.category != category || item.status != "active") return@filter false
            val matchesFilter = selectedFilter == "All" ||
                item.subtitle.contains(selectedFilter, ignoreCase = true) ||
                item.title.contains(selectedFilter, ignoreCase = true) ||
                item.description.contains(selectedFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.subtitle.contains(q, ignoreCase = true) ||
                item.description.contains(q, ignoreCase = true) ||
                item.authorName.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val (heading, subtitle, actionLabel, bannerRes) = when (category) {
        "communities" -> Quad("Communities", "Creator hubs, audio circles, and builder clubs.", "Join", R.drawable.img_nenowa_creator_hub)
        "opportunities" -> Quad("Jobs & Opportunities", "Jobs, gigs, brand collabs, and grants.", "Apply", R.drawable.img_nenowa_creator_hub)
        "agriculture" -> Quad("Agriculture", "Produce trade, equipment, farm supplies, and grower tips.", "Connect", R.drawable.img_nenowa_marketplace)
        "learning" -> Quad("Learning", "Hands-on workshops, guides, and masterclasses.", "Enroll", R.drawable.img_nenowa_creator_hub)
        "events" -> Quad("Events", "Meetups, live showcases, and community sessions.", "RSVP", R.drawable.img_nenowa_video)
        else -> Quad("Marketplace", "Studio gear, beats, presets, and creator services.", "Order", R.drawable.img_nenowa_marketplace)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Image(
                painter = painterResource(bannerRes),
                contentDescription = heading,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(heading, style = MaterialTheme.typography.headlineSmall, color = extras.text)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = extras.dim)
                }
                Spacer(Modifier.width(8.dp))
                NenowaGradientButton(
                    text = "Add",
                    onClick = { showCreate = true },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    modifier = Modifier.testTag("add_ecosystem_$category")
                )
            }
        }
        if (state.isUploadingMedia) {
            item {
                MediaUploadProgressCard(
                    progress = state.mediaUploadProgress,
                    stageLabel = state.mediaUploadStatus.ifBlank { "Uploading listing photo..." },
                    bytesLabel = state.mediaUploadBytesLabel,
                    compressionNote = state.mediaUploadCompressionNote,
                    onCancel = { vm.cancelMediaUpload() }
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search $heading...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = extras.dim) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = extras.dim)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ecosystem_search_$category")
                )
                if (filterOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filterOptions.forEach { chipLabel ->
                            FilterChip(
                                selected = selectedFilter == chipLabel,
                                onClick = { selectedFilter = chipLabel },
                                label = { Text(chipLabel) },
                                modifier = Modifier.testTag("ecosystem_filter_${category}_${chipLabel.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }
        }
        if (items.isEmpty()) {
            item {
                NenowaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (searchQuery.isNotBlank() || selectedFilter != "All") {
                            "No matching $heading listings found. Try clearing your filters."
                        } else {
                            "No $heading listings yet. Tap Add to publish the first one!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.dim
                    )
                }
            }
        }
        items(items, key = { it.id }) { item: EcosystemItem ->
            val joined = item.id in state.membershipIds
            val canDelete = item.authorId == state.profile?.uid || state.isAdmin
            val priceUnit = if (category == "agriculture") extractPriceUnit(item.subtitle) else ""
            NenowaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isDisplayableMediaUri(item.imageURL)) {
                        AsyncImage(
                            model = item.imageURL,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(176.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NenowaPillBadge(
                            label = category.replaceFirstChar { it.uppercase() },
                            color = NenowaPinkHighlight
                        )
                        if (category == "marketplace" || category == "agriculture") {
                            val badgeText = formatPriceWithUnit(item.priceUGX, priceUnit)
                            if (badgeText != "Negotiable") {
                                NenowaPillBadge(label = badgeText, color = NenowaEmerald)
                            }
                        }
                    }
                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = extras.text)
                    if (item.subtitle.isNotBlank()) {
                        Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                    }
                    if (item.description.isNotBlank()) {
                        Text(item.description, style = MaterialTheme.typography.bodySmall, color = extras.dim)
                    }
                    Text(
                        text = "By ${item.authorName} · ${item.membersCount} ${
                            when (category) {
                                "marketplace" -> "interested"
                                "opportunities" -> "applied"
                                else -> "joined"
                            }
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.dim
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (category == "marketplace") {
                            NenowaGradientButton(
                                text = "Place order",
                                onClick = {
                                    vm.clearMobiPayResult()
                                    checkoutItem = item
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ecosystem_order_${item.id}")
                            )
                        } else if (joined) {
                            OutlinedButton(
                                onClick = { vm.toggleMembership(item) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ecosystem_action_${item.id}")
                            ) {
                                Text(if (actionLabel == "Apply") "Applied" else "${actionLabel}ed")
                            }
                        } else {
                            NenowaGradientButton(
                                text = actionLabel,
                                onClick = { vm.toggleMembership(item) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ecosystem_action_${item.id}")
                            )
                        }
                        IconButton(
                            onClick = {
                                onShareToChat(InternalRefData(category, item.id, item.title, item.subtitle, "#$category"))
                            },
                            modifier = Modifier.testTag("ecosystem_share_${item.id}")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share listing", tint = extras.dim)
                        }
                        if (canDelete) {
                            IconButton(
                                onClick = { pendingDelete = item },
                                modifier = Modifier.testTag("ecosystem_delete_${item.id}")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete listing", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateEcosystemDialog(
            category = category,
            onDismiss = { showCreate = false },
            onSubmit = { title, sub, desc, price, imageUri ->
                vm.createEcosystemItem(
                    category = category,
                    title = title,
                    subtitle = sub,
                    description = desc,
                    priceUGX = price,
                    imageURL = imageUri,
                    context = context
                )
                showCreate = false
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = extras.card,
            title = { Text("Delete listing?") },
            text = { Text("Remove \"${target.title}\" permanently from $heading?") },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deleteEcosystemItem(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_ecosystem")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    checkoutItem?.let { item ->
        MobiPayCheckoutSheet(
            title = item.title,
            subtitle = "Marketplace checkout via MobiPay",
            fixedAmountUGX = item.priceUGX?.takeIf { it > 0L },
            mobiPayConfig = state.mobiPayConfig,
            isSubmitting = state.isProcessingPayment,
            result = state.mobiPayResult,
            onSubmit = { phone, amount ->
                vm.initiateMobiPayPayment(
                    itemId = item.id,
                    itemTitle = item.title,
                    amountUGX = amount,
                    phoneRaw = phone,
                    createOrderRecord = true
                )
            },
            onCheckStatus = { ref -> vm.checkMobiPayStatus(ref) },
            onRecordPendingOnly = { amount ->
                vm.recordPendingMobiPayOrder(
                    itemId = item.id,
                    itemTitle = item.title,
                    amountUGX = amount,
                    onRecorded = { checkoutItem = null }
                )
            },
            onDismiss = {
                vm.clearMobiPayResult()
                checkoutItem = null
            }
        )
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

private fun extractPriceUnit(subtitle: String): String {
    val match = Regex("""per\s+([a-zA-Z]+)""", RegexOption.IGNORE_CASE).find(subtitle)
    return match?.groupValues?.getOrNull(1)?.lowercase().orEmpty()
}

@Composable
private fun CreateEcosystemDialog(
    category: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, Long?, String) -> Unit
) {
    val extras = LocalNenowaColors.current
    var title by remember { mutableStateOf("") }
    var locationOrSubtitle by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf("") }

    val subOptions = remember(category) {
        when (category) {
            "marketplace" -> MARKETPLACE_SUBCATEGORIES.filter { it != "All" }
            "agriculture" -> AGRICULTURE_SUBCATEGORIES.filter { it != "All" }
            "opportunities" -> JOB_TYPES
            else -> emptyList()
        }
    }
    var selectedTag by remember(category) { mutableStateOf(subOptions.firstOrNull().orEmpty()) }
    var selectedUnit by remember(category) { mutableStateOf(AGRICULTURE_PRICE_UNITS.first()) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.card,
        title = { Text("New ${category.replaceFirstChar { it.uppercase() }} Listing") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ecosystem_title_input")
                )
                if (subOptions.isNotEmpty()) {
                    Text(
                        text = if (category == "opportunities") "Opportunity type" else "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = extras.dim
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subOptions.forEach { opt ->
                            FilterChip(
                                selected = selectedTag == opt,
                                onClick = { selectedTag = opt },
                                label = { Text(opt) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = locationOrSubtitle,
                    onValueChange = { locationOrSubtitle = it },
                    label = { Text("Location / subtitle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                if (category == "marketplace" || category == "agriculture") {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { c -> c.isDigit() } },
                        label = { Text("Price (UGX)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (category == "agriculture") {
                    Text("Price unit", style = MaterialTheme.typography.labelMedium, color = extras.dim)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AGRICULTURE_PRICE_UNITS.forEach { unit ->
                            FilterChip(
                                selected = selectedUnit == unit,
                                onClick = { selectedUnit = unit },
                                label = { Text("per $unit") }
                            )
                        }
                    }
                }
                if (selectedImageUri.isNotBlank()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = selectedImageUri,
                            contentDescription = "Selected listing photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        IconButton(
                            onClick = { selectedImageUri = "" },
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = extras.text)
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ecosystem_pick_image")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedImageUri.isBlank()) "Add photo" else "Change photo")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parts = buildList {
                        if (selectedTag.isNotBlank()) add(selectedTag)
                        if (category == "agriculture" && priceText.isNotBlank()) add("per $selectedUnit")
                        val extra = locationOrSubtitle.trim()
                        if (extra.isNotEmpty()) add(extra)
                    }
                    val composedSubtitle = parts.joinToString(" · ")
                    onSubmit(title, composedSubtitle, description, priceText.toLongOrNull(), selectedImageUri)
                },
                enabled = title.trim().length >= 2,
                modifier = Modifier.testTag("ecosystem_publish_button")
            ) {
                Text("Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
