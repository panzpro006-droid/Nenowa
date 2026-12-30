package com.example.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AdminAndEcosystemRepository(private val db: FirebaseFirestore) {

    fun observeEcosystemItems(): Flow<List<EcosystemItem>> =
        db.collection("ecosystemItems")
            .limit(120)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(EcosystemItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeMyMemberships(uid: String): Flow<Set<String>> =
        db.collection("memberships")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.getString("itemId") }.toSet()
            }

    fun observeReports(isAdmin: Boolean, uid: String): Flow<List<ReportRecord>> {
        val query = if (isAdmin) {
            db.collection("reports").limit(100)
        } else {
            db.collection("reports").whereEqualTo("reporterId", uid).limit(50)
        }
        return query.snapshots().map { snap ->
            snap.documents
                .mapNotNull { it.toObject(ReportRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    fun observeOrders(isAdmin: Boolean, uid: String): Flow<List<OrderRecord>> {
        val query = if (isAdmin) {
            db.collection("orders").limit(100)
        } else {
            db.collection("orders").whereEqualTo("buyerId", uid).limit(50)
        }
        return query.snapshots().map { snap ->
            snap.documents
                .mapNotNull { it.toObject(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    fun observeAuditLogs(): Flow<List<AuditLogRecord>> =
        db.collection("auditLogs")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(AuditLogRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    suspend fun createEcosystemItem(
        author: UserProfile,
        category: String,
        title: String,
        subtitle: String,
        description: String,
        priceUGX: Long?,
        imageURL: String = ""
    ): Result<Unit> {
        val id = makeSafeId("eco")
        val path = "ecosystemItems/$id"
        return try {
            val validCat = if (category in listOf("communities", "opportunities", "agriculture", "learning", "events", "marketplace")) category else "communities"
            val cleanTitle = title.trim().take(120)
            if (cleanTitle.length < 2) return Result.failure(IllegalArgumentException("Title must be at least 2 characters"))
            val cleanImage = imageURL.trim().take(500)
            val data = mutableMapOf<String, Any>(
                "category" to validCat,
                "title" to cleanTitle,
                "subtitle" to subtitle.trim().take(240),
                "description" to description.trim().take(1500),
                "authorId" to author.uid,
                "authorName" to author.displayName.take(60).ifBlank { "Creator" },
                "membersCount" to 1L,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (priceUGX != null && priceUGX >= 0L) {
                data["priceUGX"] = priceUGX
            }
            if (cleanImage.isNotEmpty()) {
                data["imageURL"] = cleanImage
            }
            db.collection("ecosystemItems").document(id).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEcosystemItem(itemId: String): Result<Unit> {
        val cleanId = itemId.trim()
        if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("Invalid listing ID"))
        val path = "ecosystemItems/$cleanId"
        return try {
            db.collection("ecosystemItems").document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMembership(uid: String, item: EcosystemItem, joined: Boolean): Result<Unit> {
        val id = "${uid}_${item.id}".take(128)
        val path = "memberships/$id"
        return try {
            val ref = db.collection("memberships").document(id)
            if (joined) {
                ref.delete().await()
                try {
                    db.collection("ecosystemItems").document(item.id).update(
                        mapOf("membersCount" to FieldValue.increment(-1L))
                    ).await()
                } catch (_: Exception) {
                }
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "category" to item.category,
                        "itemId" to item.id,
                        "itemTitle" to item.title.take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                try {
                    db.collection("ecosystemItems").document(item.id).update(
                        mapOf("membersCount" to FieldValue.increment(1L))
                    ).await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(buyerId: String, item: EcosystemItem): Result<Unit> {
        val id = makeSafeId("ord")
        val path = "orders/$id"
        return try {
            db.collection("orders").document(id).set(
                mapOf(
                    "buyerId" to buyerId,
                    "itemId" to item.id,
                    "itemTitle" to item.title.take(120),
                    "amountUGX" to (item.priceUGX ?: 0L).coerceAtLeast(0L),
                    "status" to "pending_provider",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reporterId: String,
        targetType: String,
        targetId: String,
        reason: String
    ): Result<Unit> {
        val id = makeSafeId("rpt")
        val path = "reports/$id"
        return try {
            val validType = if (targetType in listOf("post", "user", "message", "comment", "live_stream", "story")) targetType else "post"
            val cleanReason = reason.trim().take(400).ifBlank { "Flagged by user for review" }
            db.collection("reports").document(id).set(
                mapOf(
                    "reporterId" to reporterId,
                    "targetType" to validType,
                    "targetId" to targetId.take(128),
                    "reason" to cleanReason,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ---- Admin Mutations ----

    suspend fun adminWriteSetting(actor: UserProfile, key: String, value: String): Result<Unit> {
        val path = "platformSettings/$key"
        return try {
            db.collection("platformSettings").document(key).set(
                mapOf(
                    "key" to key,
                    "value" to value,
                    "updatedBy" to actor.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actor, "update_setting", "platformSettings", key, "Updated $key")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUser(
        actor: UserProfile,
        targetUid: String,
        verified: Boolean,
        suspended: Boolean,
        role: String
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            db.collection("users").document(targetUid).update(
                mapOf(
                    "verified" to verified,
                    "suspended" to suspended,
                    "role" to role,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actor, "update_user", "user", targetUid, "role=$role verified=$verified suspended=$suspended")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetPostStatus(actor: UserProfile, postId: String, status: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            db.collection("posts").document(postId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actor, "moderate_post", "post", postId, "status=$status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateReportStatus(actor: UserProfile, reportId: String, status: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            db.collection("reports").document(reportId).update(mapOf("status" to status)).await()
            logAudit(actor, "resolve_report", "report", reportId, "status=$status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateOrderStatus(actor: UserProfile, orderId: String, status: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            db.collection("orders").document(orderId).update(mapOf("status" to status)).await()
            logAudit(actor, "update_order", "order", orderId, "status=$status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminPublishStickerPack(actor: UserProfile, name: String, emoji: String, label: String): Result<Unit> {
        val id = makeSafeId("pack")
        val path = "stickerPacks/$id"
        return try {
            db.collection("stickerPacks").document(id).set(
                mapOf(
                    "name" to name.trim().take(60),
                    "description" to "Published by ${actor.displayName}",
                    "stickers" to listOf(
                        mapOf(
                            "id" to makeSafeId("s"),
                            "emoji" to emoji.trim().ifBlank { "✨" },
                            "label" to label.trim().ifBlank { "Vibe" }.take(30),
                            "bg" to "#7b22f5"
                        )
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actor, "publish_sticker_pack", "stickerPacks", id, name)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminBroadcastNotification(
        actor: UserProfile,
        recipientIds: List<String>,
        title: String,
        body: String
    ): Result<Unit> = try {
        val batch = db.batch()
        recipientIds.distinct().take(100).forEach { uid ->
            val id = makeSafeId("ntf")
            batch.set(
                db.collection("notifications").document(id),
                mapOf(
                    "recipientId" to uid,
                    "actorId" to actor.uid,
                    "actorName" to actor.displayName.take(60),
                    "type" to "broadcast",
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(300),
                    "href" to "#home",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        logAudit(actor, "broadcast", "notifications", "all", "Sent to ${recipientIds.size} users: $title")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "notifications")
        Result.failure(e)
    }

    private suspend fun logAudit(
        actor: UserProfile,
        action: String,
        targetType: String,
        targetId: String,
        details: String
    ) {
        try {
            val id = makeSafeId("aud")
            db.collection("auditLogs").document(id).set(
                mapOf(
                    "actorId" to actor.uid,
                    "actorName" to actor.displayName.take(60),
                    "action" to action.take(120),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128),
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }
}
