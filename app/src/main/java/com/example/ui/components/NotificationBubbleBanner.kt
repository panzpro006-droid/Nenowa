package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.notifications.InAppAlert
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaViolet

/**
 * Floating heads-up notification bubble displayed at the top of the screen
 * whenever a real-time alert, message, or live broadcast arrives.
 */
@Composable
fun NotificationBubbleBanner(
    alert: InAppAlert?,
    onOpen: (InAppAlert) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    AnimatedVisibility(
        visible = alert != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
        ) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val current = alert ?: return@AnimatedVisibility
        val accentColor = when (current.badge.uppercase()) {
            "LIVE" -> NenowaRose
            "MESSAGE" -> NenowaEmerald
            else -> NenowaPinkHighlight
        }
        val icon = when (current.badge.uppercase()) {
            "LIVE" -> Icons.Filled.Sensors
            "MESSAGE" -> Icons.Filled.ChatBubble
            else -> Icons.Filled.NotificationsActive
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = extras.card.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(22.dp), ambientColor = accentColor, spotColor = accentColor)
                .clickable { onOpen(current) }
                .testTag("in_app_notification_bubble")
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                accentColor.copy(alpha = 0.16f),
                                NenowaViolet.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(42.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF141028),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                        modifier = Modifier.size(38.dp).align(Alignment.Center)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_nenowa_logo),
                            contentDescription = "NENOWA",
                            modifier = Modifier.padding(4.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = current.badge,
                            tint = Color.Black,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = current.badge.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• now",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim
                        )
                    }
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = extras.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (current.body.isNotBlank()) {
                        Text(
                            text = current.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_notification_bubble")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss notification",
                        tint = extras.dim,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
