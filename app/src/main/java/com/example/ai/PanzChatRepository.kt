package com.example.ai

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val REPO_TAG = "PanzChatRepository"

class PanzChatRepository(
    private val firestore: FirebaseFirestore,
    private val appContext: Context
) {
    private val conversationsCol get() = firestore.collection("ai_conversations")
    private val imagesCol get() = firestore.collection("ai_generated_images")
    private val promptsCol get() = firestore.collection("ai_prompt_history")
    private val usageCol get() = firestore.collection("ai_usage_records")
    private val prefsCol get() = firestore.collection("ai_user_preferences")
    private val adminDoc get() = firestore.collection("platformSettings").document("panz_ai")

    private fun currentDayKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun observeConversations(userId: String): Flow<List<PanzConversation>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = conversationsCol
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(REPO_TAG, "observeConversations failed", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching { doc.toObject(PanzConversation::class.java)?.copy(id = doc.id) }.getOrNull()
                }.sortedWith(
                    compareByDescending<PanzConversation> { it.pinned }
                        .thenByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                )
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeMessages(conversationId: String, userId: String): Flow<List<PanzMessage>> = callbackFlow {
        if (conversationId.isBlank() || userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = conversationsCol.document(conversationId)
            .collection("ai_messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(REPO_TAG, "observeMessages failed", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching { doc.toObject(PanzMessage::class.java)?.copy(id = doc.id) }.getOrNull()
                }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeGeneratedImages(userId: String): Flow<List<PanzGeneratedImage>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = imagesCol
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(REPO_TAG, "observeGeneratedImages failed", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching { doc.toObject(PanzGeneratedImage::class.java)?.copy(id = doc.id) }.getOrNull()
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observePromptHistory(userId: String): Flow<List<PanzPromptRecord>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = promptsCol
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(REPO_TAG, "observePromptHistory failed", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching { doc.toObject(PanzPromptRecord::class.java)?.copy(id = doc.id) }.getOrNull()
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeTodayUsage(userId: String): Flow<PanzUsageRecord> = callbackFlow {
        if (userId.isBlank()) {
            trySend(PanzUsageRecord(dayKey = currentDayKey()))
            close()
            return@callbackFlow
        }
        val dayKey = currentDayKey()
        val docId = "${userId}_$dayKey"
        val listener = usageCol.document(docId).addSnapshotListener { snap, error ->
            if (error != null) {
                Log.e(REPO_TAG, "observeTodayUsage failed", error)
                trySend(PanzUsageRecord(userId = userId, dayKey = dayKey))
                return@addSnapshotListener
            }
            val rec = snap?.toObject(PanzUsageRecord::class.java)?.copy(id = docId)
                ?: PanzUsageRecord(id = docId, userId = userId, dayKey = dayKey)
            trySend(rec)
        }
        awaitClose { listener.remove() }
    }

    fun observeAggregateUsageForAdmin(): Flow<List<PanzUsageRecord>> = callbackFlow {
        val listener = usageCol.limit(100).addSnapshotListener { snap, error ->
            if (error != null) {
                Log.e(REPO_TAG, "observeAggregateUsageForAdmin failed", error)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents.orEmpty().mapNotNull { doc ->
                runCatching { doc.toObject(PanzUsageRecord::class.java)?.copy(id = doc.id) }.getOrNull()
            }.sortedByDescending { it.dayKey }
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    fun observePreferences(userId: String): Flow<PanzUserPreferences> = callbackFlow {
        if (userId.isBlank()) {
            trySend(PanzUserPreferences())
            close()
            return@callbackFlow
        }
        val listener = prefsCol.document(userId).addSnapshotListener { snap, error ->
            if (error != null) {
                Log.e(REPO_TAG, "observePreferences failed", error)
                trySend(PanzUserPreferences(userId = userId))
                return@addSnapshotListener
            }
            val prefs = snap?.toObject(PanzUserPreferences::class.java)?.copy(userId = userId)
                ?: PanzUserPreferences(userId = userId)
            trySend(prefs)
        }
        awaitClose { listener.remove() }
    }

    fun observeAdminConfig(): Flow<PanzAdminConfig> = callbackFlow {
        val listener = adminDoc.addSnapshotListener { snap, error ->
            if (error != null) {
                Log.e(REPO_TAG, "observeAdminConfig failed", error)
                trySend(PanzAdminConfig())
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(PanzAdminConfig())
                return@addSnapshotListener
            }
            trySend(
                PanzAdminConfig(
                    enabled = snap.getBoolean("enabled") ?: true,
                    chatEnabled = snap.getBoolean("chatEnabled") ?: true,
                    imageGenEnabled = snap.getBoolean("imageGenEnabled") ?: true,
                    promptEngineerEnabled = snap.getBoolean("promptEngineerEnabled") ?: true,
                    voiceEnabled = snap.getBoolean("voiceEnabled") ?: true,
                    multimodalEnabled = snap.getBoolean("multimodalEnabled") ?: true,
                    primaryChatModel = snap.getString("primaryChatModel") ?: "gemini-4-hydrogen",
                    fallbackChatModel = snap.getString("fallbackChatModel") ?: "gemini-3.5-flash-lite",
                    imageModel = snap.getString("imageModel") ?: "gemini-nano-banana-2.1",
                    dailyChatLimit = (snap.getLong("dailyChatLimit") ?: 100L).toInt().coerceIn(5, 1000),
                    dailyImageLimit = (snap.getLong("dailyImageLimit") ?: 20L).toInt().coerceIn(1, 200),
                    safetyNotice = snap.getString("safetyNotice")
                        ?: "PANZ AI answers with Firebase AI Logic (Gemini). Avoid sharing sensitive passwords or financial PINs."
                )
            )
        }
        awaitClose { listener.remove() }
    }

    suspend fun createConversation(
        userId: String,
        title: String,
        style: String,
        language: String
    ): Result<String> = runCatching {
        val ref = conversationsCol.document()
        val normalizedStyle = style.lowercase().takeIf { s -> PANZ_RESPONSE_STYLES.any { it.first == s } } ?: "normal"
        val data = hashMapOf(
            "userId" to userId,
            "title" to title.trim().take(80).ifBlank { "New conversation" },
            "pinned" to false,
            "archived" to false,
            "style" to normalizedStyle,
            "language" to language.ifBlank { "auto" },
            "lastMessagePreview" to "",
            "messageCount" to 0L,
            "summary" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(data).await()
        ref.id
    }

    suspend fun updateConversation(
        conversationId: String,
        updates: Map<String, Any>
    ): Result<Unit> = runCatching {
        val mutable = HashMap<String, Any>(updates)
        mutable["updatedAt"] = FieldValue.serverTimestamp()
        conversationsCol.document(conversationId).update(mutable).await()
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> = runCatching {
        val msgs = conversationsCol.document(conversationId).collection("ai_messages").get().await()
        val batch = firestore.batch()
        msgs.documents.forEach { batch.delete(it.reference) }
        batch.delete(conversationsCol.document(conversationId))
        batch.commit().await()
    }

    suspend fun addMessage(
        conversationId: String,
        userId: String,
        role: String,
        text: String,
        attachmentType: String = "",
        attachmentName: String = "",
        attachmentMime: String = "",
        modelUsed: String = "",
        isError: Boolean = false
    ): Result<String> = runCatching {
        val ref = conversationsCol.document(conversationId).collection("ai_messages").document()
        val payload = hashMapOf(
            "conversationId" to conversationId,
            "userId" to userId,
            "role" to role,
            "text" to text,
            "attachmentType" to attachmentType,
            "attachmentName" to attachmentName,
            "attachmentMime" to attachmentMime,
            "imageUrl" to "",
            "modelUsed" to modelUsed,
            "favorite" to false,
            "isError" to isError,
            "createdAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
        conversationsCol.document(conversationId).update(
            mapOf(
                "lastMessagePreview" to text.replace('\n', ' ').trim().take(120),
                "messageCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        ref.id
    }

    suspend fun updateMessageText(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit> = runCatching {
        conversationsCol.document(conversationId)
            .collection("ai_messages")
            .document(messageId)
            .update("text", newText)
            .await()
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> = runCatching {
        conversationsCol.document(conversationId)
            .collection("ai_messages")
            .document(messageId)
            .delete()
            .await()
    }

    suspend fun toggleFavoriteMessage(
        conversationId: String,
        messageId: String,
        favorite: Boolean
    ): Result<Unit> = runCatching {
        conversationsCol.document(conversationId)
            .collection("ai_messages")
            .document(messageId)
            .update("favorite", favorite)
            .await()
    }

    suspend fun saveGeneratedImageLocalAndRecord(
        userId: String,
        prompt: String,
        refinedPrompt: String,
        style: String,
        aspectRatio: String,
        modelUsed: String,
        bitmap: Bitmap
    ): Result<PanzGeneratedImage> = runCatching {
        val localFile = withContext(Dispatchers.IO) {
            val dir = File(appContext.filesDir, "panz_images").apply { mkdirs() }
            val file = File(dir, "panz_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file
        }
        val ref = imagesCol.document()
        val payload = hashMapOf(
            "userId" to userId,
            "prompt" to prompt.trim().take(1000),
            "refinedPrompt" to refinedPrompt.trim().take(1500),
            "style" to style,
            "aspectRatio" to aspectRatio,
            "localPath" to localFile.absolutePath,
            "remoteUrl" to "",
            "modelUsed" to modelUsed,
            "createdAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
        PanzGeneratedImage(
            id = ref.id,
            userId = userId,
            prompt = prompt,
            refinedPrompt = refinedPrompt,
            style = style,
            aspectRatio = aspectRatio,
            localPath = localFile.absolutePath,
            modelUsed = modelUsed
        )
    }

    suspend fun deleteGeneratedImage(image: PanzGeneratedImage): Result<Unit> = runCatching {
        imagesCol.document(image.id).delete().await()
        withContext(Dispatchers.IO) {
            if (image.localPath.isNotBlank()) {
                runCatching { File(image.localPath).delete() }
            }
        }
    }

    suspend fun saveImageToGallery(localPath: String, displayName: String): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(localPath)
            require(source.exists()) { "Image file no longer exists on device." }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PANZ_AI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = appContext.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create gallery entry.")
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Unable to write image to gallery.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share with"))
    }

    fun shareImage(context: Context, localPath: String, caption: String) {
        val file = File(localPath)
        if (!file.exists()) {
            shareText(context, "PANZ AI Prompt", caption)
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share PANZ AI Image"))
        }.onFailure {
            shareText(context, "PANZ AI Prompt", caption)
        }
    }

    suspend fun savePromptRecord(
        userId: String,
        tool: String,
        originalPrompt: String,
        improvedPrompt: String
    ): Result<String> = runCatching {
        val ref = promptsCol.document()
        ref.set(
            hashMapOf(
                "userId" to userId,
                "tool" to tool,
                "originalPrompt" to originalPrompt.trim().take(2000),
                "improvedPrompt" to improvedPrompt.trim().take(4000),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        ref.id
    }

    suspend fun deletePromptRecord(recordId: String): Result<Unit> = runCatching {
        promptsCol.document(recordId).delete().await()
    }

    /**
     * Increment usage counters strictly AFTER a successful generation.
     * Never call on failed or cancelled attempts.
     */
    suspend fun incrementUsage(
        userId: String,
        chatTurns: Long = 0L,
        imageGenerations: Long = 0L,
        promptImprovements: Long = 0L,
        voiceRequests: Long = 0L
    ): Result<Unit> = runCatching {
        val dayKey = currentDayKey()
        val ref = usageCol.document("${userId}_$dayKey")
        ref.set(
            hashMapOf(
                "userId" to userId,
                "dayKey" to dayKey,
                "chatTurns" to FieldValue.increment(chatTurns),
                "imageGenerations" to FieldValue.increment(imageGenerations),
                "promptImprovements" to FieldValue.increment(promptImprovements),
                "voiceRequests" to FieldValue.increment(voiceRequests),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
    }

    suspend fun savePreferences(userId: String, prefs: PanzUserPreferences): Result<Unit> = runCatching {
        prefsCol.document(userId).set(
            hashMapOf(
                "userId" to userId,
                "responseStyle" to prefs.responseStyle.lowercase(),
                "language" to prefs.language,
                "ttsVoice" to prefs.ttsVoice,
                "ttsSpeed" to prefs.ttsSpeed.coerceIn(0.6, 2.0),
                "autoSpeak" to prefs.autoSpeak,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
    }

    suspend fun saveAdminConfig(config: PanzAdminConfig): Result<Unit> = runCatching {
        adminDoc.set(
            hashMapOf(
                "enabled" to config.enabled,
                "chatEnabled" to config.chatEnabled,
                "imageGenEnabled" to config.imageGenEnabled,
                "promptEngineerEnabled" to config.promptEngineerEnabled,
                "voiceEnabled" to config.voiceEnabled,
                "multimodalEnabled" to config.multimodalEnabled,
                "primaryChatModel" to config.primaryChatModel.trim().ifBlank { "gemini-4-hydrogen" },
                "fallbackChatModel" to config.fallbackChatModel.trim().ifBlank { "gemini-3.5-flash-lite" },
                "imageModel" to config.imageModel.trim().ifBlank { "gemini-nano-banana-2.1" },
                "dailyChatLimit" to config.dailyChatLimit.coerceIn(5, 1000),
                "dailyImageLimit" to config.dailyImageLimit.coerceIn(1, 200),
                "safetyNotice" to config.safetyNotice.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
    }
}
