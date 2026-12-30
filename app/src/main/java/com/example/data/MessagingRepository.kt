package com.example.data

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

class MessagingRepository(private val db: FirebaseFirestore) {

    fun observeMyConversations(uid: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("memberIds", uid)
            .limit(80)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.lastMessageAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L }
            }

    fun observePublicGroups(): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereEqualTo("type", "group")
            .whereEqualTo("visibility", "public")
            .limit(50)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.memberIds.size }
            }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        db.collection("conversations").document(conversationId).collection("messages")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    fun observeStickerPacks(): Flow<List<StickerPack>> =
        db.collection("stickerPacks")
            .snapshots()
            .map { snap ->
                val remote = snap.documents.mapNotNull {
                    it.toObject(StickerPack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                if (remote.isEmpty()) DEFAULT_STICKER_PACKS else DEFAULT_STICKER_PACKS + remote
            }

    fun observeMemberState(conversationId: String, uid: String): Flow<ConversationMemberState?> =
        db.collection("conversations").document(conversationId)
            .collection("members").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(ConversationMemberState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    suspend fun markConversationRead(conversationId: String, uid: String): Result<Unit> = try {
        db.collection("conversations").document(conversationId)
            .collection("members").document(uid)
            .set(
                mapOf(
                    "uid" to uid,
                    "unreadCount" to 0L,
                    "lastReadAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun incrementUnreadForOthers(
        conversationId: String,
        senderUid: String,
        memberIds: List<String>
    ) {
        try {
            val others = memberIds.filter { it != senderUid && it.isNotBlank() }.distinct().take(49)
            if (others.isEmpty()) return
            val batch = db.batch()
            val membersCol = db.collection("conversations").document(conversationId).collection("members")
            others.forEach { otherUid ->
                batch.set(
                    membersCol.document(otherUid),
                    mapOf(
                        "uid" to otherUid,
                        "unreadCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
            }
            batch.commit().await()
        } catch (_: Exception) {
            // Unread badge increment is best-effort and never blocks sending
        }
    }

    suspend fun getOrCreateDirectConversation(me: UserProfile, other: UserProfile): Result<String> {
        val sorted = listOf(me.uid, other.uid).sorted()
        val convId = "dm_${sorted[0]}_${sorted[1]}".take(128)
        val path = "conversations/$convId"
        return try {
            val ref = db.collection("conversations").document(convId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val meta = mapOf(
                    me.uid to mapOf(
                        "displayName" to me.displayName.take(60),
                        "username" to me.username.take(40),
                        "photoURL" to me.photoURL.take(500)
                    ),
                    other.uid to mapOf(
                        "displayName" to other.displayName.take(60),
                        "username" to other.username.take(40),
                        "photoURL" to other.photoURL.take(500)
                    )
                )
                ref.set(
                    mapOf(
                        "type" to "direct",
                        "visibility" to "private",
                        "createdBy" to me.uid,
                        "memberIds" to sorted,
                        "memberMeta" to meta,
                        "adminIds" to listOf(me.uid, other.uid),
                        "lastMessageText" to "",
                        "lastMessageType" to "text",
                        "lastMessageSenderId" to "",
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "archivedBy" to emptyList<String>(),
                        "mutedBy" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        creator: UserProfile,
        title: String,
        description: String,
        visibility: String,
        selectedMembers: List<UserProfile>,
        photoURL: String = ""
    ): Result<String> {
        val convId = makeSafeId("grp")
        val path = "conversations/$convId"
        return try {
            val memberList = (listOf(creator) + selectedMembers).distinctBy { it.uid }.take(50)
            val memberIds = memberList.map { it.uid }
            val memberMeta = memberList.associate { u ->
                u.uid to mapOf(
                    "displayName" to u.displayName.take(60),
                    "username" to u.username.take(40),
                    "photoURL" to u.photoURL.take(500)
                )
            }
            val cleanPhoto = photoURL.trim().take(500)
            db.collection("conversations").document(convId).set(
                mapOf(
                    "type" to "group",
                    "visibility" to if (visibility == "public") "public" else "private",
                    "title" to title.trim().take(80).ifBlank { "Group Chat" },
                    "description" to description.trim().take(300),
                    "photoURL" to cleanPhoto,
                    "createdBy" to creator.uid,
                    "memberIds" to memberIds,
                    "memberMeta" to memberMeta,
                    "adminIds" to listOf(creator.uid),
                    "lastMessageText" to "Group created",
                    "lastMessageType" to "system",
                    "lastMessageSenderId" to creator.uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "archivedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinPublicGroup(conv: Conversation, me: UserProfile): Result<Unit> {
        val path = "conversations/${conv.id}"
        return try {
            if (me.uid in conv.memberIds) return Result.success(Unit)
            val updatedIds = conv.memberIds + me.uid
            val updatedMeta = conv.memberMeta.toMutableMap().apply {
                put(
                    me.uid,
                    mapOf(
                        "displayName" to me.displayName.take(60),
                        "username" to me.username.take(40),
                        "photoURL" to me.photoURL.take(500)
                    )
                )
            }
            db.collection("conversations").document(conv.id).update(
                mapOf(
                    "memberIds" to updatedIds,
                    "memberMeta" to updatedMeta,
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

    suspend fun toggleArchive(conv: Conversation, uid: String): Result<Unit> = try {
        val next = if (uid in conv.archivedBy) conv.archivedBy - uid else conv.archivedBy + uid
        db.collection("conversations").document(conv.id).update(
            mapOf("archivedBy" to next, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/${conv.id}")
        Result.failure(e)
    }

    suspend fun toggleMute(conv: Conversation, uid: String): Result<Unit> = try {
        val next = if (uid in conv.mutedBy) conv.mutedBy - uid else conv.mutedBy + uid
        db.collection("conversations").document(conv.id).update(
            mapOf("mutedBy" to next, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/${conv.id}")
        Result.failure(e)
    }

    suspend fun sendTextMessage(
        conversationId: String,
        sender: UserProfile,
        text: String,
        viewOnce: Boolean = false,
        replyTo: ChatMessage? = null,
        memberIds: List<String> = emptyList()
    ): Result<Unit> {
        val msgId = makeSafeId("msg")
        val path = "conversations/$conversationId/messages/$msgId"
        return try {
            val clean = text.trim().take(4000)
            if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))

            val msgData = mutableMapOf<String, Any>(
                "conversationId" to conversationId,
                "senderId" to sender.uid,
                "senderName" to sender.displayName.take(60).ifBlank { "Creator" },
                "senderPhoto" to sender.photoURL.take(500),
                "type" to "text",
                "text" to if (viewOnce) "" else clean,
                "mediaUrl" to "",
                "viewOnce" to viewOnce,
                "consumed" to false,
                "deleted" to false,
                "pinned" to false,
                "edited" to false,
                "starredBy" to emptyList<String>(),
                "status" to "sent",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!viewOnce) {
                extractFirstUrl(clean)?.let { url ->
                    msgData["linkPreview"] = mapOf(
                        "url" to url.take(400),
                        "domain" to urlDomainLabel(url).take(80)
                    )
                }
            }
            if (replyTo != null) {
                msgData["replyToId"] = replyTo.id
                msgData["replyToSender"] = replyTo.senderName.take(60)
                msgData["replyToPreview"] = replyTo.text.ifBlank { replyTo.type }.take(200)
                msgData["replyToType"] = replyTo.type
            }
            val convRef = db.collection("conversations").document(conversationId)
            convRef.collection("messages").document(msgId).set(msgData).await()
            if (viewOnce) {
                convRef.collection("viewOncePayloads").document(msgId).set(
                    mapOf(
                        "conversationId" to conversationId,
                        "messageId" to msgId,
                        "senderId" to sender.uid,
                        "kind" to "text",
                        "text" to clean,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            convRef.update(
                mapOf(
                    "lastMessageText" to if (viewOnce) "View-once message" else clean.take(240),
                    "lastMessageType" to "text",
                    "lastMessageSenderId" to sender.uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (memberIds.isNotEmpty()) {
                incrementUnreadForOthers(conversationId, sender.uid, memberIds)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendImageMessage(
        conversationId: String,
        sender: UserProfile,
        mediaUrl: String,
        caption: String = "",
        mediaName: String = "Photo",
        mediaMime: String = "image/jpeg",
        mediaSize: Long = 0L,
        replyTo: ChatMessage? = null,
        memberIds: List<String> = emptyList()
    ): Result<Unit> {
        val msgId = makeSafeId("img")
        val path = "conversations/$conversationId/messages/$msgId"
        return try {
            val cleanUrl = mediaUrl.trim().take(600)
            if (cleanUrl.isEmpty()) return Result.failure(IllegalArgumentException("Image URL is required"))
            val cleanCaption = caption.trim().take(1000)

            val msgData = mutableMapOf<String, Any>(
                "conversationId" to conversationId,
                "senderId" to sender.uid,
                "senderName" to sender.displayName.take(60).ifBlank { "Creator" },
                "senderPhoto" to sender.photoURL.take(500),
                "type" to "image",
                "text" to cleanCaption,
                "mediaUrl" to cleanUrl,
                "mediaName" to mediaName.trim().take(160).ifBlank { "Photo" },
                "mediaMime" to mediaMime.trim().take(100).ifBlank { "image/jpeg" },
                "mediaSize" to mediaSize.coerceAtLeast(0L),
                "viewOnce" to false,
                "consumed" to false,
                "deleted" to false,
                "pinned" to false,
                "edited" to false,
                "starredBy" to emptyList<String>(),
                "status" to "sent",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (replyTo != null) {
                msgData["replyToId"] = replyTo.id
                msgData["replyToSender"] = replyTo.senderName.take(60)
                msgData["replyToPreview"] = replyTo.text.ifBlank { replyTo.type }.take(200)
                msgData["replyToType"] = replyTo.type
            }
            val convRef = db.collection("conversations").document(conversationId)
            convRef.collection("messages").document(msgId).set(msgData).await()
            val preview = if (cleanCaption.isNotBlank()) "Photo: $cleanCaption" else "Photo"
            convRef.update(
                mapOf(
                    "lastMessageText" to preview.take(240),
                    "lastMessageType" to "image",
                    "lastMessageSenderId" to sender.uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (memberIds.isNotEmpty()) {
                incrementUnreadForOthers(conversationId, sender.uid, memberIds)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMediaMessage(
        conversationId: String,
        sender: UserProfile,
        type: String,
        mediaUrl: String,
        caption: String = "",
        mediaName: String = "",
        mediaMime: String = "",
        mediaSize: Long = 0L,
        mediaDuration: Double = 0.0,
        replyTo: ChatMessage? = null,
        memberIds: List<String> = emptyList()
    ): Result<Unit> {
        val safeType = when (type.lowercase()) {
            "voice", "audio" -> "voice"
            "video" -> "video"
            "image" -> "image"
            else -> "file"
        }
        val msgId = makeSafeId(safeType.take(3))
        val path = "conversations/$conversationId/messages/$msgId"
        return try {
            val cleanUrl = mediaUrl.trim().take(600)
            if (cleanUrl.isEmpty()) return Result.failure(IllegalArgumentException("Attachment URL is required"))
            val cleanCaption = caption.trim().take(1000)
            val fallbackName = when (safeType) {
                "voice" -> "Voice message"
                "video" -> "Video"
                "image" -> "Photo"
                else -> "Document"
            }
            val msgData = mutableMapOf<String, Any>(
                "conversationId" to conversationId,
                "senderId" to sender.uid,
                "senderName" to sender.displayName.take(60).ifBlank { "Creator" },
                "senderPhoto" to sender.photoURL.take(500),
                "type" to safeType,
                "text" to cleanCaption,
                "mediaUrl" to cleanUrl,
                "mediaName" to mediaName.trim().take(160).ifBlank { fallbackName },
                "mediaMime" to mediaMime.trim().take(100),
                "mediaSize" to mediaSize.coerceAtLeast(0L),
                "mediaDuration" to mediaDuration.coerceAtLeast(0.0),
                "viewOnce" to false,
                "consumed" to false,
                "deleted" to false,
                "pinned" to false,
                "edited" to false,
                "starredBy" to emptyList<String>(),
                "status" to "sent",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (replyTo != null) {
                msgData["replyToId"] = replyTo.id
                msgData["replyToSender"] = replyTo.senderName.take(60)
                msgData["replyToPreview"] = replyTo.text.ifBlank { replyTo.type }.take(200)
                msgData["replyToType"] = replyTo.type
            }
            val convRef = db.collection("conversations").document(conversationId)
            convRef.collection("messages").document(msgId).set(msgData).await()
            val preview = when (safeType) {
                "voice" -> "Voice message"
                "video" -> if (cleanCaption.isNotBlank()) "Video: $cleanCaption" else "Video"
                "image" -> if (cleanCaption.isNotBlank()) "Photo: $cleanCaption" else "Photo"
                else -> "File: ${mediaName.ifBlank { "Attachment" }}"
            }
            convRef.update(
                mapOf(
                    "lastMessageText" to preview.take(240),
                    "lastMessageType" to safeType,
                    "lastMessageSenderId" to sender.uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (memberIds.isNotEmpty()) {
                incrementUnreadForOthers(conversationId, sender.uid, memberIds)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendStickerMessage(
        conversationId: String,
        sender: UserProfile,
        stickerId: String,
        emoji: String,
        label: String,
        color: String,
        memberIds: List<String> = emptyList()
    ): Result<Unit> {
        val msgId = makeSafeId("stk")
        val path = "conversations/$conversationId/messages/$msgId"
        return try {
            val convRef = db.collection("conversations").document(conversationId)
            convRef.collection("messages").document(msgId).set(
                mapOf(
                    "conversationId" to conversationId,
                    "senderId" to sender.uid,
                    "senderName" to sender.displayName.take(60),
                    "senderPhoto" to sender.photoURL.take(500),
                    "type" to "sticker",
                    "text" to emoji,
                    "stickerId" to stickerId.take(80),
                    "stickerLabel" to label.take(80),
                    "stickerColor" to color.take(40),
                    "viewOnce" to false,
                    "consumed" to false,
                    "deleted" to false,
                    "status" to "sent",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            convRef.update(
                mapOf(
                    "lastMessageText" to "$emoji $label".take(240),
                    "lastMessageType" to "sticker",
                    "lastMessageSenderId" to sender.uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (memberIds.isNotEmpty()) {
                incrementUnreadForOthers(conversationId, sender.uid, memberIds)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun shareInternalRef(
        conversationId: String,
        sender: UserProfile,
        refData: InternalRefData
    ): Result<Unit> {
        val msgId = makeSafeId("ref")
        val path = "conversations/$conversationId/messages/$msgId"
        return try {
            val convRef = db.collection("conversations").document(conversationId)
            convRef.collection("messages").document(msgId).set(
                mapOf(
                    "conversationId" to conversationId,
                    "senderId" to sender.uid,
                    "senderName" to sender.displayName.take(60),
                    "senderPhoto" to sender.photoURL.take(500),
                    "type" to "internal_ref",
                    "text" to refData.title.take(200),
                    "internalRef" to mapOf(
                        "kind" to refData.kind,
                        "id" to refData.id,
                        "title" to refData.title,
                        "subtitle" to refData.subtitle,
                        "path" to refData.path
                    ),
                    "viewOnce" to false,
                    "consumed" to false,
                    "deleted" to false,
                    "status" to "sent",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            convRef.update(
                mapOf(
                    "lastMessageText" to "Shared: ${refData.title}".take(240),
                    "lastMessageType" to "internal_ref",
                    "lastMessageSenderId" to sender.uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun consumeViewOnceText(
        conversationId: String,
        messageId: String,
        openerUid: String
    ): Result<String> {
        val path = "conversations/$conversationId/viewOncePayloads/$messageId"
        return try {
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(messageId)
            val payloadRef = convRef.collection("viewOncePayloads").document(messageId)
            val text = db.runTransaction { tx ->
                val msgSnap = tx.get(msgRef)
                if (msgSnap.getBoolean("consumed") == true) {
                    throw IllegalStateException("This view-once message has already been opened.")
                }
                val payloadSnap = tx.get(payloadRef)
                val revealedText = payloadSnap.getString("text") ?: "(Empty view-once message)"
                tx.update(
                    msgRef,
                    mapOf(
                        "consumed" to true,
                        "openedAt" to FieldValue.serverTimestamp(),
                        "openedBy" to openerUid,
                        "status" to "read",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.delete(payloadRef)
                revealedText
            }.await()
            Result.success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMessageReaction(
        conversationId: String,
        msg: ChatMessage,
        uid: String,
        emoji: String
    ): Result<Unit> = try {
        val updated = msg.reactions.toMutableMap()
        val list = updated[emoji]?.toMutableList() ?: mutableListOf()
        if (uid in list) list.remove(uid) else list.add(uid)
        if (list.isEmpty()) updated.remove(emoji) else updated[emoji] = list
        db.collection("conversations").document(conversationId)
            .collection("messages").document(msg.id)
            .update(mapOf("reactions" to updated, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/${msg.id}")
        Result.failure(e)
    }

    suspend fun togglePinMessage(conversationId: String, msg: ChatMessage): Result<Unit> = try {
        db.collection("conversations").document(conversationId)
            .collection("messages").document(msg.id)
            .update(mapOf("pinned" to !msg.pinned, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/${msg.id}")
        Result.failure(e)
    }

    suspend fun toggleStarMessage(conversationId: String, msg: ChatMessage, uid: String): Result<Unit> = try {
        val next = if (uid in msg.starredBy) msg.starredBy - uid else msg.starredBy + uid
        db.collection("conversations").document(conversationId)
            .collection("messages").document(msg.id)
            .update(mapOf("starredBy" to next, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/${msg.id}")
        Result.failure(e)
    }

    suspend fun editMessage(conversationId: String, messageId: String, newText: String): Result<Unit> = try {
        db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
            .update(
                mapOf(
                    "text" to newText.trim().take(4000),
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> = try {
        db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
            .update(
                mapOf(
                    "text" to "",
                    "deleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun markMessagesRead(conversationId: String, messageIds: List<String>): Result<Unit> {
        val ids = messageIds.distinct().take(50)
        if (ids.isEmpty()) return Result.success(Unit)
        val path = "conversations/$conversationId/messages"
        return try {
            val batch = db.batch()
            val msgsCol = db.collection("conversations").document(conversationId).collection("messages")
            ids.forEach { id ->
                batch.update(
                    msgsCol.document(id),
                    mapOf(
                        "status" to "read",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(
        conv: Conversation,
        title: String,
        description: String,
        visibility: String,
        photoURL: String? = null
    ): Result<Unit> {
        val path = "conversations/${conv.id}"
        return try {
            val updates = mutableMapOf<String, Any>(
                "title" to title.trim().take(80).ifBlank { "Group Chat" },
                "description" to description.trim().take(300),
                "visibility" to if (visibility == "public") "public" else "private",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoURL != null) {
                updates["photoURL"] = photoURL.trim().take(500)
            }
            db.collection("conversations").document(conv.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addGroupMembers(conv: Conversation, newMembers: List<UserProfile>): Result<Unit> {
        val path = "conversations/${conv.id}"
        return try {
            val toAdd = newMembers.filter { it.uid !in conv.memberIds }
            if (toAdd.isEmpty()) return Result.success(Unit)
            val updatedIds = (conv.memberIds + toAdd.map { it.uid }).distinct().take(50)
            val updatedMeta = conv.memberMeta.toMutableMap().apply {
                toAdd.forEach { u ->
                    put(
                        u.uid,
                        mapOf(
                            "displayName" to u.displayName.take(60),
                            "username" to u.username.take(40),
                            "photoURL" to u.photoURL.take(500)
                        )
                    )
                }
            }
            db.collection("conversations").document(conv.id).update(
                mapOf(
                    "memberIds" to updatedIds,
                    "memberMeta" to updatedMeta,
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

    suspend fun removeGroupMember(conv: Conversation, targetUid: String): Result<Unit> {
        val path = "conversations/${conv.id}"
        return try {
            val updatedIds = conv.memberIds.filter { it != targetUid }
            if (updatedIds.isEmpty()) {
                return Result.failure(IllegalStateException("A group must keep at least one member."))
            }
            val updatedAdmins = conv.adminIds.filter { it != targetUid }.ifEmpty { listOf(updatedIds.first()) }
            val updatedMeta = conv.memberMeta.toMutableMap().apply { remove(targetUid) }
            db.collection("conversations").document(conv.id).update(
                mapOf(
                    "memberIds" to updatedIds,
                    "memberMeta" to updatedMeta,
                    "adminIds" to updatedAdmins,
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

    suspend fun leaveGroup(conv: Conversation, myUid: String): Result<Unit> {
        val path = "conversations/${conv.id}"
        return try {
            val updatedIds = conv.memberIds.filter { it != myUid }
            if (updatedIds.isEmpty()) {
                return Result.failure(IllegalStateException("You are the last member in this group."))
            }
            val updatedAdmins = conv.adminIds.filter { it != myUid }.ifEmpty { listOf(updatedIds.first()) }
            db.collection("conversations").document(conv.id).update(
                mapOf(
                    "memberIds" to updatedIds,
                    "adminIds" to updatedAdmins,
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

    suspend fun toggleGroupAdmin(conv: Conversation, targetUid: String): Result<Unit> {
        val path = "conversations/${conv.id}"
        return try {
            if (targetUid !in conv.memberIds) {
                return Result.failure(IllegalStateException("User is not a member of this group."))
            }
            val currentAdmins = conv.adminIds
            val updatedAdmins = if (targetUid in currentAdmins) {
                if (currentAdmins.size <= 1) {
                    return Result.failure(IllegalStateException("A group must keep at least one admin."))
                }
                currentAdmins.filter { it != targetUid }
            } else {
                (currentAdmins + targetUid).distinct().take(20)
            }
            db.collection("conversations").document(conv.id).update(
                mapOf(
                    "adminIds" to updatedAdmins,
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
}
