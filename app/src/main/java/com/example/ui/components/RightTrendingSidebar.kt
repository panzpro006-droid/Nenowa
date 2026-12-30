package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlayingTrack
import com.example.data.UserProfile
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaHotGradient
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaVerifiedBlue
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.viewmodel.NenowaMainState

private data class TrendingSoundEntry(
    val title: String,
    val url: String,
    val uses: Int,
    val sampleAuthor: String
)

@Composable
fun LivePulsingDot(
    color: Color = Color(0xFFFF3B5C),
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_pulse_alpha"
    )
    Box(
        modifier = modifier
            .size(8.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun RightTrendingSidebar(
    state: NenowaMainState,
    onClose: () -> Unit,
    onNavigate: (String) -> Unit,
    onHashtagClick: (String) -> Unit,
    onFollowUser: (UserProfile) -> Unit,
    onPlayTrack: (PlayingTrack?) -> Unit,
    onOpenSoundBrowser: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    val meUid = state.profile?.uid

    val trendingTags = remember(state.posts) {
        state.posts
            .flatMap { it.hashtags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
    }

    val trendingSounds = remember(state.posts) {
        state.posts
            .filter { it.soundTitle.isNotBlank() || it.soundUrl.startsWith("https://") }
            .groupBy { (it.soundTitle.ifBlank { "Original sound" }) to it.soundUrl }
            .map { (key, list) ->
                TrendingSoundEntry(
                    title = key.first,
                    url = key.second,
                    uses = list.size,
                    sampleAuthor = list.firstOrNull()?.authorName.orEmpty()
                )
            }
            .sortedByDescending { it.uses }
            .take(4)
    }

    val hotPosts = remember(state.posts) {
        state.posts
            .sortedByDescending { it.likesCount + it.commentsCount * 2L }
            .take(3)
    }

    val topCreators = remember(state.users, meUid) {
        state.users
            .filter { it.uid != meUid }
            .sortedByDescending { it.followersCount }
            .take(4)
    }

    Surface(
        color = extras.card,
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, extras.line),
        modifier = modifier
            .fillMaxHeight()
            .testTag("right_trending_sidebar")
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            // Sticky Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF1A1230),
                                extras.card
                            )
                        )
                    )
                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LivePulsingDot()
                    Column {
                        Text(
                            text = "Trending & Live",
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.text,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Real-time community pulse",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_right_sidebar_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close trending sidebar",
                        tint = extras.dim
                    )
                }
            }

            HorizontalDivider(color = extras.line)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // LIVE NOW card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1B1020),
                        border = BorderStroke(1.dp, Color(0xFFFF3B5C).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFFF3B5C).copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, Color(0xFFFF3B5C).copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        LivePulsingDot()
                                        Text(
                                            text = "LIVE NOW",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFF6B84),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = if (state.activeLiveCount > 0) "${state.activeLiveCount} live now" else "${state.stories.size} stories active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.dim
                                )
                            }

                            val topLive = state.liveStreams.firstOrNull { it.status == "live" }
                            Text(
                                text = topLive?.title ?: "Creator Stage & Live Rooms",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (topLive != null) {
                                    "${topLive.hostName} is live right now · ${topLive.viewerCount} watching"
                                } else {
                                    "${state.users.size} creators active across posts, music drops, and live rooms."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD5CAE8)
                            )

                            if (state.announcement.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NenowaAmber.copy(alpha = 0.14f))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = NenowaAmber, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = state.announcement,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.text,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    onClose()
                                    onNavigate("live")
                                },
                                shape = CircleShape,
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(NenowaHotGradient)
                                    .testTag("sidebar_go_live_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Sensors, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Open Live Stage",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Pulse KPIs
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PulseStatChip("Posts", "${state.posts.size}", NenowaPinkHighlight, Modifier.weight(1f))
                        PulseStatChip("Creators", "${state.users.size}", NenowaSky, Modifier.weight(1f))
                        PulseStatChip("Listings", "${state.ecosystemItems.size}", NenowaEmerald, Modifier.weight(1f))
                    }
                }

                // TRENDING HASHTAGS
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = null,
                            tint = NenowaPinkHighlight,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Trending Hashtags",
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.text,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (trendingTags.isEmpty()) {
                    item {
                        Text(
                            text = "Post with #hashtags to populate live trends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    }
                } else {
                    itemsIndexed(trendingTags, key = { _, e -> "tag_${e.key}" }) { idx, entry ->
                        Surface(
                            onClick = {
                                onClose()
                                onHashtagClick(entry.key)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = extras.bg.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, extras.line),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("sidebar_trend_${entry.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (idx < 3) NenowaPinkHighlight else extras.dim,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Column {
                                        Text(
                                            text = "#${entry.key}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = extras.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${entry.value} ${if (entry.value == 1) "post" else "posts"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = extras.dim
                                        )
                                    }
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = NenowaEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // TRENDING SOUNDS
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = NenowaSky, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Trending Sounds",
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.text,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = onOpenSoundBrowser,
                            modifier = Modifier.testTag("sidebar_browse_sounds_button")
                        ) {
                            Text("Browse", color = NenowaPinkHighlight)
                        }
                    }
                }

                if (trendingSounds.isEmpty()) {
                    item {
                        Surface(
                            onClick = onOpenSoundBrowser,
                            shape = RoundedCornerShape(12.dp),
                            color = extras.bg.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, NenowaSky.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Radio, contentDescription = null, tint = NenowaSky, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Explore online sounds", style = MaterialTheme.typography.labelLarge, color = extras.text)
                                    Text("Preview & attach tracks to posts", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(trendingSounds, key = { idx, s -> "snd_${idx}_${s.title}" }) { _, sound ->
                        val isPlaying = state.playingTrack?.url == sound.url && sound.url.isNotBlank()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isPlaying) NenowaPinkHighlight.copy(alpha = 0.14f) else extras.bg.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (isPlaying) NenowaPinkHighlight.copy(alpha = 0.6f) else extras.line),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = sound.url.startsWith("https://")) {
                                    if (isPlaying) {
                                        onPlayTrack(null)
                                    } else {
                                        onPlayTrack(PlayingTrack(sound.url, sound.title, sound.sampleAuthor))
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SpinningVinylDisc(isSpinning = isPlaying)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sound.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = extras.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${sound.uses} ${if (sound.uses == 1) "post" else "posts"} using sound",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.dim
                                    )
                                }
                                if (sound.url.startsWith("https://")) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlaying) "Stop sound" else "Play sound",
                                        tint = NenowaPinkHighlight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // HOT POSTS
                if (hotPosts.isNotEmpty()) {
                    item {
                        Text(
                            text = "Hot Right Now",
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.text,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    itemsIndexed(hotPosts, key = { _, p -> "hot_${p.id}" }) { _, post ->
                        Surface(
                            onClick = {
                                onClose()
                                onNavigate("explore")
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = extras.bg.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, extras.line),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NenowaAvatar(name = post.authorName, photoUrl = post.authorPhoto, size = 22.dp)
                                    Text(
                                        text = post.authorName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extras.dim,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = NenowaRose, modifier = Modifier.size(12.dp))
                                    Text("${post.likesCount}", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                                }
                                Text(
                                    text = post.mediaTitle.ifBlank { post.text.ifBlank { "Shared media" } },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // TOP CREATORS
                if (topCreators.isNotEmpty()) {
                    item {
                        Text(
                            text = "Rising Creators",
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.text,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    itemsIndexed(topCreators, key = { _, u -> "cr_${u.uid}" }) { _, user ->
                        val isFollowing = user.uid in state.followingIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(extras.bg.copy(alpha = 0.6f))
                                .border(1.dp, extras.line, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NenowaAvatar(name = user.displayName, photoUrl = user.photoURL, size = 32.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = user.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = extras.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (user.verified) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = NenowaVerifiedBlue, modifier = Modifier.size(12.dp))
                                    }
                                }
                                Text(
                                    text = "${user.followersCount} followers",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.dim
                                )
                            }
                            Surface(
                                onClick = { onFollowUser(user) },
                                shape = CircleShape,
                                color = if (isFollowing) extras.cardHover else NenowaPinkHighlight.copy(alpha = 0.2f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isFollowing) extras.line else NenowaPinkHighlight.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = if (isFollowing) "Following" else "Follow",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isFollowing) extras.dim else NenowaPinkHighlight,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun PulseStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = extras.bg.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, extras.line),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = extras.dim,
                maxLines = 1
            )
        }
    }
}
