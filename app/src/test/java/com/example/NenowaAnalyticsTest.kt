package com.example

import com.example.data.Conversation
import com.example.data.ConversationMemberState
import com.example.data.Post
import com.example.data.ReportRecord
import com.example.data.UserProfile
import com.example.data.computeConversationUnread
import com.example.data.computeDailyActivity
import com.example.data.computePostBreakdown
import com.example.data.computeReportBreakdown
import com.example.data.computeRoleBreakdown
import com.example.data.computeTotalUnread
import com.example.data.extractFirstUrl
import com.example.data.formatChatDateHeader
import com.example.data.isRecentlyOnline
import com.example.data.urlDomainLabel
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class NenowaAnalyticsTest {

    @Test
    fun `extractFirstUrl trims trailing punctuation and rejects unsafe schemes`() {
        assertEquals(
            "https://nenowa.app/drop/123",
            extractFirstUrl("Check this out: https://nenowa.app/drop/123!")
        )
        assertNull(extractFirstUrl("Try javascript:alert(1) or plain text"))
        assertEquals("nenowa.app", urlDomainLabel("https://www.nenowa.app/music"))
    }

    @Test
    fun `computePostBreakdown groups and sorts formats descending`() {
        val posts = listOf(
            Post(id = "1", type = "music"),
            Post(id = "2", type = "photo"),
            Post(id = "3", type = "music"),
            Post(id = "4", type = "text"),
            Post(id = "5", type = "music")
        )
        val slices = computePostBreakdown(posts)
        assertEquals("music", slices.first().key)
        assertEquals(3, slices.first().count)
        assertEquals(5, slices.sumOf { it.count })
    }

    @Test
    fun `computeDailyActivity buckets posts and engagement across 7 days`() {
        val now = System.currentTimeMillis()
        val twoDaysAgo = now - 2L * 24L * 60L * 60L * 1000L
        val posts = listOf(
            Post(id = "1", likesCount = 4, commentsCount = 2, createdAt = Timestamp(Date(now))),
            Post(id = "2", likesCount = 5, sharesCount = 1, createdAt = Timestamp(Date(twoDaysAgo)))
        )
        val metrics = computeDailyActivity(posts, days = 7, nowMs = now)
        assertEquals(7, metrics.size)
        assertEquals(2, metrics.sumOf { it.postsCount })
        assertEquals(12L, metrics.sumOf { it.engagementCount })
    }

    @Test
    fun `computeRoleAndReportBreakdown return expected counts`() {
        val users = listOf(
            UserProfile(uid = "1", role = "creator"),
            UserProfile(uid = "2", role = "creator"),
            UserProfile(uid = "3", role = "super_admin")
        )
        val roles = computeRoleBreakdown(users)
        assertEquals("creator", roles.first().key)
        assertEquals(2, roles.first().count)

        val reports = listOf(
            ReportRecord(id = "r1", status = "pending"),
            ReportRecord(id = "r2", status = "resolved"),
            ReportRecord(id = "r3", status = "pending")
        )
        val reportSlices = computeReportBreakdown(reports)
        assertEquals("pending", reportSlices.first().key)
        assertEquals(2, reportSlices.first().count)
    }

    @Test
    fun `computeTotalUnread respects archived chats and stored counts`() {
        val now = Timestamp(Date())
        val conv1 = Conversation(id = "c1", memberIds = listOf("me", "a"), lastMessageSenderId = "a", lastMessageAt = now)
        val conv2 = Conversation(id = "c2", memberIds = listOf("me", "b"), archivedBy = listOf("me"), lastMessageSenderId = "b", lastMessageAt = now)
        val conv3 = Conversation(id = "c3", memberIds = listOf("me", "c"), lastMessageSenderId = "me", lastMessageAt = now)
        val states = mapOf(
            "c1" to ConversationMemberState(uid = "me", unreadCount = 3L),
            "c2" to ConversationMemberState(uid = "me", unreadCount = 5L),
            "c3" to ConversationMemberState(uid = "me", unreadCount = 0L)
        )
        assertEquals(3, computeConversationUnread(conv1, states["c1"], "me"))
        assertEquals(0, computeConversationUnread(conv2, states["c2"], "me"))
        assertEquals(0, computeConversationUnread(conv3, states["c3"], "me"))
        assertEquals(3, computeTotalUnread(listOf(conv1, conv2, conv3), states, "me"))
    }

    @Test
    fun `presence and chat date header helpers handle recent timestamps`() {
        val nowMs = System.currentTimeMillis()
        assertTrue(isRecentlyOnline(Timestamp(Date(nowMs - 2L * 60_000L))))
        assertFalse(isRecentlyOnline(Timestamp(Date(nowMs - 30L * 60_000L))))
        assertEquals("Today", formatChatDateHeader(Timestamp(Date(nowMs))))
    }
}
