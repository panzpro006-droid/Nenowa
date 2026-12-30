package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ai.PANZ_ASPECT_RATIOS
import com.example.ai.PANZ_IMAGE_STYLES
import com.example.ai.PanzChatViewModel
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaRose
import java.io.File

@Composable
fun PanzImageStudioScreen(
    vm: PanzChatViewModel,
    onBack: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val state by vm.uiState.collectAsState()

    var promptText by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(PANZ_IMAGE_STYLES.first()) }
    var selectedRatio by remember { mutableStateOf("1:1") }

    LaunchedEffect(state.draftPromptForImageStudio) {
        val draft = vm.consumeDraftPromptForImageStudio()
        if (draft.isNotBlank()) {
            promptText = draft
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        if (!state.snackbarMessage.isNullOrBlank()) {
            android.widget.Toast.makeText(context, state.snackbarMessage, android.widget.Toast.LENGTH_SHORT).show()
            vm.clearSnackbar()
        }
    }

    val refPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) vm.attachReferenceImage(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
            .testTag("panz_image_studio_screen")
    ) {
        Surface(color = extras.card) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("panz_image_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.text)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PANZ Image Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = extras.text
                        )
                        Text(
                            text = "${state.adminConfig.imageModel} · ${state.todayUsage.imageGenerations}/${state.adminConfig.dailyImageLimit} today",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim
                        )
                    }
                }
                HorizontalDivider(color = extras.line)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.adminConfig.enabled || !state.adminConfig.imageGenEnabled) {
                item {
                    Surface(
                        color = NenowaRose.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "PANZ Image Studio is currently paused by the administrator.",
                            color = NenowaRose,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Prompt & Controls Card
            item {
                Surface(
                    color = extras.card,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            label = { Text("Describe your image") },
                            placeholder = { Text("e.g., Cinematic sunset over Kampala skyline, ultra detailed") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("panz_image_prompt_input")
                        )

                        // Optional Reference Image
                        val ref = state.referenceImagePayload
                        if (ref != null) {
                            Surface(
                                color = extras.cardHover,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val bmp = remember(ref.bytes) {
                                        ref.bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Reference image",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    }
                                    Text(
                                        text = "Reference: ${ref.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { vm.clearReferenceImage() }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove reference", tint = extras.dim)
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    refPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add reference photo (optional edit)")
                            }
                        }

                        Text("Style", style = MaterialTheme.typography.labelLarge, color = extras.text, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PANZ_IMAGE_STYLES) { style ->
                                FilterChip(
                                    selected = selectedStyle == style,
                                    onClick = { selectedStyle = style },
                                    label = { Text(style) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = extras.text, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PANZ_ASPECT_RATIOS) { ratio ->
                                FilterChip(
                                    selected = selectedRatio == ratio,
                                    onClick = { selectedRatio = ratio },
                                    label = { Text(ratio) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { vm.generateOrEditImage(promptText, selectedStyle, selectedRatio) },
                                enabled = !state.isGeneratingImage && promptText.isNotBlank() && state.adminConfig.imageGenEnabled,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("panz_generate_image_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (ref != null) "Edit Image" else "Generate")
                            }
                            if (state.latestGeneratedImage != null && !state.isGeneratingImage) {
                                OutlinedButton(
                                    onClick = {
                                        val basePrompt = promptText.ifBlank { state.latestGeneratedImage?.prompt.orEmpty() }
                                        vm.generateOrEditImage(basePrompt, selectedStyle, selectedRatio, isVariation = true)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Variation", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Vary")
                                }
                            }
                        }
                    }
                }
            }

            // Loading State (30-60s realistic duration)
            if (state.isGeneratingImage) {
                item {
                    Surface(
                        color = extras.card,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = extras.accent)
                            Text(
                                text = "Synthesizing artwork with Gemini…",
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.text,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Image generation typically takes 30–60 seconds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.dim
                            )
                        }
                    }
                }
            }

            // Transparent Real Error Display (NO fake placeholder image!)
            state.imageError?.let { err ->
                item {
                    Surface(
                        color = NenowaRose.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panz_image_error_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Generation failed", color = NenowaRose, fontWeight = FontWeight.Bold)
                            Text(err, color = NenowaRose, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = { vm.generateOrEditImage(promptText, selectedStyle, selectedRatio) },
                                enabled = promptText.isNotBlank() && !state.isGeneratingImage
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            // Selected / Latest Image Preview
            state.latestGeneratedImage?.let { img ->
                item {
                    Surface(
                        color = extras.card,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val file = File(img.localPath)
                            if (file.exists()) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = img.prompt,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.08f))
                                )
                            }
                            Text(
                                text = img.prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.text
                            )
                            Text(
                                text = "${img.style} · ${img.aspectRatio} · ${img.modelUsed}",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.dim
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { vm.saveImageToGallery(img) },
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = "Save to gallery", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { vm.repository.shareImage(context, img.localPath, img.prompt) },
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share image", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share", maxLines = 1)
                                }
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(img.prompt))
                                    vm.showMessage("Prompt copied")
                                }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy prompt", tint = extras.text)
                                }
                                IconButton(onClick = { vm.deleteGeneratedImage(img) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete image", tint = NenowaRose)
                                }
                            }
                        }
                    }
                }
            }

            // History Grid
            if (state.generatedImages.isNotEmpty()) {
                item {
                    Text(
                        text = "Your Studio History (${state.generatedImages.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = extras.text,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(state.generatedImages.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { item ->
                            val f = File(item.localPath)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = extras.card,
                                border = BorderStroke(
                                    1.dp,
                                    if (state.latestGeneratedImage?.id == item.id) extras.accent else extras.line
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        vm.selectGeneratedImage(item)
                                        promptText = item.prompt
                                        selectedStyle = item.style
                                        selectedRatio = item.aspectRatio
                                    }
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .background(extras.cardHover),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (f.exists()) {
                                            AsyncImage(
                                                model = f,
                                                contentDescription = item.prompt,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text("Saved off-device", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                                        }
                                    }
                                    Text(
                                        text = item.prompt,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.text,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
