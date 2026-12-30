package com.example.data

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs

const val BOOTSTRAPPED_ADMIN_EMAIL = "panzpro006@gmail.com"

val LOCKED_PAGE_IDS = setOf("home", "profile", "settings", "notifications")

val PUBLIC_NAV_ROUTES = listOf(
    "home" to "Home",
    "panz" to "PANZ AI",
    "explore" to "Explore",
    "watch" to "Watch",
    "media" to "Media",
    "music" to "Music",
    "live" to "Live",
    "discover" to "Discover",
    "communities" to "Communities",
    "opportunities" to "Jobs & Opportunities",
    "agriculture" to "Agriculture",
    "learning" to "Learning",
    "events" to "Events",
    "marketplace" to "Marketplace",
    "messages" to "Messages",
    "notifications" to "Notifications",
    "saved" to "Saved",
    "wallet" to "Wallet",
    "studio" to "Studio",
    "profile" to "Profile",
    "settings" to "Settings",
    "help" to "Help & Support"
)

val DRAWER_PRIMARY_ROUTES = listOf(
    "home" to "Home",
    "discover" to "Discover",
    "media" to "Media",
    "marketplace" to "Marketplace",
    "opportunities" to "Jobs",
    "agriculture" to "Agriculture",
    "communities" to "Communities",
    "messages" to "Messages",
    "wallet" to "Wallet",
    "notifications" to "Notifications",
    "profile" to "Profile",
    "settings" to "Settings",
    "help" to "Help and Support"
)

val DRAWER_SECONDARY_ROUTES = listOf(
    "panz" to "PANZ AI",
    "watch" to "Watch",
    "music" to "Music",
    "live" to "Live",
    "learning" to "Learning",
    "events" to "Events",
    "saved" to "Saved",
    "studio" to "Creator Studio"
)

val CONTROLLABLE_PAGES = listOf(
    ControllablePageDef("home", "Home", "Main feed, hero banner, and status strip", "Core", locked = true),
    ControllablePageDef("panz", "PANZ AI", "AI assistant, Image Studio & Prompt Engineer", "Core"),
    ControllablePageDef("explore", "Explore", "Global search, trending hashtags, and discovery", "Core"),
    ControllablePageDef("watch", "Watch", "Short & long-form video feed", "Media"),
    ControllablePageDef("media", "Media", "Photo & visual gallery feed", "Media"),
    ControllablePageDef("music", "Music", "Audio tracks & creator sound player", "Media"),
    ControllablePageDef("live", "Live", "LiveKit audio & video streaming stage", "Media"),
    ControllablePageDef("discover", "Discover", "Find and follow creators across Nenowa", "Social"),
    ControllablePageDef("messages", "Messages", "Direct chats, groups, stickers & view-once", "Social"),
    ControllablePageDef("communities", "Communities", "Creator groups & discussion hubs", "Ecosystem"),
    ControllablePageDef("opportunities", "Jobs & Opportunities", "Jobs, gigs, grants, and collaborations", "Ecosystem"),
    ControllablePageDef("agriculture", "Agriculture", "Agri-trade, produce, equipment & farming tips", "Ecosystem"),
    ControllablePageDef("learning", "Learning", "Courses, workshops, and tutorials", "Ecosystem"),
    ControllablePageDef("events", "Events", "Upcoming meetups, concerts, and sessions", "Ecosystem"),
    ControllablePageDef("marketplace", "Marketplace", "Buy & sell gear, beats, and digital assets", "Ecosystem"),
    ControllablePageDef("saved", "Saved", "Bookmarked posts and inspiration", "Personal"),
    ControllablePageDef("wallet", "Wallet", "Balance overview & creator earnings", "Personal"),
    ControllablePageDef("studio", "Creator Studio", "Analytics and content manager", "Personal"),
    ControllablePageDef("notifications", "Notifications", "Activity alerts inbox", "Core", locked = true),
    ControllablePageDef("profile", "Profile", "User profile page", "Core", locked = true),
    ControllablePageDef("settings", "Settings", "Account, privacy & sign out", "Core", locked = true),
    ControllablePageDef("help", "Help & Support", "Guides, FAQs, and safety support", "Core", locked = true)
)

