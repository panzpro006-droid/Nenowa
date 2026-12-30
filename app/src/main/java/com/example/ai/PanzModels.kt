package com.example.ai

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

val PANZ_RESPONSE_STYLES = listOf(
    "normal" to "Normal",
    "professional" to "Professional",
    "friendly" to "Friendly",
    "creative" to "Creative",
    "detailed" to "Detailed",
    "simple" to "Simple"
)

val PANZ_LANGUAGES = listOf(
    "auto" to "Auto",
    "English" to "English",
    "Acholi" to "Acholi",
    "Luo" to "Luo",
    "Swahili" to "Swahili",
    "French" to "French",
    "Arabic" to "Arabic"
)

val PANZ_IMAGE_STYLES = listOf(
    "Photorealistic",
    "Cinematic",
    "3D render",
    "Anime",
    "Illustration",
    "Cartoon",
    "Professional photography",
    "Digital art",
    "Product photography"
)

val PANZ_ASPECT_RATIOS = listOf("1:1", "16:9", "9:16", "4:5", "3:2")

val PANZ_PROMPT_TOOLS = listOf(
    "Improve" to "Improve prompt",
    "Expand" to "Expand prompt",
    "Shorten" to "Shorten prompt",
    "Rewrite" to "Rewrite prompt",
    "Translate" to "Translate prompt",
    "Image" to "Image prompt",
    "Video" to "Video prompt",
    "Music" to "Music prompt",
    "Website" to "Website prompt",
    "App" to "App prompt",
    "Ad" to "Ad prompt",
    "Story" to "Story prompt",
    "Coding" to "Coding prompt"
)

@Keep
@IgnoreExtraProperties
data class PanzConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New conversation",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val style: String = "normal",
    val language: String = "auto",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val summary: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PanzMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val attachmentType: String = "",
    val attachmentName: String = "",
    val attachmentMime: String = "",
    val imageUrl: String = "",
    val modelUsed: String = "",
    val favorite: Boolean = false,
    @get:PropertyName("isError")
    @PropertyName("isError")
    val isError: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PanzGeneratedImage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val refinedPrompt: String = "",
    val style: String = "Photorealistic",
    val aspectRatio: String = "1:1",
    val localPath: String = "",
    val remoteUrl: String = "",
    val modelUsed: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PanzPromptRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tool: String = "Improve",
    val originalPrompt: String = "",
    val improvedPrompt: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PanzUsageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayKey: String = "",
    val chatTurns: Long = 0L,
    val imageGenerations: Long = 0L,
    val promptImprovements: Long = 0L,
    val voiceRequests: Long = 0L,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PanzUserPreferences(
    val userId: String = "",
    val responseStyle: String = "normal",
    val language: String = "auto",
    val ttsVoice: String = "",
    val ttsSpeed: Double = 1.0,
    val autoSpeak: Boolean = false,
    val updatedAt: Timestamp? = null
)

data class PanzAdminConfig(
    val enabled: Boolean = true,
    val chatEnabled: Boolean = true,
    val imageGenEnabled: Boolean = true,
    val promptEngineerEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val multimodalEnabled: Boolean = true,
    val primaryChatModel: String = "gemini-4-hydrogen",
    val fallbackChatModel: String = "gemini-3.5-flash-lite",
    val imageModel: String = "gemini-nano-banana-2.1",
    val dailyChatLimit: Int = 100,
    val dailyImageLimit: Int = 20,
    val safetyNotice: String = "PANZ AI answers with Firebase AI Logic (Gemini). Avoid sharing sensitive passwords or financial PINs."
)

data class PanzAttachmentPayload(
    val uriString: String,
    val name: String,
    val mimeType: String,
    val kind: String, // "image", "pdf", "text", "audio", "video"
    val sizeBytes: Long,
    val bytes: ByteArray? = null,
    val textContent: String? = null
)
