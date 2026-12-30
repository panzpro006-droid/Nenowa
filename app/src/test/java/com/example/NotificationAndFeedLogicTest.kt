package com.example

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppNotification
import com.example.data.Conversation
import com.example.notifications.CHANNEL_ACTIVITY_ID
import com.example.notifications.CHANNEL_LIVE_ID
import com.example.notifications.CHANNEL_MESSAGES_ID
import com.example.notifications.NenowaNotifier
import com.example.notifications.NotificationEventTracker
import com.example.notifications.resolveNotificationRoute
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationAndFeedLogicTest {

    @Test
    fun `notification tracker ignores initial snapshot and emits only new unread alerts`() {
        val tracker = NotificationEventTracker()
        val initial = listOf(
            AppNotification(id = "n1", title = "Old like", read = false),
            AppNotification(id = "n2", title = "Old read", read = true)
        )
        assertTrue(tracker.processNotifications(initial).isEmpty())

        val next = initial + listOf(
            AppNotification(id = "n3", title = "New comment", read = false),
            AppNotification(id = "n4", title = "Already read", read = true)
        )
        val emitted = tracker.processNotifications(next)
        assertEquals(listOf("n3"), emitted.map { it.id })

        // Repeating the same snapshot does not re-notify
        assertTrue(tracker.processNotifications(next).isEmpty())
    }

    @Test
    fun `conversation alert tracker filters self muted archived and active chat`() {
        val tracker = NotificationEventTracker()
        val t1 = Timestamp(Date(1_000L))
        val t2 = Timestamp(Date(5_000L))

        val base = listOf(
            Conversation(id = "c1", lastMessageSenderId = "u2", lastMessageText = "hi", lastMessageAt = t1),
            Conversation(id = "c2", lastMessageSenderId = "u2", lastMessageText = "hi", lastMessageAt = t1, mutedBy = listOf("me")),
            Conversation(id = "c3", lastMessageSenderId = "u2", lastMessageText = "hi", lastMessageAt = t1, archivedBy = listOf("me")),
            Conversation(id = "c4", lastMessageSenderId = "u2", lastMessageText = "hi", lastMessageAt = t1)
        )
        assertTrue(tracker.processConversations(base, myUid = "me", activeRoute = "home").isEmpty())

        val updated = listOf(
            Conversation(id = "c1", lastMessageSenderId = "u2", lastMessageText = "new msg", lastMessageAt = t2),
            Conversation(id = "c2", lastMessageSenderId = "u2", lastMessageText = "muted msg", lastMessageAt = t2, mutedBy = listOf("me")),
            Conversation(id = "c3", lastMessageSenderId = "u2", lastMessageText = "archived msg", lastMessageAt = t2, archivedBy = listOf("me")),
            Conversation(id = "c4", lastMessageSenderId = "u2", lastMessageText = "open chat msg", lastMessageAt = t2),
            Conversation(id = "c5", lastMessageSenderId = "me", lastMessageText = "my msg", lastMessageAt = t2)
        )
        val emitted = tracker.processConversations(updated, myUid = "me", activeRoute = "messages/c4")
        assertEquals(listOf("c1"), emitted.map { it.id })
    }

    @Test
    fun `live stream tracker ignores baseline and own broadcasts`() {
        val tracker = NotificationEventTracker()
        assertTrue(tracker.processLiveStreams(listOf("s1" to "host1"), myUid = "me").isEmpty())
        val fresh = tracker.processLiveStreams(
            listOf("s1" to "host1", "s2" to "me", "s3" to "host2"),
            myUid = "me"
        )
        assertEquals(listOf("s3"), fresh)
    }

    @Test
    fun `resolveNotificationRoute maps href and follow fallbacks cleanly`() {
        assertEquals("user/abc", resolveNotificationRoute(AppNotification(type = "follow", actorId = "abc", href = "")))
        assertEquals("messages/dm_1", resolveNotificationRoute(AppNotification(href = "#messages/dm_1")))
        assertEquals("live/stream_9", resolveNotificationRoute(AppNotification(href = "#live/stream_9")))
        assertEquals("notifications", resolveNotificationRoute(AppNotification(href = "")))
    }

    @Test
    fun `ensureChannels registers all three high importance notification channels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NenowaNotifier.ensureChannels(context)
        val mgr = context.getSystemService(NotificationManager::class.java)
        listOf(CHANNEL_ACTIVITY_ID, CHANNEL_MESSAGES_ID, CHANNEL_LIVE_ID).forEach { id ->
            val ch = mgr.getNotificationChannel(id)
            assertTrue("Expected channel $id", ch != null)
            assertEquals(NotificationManager.IMPORTANCE_HIGH, ch.importance)
        }
    }
}
