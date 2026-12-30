package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppNotification
import com.example.data.Conversation

const val EXTRA_NOTIFICATION_ROUTE = "extra_notification_route"
const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

const val CHANNEL_ACTIVITY_ID = "nenowa_activity"
const val CHANNEL_MESSAGES_ID = "nenowa_messages"
const val CHANNEL_LIVE_ID = "nenowa_live"

data class InAppAlert(
    val id: String,
    val title: String,
    val body: String,
    val route: String,
    val badge: String = "ALERT",
    val actorName: String = "",
    val notificationDocId: String? = null
)

/**
 * Pure, testable tracker that suppresses baseline Firestore snapshot items
 * on initial connect and emits only genuinely new notifications or messages.
 */
class NotificationEventTracker {
    private var notificationsSeeded = false
    private val seenNotificationIds = mutableSetOf<String>()

    private var conversationsSeeded = false
    private val lastMessageTimestamps = mutableMapOf<String, Long>()
    private val lastMessageKeys = mutableMapOf<String, String>()

    private var liveSeeded = false
    private val seenLiveIds = mutableSetOf<String>()

    fun processNotifications(items: List<AppNotification>): List<AppNotification> {
        if (!notificationsSeeded) {
            seenNotificationIds.addAll(items.map { it.id })
            notificationsSeeded = true
            return emptyList()
        }
        val fresh = items.filter { it.id.isNotBlank() && it.id !in seenNotificationIds && !it.read }
        seenNotificationIds.addAll(items.map { it.id })
        return fresh
    }

    fun processConversations(
        conversations: List<Conversation>,
        myUid: String,
        activeRoute: String
    ): List<Conversation> {
        if (!conversationsSeeded) {
            conversations.forEach { conv ->
                lastMessageTimestamps[conv.id] = conv.lastMessageAt?.toDate()?.time ?: 0L
                lastMessageKeys[conv.id] = messageKey(conv)
            }
            conversationsSeeded = true
            return emptyList()
        }
        val fresh = mutableListOf<Conversation>()
        conversations.forEach { conv ->
            val ts = conv.lastMessageAt?.toDate()?.time ?: 0L
            val key = messageKey(conv)
            val prevTs = lastMessageTimestamps[conv.id] ?: 0L
            val prevKey = lastMessageKeys[conv.id].orEmpty()
            val isNewer = (ts > prevTs) || (key.isNotBlank() && key != prevKey)
            val isFromOther = conv.lastMessageSenderId.isNotBlank() && conv.lastMessageSenderId != myUid
            val isMutedOrArchived = myUid in conv.mutedBy || myUid in conv.archivedBy
            val isViewingThisChat = activeRoute.equals("messages/${conv.id}", ignoreCase = true)

            if (isNewer && isFromOther && !isMutedOrArchived && !isViewingThisChat && conv.lastMessageText.isNotBlank()) {
                fresh.add(conv)
            }
            lastMessageTimestamps[conv.id] = maxOf(prevTs, ts)
            if (key.isNotBlank()) lastMessageKeys[conv.id] = key
        }
        return fresh
    }

    fun processLiveStreams(liveIds: List<Pair<String, String>>, myUid: String): List<String> {
        if (!liveSeeded) {
            seenLiveIds.addAll(liveIds.map { it.first })
            liveSeeded = true
            return emptyList()
        }
        val fresh = liveIds
            .filter { (id, hostId) -> id.isNotBlank() && id !in seenLiveIds && hostId != myUid }
            .map { it.first }
        seenLiveIds.addAll(liveIds.map { it.first })
        return fresh
    }

    private fun messageKey(conv: Conversation): String {
        val ts = conv.lastMessageAt?.toDate()?.time ?: 0L
        return "${conv.lastMessageSenderId}|$ts|${conv.lastMessageText}"
    }
}

fun resolveNotificationRoute(ntf: AppNotification): String {
    val cleanHref = ntf.href.removePrefix("#").trim()
    return when {
        cleanHref.startsWith("user/") -> cleanHref
        cleanHref.startsWith("messages/") -> cleanHref
        cleanHref.startsWith("live/") -> cleanHref
        ntf.type == "follow" && ntf.actorId.isNotBlank() -> "user/${ntf.actorId}"
        cleanHref.isNotBlank() -> cleanHref
        else -> "notifications"
    }
}

object NenowaNotifier {

    @Volatile
    private var cachedLogoBitmap: Bitmap? = null

    private fun getLogoLargeIcon(context: Context): Bitmap? {
        cachedLogoBitmap?.let { if (!it.isRecycled) return it }
        return runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_nenowa_logo, opts)?.also {
                cachedLogoBitmap = it
            }
        }.getOrNull()
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val activityChannel = NotificationChannel(
            CHANNEL_ACTIVITY_ID,
            context.getString(R.string.notif_channel_activity_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_activity_desc)
            enableVibration(true)
            setShowBadge(true)
        }

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES_ID,
            context.getString(R.string.notif_channel_messages_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_messages_desc)
            enableVibration(true)
            setShowBadge(true)
        }

        val liveChannel = NotificationChannel(
            CHANNEL_LIVE_ID,
            context.getString(R.string.notif_channel_live_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_live_desc)
            enableVibration(true)
            setShowBadge(true)
        }

        manager.createNotificationChannels(listOf(activityChannel, messagesChannel, liveChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showSystemAlert(
        context: Context,
        alert: InAppAlert,
        channelId: String = CHANNEL_ACTIVITY_ID,
        unreadBadgeCount: Int = 1
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ROUTE, alert.route)
            if (!alert.notificationDocId.isNullOrBlank()) {
                putExtra(EXTRA_NOTIFICATION_ID, alert.notificationDocId)
            }
        }
        val requestCode = alert.id.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val category = when (channelId) {
            CHANNEL_MESSAGES_ID -> NotificationCompat.CATEGORY_MESSAGE
            CHANNEL_LIVE_ID -> NotificationCompat.CATEGORY_EVENT
            else -> NotificationCompat.CATEGORY_SOCIAL
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_nenowa)
            .setContentTitle(alert.title.ifBlank { "NENOWA" })
            .setContentText(alert.body.ifBlank { "Tap to open" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body.ifBlank { alert.title }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setCategory(category)
            .setAutoCancel(true)
            .setNumber(unreadBadgeCount.coerceAtLeast(1))
            .setContentIntent(pendingIntent)

        getLogoLargeIcon(context)?.let { builder.setLargeIcon(it) }

        val notification = builder.build()

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        }
    }
}
