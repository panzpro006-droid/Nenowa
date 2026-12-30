package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

private val ALLOWED_LIVE_CATEGORIES = setOf(
    "music", "gaming", "talk", "art", "tech", "fitness", "events", "other"
)

fun isValidLiveStreamUrl(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return true
    if (trimmed.length > 600) return false
    return trimmed.startsWith("https://", ignoreCase = true) && !trimmed.contains(' ')
}

fun normalizeLiveCategory(raw: String): String {
    val key = raw.trim().lowercase(Locale.US)
    return if (key in ALLOWED_LIVE_CATEGORIES) key else "other"
}

fun formatViewerCount(count: Long): String {
    val safe = count.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000L -> String.format(Locale.US, "%.1fM", safe / 1_000_000.0)
        safe >= 1_000L -> String.format(Locale.US, "%.1fK", safe / 1_000.0)
        else -> safe.toString()
    }
}

fun formatStreamDuration(elapsedSeconds: Long): String {
    val safe = elapsedSeconds.coerceAtLeast(0L)
    val hrs = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun filterActiveViewers(viewers: List<LiveViewer>, nowMillis: Long, ttlMillis: Long = 120_000L): List<LiveViewer> {
    return viewers.filter { viewer ->
        val pingMillis = viewer.lastPingAt?.toDate()?.time ?: nowMillis
        (nowMillis - pingMillis) <= ttlMillis
    }.sortedByDescending { it.lastPingAt?.seconds ?: 0L }
}

class LiveRepository(private val db: FirebaseFirestore) {

    private fun requireUserId(): String {
        val uid = Firebase.auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Please sign in with Google to continue." }
        return uid
    }

    private fun DocumentSnapshot.toLiveStream(): LiveStream? {
        return try {
            toObject(LiveStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (_: Exception) {
            null
        }
    }

    private fun DocumentSnapshot.toLiveChatMessage(): LiveChatMessage? {
        return try {
            toObject(LiveChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (_: Exception) {
            null
        }
    }

    private fun DocumentSnapshot.toLiveViewer(): LiveViewer? {
        return try {
            toObject(LiveViewer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (_: Exception) {
            null
        }
    }

    fun observeLiveStreams(): Flow<List<LiveStream>> {
        return db.collection("liveStreams")
            .orderBy("startedAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toLiveStream() }
            }
    }

    fun observeStream(streamId: String): Flow<LiveStream?> {
        return db.collection("liveStreams")
            .document(streamId)
            .snapshots()
            .map { doc ->
                if (doc.exists()) doc.toLiveStream() else null
            }
    }

    fun observeMessages(streamId: String): Flow<List<LiveChatMessage>> {
        return db.collection("liveStreams")
            .document(streamId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(120)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toLiveChatMessage() }
            }
    }

    fun observeViewers(streamId: String): Flow<List<LiveViewer>> {
        return db.collection("liveStreams")
            .document(streamId)
            .collection("viewers")
            .limit(60)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toLiveViewer() }
            }
    }

    suspend fun startBroadcast(
        host: UserProfile,
        title: String,
        description: String,
        category: String,
        streamUrl: String,
        coverUrl: String = ""
    ): Result<LiveStream> {
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2 || cleanTitle.length > 100) {
            return Result.failure(IllegalArgumentException("Broadcast title must be 2–100 characters."))
        }
        val cleanUrl = streamUrl.trim()
        if (!isValidLiveStreamUrl(cleanUrl)) {
            return Result.failure(IllegalArgumentException("Stream URL must be empty or start with https://"))
        }
        val cleanDesc = description.trim().take(400)
        val cleanCategory = normalizeLiveCategory(category)
        val cleanCover = coverUrl.trim().take(500)

        return try {
            val uid = requireUserId()
            val ref = db.collection("liveStreams").document()
            val payload = mapOf(
                "hostId" to uid,
                "hostName" to host.displayName.ifBlank { "Creator" }.take(60),
                "hostUsername" to host.username.take(40),
                "hostPhoto" to host.photoURL.take(500),
                "hostVerified" to host.verified,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to cleanCategory,
                "status" to "live",
                "streamUrl" to cleanUrl,
                "coverUrl" to cleanCover,
                "cameraMuted" to false,
                "micMuted" to false,
                "viewerCount" to 0L,
                "likesCount" to 0L,
                "pinnedMessage" to "",
                "startedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()

            // Post initial system welcome message
            val sysMsg = mapOf(
                "streamId" to ref.id,
                "senderId" to uid,
                "senderName" to host.displayName.ifBlank { "Creator" }.take(60),
                "senderPhoto" to host.photoURL.take(500),
                "senderVerified" to host.verified,
                "type" to "system",
                "text" to "${host.displayName.ifBlank { "Creator" }} went live! Say hello in chat.",
                "createdAt" to FieldValue.serverTimestamp()
            )
            runCatching {
                ref.collection("messages").document().set(sysMsg).await()
            }

            Result.success(
                LiveStream(
                    id = ref.id,
                    hostId = uid,
                    hostName = host.displayName.ifBlank { "Creator" }.take(60),
                    hostUsername = host.username.take(40),
                    hostPhoto = host.photoURL.take(500),
                    hostVerified = host.verified,
                    title = cleanTitle,
                    description = cleanDesc,
                    category = cleanCategory,
                    status = "live",
                    streamUrl = cleanUrl,
                    coverUrl = cleanCover,
                    startedAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "liveStreams")
            Result.failure(e)
        }
    }

    suspend fun endBroadcast(streamId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("liveStreams").document(streamId).update(
                mapOf(
                    "status" to "ended",
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "liveStreams/$streamId")
            Result.failure(e)
        }
    }

    suspend fun updateControls(
        streamId: String,
        cameraMuted: Boolean? = null,
        micMuted: Boolean? = null,
        streamUrl: String? = null,
        pinnedMessage: String? = null,
        title: String? = null
    ): Result<Unit> {
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (cameraMuted != null) updates["cameraMuted"] = cameraMuted
        if (micMuted != null) updates["micMuted"] = micMuted
        if (streamUrl != null) {
            val clean = streamUrl.trim()
            if (!isValidLiveStreamUrl(clean)) {
                return Result.failure(IllegalArgumentException("Stream URL must be empty or start with https://"))
            }
            updates["streamUrl"] = clean
        }
        if (pinnedMessage != null) updates["pinnedMessage"] = pinnedMessage.trim().take(240)
        if (title != null) {
            val cleanTitle = title.trim()
            if (cleanTitle.length !in 2..100) {
                return Result.failure(IllegalArgumentException("Title must be 2–100 characters."))
            }
            updates["title"] = cleanTitle
        }
        return try {
            requireUserId()
            db.collection("liveStreams").document(streamId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "liveStreams/$streamId")
            Result.failure(e)
        }
    }

    suspend fun sendLiveMessage(
        streamId: String,
        sender: UserProfile,
        text: String,
        type: String = "chat"
    ): Result<Unit> {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > 300) {
            return Result.failure(IllegalArgumentException("Message must be 1–300 characters."))
        }
        val safeType = if (type in setOf("chat", "question", "system", "reaction")) type else "chat"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "streamId" to streamId,
                "senderId" to uid,
                "senderName" to sender.displayName.ifBlank { "Viewer" }.take(60),
                "senderPhoto" to sender.photoURL.take(500),
                "senderVerified" to sender.verified,
                "type" to safeType,
                "text" to clean,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("liveStreams").document(streamId)
                .collection("messages")
                .document()
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "liveStreams/$streamId/messages")
            Result.failure(e)
        }
    }

    suspend fun deleteLiveMessage(streamId: String, messageId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("liveStreams").document(streamId)
                .collection("messages")
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "liveStreams/$streamId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun sendLikeBurst(streamId: String, delta: Long = 1L): Result<Unit> {
        val safeDelta = delta.coerceIn(1L, 25L)
        return try {
            requireUserId()
            db.collection("liveStreams").document(streamId).update(
                mapOf(
                    "likesCount" to FieldValue.increment(safeDelta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "liveStreams/$streamId")
            Result.failure(e)
        }
    }

    suspend fun joinAsViewer(streamId: String, viewer: UserProfile, incrementCounter: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val viewerRef = db.collection("liveStreams").document(streamId)
                .collection("viewers").document(uid)
            val data = mapOf(
                "uid" to uid,
                "displayName" to viewer.displayName.ifBlank { "Viewer" }.take(60),
                "photoURL" to viewer.photoURL.take(500),
                "joinedAt" to FieldValue.serverTimestamp(),
                "lastPingAt" to FieldValue.serverTimestamp()
            )
            viewerRef.set(data, SetOptions.merge()).await()
            if (incrementCounter) {
                runCatching {
                    db.collection("liveStreams").document(streamId).update(
                        mapOf(
                            "viewerCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "liveStreams/$streamId/viewers")
            Result.failure(e)
        }
    }

    suspend fun pingViewer(streamId: String, viewer: UserProfile): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("liveStreams").document(streamId)
                .collection("viewers").document(uid)
                .set(
                    mapOf(
                        "uid" to uid,
                        "displayName" to viewer.displayName.ifBlank { "Viewer" }.take(60),
                        "photoURL" to viewer.photoURL.take(500),
                        "lastPingAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun leaveAsViewer(streamId: String, currentViewerCount: Long): Result<Unit> {
        return try {
            val uid = requireUserId()
            runCatching {
                db.collection("liveStreams").document(streamId)
                    .collection("viewers").document(uid)
                    .delete()
                    .await()
            }
            if (currentViewerCount > 0L) {
                runCatching {
                    db.collection("liveStreams").document(streamId).update(
                        mapOf(
                            "viewerCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
