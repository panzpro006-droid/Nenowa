package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "PanzAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val MAX_CONTEXT_MESSAGES = 16

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class PanzStreamResult(
    val fullText: String,
    val modelUsed: String
)

data class PanzImageGenResult(
    val bitmap: Bitmap,
    val modelUsed: String
)

/**
 * Provider abstraction wrapping Firebase AI Logic (Gemini) with App Check attestation,
 * explicit thinkingConfig, split-timeout transient failover, multimodal inputs,
 * streaming chat, prompt engineering, and image generation/editing.
 */
class PanzAiEngine {

    private var cachedPrimaryChatKey: String = ""
    private var cachedFallbackChatKey: String = ""
    private var cachedPrimaryModel: GenerativeModel? = null
    private var cachedFallbackModel: GenerativeModel? = null

    private fun buildSystemInstruction(style: String, language: String): Content {
        val styleRule = when (style.lowercase()) {
            "professional" -> "Use a crisp, executive, well-structured, and authoritative tone."
            "friendly" -> "Use a warm, encouraging, approachable, conversational tone."
            "creative" -> "Use vivid, imaginative, expressive ideas while staying genuinely useful."
            "detailed" -> "Give thorough, step-by-step explanations with examples and nuance."
            "simple" -> "Explain clearly in short sentences and everyday words so anyone can follow."
            else -> "Balance clarity, warmth, brevity, and practical usefulness."
        }
        val languageRule = when (language.lowercase()) {
            "auto", "" -> "Reply in the same language the user writes in."
            else -> "Prefer responding in $language unless the user explicitly asks for another language."
        }
        val text = """
            You are PANZ AI — "Think. Create. Discover." — the built-in intelligent assistant inside Nenowa.
            Style guideline: $styleRule
            Language guideline: $languageRule
            Formatting: Use clean Markdown (headings, bullet lists, bold emphasis, tables, and fenced code blocks with language tags) when helpful.
            Honesty: Be transparent about limitations. Never invent URLs, real-time facts you cannot verify, or fake media results.
            Safety: Decline harmful, deceptive, or illegal requests politely and remind users not to paste passwords or financial PINs.
        """.trimIndent()
        return content { text(text) }
    }

    private fun resolveThinkingLevelForModel(modelName: String, isFallback: Boolean): ThinkingLevel {
        // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400.
        return if (modelName.contains("flash-lite", ignoreCase = true) || isFallback && !modelName.contains("hydrogen", ignoreCase = true) && !modelName.contains("3.8-flash", ignoreCase = true)) {
            ThinkingLevel.MINIMAL
        } else {
            ThinkingLevel.LOW
        }
    }

