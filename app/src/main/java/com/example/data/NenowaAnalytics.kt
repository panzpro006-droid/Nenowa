package com.example.data

import java.net.URI
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ChartSlice(
    val key: String,
    val label: String,
    val count: Int
)

data class DailyMetric(
    val dayLabel: String,
    val postsCount: Int,
    val engagementCount: Long
)

private val URL_REGEX = Regex("""https?://[^\s<>"'()]+""", RegexOption.IGNORE_CASE)

fun extractFirstUrl(text: String): String? {
    val raw = URL_REGEX.find(text)?.value ?: return null
    val trimmed = raw.trimEnd('.', ',', ';', ':', '!', '?')
    return safeHref(trimmed)
}

fun urlDomainLabel(url: String): String {
    return try {
        val host = URI(url).host.orEmpty()
        host.removePrefix("www.").ifBlank { url.take(40) }
    } catch (_: Exception) {
        url.removePrefix("https://").removePrefix("http://").substringBefore("/").take(40)
    }
}

fun computePostBreakdown(posts: List<Post>): List<ChartSlice> {
    if (posts.isEmpty()) return emptyList()
    val counts = posts.groupingBy { it.type.lowercase(Locale.US).ifBlank { "text" } }.eachCount()
    val order = listOf("text", "photo", "video", "music", "link", "poll")
    val sorted = order.mapNotNull { key ->
        val c = counts[key] ?: return@mapNotNull null
        ChartSlice(key = key, label = key.replaceFirstChar { it.uppercase() }, count = c)
    }
    val extras = counts.entries
        .filter { it.key !in order }
        .map { ChartSlice(it.key, it.key.replaceFirstChar { ch -> ch.uppercase() }, it.value) }
    return (sorted + extras).sortedByDescending { it.count }
}

fun computeDailyActivity(
    posts: List<Post>,
    days: Int = 7,
    nowMs: Long = System.currentTimeMillis()
): List<DailyMetric> {
    val safeDays = days.coerceIn(1, 30)
    val dayFormat = SimpleDateFormat("EEE", Locale.US)
    val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val buckets = linkedMapOf<String, Pair<String, Long>>()
    val postCounts = mutableMapOf<String, Int>()
    val engageCounts = mutableMapOf<String, Long>()

    for (offset in (safeDays - 1) downTo 0) {
        val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
        val key = keyFormat.format(c.time)
        buckets[key] = dayFormat.format(c.time) to c.timeInMillis
        postCounts[key] = 0
        engageCounts[key] = 0L
    }

    posts.forEach { post ->
        val d: Date = post.createdAt?.toDate() ?: return@forEach
        val key = keyFormat.format(d)
        if (key in buckets) {
            postCounts[key] = (postCounts[key] ?: 0) + 1
            engageCounts[key] = (engageCounts[key] ?: 0L) + post.likesCount + post.commentsCount + post.sharesCount
        }
    }

    return buckets.entries.map { (key, info) ->
        DailyMetric(
            dayLabel = info.first,
            postsCount = postCounts[key] ?: 0,
            engagementCount = engageCounts[key] ?: 0L
        )
    }
}

fun computeRoleBreakdown(users: List<UserProfile>): List<ChartSlice> {
    if (users.isEmpty()) return emptyList()
    return users
        .groupingBy { it.role.lowercase(Locale.US).ifBlank { "user" } }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .map { (role, count) ->
            ChartSlice(
                key = role,
                label = role.replace("_", " ").replaceFirstChar { it.uppercase() },
                count = count
            )
        }
}

fun computeReportBreakdown(reports: List<ReportRecord>): List<ChartSlice> {
    if (reports.isEmpty()) return emptyList()
    return reports
        .groupingBy { it.status.lowercase(Locale.US).ifBlank { "pending" } }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .map { (status, count) ->
            ChartSlice(
                key = status,
                label = status.replace("_", " ").replaceFirstChar { it.uppercase() },
                count = count
            )
        }
}

fun computeConversationUnread(
    conv: Conversation,
    memberState: ConversationMemberState?,
    myUid: String
): Int {
    if (myUid.isBlank()) return 0
    if (myUid in conv.archivedBy) return 0
    val stored = memberState?.unreadCount?.toInt()?.coerceAtLeast(0) ?: 0
    if (stored > 0) return stored
    if (conv.lastMessageSenderId.isBlank() || conv.lastMessageSenderId == myUid) return 0
    val lastMsgMs = conv.lastMessageAt?.toDate()?.time ?: return 0
    val lastReadMs = memberState?.lastReadAt?.toDate()?.time ?: 0L
    return if (lastMsgMs > lastReadMs && lastReadMs > 0L) 1 else 0
}

fun computeTotalUnread(
    conversations: List<Conversation>,
    memberStates: Map<String, ConversationMemberState>,
    myUid: String
): Int = conversations.sumOf { conv -> computeConversationUnread(conv, memberStates[conv.id], myUid) }
