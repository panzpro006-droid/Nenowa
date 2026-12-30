package com.example.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.Locale

class SocialRepository(private val db: FirebaseFirestore) {

    fun observePlatformSettings(): Flow<Map<String, String>> =
        db.collection("platformSettings")
            .snapshots()
            .map { snap ->
                buildMap {
                    snap.documents.forEach { doc ->
                        val value = doc.getString("value") ?: ""
                        put(doc.id, value)
                    }
                }
            }

    fun observePublicPosts(): Flow<List<Post>> =
        db.collection("posts")
            .whereEqualTo("visibility", "public")
            .limit(80)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .filter { it.status == "published" }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeMyPosts(uid: String): Flow<List<Post>> =
        db.collection("posts")
            .whereEqualTo("authorId", uid)
            .limit(80)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeUserPosts(uid: String): Flow<List<Post>> =
        db.collection("posts")
            .whereEqualTo("authorId", uid)
            .whereEqualTo("visibility", "public")
            .limit(60)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .filter { it.status == "published" }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeFollowerIds(uid: String): Flow<Set<String>> =
        db.collection("follows")
            .whereEqualTo("followingId", uid)
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.getString("followerId") }.toSet()
            }

    fun observeUsers(): Flow<List<UserProfile>> =
        db.collection("users")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.followersCount }
            }

    fun observeVisibleStories(uid: String, followingIds: Set<String>): Flow<List<Story>> {
        val ownFlow = db.collection("stories")
            .whereEqualTo("authorId", uid)
            .limit(30)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    it.toObject(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            .catch { emit(emptyList()) }

        val followedChunks = followingIds
            .filter { it.isNotBlank() && it != uid }
            .distinct()
            .sorted()
            .take(30)
            .chunked(10)

        if (followedChunks.isEmpty()) {
            return ownFlow.map { own -> filterActiveVisibleStories(own, uid, emptySet()) }
        }

        val chunkFlows = followedChunks.map { chunk ->
            db.collection("stories")
                .whereIn("authorId", chunk)
                .whereEqualTo("privacy", "followers")
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull {
                        it.toObject(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { emit(emptyList()) }
        }

        val allFlows = listOf(ownFlow) + chunkFlows
        return combine(allFlows) { batches ->
            val merged = batches.flatMap { it }.distinctBy { it.id }
            filterActiveVisibleStories(merged, uid, followingIds)
        }
    }

    private fun filterActiveVisibleStories(
        stories: List<Story>,
        viewerUid: String,
        followingIds: Set<String>
    ): List<Story> {
        val nowMs = System.currentTimeMillis()
        return stories
            .filter {
                canViewStory(
                    storyAuthorId = it.authorId,
                    storyPrivacy = it.privacy,
                    viewerUid = viewerUid,
                    followingIds = followingIds
                ) && computeStoryRemainingMs(
                    expiresAtMs = it.expiresAt?.toDate()?.time,
                    createdAtMs = it.createdAt?.toDate()?.time,
                    nowMs = nowMs
                ) > 0L
            }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    fun observeMyNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("notifications")
            .whereEqualTo("recipientId", uid)
            .limit(60)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeMySavedIds(uid: String): Flow<Set<String>> =
        db.collection("savedItems")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.getString("postId") }.toSet()
            }

    fun observeMyFollowingIds(uid: String): Flow<Set<String>> =
        db.collection("follows")
            .whereEqualTo("followerId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.getString("followingId") }.toSet()
            }

    fun observeComments(postId: String): Flow<List<PostComment>> =
        db.collection("posts").document(postId).collection("comments")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observePostReactions(postId: String): Flow<Map<String, String>> =
        db.collection("posts").document(postId).collection("reactions")
            .snapshots()
            .map { snap ->
                buildMap {
                    snap.documents.forEach { doc ->
                        val r = doc.getString("reaction")
                        if (!r.isNullOrBlank()) put(doc.id, r)
                    }
                }
            }

    fun observeMyReaction(postId: String, uid: String): Flow<String?> =
        db.collection("posts").document(postId).collection("reactions").document(uid)
            .snapshots()
            .map { doc -> if (doc.exists()) doc.getString("reaction") else null }

    suspend fun refreshPublicPosts(): Result<List<Post>> {
        val path = "posts"
        return try {
            val snap = db.collection("posts")
                .whereEqualTo("visibility", "public")
                .limit(80)
                .get()
                .await()
            val posts = snap.documents
                .mapNotNull { it.toObject(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .filter { it.status == "published" }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            Result.success(posts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun syncUserOnSignIn(user: FirebaseUser): Result<Pair<UserProfile, UserPrivate>> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val privateRef = db.collection("usersPrivate").document(uid)
            val (userSnap, privateSnap) = coroutineScope {
                val uDef = async { userRef.get().await() }
                val pDef = async { privateRef.get().await() }
                uDef.await() to pDef.await()
            }

            val phone = user.phoneNumber.orEmpty().trim().take(32)
            val email = user.email.orEmpty().ifBlank { "$uid@users.nenowa.app" }
            val rawName = user.displayName.orEmpty().ifBlank {
                when {
                    user.email.orEmpty().isNotBlank() -> user.email!!.substringBefore("@").replace(".", " ").replaceFirstChar { it.uppercase() }
                    phone.length >= 4 -> "Creator ${phone.takeLast(4)}"
                    else -> "Creator"
                }
            }.take(60)
            val cleanUsername = rawName.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]"), "")
                .ifBlank { "user${uid.take(6).lowercase(Locale.US)}" }
                .take(36)

            val isBootstrap = user.isEmailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            val profile = if (!userSnap.exists()) {
                val initialRole = if (isBootstrap) "super_admin" else "creator"
                val data = mapOf(
                    "uid" to uid,
                    "displayName" to rawName,
                    "username" to cleanUsername,
                    "role" to initialRole,
                    "bio" to "",
                    "location" to "",
                    "website" to "",
                    "photoURL" to user.photoUrl?.toString().orEmpty().take(500),
                    "coverURL" to "",
                    "interests" to emptyList<String>(),
                    "skills" to emptyList<String>(),
                    "verified" to false,
                    "suspended" to false,
                    "isPrivate" to false,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(data).await()
                UserProfile(
                    uid = uid,
                    displayName = rawName,
                    username = cleanUsername,
                    role = initialRole,
                    photoURL = user.photoUrl?.toString().orEmpty().take(500)
                )
            } else {
                try {
                    userRef.update(
                        mapOf(
                            "lastSeen" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                    // Non-critical presence ping
                }
                val existingProfile = userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(uid = uid, displayName = rawName, username = cleanUsername)
                if (isBootstrap && existingProfile.role != "super_admin") {
                    try {
                        userRef.update(
                            mapOf(
                                "role" to "super_admin",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        existingProfile.copy(role = "super_admin")
                    } catch (_: Exception) {
                        existingProfile
                    }
                } else {
                    existingProfile
                }
            }

            if (isBootstrap) {
                try {
                    val adminRef = db.collection("admins").document(uid)
                    if (!adminRef.get().await().exists()) {
                        adminRef.set(
                            mapOf(
                                "uid" to uid,
                                "role" to "super_admin",
                                "grantedBy" to uid,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                } catch (_: Exception) {
                    // Bootstrapped admin already has isBootstrappedAdmin() access in rules
                }
            }

            val priv = if (!privateSnap.exists()) {
                val pData = mapOf(
                    "uid" to uid,
                    "email" to email.take(160),
                    "phone" to phone,
                    "messagingPrivacy" to "everyone",
                    "groupInvitePrivacy" to "everyone",
                    "showOnlineStatus" to true,
                    "showLastSeen" to true,
                    "showReadReceipts" to true,
                    "walletBalanceUGX" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                privateRef.set(pData).await()
                UserPrivate(uid = uid, email = email, phone = phone)
            } else {
                privateSnap.toObject(UserPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserPrivate(uid = uid, email = email)
            }

            Result.success(profile to priv)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(user: FirebaseUser): Boolean {
        if (user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            return true
        }
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun updateProfile(
        uid: String,
        displayName: String,
        username: String,
        bio: String,
        location: String,
        website: String,
        role: String,
        isPrivate: Boolean
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val allowedSelfRoles = setOf("user", "creator", "artist", "business", "employer")
            val payload = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().take(60).ifBlank { "Creator" },
                "username" to username.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9._-]"), "").take(40).ifBlank { "user" },
                "bio" to bio.trim().take(400),
                "location" to location.trim().take(80),
                "website" to website.trim().take(200),
                "isPrivate" to isPrivate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (role in allowedSelfRoles) {
                payload["role"] = role
            }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileMedia(
        uid: String,
        photoURL: String? = null,
        coverURL: String? = null
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val payload = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoURL != null) payload["photoURL"] = photoURL.trim().take(500)
            if (coverURL != null) payload["coverURL"] = coverURL.trim().take(500)
            if (payload.size <= 1) return Result.success(Unit)
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeOnboardingProfile(
        uid: String,
        displayName: String,
        username: String,
        bio: String,
        location: String,
        role: String
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val allowedSelfRoles = setOf("user", "creator", "artist", "business", "employer")
            val safeName = displayName.trim().take(60).ifBlank { "Creator" }
            val rawHandle = username.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9._-]"), "").take(40)
            val safeHandle = if (rawHandle.length >= 2) rawHandle else "user${uid.take(6).lowercase(Locale.US)}"
            val payload = mutableMapOf<String, Any>(
                "displayName" to safeName,
                "username" to safeHandle,
                "bio" to bio.trim().take(400),
                "location" to location.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (role in allowedSelfRoles) {
                payload["role"] = role
            }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountData(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            db.collection("usersPrivate").document(uid).delete().await()
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(
        uid: String,
        messagingPrivacy: String,
        groupInvitePrivacy: String,
        showOnlineStatus: Boolean,
        showLastSeen: Boolean,
        showReadReceipts: Boolean
    ): Result<Unit> {
        val path = "usersPrivate/$uid"
        return try {
            val valid = setOf("everyone", "followers", "nobody")
            db.collection("usersPrivate").document(uid).update(
                mapOf(
                    "messagingPrivacy" to if (messagingPrivacy in valid) messagingPrivacy else "everyone",
                    "groupInvitePrivacy" to if (groupInvitePrivacy in valid) groupInvitePrivacy else "everyone",
                    "showOnlineStatus" to showOnlineStatus,
                    "showLastSeen" to showLastSeen,
                    "showReadReceipts" to showReadReceipts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLastSeen(uid: String): Result<Unit> = try {
        db.collection("users").document(uid).update(
            mapOf(
                "lastSeen" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun createPost(
        author: UserProfile,
        type: String,
        text: String,
        mediaTitle: String = "",
        mediaUrl: String = "",
        linkUrl: String = "",
        visibility: String = "public",
        soundUrl: String = "",
        soundTitle: String = ""
    ): Result<String> {
        val id = makeSafeId("post")
        val path = "posts/$id"
        return try {
            val validType = if (type in listOf("text", "photo", "video", "music", "link", "poll")) type else "text"
            val validVis = if (visibility in listOf("public", "followers", "private")) visibility else "public"
            val trimmedText = text.trim().take(2000)
            val safeSoundUrl = safeHref(soundUrl)?.take(600).orEmpty()
            val cleanSoundTitle = soundTitle.trim().take(120)
            val data = mapOf(
                "authorId" to author.uid,
                "authorName" to author.displayName.take(60).ifBlank { "Creator" },
                "authorUsername" to author.username.take(40),
                "authorPhoto" to author.photoURL.take(500),
                "authorVerified" to author.verified,
                "type" to validType,
                "text" to trimmedText,
                "mediaUrl" to mediaUrl.trim().take(600),
                "mediaTitle" to mediaTitle.trim().take(120),
                "soundUrl" to safeSoundUrl,
                "soundTitle" to cleanSoundTitle,
                "linkUrl" to (safeHref(linkUrl) ?: ""),
                "hashtags" to extractHashtags("$trimmedText $mediaTitle"),
                "visibility" to validVis,
                "status" to "published",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("posts").document(id).set(data).await()
            try {
                db.collection("users").document(author.uid).update(
                    mapOf(
                        "postsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
                // Counter update is non-blocking
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePost(
        postId: String,
        text: String,
        visibility: String
    ): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val validVis = if (visibility in listOf("public", "followers", "private")) visibility else "public"
            val trimmedText = text.trim().take(2000)
            db.collection("posts").document(postId).update(
                mapOf(
                    "text" to trimmedText,
                    "visibility" to validVis,
                    "hashtags" to extractHashtags(trimmedText),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String, authorId: String, isOwner: Boolean): Result<Unit> {
        val path = "posts/$postId"
        return try {
            db.collection("posts").document(postId).delete().await()
            if (isOwner) {
                try {
                    db.collection("users").document(authorId).update(
                        mapOf(
                            "postsCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun reactToPost(post: Post, actor: UserProfile, reaction: String): Result<String?> {
        val path = "posts/${post.id}/reactions/${actor.uid}"
        return try {
            val validReaction = if (reaction in listOf("like", "love", "funny", "wow", "sad", "celebrate")) reaction else "like"
            val postRef = db.collection("posts").document(post.id)
            val reactRef = postRef.collection("reactions").document(actor.uid)

            val outcome = db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val existingSnap = tx.get(reactRef)
                val currentLikes = (postSnap.get("likesCount") as? Number)?.toLong() ?: 0L
                val existingReaction = if (existingSnap.exists()) existingSnap.getString("reaction") else null

                if (existingReaction == validReaction) {
                    tx.delete(reactRef)
                    tx.update(
                        postRef,
                        mapOf(
                            "likesCount" to (currentLikes - 1L).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    Pair(null as String?, false)
                } else {
                    tx.set(
                        reactRef,
                        mapOf(
                            "userId" to actor.uid,
                            "reaction" to validReaction,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val isNewReaction = existingReaction == null
                    if (isNewReaction) {
                        tx.update(
                            postRef,
                            mapOf(
                                "likesCount" to (currentLikes + 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    Pair(validReaction, isNewReaction)
                }
            }.await()

            val (newReaction, isNewReaction) = outcome
            if (isNewReaction && post.authorId != actor.uid) {
                sendNotification(
                    recipientId = post.authorId,
                    actor = actor,
                    type = "reaction",
                    title = "${actor.displayName} reacted to your post",
                    body = post.text.take(120),
                    href = "#home"
                )
            }
            Result.success(newReaction)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        post: Post,
        actor: UserProfile,
        text: String,
        replyToId: String = ""
    ): Result<PostComment> {
        val commentId = makeSafeId("cmt")
        val path = "posts/${post.id}/comments/$commentId"
        return try {
            val clean = text.trim().take(800)
            if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty"))
            val cleanReply = replyToId.trim().take(128)
            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document(commentId)
            val authorName = actor.displayName.take(60).ifBlank { "Creator" }
            val authorPhoto = actor.photoURL.take(500)

            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val currentCount = (postSnap.get("commentsCount") as? Number)?.toLong() ?: 0L
                val payload = mutableMapOf<String, Any>(
                    "postId" to post.id,
                    "authorId" to actor.uid,
                    "authorName" to authorName,
                    "authorPhoto" to authorPhoto,
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (cleanReply.isNotEmpty()) {
                    payload["replyToId"] = cleanReply
                }
                tx.set(commentRef, payload)
                tx.update(
                    postRef,
                    mapOf(
                        "commentsCount" to (currentCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            if (post.authorId != actor.uid) {
                sendNotification(
                    recipientId = post.authorId,
                    actor = actor,
                    type = "comment",
                    title = "${actor.displayName} commented on your post",
                    body = clean.take(140),
                    href = "#home"
                )
            }
            Result.success(
                PostComment(
                    id = commentId,
                    postId = post.id,
                    authorId = actor.uid,
                    authorName = authorName,
                    authorPhoto = authorPhoto,
                    text = clean,
                    replyToId = cleanReply
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(post: Post, commentId: String): Result<Unit> {
        val path = "posts/${post.id}/comments/$commentId"
        return try {
            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document(commentId)
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val currentCount = (postSnap.get("commentsCount") as? Number)?.toLong() ?: 0L
                tx.delete(commentRef)
                tx.update(
                    postRef,
                    mapOf(
                        "commentsCount" to (currentCount - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSavePost(uid: String, postId: String, currentlySaved: Boolean): Result<Unit> {
        val saveId = "${uid}_$postId".take(128)
        val path = "savedItems/$saveId"
        return try {
            val ref = db.collection("savedItems").document(saveId)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(actor: UserProfile, target: UserProfile, currentlyFollowing: Boolean): Result<Unit> {
        val followId = "${actor.uid}_${target.uid}".take(128)
        val path = "follows/$followId"
        return try {
            val ref = db.collection("follows").document(followId)
            if (currentlyFollowing) {
                ref.delete().await()
                try {
                    db.collection("users").document(target.uid).update(
                        mapOf(
                            "followersCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    db.collection("users").document(actor.uid).update(
                        mapOf(
                            "followingCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                }
            } else {
                ref.set(
                    mapOf(
                        "followerId" to actor.uid,
                        "followingId" to target.uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                try {
                    db.collection("users").document(target.uid).update(
                        mapOf(
                            "followersCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    db.collection("users").document(actor.uid).update(
                        mapOf(
                            "followingCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                }
                sendNotification(
                    recipientId = target.uid,
                    actor = actor,
                    type = "follow",
                    title = "${actor.displayName} started following you",
                    body = "@${actor.username}",
                    href = "#user/${actor.uid}"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createStory(
        author: UserProfile,
        text: String,
        bgGradient: String = "violet",
        type: String = "text",
        mediaUrl: String = "",
        privacy: String = "followers"
    ): Result<Unit> {
        val storyId = makeSafeId("story")
        val path = "stories/$storyId"
        return try {
            val validType = if (type in listOf("text", "photo", "video")) type else "text"
            val validPrivacy = normalizeStoryPrivacy(privacy)
            val clean = text.trim().take(280)
            val cleanMedia = mediaUrl.trim().take(600)
            if (validType == "text" && clean.isEmpty()) {
                return Result.failure(IllegalArgumentException("Status text is required"))
            }
            if (validType != "text" && cleanMedia.isEmpty()) {
                return Result.failure(IllegalArgumentException("Select a $validType for your status"))
            }
            val expires = Timestamp(Date(System.currentTimeMillis() + STORY_TTL_MS))
            val payload = mutableMapOf<String, Any>(
                "authorId" to author.uid,
                "authorName" to author.displayName.take(60).ifBlank { "Creator" },
                "authorPhoto" to author.photoURL.take(500),
                "type" to validType,
                "text" to clean,
                "bgGradient" to bgGradient.ifBlank { "violet" }.take(120),
                "privacy" to validPrivacy,
                "viewsCount" to 0L,
                "expiresAt" to expires,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanMedia.isNotEmpty()) {
                payload["mediaUrl"] = cleanMedia
            }
            db.collection("stories").document(storyId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStory(
        storyId: String,
        text: String,
        privacy: String,
        bgGradient: String
    ): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            val validPrivacy = normalizeStoryPrivacy(privacy)
            val cleanText = text.trim().take(280)
            val cleanGradient = bgGradient.ifBlank { "violet" }.take(120)
            db.collection("stories").document(storyId).update(
                mapOf(
                    "text" to cleanText,
                    "privacy" to validPrivacy,
                    "bgGradient" to cleanGradient
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordStoryView(story: Story, viewer: UserProfile): Result<Unit> {
        if (story.id.isBlank() || viewer.uid.isBlank() || story.authorId == viewer.uid) {
            return Result.success(Unit)
        }
        val path = "stories/${story.id}/viewers/${viewer.uid}"
        return try {
            val storyRef = db.collection("stories").document(story.id)
            val viewerRef = storyRef.collection("viewers").document(viewer.uid)
            db.runTransaction { tx ->
                val existingViewer = tx.get(viewerRef)
                val storySnap = tx.get(storyRef)
                if (!storySnap.exists()) return@runTransaction
                if (!existingViewer.exists()) {
                    val count = (storySnap.get("viewsCount") as? Number)?.toLong() ?: 0L
                    tx.set(
                        viewerRef,
                        mapOf(
                            "uid" to viewer.uid,
                            "displayName" to viewer.displayName.take(60).ifBlank { "Creator" },
                            "photoURL" to viewer.photoURL.take(500),
                            "viewedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(storyRef, mapOf("viewsCount" to count + 1L))
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking telemetry
            Result.success(Unit)
        }
    }

    fun observeStoryViewers(storyId: String): Flow<List<StoryViewer>> =
        db.collection("stories").document(storyId).collection("viewers")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(StoryViewer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.viewedAt?.toDate()?.time ?: 0L }
            }

    suspend fun sendNotification(
        recipientId: String,
        actor: UserProfile,
        type: String,
        title: String,
        body: String,
        href: String = "#home"
    ) {
        try {
            val id = makeSafeId("ntf")
            db.collection("notifications").document(id).set(
                mapOf(
                    "recipientId" to recipientId,
                    "actorId" to actor.uid,
                    "actorName" to actor.displayName.take(60),
                    "type" to type,
                    "title" to title.take(120),
                    "body" to body.take(300),
                    "href" to href.take(200),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking notification
        }
    }

    suspend fun markNotificationRead(id: String): Result<Unit> = try {
        db.collection("notifications").document(id).update(mapOf("read" to true)).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/$id")
        Result.failure(e)
    }

    suspend fun markAllNotificationsRead(ids: List<String>): Result<Unit> = try {
        val batch = db.batch()
        ids.take(400).forEach { id ->
            batch.update(db.collection("notifications").document(id), mapOf("read" to true))
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications")
        Result.failure(e)
    }
}
