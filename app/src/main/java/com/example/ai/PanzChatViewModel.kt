package com.example.ai

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PanzUiState(
    val userId: String = "",
    val isAdmin: Boolean = false,
    val conversations: List<PanzConversation> = emptyList(),
    val activeConversationId: String? = null,
    val messages: List<PanzMessage> = emptyList(),
    val streamingText: String = "",
    val isGenerating: Boolean = false,
    val pendingAttachment: PanzAttachmentPayload? = null,
    val isAttaching: Boolean = false,
    val chatError: String? = null,
    val draftPromptForChat: String = "",
    // Prompt Engineer
    val promptHistory: List<PanzPromptRecord> = emptyList(),
    val promptResult: String = "",
    val isImprovingPrompt: Boolean = false,
    val promptError: String? = null,
    val draftPromptForImageStudio: String = "",
    // Image Studio
    val generatedImages: List<PanzGeneratedImage> = emptyList(),
    val isGeneratingImage: Boolean = false,
    val imageError: String? = null,
    val latestGeneratedImage: PanzGeneratedImage? = null,
    val referenceImagePayload: PanzAttachmentPayload? = null,
    // Usage, prefs, admin
    val todayUsage: PanzUsageRecord = PanzUsageRecord(),
    val adminAggregateUsage: List<PanzUsageRecord> = emptyList(),
    val preferences: PanzUserPreferences = PanzUserPreferences(),
    val adminConfig: PanzAdminConfig = PanzAdminConfig(),
    val snackbarMessage: String? = null
)