    private fun getPrimaryChatModel(modelName: String, style: String, language: String): GenerativeModel {
        val key = "$modelName|$style|$language"
        if (cachedPrimaryModel != null && cachedPrimaryChatKey == key) return cachedPrimaryModel!!
        val model = Firebase.ai.generativeModel(
            modelName = modelName.ifBlank { "gemini-4-hydrogen" },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = resolveThinkingLevelForModel(modelName, isFallback = false)
                }
            },
            systemInstruction = buildSystemInstruction(style, language)
        )
        cachedPrimaryChatKey = key
        cachedPrimaryModel = model
        return model
    }

    private fun getFallbackChatModel(modelName: String, style: String, language: String): GenerativeModel {
        val key = "$modelName|$style|$language"
        if (cachedFallbackModel != null && cachedFallbackChatKey == key) return cachedFallbackModel!!
        val model = Firebase.ai.generativeModel(
            modelName = modelName.ifBlank { "gemini-3.5-flash-lite" },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = resolveThinkingLevelForModel(modelName, isFallback = true)
                }
            },
            systemInstruction = buildSystemInstruction(style, language)
        )
        cachedFallbackChatKey = key
        cachedFallbackModel = model
        return model
    }

    private val defaultPromptPrimary by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = content {
                text(
                    "You are the PANZ AI Prompt Engineer inside Nenowa. Rewrite and upgrade user ideas " +
                        "into clear, actionable, high-impact prompts. Return ONLY the final upgraded prompt " +
                        "ready to copy and paste — no extra preamble unless a brief structured layout improves the prompt itself."
                )
            }
        )
    }

    private val defaultPromptFallback by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = content {
                text(
                    "You are the PANZ AI Prompt Engineer inside Nenowa. Rewrite and upgrade user ideas " +
                        "into clear, actionable, high-impact prompts. Return ONLY the final upgraded prompt " +
                        "ready to copy and paste — no extra preamble unless a brief structured layout improves the prompt itself."
                )
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        primaryName: String,
        fallback: GenerativeModel,
        fallbackName: String,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $fallbackName", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model $primaryName hit transient error; failing over to $fallbackName", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackName) }
    }

    suspend fun streamChatReply(
        historyMessages: List<PanzMessage>,
        userText: String,
        attachment: PanzAttachmentPayload?,
        style: String,
        language: String,
        config: PanzAdminConfig,
        onDelta: (accumulatedText: String) -> Unit
    ): Result<PanzStreamResult> {
        return try {
            val primaryName = config.primaryChatModel.ifBlank { "gemini-4-hydrogen" }
            val fallbackName = config.fallbackChatModel.ifBlank { "gemini-3.5-flash-lite" }
            val primary = getPrimaryChatModel(primaryName, style, language)
            val fallback = getFallbackChatModel(fallbackName, style, language)

            // Keep recent turns only to manage context window cleanly
            val trimmedHistory = historyMessages
                .filter { !it.isError && it.text.isNotBlank() }
                .takeLast(MAX_CONTEXT_MESSAGES)
                .map { msg ->
                    val role = if (msg.role == "model" || msg.role == "assistant") "model" else "user"
                    content(role) { text(msg.text) }
                }

            val userContent = buildMultimodalContent(userText, attachment)

            val result = runWithFallback(primary, primaryName, fallback, fallbackName) { model, usedName ->
                val chat = model.startChat(history = trimmedHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onDelta(accumulated.toString())
                    }
                }
                PanzStreamResult(accumulated.toString(), usedName)
            }

            if (result.fullText.isBlank()) {
                Result.failure(IllegalStateException("PANZ AI returned an empty response. Please try again."))
            } else {
                Result.success(result)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "PANZ chat timed out after fallback", e)
            Result.failure(IllegalStateException("Request timed out. Please check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "PANZ chat generation failed", e)
            Result.failure(IllegalStateException(formatReadableError(e)))
        }
    }

    suspend fun improvePrompt(
        tool: String,
        idea: String,
        targetLanguage: String,
        onDelta: (String) -> Unit
    ): Result<PanzStreamResult> {
        return try {
            val instruction = when (tool.lowercase()) {
                "improve" -> "Polish and strengthen this prompt with clear context, constraints, tone, and expected output format."
                "expand" -> "Expand this short prompt into a rich, detailed, multi-part prompt with specific quality criteria."
                "shorten" -> "Condense this prompt into a punchy, concise version without losing its core intent."
                "rewrite" -> "Rewrite this prompt from a clearer, fresher angle for better AI results."
                "translate" -> "Translate and culturally adapt this prompt into ${if (targetLanguage == "auto") "English" else targetLanguage} while preserving exact intent."
                "image" -> "Transform this idea into a vivid visual image-generation prompt describing subject, setting, lighting, composition, lens/camera mood, and style."
                "video" -> "Turn this idea into a cinematic video-generation prompt specifying scenes, camera movement, lighting, pacing, and sound mood."
                "music" -> "Turn this idea into a detailed music/song prompt covering genre, tempo, mood, instrumentation, vocals, and structure."
                "website" -> "Turn this idea into a clear website design & build prompt with target audience, layout sections, visual aesthetic, and features."
                "app" -> "Turn this idea into a structured mobile app prompt covering core user flow, screens, design language, and key features."
                "ad" -> "Turn this idea into a high-converting advertisement/campaign prompt with hook, value proposition, audience, visual direction, and CTA."
                "story" -> "Turn this idea into a compelling creative storytelling prompt with characters, conflict, atmosphere, setting, and pacing."
                "coding" -> "Turn this idea into a precise software engineering prompt with requirements, edge cases, architecture expectations, and output format."
                else -> "Improve this prompt for maximum clarity and usefulness."
            }
            val langSuffix = if (targetLanguage.isNotBlank() && targetLanguage != "auto" && tool.lowercase() != "translate") {
                "\nWrite the final prompt in $targetLanguage."
            } else {
                ""
            }
            val fullPrompt = "Task: $instruction$langSuffix\n\nUser idea:\n$idea"

            val result = runWithFallback(
                primary = defaultPromptPrimary,
                primaryName = "gemini-4-hydrogen",
                fallback = defaultPromptFallback,
                fallbackName = "gemini-3.5-flash-lite"
            ) { model, usedName ->
                val accumulated = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onDelta(accumulated.toString())
                    }
                }
                PanzStreamResult(accumulated.toString(), usedName)
            }

            if (result.fullText.isBlank()) {
                Result.failure(IllegalStateException("Prompt Engineer returned an empty result."))
            } else {
                Result.success(result)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Prompt improvement timed out", e)
            Result.failure(IllegalStateException("Prompt optimization timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Prompt improvement failed", e)
            Result.failure(IllegalStateException(formatReadableError(e)))
        }
    }

    suspend fun generateImage(
        prompt: String,
        style: String,
        aspectRatio: String,
        referenceBitmap: Bitmap?,
        modelName: String = "gemini-nano-banana-2.1"
    ): Result<PanzImageGenResult> {
        return try {
            val resolvedModelName = modelName.ifBlank { "gemini-nano-banana-2.1" }
            val resolvedRatio = mapAspectRatio(aspectRatio)
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(resolvedRatio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
            val model = Firebase.ai.generativeModel(
                modelName = resolvedModelName,
                generationConfig = config
            )
            val fullPrompt = buildString {
                append(prompt.trim())
                if (style.isNotBlank()) {
                    append(". Style: ")
                    append(style)
                    append(".")
                }
            }

            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = if (referenceBitmap != null) {
                    model.generateContent(
                        content {
                            image(referenceBitmap)
                            text("Using the attached reference image, apply this request: $fullPrompt")
                        }
                    )
                } else {
                    model.generateContent(fullPrompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }

            if (bitmap != null) {
                Result.success(PanzImageGenResult(bitmap, resolvedModelName))
            } else {
                Result.failure(IllegalStateException("No image was returned by $resolvedModelName. Try adjusting your prompt."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out after 60s", e)
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds. Please retry."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image generation quota exceeded", e)
            Result.failure(
                IllegalStateException(
                    "Image generation quota exceeded. Runtime Gemini image generation requires the Firebase Blaze plan and active quota."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(IllegalStateException(formatReadableError(e, isImage = true)))
        }
    }

    private fun buildMultimodalContent(userText: String, attachment: PanzAttachmentPayload?): Content {
        if (attachment == null) {
            return content("user") { text(userText.ifBlank { "Hello" }) }
        }
        return content("user") {
            when (attachment.kind) {
                "image" -> {
                    val bmp = PanzAttachmentManager.decodeBitmap(attachment.bytes, maxDim = 1280)
                    if (bmp != null) {
                        image(bmp)
                    }
                    text(userText.ifBlank { "Please analyze this image and describe what you see." })
                }
                "text" -> {
                    val docText = attachment.textContent.orEmpty()
                    val promptBody = buildString {
                        if (userText.isNotBlank()) {
                            append(userText.trim())
                            append("\n\n")
                        } else {
                            append("Please summarize and analyze this attached file.\n\n")
                        }
                        append("Attached file: ")
                        append(attachment.name)
                        append("\n---\n")
                        append(docText)
                    }
                    text(promptBody)
                }
                else -> {
                    // PDF, audio, or short MP4 video via inlineData
                    val bytes = attachment.bytes
                    if (bytes != null && bytes.isNotEmpty()) {
                        inlineData(bytes, attachment.mimeType)
                    }
                    text(
                        userText.ifBlank {
                            "Please analyze the attached ${attachment.kind} (${attachment.name})."
                        }
                    )
                }
            }
        }
    }

    private fun mapAspectRatio(ratio: String): AspectRatio = when (ratio) {
        "16:9" -> AspectRatio.LANDSCAPE_16x9
        "9:16" -> AspectRatio.PORTRAIT_9x16
        "4:5" -> AspectRatio.PORTRAIT_4x5
        "3:2" -> AspectRatio.LANDSCAPE_3x2
        else -> AspectRatio.SQUARE_1x1
    }

    private fun formatReadableError(e: Exception, isImage: Boolean = false): String {
        val raw = e.localizedMessage ?: e.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            "app check" in lower || ("403" in lower && "attest" in lower) ->
                "App Check verification failed ($raw). Ensure this build's App Check debug token or reCAPTCHA key is active."
            "quota" in lower || "429" in lower || "billing" in lower ->
                if (isImage) {
                    "Image generation unavailable due to quota/billing ($raw). Gemini image generation requires the Firebase Blaze plan."
                } else {
                    "Rate limit reached right now ($raw). Please wait a moment and try again."
                }
            raw.isNotBlank() -> raw
            else -> if (isImage) "Image generation failed." else "PANZ AI could not complete this request."
        }
    }
}