val ADMIN_SECTIONS = listOf(
    AdminSectionDef("overview", "Overview", "Dashboard"),
    AdminSectionDef("panz-ai", "PANZ AI", "AI"),
    AdminSectionDef("pages", "Pages Visibility", "Platform"),
    AdminSectionDef("hero-banner", "Hero Banner", "Platform"),
    AdminSectionDef("cloud-storage", "Cloud Storage", "Platform"),
    AdminSectionDef("users", "Users & Roles", "Community"),
    AdminSectionDef("content", "Content Moderation", "Community"),
    AdminSectionDef("messages-safety", "Messages Safety", "Community"),
    AdminSectionDef("reports", "Reports Queue", "Safety"),
    AdminSectionDef("orders", "Orders", "Commerce"),
    AdminSectionDef("payments", "Payments", "Commerce"),
    AdminSectionDef("wallet", "Wallet Controls", "Commerce"),
    AdminSectionDef("withdrawals", "Withdrawals", "Commerce"),
    AdminSectionDef("subscriptions", "Subscriptions", "Commerce"),
    AdminSectionDef("monetization", "Monetization", "Commerce"),
    AdminSectionDef("advertisements", "Advertisements", "Growth"),
    AdminSectionDef("notifications", "Broadcast", "Growth"),
    AdminSectionDef("live-streams", "Live Streams", "Operations"),
    AdminSectionDef("security", "Security", "Operations"),
    AdminSectionDef("audit-logs", "Audit Logs", "Operations"),
    AdminSectionDef("settings", "Platform Settings", "Operations")
)

val DEFAULT_HERO_BANNER = HeroBannerConfig()

fun parseDisabledPages(settings: Map<String, String>): Set<String> {
    val raw = settings["disabled_pages"] ?: return emptySet()
    return try {
        val arr = JSONArray(raw)
        buildSet {
            for (i in 0 until arr.length()) {
                val id = arr.optString(i).trim().lowercase(Locale.US)
                if (id.isNotBlank() && id !in LOCKED_PAGE_IDS) add(id)
            }
        }
    } catch (_: Exception) {
        emptySet()
    }
}

fun parseHeroBanner(settings: Map<String, String>): HeroBannerConfig {
    val raw = settings["hero_banner"] ?: return DEFAULT_HERO_BANNER
    return try {
        val obj = JSONObject(raw)
        HeroBannerConfig(
            badge = obj.optString("badge", DEFAULT_HERO_BANNER.badge).ifBlank { DEFAULT_HERO_BANNER.badge },
            title = obj.optString("title", DEFAULT_HERO_BANNER.title).ifBlank { DEFAULT_HERO_BANNER.title },
            subtitle = obj.optString("subtitle", DEFAULT_HERO_BANNER.subtitle),
            primaryCtaLabel = obj.optString("primaryCtaLabel", DEFAULT_HERO_BANNER.primaryCtaLabel),
            primaryCtaRoute = obj.optString("primaryCtaRoute", "create").removePrefix("#"),
            secondaryCtaLabel = obj.optString("secondaryCtaLabel", DEFAULT_HERO_BANNER.secondaryCtaLabel),
            secondaryCtaRoute = obj.optString("secondaryCtaRoute", "explore").removePrefix("#"),
            imageUrl = obj.optString("imageUrl", ""),
            enabled = obj.optBoolean("enabled", true)
        )
    } catch (_: Exception) {
        DEFAULT_HERO_BANNER
    }
}