class PanzChatViewModel(
    private val firestore: FirebaseFirestore,
    private val appContext: Context,
    private val userId: String,
    private val isAdmin: Boolean = false
) : ViewModel() {

    private val engine = PanzAiEngine()
    val repository = PanzChatRepository(firestore, appContext)
    val voiceManager = PanzVoiceManager(appContext)

    private val _uiState = MutableStateFlow(PanzUiState(userId = userId, isAdmin = isAdmin))
    val uiState: StateFlow<PanzUiState> = _uiState.asStateFlow()

    val voiceState: StateFlow<PanzVoiceState> = voiceManager.voiceState

    private var messagesJob: Job? = null
    private var activeGenerationJob: Job? = null
    private var activePromptJob: Job? = null
    private var activeImageJob: Job? = null

    init {
        startObservers()
    }

    private fun startObservers() {
        viewModelScope.launch {
            repository.observeAdminConfig().collect { cfg ->
                _uiState.update { it.copy(adminConfig = cfg) }
            }
        }
        if (userId.isBlank()) return

        viewModelScope.launch {
            repository.observeConversations(userId).collect { list ->
                _uiState.update { cur ->
                    val stillExists = cur.activeConversationId != null && list.any { it.id == cur.activeConversationId }
                    cur.copy(
                        conversations = list,
                        activeConversationId = if (stillExists) cur.activeConversationId else cur.activeConversationId
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.observeGeneratedImages(userId).collect { imgs ->
                _uiState.update { it.copy(generatedImages = imgs) }
            }
        }
        viewModelScope.launch {
            repository.observePromptHistory(userId).collect { history ->
                _uiState.update { it.copy(promptHistory = history) }
            }
        }
        viewModelScope.launch {
            repository.observeTodayUsage(userId).collect { usage ->
                _uiState.update { it.copy(todayUsage = usage) }
            }
        }
        viewModelScope.launch {
            repository.observePreferences(userId).collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
        if (isAdmin) {
            viewModelScope.launch {
                repository.observeAggregateUsageForAdmin().collect { records ->
                    _uiState.update { it.copy(adminAggregateUsage = records) }
                }
            }
        }
    }

    fun selectConversation(conversationId: String?) {
        activeGenerationJob?.cancel()
        messagesJob?.cancel()
        _uiState.update {
            it.copy(
                activeConversationId = conversationId,
                messages = emptyList(),
                streamingText = "",
                isGenerating = false,
                chatError = null
            )
        }
        if (!conversationId.isNullOrBlank() && userId.isNotBlank()) {
            messagesJob = viewModelScope.launch {
                repository.observeMessages(conversationId, userId).collect { msgs ->
                    _uiState.update { it.copy(messages = msgs) }
                }
            }
        }
    }

    fun newConversation() {
        selectConversation(null)
        _uiState.update { it.copy(pendingAttachment = null, chatError = null) }
    }

    fun consumeDraftPromptForChat(): String {
        val text = _uiState.value.draftPromptForChat
        if (text.isNotBlank()) {
            _uiState.update { it.copy(draftPromptForChat = "") }
        }
        return text
    }

    fun sendPromptToChat(prompt: String) {
        _uiState.update { it.copy(draftPromptForChat = prompt) }
    }

    fun consumeDraftPromptForImageStudio(): String {
        val text = _uiState.value.draftPromptForImageStudio
        if (text.isNotBlank()) {
            _uiState.update { it.copy(draftPromptForImageStudio = "") }
        }
        return text
    }

    fun sendPromptToImageStudio(prompt: String) {
        _uiState.update { it.copy(draftPromptForImageStudio = prompt) }
    }

    fun attachUri(uri: Uri) {
        if (!_uiState.value.adminConfig.multimodalEnabled) {
            showMessage("File attachments are temporarily disabled by the administrator.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAttaching = true, chatError = null) }
            when (val res = PanzAttachmentManager.readUri(appContext, uri)) {
                is AttachmentReadResult.Success -> {
                    _uiState.update { it.copy(pendingAttachment = res.payload, isAttaching = false) }
                }
                is AttachmentReadResult.Error -> {
                    _uiState.update { it.copy(isAttaching = false, chatError = res.message) }
                }
            }
        }
    }

    fun clearAttachment() {
        _uiState.update { it.copy(pendingAttachment = null) }
    }

    fun attachReferenceImage(uri: Uri) {
        viewModelScope.launch {
            when (val res = PanzAttachmentManager.readUri(appContext, uri)) {
                is AttachmentReadResult.Success -> {
                    if (res.payload.kind == "image") {
                        _uiState.update { it.copy(referenceImagePayload = res.payload, imageError = null) }
                    } else {
                        _uiState.update { it.copy(imageError = "Please select an image file as a reference.") }
                    }
                }
                is AttachmentReadResult.Error -> {
                    _uiState.update { it.copy(imageError = res.message) }
                }
            }
        }
    }

    fun clearReferenceImage() {
        _uiState.update { it.copy(referenceImagePayload = null) }
    }

    fun sendMessage(rawText: String, usedVoice: Boolean = false) {
        val state = _uiState.value
        val cfg = state.adminConfig
        if (!cfg.enabled || !cfg.chatEnabled) {
            _uiState.update { it.copy(chatError = "PANZ AI chat is currently disabled by the administrator.") }
            return
        }
        if (userId.isBlank()) {
            _uiState.update { it.copy(chatError = "Please sign in with Google to use PANZ AI.") }
            return
        }
        val attachment = state.pendingAttachment
        val text = rawText.trim()
        if (text.isBlank() && attachment == null) return
        if (state.todayUsage.chatTurns >= cfg.dailyChatLimit) {
            _uiState.update {
                it.copy(chatError = "You reached your daily limit of ${cfg.dailyChatLimit} PANZ AI messages. Try again tomorrow.")
            }
            return
        }

        val effectivePrompt = text.ifBlank { "Please analyze the attached ${attachment?.kind ?: "file"}." }
        val historySnapshot = state.messages

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    chatError = null,
                    pendingAttachment = null
                )
            }
            try {
                val convId = state.activeConversationId ?: run {
                    val autoTitle = effectivePrompt.replace('\n', ' ').take(44).ifBlank { "New conversation" }
                    val created = repository.createConversation(
                        userId = userId,
                        title = autoTitle,
                        style = state.preferences.responseStyle,
                        language = state.preferences.language
                    ).getOrThrow()
                    selectConversationKeepingGenerating(created)
                    created
                }

                repository.addMessage(
                    conversationId = convId,
                    userId = userId,
                    role = "user",
                    text = effectivePrompt,
                    attachmentType = attachment?.kind.orEmpty(),
                    attachmentName = attachment?.name.orEmpty(),
                    attachmentMime = attachment?.mimeType.orEmpty()
                ).getOrThrow()

                val aiResult = engine.streamChatReply(
                    historyMessages = historySnapshot,
                    userText = effectivePrompt,
                    attachment = attachment,
                    style = state.preferences.responseStyle,
                    language = state.preferences.language,
                    config = cfg,
                    onDelta = { partial ->
                        _uiState.update { it.copy(streamingText = partial) }
                    }
                )

                aiResult.onSuccess { res ->
                    val savedId = repository.addMessage(
                        conversationId = convId,
                        userId = userId,
                        role = "model",
                        text = res.fullText,
                        modelUsed = res.modelUsed
                    ).getOrNull().orEmpty()
                    // Charge usage ONLY after success
                    repository.incrementUsage(
                        userId = userId,
                        chatTurns = 1L,
                        voiceRequests = if (usedVoice) 1L else 0L
                    )
                    _uiState.update { it.copy(isGenerating = false, streamingText = "") }
                    if (state.preferences.autoSpeak && savedId.isNotBlank()) {
                        voiceManager.speak(
                            messageId = savedId,
                            text = res.fullText,
                            speed = state.preferences.ttsSpeed.toFloat(),
                            voiceName = state.preferences.ttsVoice
                        )
                    }
                }.onFailure { err ->
                    val errMsg = err.localizedMessage ?: "PANZ AI could not answer right now."
                    repository.addMessage(
                        conversationId = convId,
                        userId = userId,
                        role = "model",
                        text = errMsg,
                        isError = true
                    )
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            streamingText = "",
                            chatError = errMsg
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGenerating = false, streamingText = "") }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = "",
                        chatError = e.localizedMessage ?: "Unable to send message."
                    )
                }
            }
        }
    }

    private fun selectConversationKeepingGenerating(conversationId: String) {
        messagesJob?.cancel()
        _uiState.update { it.copy(activeConversationId = conversationId) }
        messagesJob = viewModelScope.launch {
            repository.observeMessages(conversationId, userId).collect { msgs ->
                _uiState.update { it.copy(messages = msgs) }
            }
        }
    }

    fun stopGenerating() {
        val partial = _uiState.value.streamingText.trim()
        val convId = _uiState.value.activeConversationId
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _uiState.update { it.copy(isGenerating = false, streamingText = "") }
        if (partial.isNotBlank() && !convId.isNullOrBlank() && userId.isNotBlank()) {
            viewModelScope.launch {
                repository.addMessage(
                    conversationId = convId,
                    userId = userId,
                    role = "model",
                    text = "$partial\n\n*(Stopped)*",
                    modelUsed = "stopped"
                )
            }
        }
    }

    fun regenerateLastResponse() {
        val msgs = _uiState.value.messages
        val convId = _uiState.value.activeConversationId ?: return
        val lastUserIdx = msgs.indexOfLast { it.role == "user" }
        if (lastUserIdx < 0) return
        val lastUserMsg = msgs[lastUserIdx]
        val historyBefore = msgs.take(lastUserIdx)

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, streamingText = "", chatError = null) }
            try {
                // Remove trailing model/error message(s) after last user prompt
                msgs.drop(lastUserIdx + 1).forEach { trailing ->
                    repository.deleteMessage(convId, trailing.id)
                }
                val res = engine.streamChatReply(
                    historyMessages = historyBefore,
                    userText = lastUserMsg.text,
                    attachment = null,
                    style = _uiState.value.preferences.responseStyle,
                    language = _uiState.value.preferences.language,
                    config = _uiState.value.adminConfig,
                    onDelta = { partial -> _uiState.update { it.copy(streamingText = partial) } }
                )
                res.onSuccess { reply ->
                    repository.addMessage(
                        conversationId = convId,
                        userId = userId,
                        role = "model",
                        text = reply.fullText,
                        modelUsed = reply.modelUsed
                    )
                    repository.incrementUsage(userId = userId, chatTurns = 1L)
                    _uiState.update { it.copy(isGenerating = false, streamingText = "") }
                }.onFailure { err ->
                    val errMsg = err.localizedMessage ?: "Failed to regenerate response."
                    repository.addMessage(convId, userId, "model", errMsg, isError = true)
                    _uiState.update { it.copy(isGenerating = false, streamingText = "", chatError = errMsg) }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGenerating = false, streamingText = "") }
                throw e
            }
        }
    }

    fun editAndResendPrompt(message: PanzMessage, newText: String) {
        val convId = _uiState.value.activeConversationId ?: return
        val trimmed = newText.trim()
        if (trimmed.isBlank()) return
        val msgs = _uiState.value.messages
        val idx = msgs.indexOfFirst { it.id == message.id }
        val historyBefore = if (idx >= 0) msgs.take(idx) else emptyList()

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, streamingText = "", chatError = null) }
            try {
                repository.updateMessageText(convId, message.id, trimmed)
                if (idx >= 0) {
                    msgs.drop(idx + 1).forEach { trailing ->
                        repository.deleteMessage(convId, trailing.id)
                    }
                }
                val res = engine.streamChatReply(
                    historyMessages = historyBefore,
                    userText = trimmed,
                    attachment = null,
                    style = _uiState.value.preferences.responseStyle,
                    language = _uiState.value.preferences.language,
                    config = _uiState.value.adminConfig,
                    onDelta = { partial -> _uiState.update { it.copy(streamingText = partial) } }
                )
                res.onSuccess { reply ->
                    repository.addMessage(convId, userId, "model", reply.fullText, modelUsed = reply.modelUsed)
                    repository.incrementUsage(userId = userId, chatTurns = 1L)
                    _uiState.update { it.copy(isGenerating = false, streamingText = "") }
                }.onFailure { err ->
                    val errMsg = err.localizedMessage ?: "Failed to generate updated reply."
                    repository.addMessage(convId, userId, "model", errMsg, isError = true)
                    _uiState.update { it.copy(isGenerating = false, streamingText = "", chatError = errMsg) }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGenerating = false, streamingText = "") }
                throw e
            }
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        val clean = newTitle.trim().take(80)
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.updateConversation(conversationId, mapOf("title" to clean))
                .onSuccess { showMessage("Conversation renamed") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to rename") }
        }
    }

    fun togglePinConversation(conv: PanzConversation) {
        viewModelScope.launch {
            repository.updateConversation(conv.id, mapOf("pinned" to !conv.pinned))
                .onSuccess { showMessage(if (!conv.pinned) "Conversation pinned" else "Unpinned") }
        }
    }

    fun toggleArchiveConversation(conv: PanzConversation) {
        viewModelScope.launch {
            repository.updateConversation(conv.id, mapOf("archived" to !conv.archived))
                .onSuccess { showMessage(if (!conv.archived) "Conversation archived" else "Restored from archive") }
        }
    }

    fun deleteConversation(conv: PanzConversation) {
        viewModelScope.launch {
            repository.deleteConversation(conv.id)
                .onSuccess {
                    if (_uiState.value.activeConversationId == conv.id) {
                        selectConversation(null)
                    }
                    showMessage("Conversation deleted")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete conversation") }
        }
    }

    fun toggleFavoriteMessage(msg: PanzMessage) {
        val convId = _uiState.value.activeConversationId ?: return
        viewModelScope.launch {
            repository.toggleFavoriteMessage(convId, msg.id, !msg.favorite)
        }
    }

    fun improvePrompt(tool: String, idea: String, targetLanguage: String) {
        val cfg = _uiState.value.adminConfig
        if (!cfg.enabled || !cfg.promptEngineerEnabled) {
            _uiState.update { it.copy(promptError = "Prompt Engineer is currently disabled by the administrator.") }
            return
        }
        val trimmed = idea.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(promptError = "Enter an idea or draft prompt first.") }
            return
        }
        activePromptJob?.cancel()
        activePromptJob = viewModelScope.launch {
            _uiState.update { it.copy(isImprovingPrompt = true, promptResult = "", promptError = null) }
            try {
                val res = engine.improvePrompt(tool, trimmed, targetLanguage) { partial ->
                    _uiState.update { it.copy(promptResult = partial) }
                }
                res.onSuccess { out ->
                    _uiState.update { it.copy(isImprovingPrompt = false, promptResult = out.fullText) }
                    if (userId.isNotBlank()) {
                        repository.savePromptRecord(userId, tool, trimmed, out.fullText)
                        repository.incrementUsage(userId = userId, promptImprovements = 1L)
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isImprovingPrompt = false,
                            promptError = err.localizedMessage ?: "Could not optimize prompt."
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isImprovingPrompt = false) }
                throw e
            }
        }
    }

    fun deletePromptRecord(recordId: String) {
        viewModelScope.launch {
            repository.deletePromptRecord(recordId)
        }
    }

    fun generateOrEditImage(
        prompt: String,
        style: String,
        aspectRatio: String,
        isVariation: Boolean = false
    ) {
        val state = _uiState.value
        val cfg = state.adminConfig
        if (!cfg.enabled || !cfg.imageGenEnabled) {
            _uiState.update { it.copy(imageError = "PANZ Image Studio is currently disabled by the administrator.") }
            return
        }
        if (userId.isBlank()) {
            _uiState.update { it.copy(imageError = "Please sign in with Google to generate images.") }
            return
        }
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            _uiState.update { it.copy(imageError = "Please describe the image you want to create.") }
            return
        }
        if (state.todayUsage.imageGenerations >= cfg.dailyImageLimit) {
            _uiState.update {
                it.copy(imageError = "You reached your daily limit of ${cfg.dailyImageLimit} image generations. Try again tomorrow.")
            }
            return
        }

        val effectivePrompt = if (isVariation) {
            "$cleanPrompt (Create a fresh creative variation with distinct composition and lighting)"
        } else {
            cleanPrompt
        }
        val refBitmap = state.referenceImagePayload?.bytes?.let { PanzAttachmentManager.decodeBitmap(it, 1024) }

        activeImageJob?.cancel()
        activeImageJob = viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingImage = true, imageError = null) }
            try {
                val res = engine.generateImage(
                    prompt = effectivePrompt,
                    style = style,
                    aspectRatio = aspectRatio,
                    referenceBitmap = refBitmap,
                    modelName = cfg.imageModel
                )
                res.onSuccess { imgRes ->
                    val saved = repository.saveGeneratedImageLocalAndRecord(
                        userId = userId,
                        prompt = cleanPrompt,
                        refinedPrompt = effectivePrompt,
                        style = style,
                        aspectRatio = aspectRatio,
                        modelUsed = imgRes.modelUsed,
                        bitmap = imgRes.bitmap
                    )
                    saved.onSuccess { record ->
                        // Charge quota ONLY after success
                        repository.incrementUsage(userId = userId, imageGenerations = 1L)
                        _uiState.update {
                            it.copy(
                                isGeneratingImage = false,
                                latestGeneratedImage = record,
                                imageError = null
                            )
                        }
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isGeneratingImage = false,
                                imageError = err.localizedMessage ?: "Generated image could not be saved locally."
                            )
                        }
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingImage = false,
                            imageError = err.localizedMessage ?: "Image generation failed."
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGeneratingImage = false) }
                throw e
            }
        }
    }

    fun selectGeneratedImage(image: PanzGeneratedImage) {
        _uiState.update { it.copy(latestGeneratedImage = image, imageError = null) }
    }

    fun saveImageToGallery(image: PanzGeneratedImage) {
        viewModelScope.launch {
            val fileName = "PANZ_AI_${System.currentTimeMillis()}.png"
            repository.saveImageToGallery(image.localPath, fileName)
                .onSuccess { showMessage("Saved to Pictures/PANZ_AI") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to save image to gallery") }
        }
    }

    fun deleteGeneratedImage(image: PanzGeneratedImage) {
        viewModelScope.launch {
            repository.deleteGeneratedImage(image)
                .onSuccess {
                    _uiState.update { cur ->
                        cur.copy(
                            latestGeneratedImage = if (cur.latestGeneratedImage?.id == image.id) null else cur.latestGeneratedImage
                        )
                    }
                    showMessage("Image deleted")
                }
        }
    }

    fun updatePreferences(prefs: PanzUserPreferences) {
        if (userId.isBlank()) return
        viewModelScope.launch {
            repository.savePreferences(userId, prefs)
                .onSuccess { showMessage("PANZ AI preferences saved") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to save preferences") }
        }
    }

    fun saveAdminConfig(config: PanzAdminConfig) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.saveAdminConfig(config)
                .onSuccess { showMessage("PANZ AI platform settings saved") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to save PANZ AI settings") }
        }
    }

    fun clearChatError() {
        _uiState.update { it.copy(chatError = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun buildConversationTranscript(): String {
        val conv = _uiState.value.conversations.firstOrNull { it.id == _uiState.value.activeConversationId }
        val title = conv?.title ?: "PANZ AI Conversation"
        return buildString {
            appendLine(title)
            appendLine("— PANZ AI inside Nenowa —")
            appendLine()
            _uiState.value.messages.forEach { m ->
                val who = if (m.role == "user") "You" else "PANZ AI"
                appendLine("$who: ${m.text}")
                appendLine()
            }
        }.trim()
    }

    override fun onCleared() {
        activeGenerationJob?.cancel()
        activePromptJob?.cancel()
        activeImageJob?.cancel()
        messagesJob?.cancel()
        voiceManager.release()
        super.onCleared()
    }

    companion object {
        fun provideFactory(
            firestore: FirebaseFirestore,
            appContext: Context,
            userId: String,
            isAdmin: Boolean
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PanzChatViewModel(
                    firestore = firestore,
                    appContext = appContext.applicationContext,
                    userId = userId,
                    isAdmin = isAdmin
                )
            }
        }
    }
}
