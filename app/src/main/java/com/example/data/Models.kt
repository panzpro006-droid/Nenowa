package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val role: String = "user",
    val bio: String = "",
    val location: String = "",
    val website: String = "",
    val photoURL: String = "",
    val coverURL: String = "",
    val interests: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val verified: Boolean = false,
    val suspended: Boolean = false,
    @get:PropertyName("isPrivate")
    @PropertyName("isPrivate")
    val isPrivate: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivate(
    val uid: String = "",
    val email: String = "",
    val phone: String = "",
    val messagingPrivacy: String = "everyone",
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = true,
    val showReadReceipts: Boolean = true,
    val groupInvitePrivacy: String = "everyone",
    val walletBalanceUGX: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorPhoto: String = "",
    val authorVerified: Boolean = false,
    val type: String = "text",
    val text: String = "",
    val mediaUrl: String = "",
    val mediaTitle: String = "",
    val soundUrl: String = "",
    val soundTitle: String = "",
    val linkUrl: String = "",
    val hashtags: List<String> = emptyList(),
    val visibility: String = "public",
    val status: String = "published",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhoto: String = "",
    val text: String = "",
    val replyToId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhoto: String = "",
    val type: String = "text",
    val text: String = "",
    val mediaUrl: String = "",
    val soundUrl: String = "",
    val soundTitle: String = "",
    val bgGradient: String = "violet",
    val privacy: String = "followers",
    val viewsCount: Long = 0L,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryViewer(
    @DocumentId val uid: String = "",
    val displayName: String = "",
    val photoURL: String = "",
    @ServerTimestamp val viewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EcosystemItem(
    @DocumentId val id: String = "",
    val category: String = "communities",
    val title: String = "",
    val subtitle: String = "",
    val description: String = "",
    val priceUGX: Long? = null,
    val imageURL: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val membersCount: Long = 0L,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberMeta(
    val displayName: String = "",
    val username: String = "",
    val photoURL: String = ""
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val type: String = "direct",
    val visibility: String = "private",
    val title: String = "",
    val description: String = "",
    val photoURL: String = "",
    val createdBy: String = "",
    val memberIds: List<String> = emptyList(),
    val memberMeta: Map<String, Map<String, Any>> = emptyMap(),
    val adminIds: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageType: String = "text",
    val lastMessageSenderId: String = "",
    val lastMessageAt: Timestamp? = null,
    val archivedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun metaName(uid: String): String {
        val m = memberMeta[uid] ?: return "User"
        return (m["displayName"] as? String)?.takeIf { it.isNotBlank() } ?: "User"
    }

    fun metaPhoto(uid: String): String {
        val m = memberMeta[uid] ?: return ""
        return (m["photoURL"] as? String) ?: ""
    }

    fun metaUsername(uid: String): String {
        val m = memberMeta[uid] ?: return ""
        return (m["username"] as? String) ?: ""
    }
}

@Keep
@IgnoreExtraProperties
data class InternalRefData(
    val kind: String = "post",
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val path: String = "#home"
)

@Keep
@IgnoreExtraProperties
data class ConversationMemberState(
    @DocumentId val uid: String = "",
    val unreadCount: Long = 0L,
    val lastReadAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhoto: String = "",
    val type: String = "text",
    val text: String = "",
    val mediaUrl: String = "",
    val mediaName: String = "",
    val mediaMime: String = "",
    val mediaSize: Long = 0L,
    val mediaDuration: Double = 0.0,
    val stickerId: String = "",
    val stickerLabel: String = "",
    val stickerColor: String = "",
    val viewOnce: Boolean = false,
    val consumed: Boolean = false,
    val openedAt: Timestamp? = null,
    val openedBy: String = "",
    val replyToId: String = "",
    val replyToSender: String = "",
    val replyToPreview: String = "",
    val replyToType: String = "",
    val linkPreview: Map<String, Any>? = null,
    val internalRef: Map<String, Any>? = null,
    val reactions: Map<String, List<String>> = emptyMap(),
    val pinned: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val starredBy: List<String> = emptyList(),
    val status: String = "sent",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val type: String = "system",
    val title: String = "",
    val body: String = "",
    val href: String = "#home",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportRecord(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "post",
    val targetId: String = "",
    val reason: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val itemId: String = "",
    val itemTitle: String = "",
    val amountUGX: Long = 0L,
    val status: String = "pending_provider",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogRecord(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StickerItem(
    val id: String = "",
    val emoji: String = "",
    val label: String = "",
    val bg: String = "#7b22f5"
)

@Keep
@IgnoreExtraProperties
data class StickerPack(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val stickers: List<Map<String, Any>> = emptyList()
)

data class HeroBannerConfig(
    val badge: String = "MORE THAN SOCIAL",
    val title: String = "Create, connect & earn on NENOWA",
    val subtitle: String = "Real-time messaging, 24h stories, music, video, communities, opportunities, and marketplace in one unified creator home.",
    val primaryCtaLabel: String = "Start creating",
    val primaryCtaRoute: String = "create",
    val secondaryCtaLabel: String = "Explore feed",
    val secondaryCtaRoute: String = "explore",
    val imageUrl: String = "",
    val enabled: Boolean = true
)

data class PlayingTrack(
    val url: String,
    val title: String,
    val artist: String,
    val artworkUrl: String = ""
)

data class ControllablePageDef(
    val id: String,
    val label: String,
    val description: String,
    val group: String,
    val locked: Boolean = false
)

data class AdminSectionDef(
    val key: String,
    val label: String,
    val group: String
)

@Keep
@IgnoreExtraProperties
data class LiveStream(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val hostUsername: String = "",
    val hostPhoto: String = "",
    val hostVerified: Boolean = false,
    val title: String = "",
    val description: String = "",
    val category: String = "talk",
    val status: String = "live",
    val streamUrl: String = "",
    val coverUrl: String = "",
    val cameraMuted: Boolean = false,
    val micMuted: Boolean = false,
    val viewerCount: Long = 0L,
    val likesCount: Long = 0L,
    val pinnedMessage: String = "",
    @ServerTimestamp val startedAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveChatMessage(
    @DocumentId val id: String = "",
    val streamId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhoto: String = "",
    val senderVerified: Boolean = false,
    val type: String = "chat",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveViewer(
    @DocumentId val uid: String = "",
    val displayName: String = "",
    val photoURL: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val lastPingAt: Timestamp? = null
)

val LIVE_CATEGORIES: List<Pair<String, String>> = listOf(
    "music" to "Music",
    "talk" to "Talk & Q&A",
    "gaming" to "Gaming",
    "art" to "Art & Design",
    "tech" to "Tech",
    "fitness" to "Fitness",
    "events" to "Events",
    "other" to "Other"
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
