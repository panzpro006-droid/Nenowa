package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.OnlineSound
import com.example.data.PlayingTrack
import com.example.data.SOUND_CATEGORIES
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaHotGradient
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky

@Composable
fun SpinningVinylDisc(
    isSpinning: Boolean,
    modifier: Modifier = Modifier
) {
    val rotation = if (isSpinning) {
        val transition = rememberInfiniteTransition(label = "vinyl_spin")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vinyl_angle"
        )
        angle
    } else {
        0f
    }

    Box(
        modifier = modifier
            .size(28.dp)
            .rotate(rotation)
            .clip(CircleShape)
            .background(
                Brush.sweepGradient(
                    listOf(Color(0xFF1A162B), Color(0xFF392B5F), Color(0xFF110E1E), Color(0xFF392B5F))
                )
            )
            .border(1.5.dp, if (isSpinning) NenowaPinkHighlight else Color(0xFF6B658E), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Album,
            contentDescription = null,
            tint = if (isSpinning) NenowaPinkHighlight else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun TikTokSoundBar(
    soundTitle: String,
    soundUrl: String,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    val canPlay = soundUrl.startsWith("https://")
    Surface(
        shape = CircleShape,
        color = if (isPlaying) NenowaPinkHighlight.copy(alpha = 0.16f) else extras.cardHover,
        border = BorderStroke(
            1.dp,
            if (isPlaying) NenowaPinkHighlight.copy(alpha = 0.65f) else extras.line
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(enabled = canPlay) { onTogglePlay() }
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = if (onRemove != null) 4.dp else 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpinningVinylDisc(isSpinning = isPlaying)
            Icon(
                imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.MusicNote,
                contentDescription = if (isPlaying) "Playing sound" else "Sound track",
                tint = NenowaPinkHighlight,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = soundTitle.ifBlank { "Original sound" },
                style = MaterialTheme.typography.labelMedium,
                color = extras.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (canPlay) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Stop preview" else "Play preview",
                    tint = if (isPlaying) NenowaPinkHighlight else extras.dim,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_attached_sound_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove sound",
                        tint = extras.dim,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundPickerSheet(
    sounds: List<OnlineSound>,
    isLoading: Boolean,
    error: String?,
    selectedCategory: String,
    searchQuery: String,
    playingTrack: PlayingTrack?,
    selectedSoundId: String?,
    onEnsureLoaded: () -> Unit,
    onCategorySelected: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPreviewTrack: (PlayingTrack?) -> Unit,
    onUseSound: (OnlineSound) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        onEnsureLoaded()
    }

    ModalBottomSheet(
        onDismissRequest = {
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = extras.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(NenowaHotGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            "Add Sound",
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.text,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Search online previews · TikTok-style audio",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_sound_picker_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close sound picker", tint = extras.dim)
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { onSearchQueryChange(it) },
                placeholder = { Text("Search songs, artists, moods...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search sounds") },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchQueryChange(searchQuery) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sound_search_input")
            )

            // Genre / mood chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SOUND_CATEGORIES, key = { it.first }) { (label, _) ->
                    FilterChip(
                        selected = selectedCategory == label && searchQuery.isBlank(),
                        onClick = { onCategorySelected(label) },
                        label = { Text(label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sound_category_$label")
                    )
                }
            }

            // Results
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = NenowaPinkHighlight)
                            Text("Fetching online sounds...", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                        }
                    }
                }

                error != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(error, style = MaterialTheme.typography.bodyMedium, color = NenowaRose)
                            Button(
                                onClick = {
                                    if (searchQuery.isNotBlank()) onSearchQueryChange(searchQuery)
                                    else onCategorySelected(selectedCategory)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }

                sounds.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No matching sounds found. Try another search.", color = extras.dim)
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("sound_results_list"),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sounds, key = { it.id }) { sound ->
                            val isPlaying = playingTrack?.url == sound.previewUrl
                            val isSelected = selectedSoundId == sound.id
                            SoundTrackRow(
                                sound = sound,
                                isPlaying = isPlaying,
                                isSelected = isSelected,
                                onTogglePlay = {
                                    if (isPlaying) {
                                        onPreviewTrack(null)
                                    } else {
                                        onPreviewTrack(
                                            PlayingTrack(
                                                url = sound.previewUrl,
                                                title = sound.title,
                                                artist = sound.artist,
                                                artworkUrl = sound.artworkUrl
                                            )
                                        )
                                    }
                                },
                                onUse = {
                                    onUseSound(sound)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundTrackRow(
    sound: OnlineSound,
    isPlaying: Boolean,
    isSelected: Boolean,
    onTogglePlay: () -> Unit,
    onUse: () -> Unit
) {
    val extras = LocalNenowaColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isPlaying || isSelected) extras.cardHover else extras.bg.copy(alpha = 0.65f),
        border = BorderStroke(
            1.dp,
            when {
                isSelected -> NenowaSky.copy(alpha = 0.7f)
                isPlaying -> NenowaPinkHighlight.copy(alpha = 0.7f)
                else -> extras.line
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTogglePlay() }
            .testTag("sound_row_${sound.id}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cover art with play overlay
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(extras.cardHover),
                contentAlignment = Alignment.Center
            ) {
                if (sound.artworkUrl.startsWith("https://")) {
                    AsyncImage(
                        model = sound.artworkUrl,
                        contentDescription = sound.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = NenowaPinkHighlight)
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = if (isPlaying) 0.45f else 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Stop preview" else "Play preview",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = sound.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = extras.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        sound.artist.takeIf { it.isNotBlank() },
                        "0:30 preview"
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sound.genre.isNotBlank()) {
                    Text(
                        text = sound.genre,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPlaying) NenowaPinkHighlight else NenowaSky,
                        maxLines = 1
                    )
                }
            }

            Surface(
                onClick = onUse,
                shape = CircleShape,
                color = if (isSelected) NenowaSky.copy(alpha = 0.2f) else NenowaPinkHighlight,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("use_sound_${sound.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isSelected) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = NenowaSky, modifier = Modifier.size(14.dp))
                        Text("Added", style = MaterialTheme.typography.labelMedium, color = NenowaSky)
                    } else {
                        Text("Use", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