fun serializeHeroBanner(config: HeroBannerConfig): String {
    return JSONObject().apply {
        put("badge", config.badge)
        put("title", config.title)
        put("subtitle", config.subtitle)
        put("primaryCtaLabel", config.primaryCtaLabel)
        put("primaryCtaRoute", "#${config.primaryCtaRoute.removePrefix("#")}")
        put("secondaryCtaLabel", config.secondaryCtaLabel)
        put("secondaryCtaRoute", "#${config.secondaryCtaRoute.removePrefix("#")}")
        put("imageUrl", config.imageUrl)
        put("enabled", config.enabled)
    }.toString()
}

fun resolveConversationPhotoUrl(
    conversationPhotoUrl: String,
    isGroup: Boolean,
    otherUserPhotoUrl: String?,
    metaPhotoUrl: String
): String {
    if (isGroup) {
        return conversationPhotoUrl.trim()
    }
    return otherUserPhotoUrl?.trim()?.takeIf { it.isNotBlank() }
        ?: metaPhotoUrl.trim().takeIf { it.isNotBlank() }
        ?: conversationPhotoUrl.trim()
}

fun resolveSenderPhotoUrl(
    liveUserPhotoUrl: String?,
    messageSenderPhotoUrl: String
): String {
    return liveUserPhotoUrl?.trim()?.takeIf { it.isNotBlank() }
        ?: messageSenderPhotoUrl.trim()
}

val REACTION_OPTIONS = listOf(
    "like" to "👍",
    "love" to "❤️",
    "funny" to "😂",
    "wow" to "😮",
    "sad" to "😢",
    "celebrate" to "🎉"
)

val QUICK_CHAT_REACTIONS = listOf("❤️", "😂", "👍", "🔥", "😮", "🙏")

val STORY_GRADIENTS: Map<String, Brush> = mapOf(
    "violet" to Brush.linearGradient(listOf(Color(0xFFD61FD0), Color(0xFF7B22F5), Color(0xFF3522EE))),
    "sunset" to Brush.linearGradient(listOf(Color(0xFFFF6B6B), Color(0xFFFFA500), Color(0xFFD61FD0))),
    "ocean" to Brush.linearGradient(listOf(Color(0xFF00C6FF), Color(0xFF0072FF), Color(0xFF4A00E0))),
    "emerald" to Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF059669), Color(0xFF0F766E))),
    "obsidian" to Brush.linearGradient(listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF07060F)))
)

val EMOJI_CATEGORIES: Map<String, List<String>> = mapOf(
    "Popular" to listOf("🔥", "❤️", "😂", "😍", "🎉", "👏", "🙌", "✨", "🚀", "💯", "🎶", "🎧", "😎", "🤩", "🙏", "💪", "👌", "🫶"),
    "Smileys" to listOf("😀", "😃", "😄", "😁", "😅", "🤣", "😊", "😇", "😉", "😌", "😘", "😜", "🤪", "🤔", "🫡", "🥳", "😢", "😭", "😮", "🤯"),
    "Creative" to listOf("🎵", "🎤", "🎸", "🥁", "🎹", "🎬", "📸", "🎨", "💡", "⚡", "🌟", "👑", "💎", "🏆", "📱", "💻", "🌍", "🛍️")
)

val DEFAULT_STICKER_PACKS = listOf(
    StickerPack(
        id = "nenowa-vibes",
        name = "NENOWA Vibes",
        description = "Official creator stickers",
        stickers = listOf(
            mapOf("id" to "nv-fire", "emoji" to "🔥", "label" to "Big Energy", "bg" to "#d61fd0"),
            mapOf("id" to "nv-music", "emoji" to "🎧", "label" to "In The Zone", "bg" to "#7b22f5"),
            mapOf("id" to "nv-crown", "emoji" to "👑", "label" to "Top Creator", "bg" to "#3522ee"),
            mapOf("id" to "nv-love", "emoji" to "💜", "label" to "NENOWA Love", "bg" to "#9333ea"),
            mapOf("id" to "nv-rocket", "emoji" to "🚀", "label" to "Going Live", "bg" to "#0ea5e9"),
            mapOf("id" to "nv-clap", "emoji" to "👏", "label" to "Bravo!", "bg" to "#10b981")
        )
    )
)

fun makeSafeId(prefix: String = "id"): String {
    val cleanPrefix = prefix.lowercase(Locale.US).replace(Regex("[^a-z0-9_-]"), "").take(16).ifBlank { "id" }
    val token = UUID.randomUUID().toString().replace("-", "").take(16)
    return "${cleanPrefix}_$token"
}

fun extractHashtags(text: String): List<String> {
    return Regex("#([A-Za-z0-9_]{2,30})")
        .findAll(text)
        .map { it.groupValues[1].lowercase(Locale.US) }
        .distinct()
        .take(10)
        .toList()
}

fun extractMentions(text: String): List<String> {
    return Regex("@([A-Za-z0-9._-]{2,30})")
        .findAll(text)
        .map { it.groupValues[1].lowercase(Locale.US) }
        .distinct()
        .take(10)
        .toList()
}

fun safeHref(url: String?): String? {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) trimmed else null
}

fun formatRelativeTime(ts: Timestamp?): String {
    if (ts == null) return "just now"
    val diffMs = System.currentTimeMillis() - ts.toDate().time
    if (diffMs < 0) return "just now"
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hrs = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "${mins}m"
        hrs < 24 -> "${hrs}h"
        days < 7 -> "${days}d"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(ts.toDate())
    }
}

fun formatClockTime(ts: Timestamp?): String {
    if (ts == null) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(ts.toDate())
}

fun formatChatDateHeader(ts: Timestamp?): String {
    if (ts == null) return "Today"
    val calNow = java.util.Calendar.getInstance()
    val calMsg = java.util.Calendar.getInstance().apply { time = ts.toDate() }
    val sameYear = calNow.get(java.util.Calendar.YEAR) == calMsg.get(java.util.Calendar.YEAR)
    val dayDiff = calNow.get(java.util.Calendar.DAY_OF_YEAR) - calMsg.get(java.util.Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "Today"
        sameYear && dayDiff == 1 -> "Yesterday"
        sameYear -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(ts.toDate())
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(ts.toDate())
    }
}

fun isRecentlyOnline(lastSeen: Timestamp?, windowMinutes: Long = 10L): Boolean {
    val date = lastSeen?.toDate() ?: return false
    val diffMs = System.currentTimeMillis() - date.time
    return diffMs in -60_000L..(windowMinutes * 60_000L)
}

const val STORY_TTL_MS = 24L * 60L * 60L * 1000L
const val STORY_VIEW_DURATION_MS = 6_000L
val STORY_ALLOWED_PRIVACIES = setOf("followers", "private")

fun normalizeStoryPrivacy(raw: String?): String =
    if (raw in STORY_ALLOWED_PRIVACIES) raw!! else "followers"

fun canViewStory(
    storyAuthorId: String,
    storyPrivacy: String?,
    viewerUid: String,
    followingIds: Set<String>
): Boolean {
    if (viewerUid.isBlank()) return false
    if (storyAuthorId == viewerUid) return true
    return storyPrivacy == "followers" && storyAuthorId in followingIds
}

fun computeStoryRemainingMs(
    expiresAtMs: Long?,
    createdAtMs: Long?,
    nowMs: Long = System.currentTimeMillis()
): Long {
    val expiry = when {
        expiresAtMs != null && expiresAtMs > 0L -> expiresAtMs
        createdAtMs != null && createdAtMs > 0L -> createdAtMs + STORY_TTL_MS
        else -> nowMs + STORY_TTL_MS
    }
    return (expiry - nowMs).coerceAtLeast(0L)
}

fun formatStoryCountdown(remainingMs: Long): String {
    if (remainingMs <= 0L) return "Expired"
    val totalSec = remainingMs / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return when {
        hours > 0L -> String.format(Locale.US, "%dh %02dm %02ds left", hours, mins, secs)
        mins > 0L -> String.format(Locale.US, "%dm %02ds left", mins, secs)
        else -> "${secs}s left"
    }
}

fun formatStoryBadge(remainingMs: Long): String {
    if (remainingMs <= 0L) return "Expired"
    val totalMins = remainingMs / 60_000L
    val hours = totalMins / 60L
    return when {
        hours >= 1L -> "${hours}h"
        totalMins >= 1L -> "${totalMins}m"
        else -> "<1m"
    }
}

fun formatUGX(amount: Long): String {
    val formatted = "%,d".format(Locale.US, abs(amount))
    return if (amount < 0) "-UGX $formatted" else "UGX $formatted"
}

fun initialsOf(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "N"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
        else -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
    }
}

fun parseHexColor(hex: String?, fallback: Color = Color(0xFF7B22F5)): Color {
    val clean = hex?.trim()?.removePrefix("#").orEmpty()
    return try {
        when (clean.length) {
            6 -> Color(("FF$clean").toLong(16))
            8 -> Color(clean.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
