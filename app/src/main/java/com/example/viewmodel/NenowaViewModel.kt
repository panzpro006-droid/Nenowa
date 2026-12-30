package com.example.viewmodel

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminAndEcosystemRepository
import com.example.data.AppNotification
import com.example.data.AuditLogRecord
import com.example.data.CloudMediaUploader
import com.example.data.CloudStorageConfig
import com.example.data.CloudStorageProvider
import com.example.data.CloudUploadOutcome
import com.example.data.formatBytes
import com.example.data.Conversation
import com.example.data.ConversationMemberState
import com.example.data.computeConversationUnread
import com.example.data.computeTotalUnread
import com.example.data.EcosystemItem
import com.example.data.LiveRepository
import com.example.data.LiveStream
import com.example.data.MessagingRepository
import com.example.data.MobiPayClient
import com.example.data.MobiPayConfig
import com.example.data.MobiPayResult
import com.example.data.OrderRecord
import com.example.data.validateMobiPayAmount
import com.example.data.PlayingTrack
import com.example.data.Post
import com.example.data.ReportRecord
import com.example.data.OnlineSound
import com.example.data.SOUND_CATEGORIES
import com.example.data.SocialRepository
import com.example.data.SoundRepository
import com.example.data.StickerPack
import com.example.data.Story
import com.example.data.UserPrivate
import com.example.data.UserProfile
import com.example.data.friendlyErrorMessage
import com.example.data.isLocalMediaUri
import com.example.data.isPureCancellation
import com.example.data.parseDisabledPages
import com.example.data.parseHeroBanner
import com.example.data.serializeHeroBanner
import com.example.data.HeroBannerConfig
import com.example.data.InternalRefData
import com.example.data.ChatMessage
import com.example.data.DEFAULT_STICKER_PACKS
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.notifications.CHANNEL_ACTIVITY_ID
import com.example.notifications.CHANNEL_LIVE_ID
import com.example.notifications.CHANNEL_MESSAGES_ID
import com.example.notifications.InAppAlert
import com.example.notifications.NenowaNotifier
import com.example.notifications.NotificationEventTracker
import com.example.notifications.resolveNotificationRoute
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray

data class NenowaMainState(
    val isReady: Boolean = false,
    val profile: UserProfile? = null,
    val userPrivate: UserPrivate? = null,
    val isAdmin: Boolean = false,
    val platformSettings: Map<String, String> = emptyMap(),
    val posts: List<Post> = emptyList(),
    val postsLoading: Boolean = true,
    val postsError: String? = null,
    val isRefreshingFeed: Boolean = false,
    val isCreatingPost: Boolean = false,
    val createPostError: String? = null,
    val storageConfig: CloudStorageConfig = CloudStorageConfig.fromBuildConfig(),
    val preferredStorageProvider: CloudStorageProvider = CloudStorageProvider.AUTO,
    val isUploadingMedia: Boolean = false,
    val mediaUploadProgress: Float = 0f,
    val mediaUploadStatus: String = "",
    val mediaUploadBytesLabel: String = "",
    val mediaUploadCompressionNote: String = "",
    val reactingPostIds: Set<String> = emptySet(),
    val myPosts: List<Post> = emptyList(),
    val users: List<UserProfile> = emptyList(),
    val stories: List<Story> = emptyList(),
    val isPublishingStory: Boolean = false,
    val storyError: String? = null,
    val mutedStoryAuthorIds: Set<String> = emptySet(),
    val ecosystemItems: List<EcosystemItem> = emptyList(),
    val savedIds: Set<String> = emptySet(),
    val followingIds: Set<String> = emptySet(),
    val membershipIds: Set<String> = emptySet(),
    val notifications: List<AppNotification> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val memberStates: Map<String, ConversationMemberState> = emptyMap(),
    val publicGroups: List<Conversation> = emptyList(),
    val stickerPacks: List<StickerPack> = DEFAULT_STICKER_PACKS,
    val reports: List<ReportRecord> = emptyList(),
    val orders: List<OrderRecord> = emptyList(),
    val auditLogs: List<AuditLogRecord> = emptyList(),
    val liveStreams: List<LiveStream> = emptyList(),
    val playingTrack: PlayingTrack? = null,
    val rightSidebarOpen: Boolean = false,
    val sounds: List<OnlineSound> = emptyList(),
    val soundsLoading: Boolean = false,
    val soundsError: String? = null,
    val selectedSoundCategory: String = "Trending",
    val soundSearchQuery: String = "",
    val draftSound: OnlineSound? = null,
    val toastMessage: String? = null,
    val errorMessage: String? = null,
    val inAppAlert: InAppAlert? = null,
    val disabledPages: Set<String> = emptySet(),
    val heroBanner: HeroBannerConfig = HeroBannerConfig(),
    val unreadNotifications: Int = 0,
    val activeLiveCount: Int = 0,
    val totalUnreadMessages: Int = 0,
    val mobiPayConfig: MobiPayConfig = MobiPayConfig.fromBuildConfig(),
    val isProcessingPayment: Boolean = false,
    val mobiPayResult: MobiPayResult? = null
) {
    val announcement: String get() = platformSettings["announcement"].orEmpty().trim()
    val maintenanceMode: Boolean get() = platformSettings["maintenance_mode"] == "true"
    val activeStorageProvider: CloudStorageProvider?
        get() = storageConfig.resolveProvider(preferredStorageProvider)

    fun isPageEnabled(pageId: String): Boolean = pageId !in disabledPages
    fun unreadCountFor(conv: Conversation): Int = computeConversationUnread(conv, memberStates[conv.id], profile?.uid.orEmpty())
}

class NenowaViewModel(
    private val firebaseUser: FirebaseUser,
    val socialRepo: SocialRepository,
    val messagingRepo: MessagingRepository,
    val adminRepo: AdminAndEcosystemRepository,
    val liveRepo: LiveRepository,
    val soundRepo: SoundRepository = SoundRepository(),
    private val appContext: Context? = null,
    private val mobiPayClient: MobiPayClient = MobiPayClient()
) : ViewModel() {

    private val initialProfile = UserProfile(
        uid = firebaseUser.uid,
        displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
            ?: firebaseUser.email?.substringBefore("@")?.replace(".", " ")?.replaceFirstChar { it.uppercase() }
            ?: "Creator",
        username = firebaseUser.email?.substringBefore("@")?.lowercase()?.replace(Regex("[^a-z0-9]"), "").orEmpty(),
        photoURL = firebaseUser.photoUrl?.toString().orEmpty()
    )

    private val _state = MutableStateFlow(
        NenowaMainState(
            isReady = true,
            profile = initialProfile
        )
    )
    val state: StateFlow<NenowaMainState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var adminJobs = mutableListOf<Job>()
    private var publicPostsJob: Job? = null
    private var storiesJob: Job? = null
    private var lastStoryFollowingIds: Set<String>? = null
    private var soundSearchJob: Job? = null
    private var presenceJob: Job? = null
    private var alertDismissJob: Job? = null
    private var uploadJob: Job? = null
    private val memberStateJobs = mutableMapOf<String, Job>()
    private val alertTracker = NotificationEventTracker()
    private var activeRoute: String = "home"

    init {
        bootstrap()
    }

    fun setActiveRoute(route: String) {
        activeRoute = route.removePrefix("#").ifBlank { "home" }
    }

    fun dismissInAppAlert() {
        alertDismissJob?.cancel()
        _state.update { it.copy(inAppAlert = null) }
    }

    private fun pushAlertBubble(
        alert: InAppAlert,
        channelId: String,
        badgeCount: Int
    ) {
        _state.update { it.copy(inAppAlert = alert) }
        alertDismissJob?.cancel()
        alertDismissJob = viewModelScope.launch {
            delay(4_800L)
            _state.update { cur -> if (cur.inAppAlert?.id == alert.id) cur.copy(inAppAlert = null) else cur }
        }
        appContext?.let { ctx ->
            NenowaNotifier.showSystemAlert(
                context = ctx,
                alert = alert,
                channelId = channelId,
                unreadBadgeCount = badgeCount
            )
        }
    }

    private fun bootstrap() {
        val uid = firebaseUser.uid
        // Kick off profile sync and admin check in parallel without blocking initial UI render
        viewModelScope.launch {
            val adminDeferred = async { socialRepo.checkIsAdmin(firebaseUser) }
            val synced = socialRepo.syncUserOnSignIn(firebaseUser)
            val isAdmin = adminDeferred.await()
            synced.onSuccess { (profile, priv) ->
                _state.update {
                    it.copy(
                        isReady = true,
                        profile = profile,
                        userPrivate = priv,
                        isAdmin = isAdmin,
                        errorMessage = null
                    )
                }
                startAdminStreams(isAdmin, uid)
                startPresenceHeartbeat()
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isReady = true,
                        isAdmin = isAdmin,
                        errorMessage = friendlyErrorMessage(err)
                    )
                }
                if (isAdmin) startAdminStreams(true, uid)
            }
        }

        collectSafe(socialRepo.observePlatformSettings(), "platformSettings") { settings ->
            _state.update {
                it.copy(
                    platformSettings = settings,
                    disabledPages = parseDisabledPages(settings),
                    heroBanner = parseHeroBanner(settings),
                    preferredStorageProvider = CloudStorageProvider.fromKey(settings["storage_provider"])
                )
            }
        }
        startPublicPostsListener()
        collectSafe(socialRepo.observeMyPosts(uid), "posts/mine") { posts ->
            _state.update { it.copy(myPosts = posts) }
        }
        collectSafe(socialRepo.observeUsers(), "users") { users ->
            val mine = users.firstOrNull { it.uid == uid }
            _state.update { cur ->
                cur.copy(users = users, profile = mine ?: cur.profile)
            }
        }
        startStoriesListener(uid, emptySet())
        collectSafe(socialRepo.observeMySavedIds(uid), "savedItems") { ids ->
            _state.update { it.copy(savedIds = ids) }
        }
        collectSafe(socialRepo.observeMyFollowingIds(uid), "follows") { ids ->
            _state.update { it.copy(followingIds = ids) }
            if (lastStoryFollowingIds != ids) {
                startStoriesListener(uid, ids)
            }
        }
        collectSafe(socialRepo.observeMyNotifications(uid), "notifications") { items ->
            val unreadCount = items.count { !it.read }
            _state.update { it.copy(notifications = items, unreadNotifications = unreadCount) }
            val fresh = alertTracker.processNotifications(items)
            fresh.firstOrNull()?.let { ntf ->
                val badge = when (ntf.type) {
                    "follow" -> "FOLLOW"
                    "comment" -> "COMMENT"
                    "reaction" -> "LIKE"
                    else -> "ALERT"
                }
                pushAlertBubble(
                    alert = InAppAlert(
                        id = "ntf_${ntf.id}",
                        title = ntf.title.ifBlank { "New activity on NENOWA" },
                        body = ntf.body,
                        route = resolveNotificationRoute(ntf),
                        badge = badge,
                        actorName = ntf.actorName,
                        notificationDocId = ntf.id
                    ),
                    channelId = CHANNEL_ACTIVITY_ID,
                    badgeCount = unreadCount.coerceAtLeast(1)
                )
            }
        }
        collectSafe(adminRepo.observeEcosystemItems(), "ecosystemItems") { items ->
            _state.update { it.copy(ecosystemItems = items) }
        }
        collectSafe(adminRepo.observeMyMemberships(uid), "memberships") { ids ->
            _state.update { it.copy(membershipIds = ids) }
        }
        collectSafe(messagingRepo.observeMyConversations(uid), "conversations") { convs ->
            _state.update { cur ->
                cur.copy(
                    conversations = convs,
                    totalUnreadMessages = computeTotalUnread(convs, cur.memberStates, uid)
                )
            }
            val freshConvs = alertTracker.processConversations(convs, uid, activeRoute)
            freshConvs.firstOrNull()?.let { conv ->
                val senderLabel = if (conv.type == "group") {
                    conv.title.ifBlank { "Group Chat" }
                } else {
                    conv.metaName(conv.lastMessageSenderId)
                }
                val unreadTotal = _state.value.totalUnreadMessages.coerceAtLeast(1)
                pushAlertBubble(
                    alert = InAppAlert(
                        id = "msg_${conv.id}_${conv.lastMessageAt?.toDate()?.time ?: System.currentTimeMillis()}",
                        title = senderLabel,
                        body = conv.lastMessageText,
                        route = "messages/${conv.id}",
                        badge = "MESSAGE",
                        actorName = senderLabel
                    ),
                    channelId = CHANNEL_MESSAGES_ID,
                    badgeCount = unreadTotal
                )
            }
            syncMemberStateListeners(convs.map { it.id }, uid)
        }
        collectSafe(messagingRepo.observePublicGroups(), "conversations/public") { groups ->
            _state.update { it.copy(publicGroups = groups) }
        }
        collectSafe(messagingRepo.observeStickerPacks(), "stickerPacks") { packs ->
            _state.update { it.copy(stickerPacks = packs) }
        }
        collectSafe(liveRepo.observeLiveStreams(), "liveStreams") { streams ->
            val liveOnly = streams.filter { it.status == "live" }
            _state.update { it.copy(liveStreams = streams, activeLiveCount = liveOnly.size) }
            val freshLiveIds = alertTracker.processLiveStreams(liveOnly.map { it.id to it.hostId }, uid)
            freshLiveIds.firstOrNull()?.let { streamId ->
                val stream = liveOnly.firstOrNull { it.id == streamId }
                if (stream != null) {
                    pushAlertBubble(
                        alert = InAppAlert(
                            id = "live_${stream.id}",
                            title = "${stream.hostName} is LIVE",
                            body = stream.title.ifBlank { "Tap to join the broadcast" },
                            route = "live/${stream.id}",
                            badge = "LIVE",
                            actorName = stream.hostName
                        ),
                        channelId = CHANNEL_LIVE_ID,
                        badgeCount = liveOnly.size.coerceAtLeast(1)
                    )
                }
            }
        }
    }

    private fun startPresenceHeartbeat() {
        presenceJob?.cancel()
        presenceJob = viewModelScope.launch {
            while (isActive) {
                sendPresenceBeat()
                delay(60_000L)
            }
        }
    }

    fun sendPresenceBeat() {
        val showOnline = _state.value.userPrivate?.showOnlineStatus != false
        if (!showOnline) return
        viewModelScope.launch {
            socialRepo.updateLastSeen(firebaseUser.uid)
        }
    }

    private fun syncMemberStateListeners(convIds: List<String>, uid: String) {
        val activeSet = convIds.toSet()
        val stale = memberStateJobs.keys.filter { it !in activeSet }
        stale.forEach { id ->
            memberStateJobs.remove(id)?.cancel()
        }
        convIds.forEach { convId ->
            if (convId !in memberStateJobs) {
                memberStateJobs[convId] = viewModelScope.launch {
                    messagingRepo.observeMemberState(convId, uid)
                        .catch { /* non-blocking member state */ }
                        .collect { memberState ->
                            _state.update { cur ->
                                val next = cur.memberStates.toMutableMap()
                                if (memberState != null) next[convId] = memberState else next.remove(convId)
                                cur.copy(
                                    memberStates = next,
                                    totalUnreadMessages = computeTotalUnread(cur.conversations, next, uid)
                                )
                            }
                        }
                }
            }
        }
    }

    private fun startAdminStreams(isAdmin: Boolean, uid: String) {
        adminJobs.forEach { it.cancel() }
        adminJobs.clear()
        adminJobs += collectSafe(adminRepo.observeReports(isAdmin, uid), "reports") { reports ->
            _state.update { it.copy(reports = reports) }
        }
        adminJobs += collectSafe(adminRepo.observeOrders(isAdmin, uid), "orders") { orders ->
            _state.update { it.copy(orders = orders) }
        }
        if (isAdmin) {
            adminJobs += collectSafe(adminRepo.observeAuditLogs(), "auditLogs") { logs ->
                _state.update { it.copy(auditLogs = logs) }
            }
        }
    }

    private fun <T> collectSafe(flow: Flow<T>, path: String, onValue: (T) -> Unit): Job {
        return viewModelScope.launch {
            flow.catch { err ->
                if (err.isPureCancellation()) throw err
                handleFirestoreError(err, OperationType.LIST, path)
                _state.update { it.copy(toastMessage = friendlyErrorMessage(err)) }
            }.collect { onValue(it) }
        }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _state.update { it.copy(toastMessage = msg) }
    }

    fun toggleRightSidebar() {
        _state.update { it.copy(rightSidebarOpen = !it.rightSidebarOpen) }
    }

    fun setRightSidebarOpen(open: Boolean) {
        _state.update { it.copy(rightSidebarOpen = open) }
    }

    fun ensureSoundsLoaded() {
        val cur = _state.value
        if (cur.sounds.isEmpty() && !cur.soundsLoading) {
            loadSoundsForCategory(cur.selectedSoundCategory)
        }
    }

    fun loadSoundsForCategory(category: String) {
        val query = SOUND_CATEGORIES.firstOrNull { it.first == category }?.second ?: category
        _state.update { it.copy(selectedSoundCategory = category, soundSearchQuery = "") }
        fetchSounds(query)
    }

    fun searchSounds(query: String) {
        _state.update { it.copy(soundSearchQuery = query) }
        val trimmed = query.trim()
        val effective = if (trimmed.isNotBlank()) {
            trimmed
        } else {
            SOUND_CATEGORIES.firstOrNull { it.first == _state.value.selectedSoundCategory }?.second
                ?: "afrobeats hits"
        }
        fetchSounds(effective)
    }

    private fun fetchSounds(query: String) {
        soundSearchJob?.cancel()
        soundSearchJob = viewModelScope.launch {
            _state.update { it.copy(soundsLoading = true, soundsError = null) }
            soundRepo.searchSounds(query)
                .onSuccess { list ->
                    _state.update {
                        it.copy(
                            sounds = list,
                            soundsLoading = false,
                            soundsError = null
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            soundsLoading = false,
                            soundsError = err.message ?: "Unable to fetch online sounds right now."
                        )
                    }
                }
        }
    }

    fun selectDraftSound(sound: OnlineSound?) {
        _state.update { it.copy(draftSound = sound) }
    }

    fun playTrack(track: PlayingTrack?) {
        stopPlayer()
        if (track == null || track.url.isBlank()) {
            _state.update { it.copy(playingTrack = null) }
            return
        }
        _state.update { it.copy(playingTrack = track) }
        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(track.url)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { _state.update { s -> s.copy(playingTrack = null) } }
                setOnErrorListener { _, _, _ ->
                    showToast("Unable to play audio stream.")
                    _state.update { s -> s.copy(playingTrack = null) }
                    true
                }
                prepareAsync()
            }
        } catch (_: Exception) {
            showToast("Unable to start audio playback.")
            _state.update { it.copy(playingTrack = null) }
        }
    }

    private fun stopPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    override fun onCleared() {
        presenceJob?.cancel()
        alertDismissJob?.cancel()
        memberStateJobs.values.forEach { it.cancel() }
        memberStateJobs.clear()
        stopPlayer()
        super.onCleared()
    }

    // ---- Social Actions ----

    private fun startStoriesListener(uid: String, followingIds: Set<String>) {
        lastStoryFollowingIds = followingIds
        storiesJob?.cancel()
        storiesJob = collectSafe(socialRepo.observeVisibleStories(uid, followingIds), "stories") { stories ->
            _state.update { it.copy(stories = stories) }
        }
    }

    private fun startPublicPostsListener() {
        publicPostsJob?.cancel()
        _state.update { it.copy(postsLoading = it.posts.isEmpty(), postsError = null) }
        publicPostsJob = viewModelScope.launch {
            socialRepo.observePublicPosts()
                .catch { err ->
                    if (err.isPureCancellation()) throw err
                    handleFirestoreError(err, OperationType.LIST, "posts")
                    val msg = friendlyErrorMessage(err)
                    _state.update {
                        it.copy(
                            postsLoading = false,
                            isRefreshingFeed = false,
                            postsError = msg,
                            toastMessage = msg
                        )
                    }
                }
                .collect { posts ->
                    _state.update {
                        it.copy(
                            posts = posts,
                            postsLoading = false,
                            postsError = null
                        )
                    }
                }
        }
    }

    fun retryLoadPosts() {
        startPublicPostsListener()
    }

    fun refreshFeed() {
        if (_state.value.isRefreshingFeed) return
        viewModelScope.launch {
            _state.update { it.copy(isRefreshingFeed = true, postsError = null) }
            socialRepo.refreshPublicPosts()
                .onSuccess { refreshed ->
                    _state.update {
                        it.copy(
                            posts = refreshed,
                            postsLoading = false,
                            isRefreshingFeed = false,
                            postsError = null
                        )
                    }
                }
                .onFailure { err ->
                    val msg = friendlyErrorMessage(err)
                    _state.update {
                        it.copy(
                            isRefreshingFeed = false,
                            postsError = if (it.posts.isEmpty()) msg else null,
                            toastMessage = msg
                        )
                    }
                }
        }
    }

    fun clearCreatePostError() {
        _state.update { it.copy(createPostError = null) }
    }

    fun cancelMediaUpload() {
        val active = uploadJob
        if (active != null && active.isActive) {
            active.cancel()
        }
        uploadJob = null
        _state.update {
            it.copy(
                isUploadingMedia = false,
                mediaUploadProgress = 0f,
                mediaUploadStatus = "",
                mediaUploadBytesLabel = "",
                mediaUploadCompressionNote = "",
                isCreatingPost = false,
                isPublishingStory = false,
                toastMessage = "Upload cancelled"
            )
        }
    }

    fun clearStoryError() {
        _state.update { it.copy(storyError = null) }
    }

    private suspend fun resolveAndUploadMedia(
        context: Context?,
        rawMediaUrl: String,
        folder: String,
        resourceType: String
    ): Result<Pair<String, CloudStorageProvider?>> {
        val clean = rawMediaUrl.trim()
        if (clean.isEmpty() || !isLocalMediaUri(clean) || context == null) {
            return Result.success(clean to null)
        }
        val active = _state.value.storageConfig.resolveProvider(_state.value.preferredStorageProvider)
            ?: return Result.success(clean to null)

        _state.update {
            it.copy(
                isUploadingMedia = true,
                mediaUploadProgress = 0.02f,
                mediaUploadStatus = "Preparing media for ${active.label}...",
                mediaUploadBytesLabel = "",
                mediaUploadCompressionNote = ""
            )
        }
        return try {
            when (
                val outcome = CloudMediaUploader.uploadMediaUri(
                    context = context.applicationContext,
                    sourceUriString = clean,
                    folder = folder,
                    resourceType = resourceType,
                    config = _state.value.storageConfig,
                    preferredProvider = _state.value.preferredStorageProvider,
                    onDetailedProgress = { detail ->
                        val bytesText = if (detail.totalBytes > 0L) {
                            "${formatBytes(detail.uploadedBytes)} / ${formatBytes(detail.totalBytes)}"
                        } else ""
                        _state.update {
                            it.copy(
                                isUploadingMedia = true,
                                mediaUploadProgress = detail.progress,
                                mediaUploadStatus = detail.stage,
                                mediaUploadBytesLabel = bytesText,
                                mediaUploadCompressionNote = detail.compressionNote
                            )
                        }
                    }
                )
            ) {
                is CloudUploadOutcome.Uploaded -> Result.success(outcome.secureUrl to outcome.provider)
                is CloudUploadOutcome.AlreadyRemote -> Result.success(outcome.url to null)
                is CloudUploadOutcome.NotConfigured -> Result.success(clean to null)
                is CloudUploadOutcome.Failed -> Result.failure(IllegalStateException(outcome.message))
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } finally {
            _state.update {
                it.copy(
                    isUploadingMedia = false,
                    mediaUploadProgress = 0f,
                    mediaUploadStatus = "",
                    mediaUploadBytesLabel = "",
                    mediaUploadCompressionNote = ""
                )
            }
        }
    }

    fun createPost(
        type: String,
        text: String,
        mediaTitle: String = "",
        mediaUrl: String = "",
        linkUrl: String = "",
        visibility: String = "public",
        soundUrl: String = "",
        soundTitle: String = "",
        context: Context? = null,
        onSuccess: () -> Unit = {}
    ) {
        val profile = _state.value.profile ?: return
        if (_state.value.isCreatingPost) return
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            _state.update { it.copy(isCreatingPost = true, createPostError = null) }
            val uploadResult = resolveAndUploadMedia(
                context = context,
                rawMediaUrl = mediaUrl,
                folder = "nenowa/posts",
                resourceType = type
            )
            if (uploadResult.isFailure) {
                val msg = uploadResult.exceptionOrNull()?.message ?: "Media upload failed."
                _state.update {
                    it.copy(
                        isCreatingPost = false,
                        createPostError = msg,
                        toastMessage = msg
                    )
                }
                return@launch
            }
            val (resolvedMediaUrl, uploadedProvider) = uploadResult.getOrThrow()
            val savedLocalFallback = isLocalMediaUri(resolvedMediaUrl) && uploadedProvider == null
            socialRepo.createPost(
                author = profile,
                type = type,
                text = text,
                mediaTitle = mediaTitle,
                mediaUrl = resolvedMediaUrl,
                linkUrl = linkUrl,
                visibility = visibility,
                soundUrl = soundUrl,
                soundTitle = soundTitle
            )
                .onSuccess {
                    val toast = if (uploadedProvider != null) {
                        "Published to NENOWA"
                    } else {
                        "Published to NENOWA"
                    }
                    _state.update {
                        it.copy(
                            isCreatingPost = false,
                            createPostError = null,
                            draftSound = null,
                            toastMessage = toast
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    val msg = friendlyErrorMessage(err)
                    _state.update {
                        it.copy(
                            isCreatingPost = false,
                            createPostError = msg,
                            toastMessage = msg
                        )
                    }
                }
        }
    }

    fun updatePost(
        postId: String,
        text: String,
        visibility: String,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        if (_state.value.profile == null) {
            onComplete(false, "Sign in to edit posts.")
            return
        }
        viewModelScope.launch {
            socialRepo.updatePost(postId, text, visibility)
                .onSuccess {
                    showToast("Post updated")
                    onComplete(true, null)
                }
                .onFailure { err ->
                    val msg = friendlyErrorMessage(err)
                    showToast(msg)
                    onComplete(false, msg)
                }
        }
    }

    fun deletePost(post: Post) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            socialRepo.deletePost(post.id, post.authorId, post.authorId == me.uid)
                .onSuccess { showToast("Post deleted") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun reactToPost(post: Post, reaction: String = "like") {
        val me = _state.value.profile ?: return
        if (post.id in _state.value.reactingPostIds) return
        viewModelScope.launch {
            _state.update { it.copy(reactingPostIds = it.reactingPostIds + post.id) }
            socialRepo.reactToPost(post, me, reaction)
                .onFailure { showToast(friendlyErrorMessage(it)) }
            _state.update { it.copy(reactingPostIds = it.reactingPostIds - post.id) }
        }
    }

    fun addComment(
        post: Post,
        text: String,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) = addComment(post = post, text = text, replyToId = "", onComplete = onComplete)

    fun addComment(
        post: Post,
        text: String,
        replyToId: String,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val me = _state.value.profile ?: run {
            onComplete(false, "Sign in to comment.")
            return
        }
        viewModelScope.launch {
            socialRepo.addComment(post, me, text, replyToId)
                .onSuccess { onComplete(true, null) }
                .onFailure { err ->
                    val msg = friendlyErrorMessage(err)
                    showToast(msg)
                    onComplete(false, msg)
                }
        }
    }

    fun deleteComment(post: Post, commentId: String) {
        viewModelScope.launch {
            socialRepo.deleteComment(post, commentId)
                .onSuccess { showToast("Comment deleted") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun toggleSave(postId: String) {
        val me = _state.value.profile ?: return
        val currentlySaved = postId in _state.value.savedIds
        viewModelScope.launch {
            socialRepo.toggleSavePost(me.uid, postId, currentlySaved)
                .onSuccess { showToast(if (currentlySaved) "Removed from Saved" else "Saved") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun toggleFollow(target: UserProfile) {
        val me = _state.value.profile ?: return
        if (target.uid == me.uid) return
        val currently = target.uid in _state.value.followingIds
        viewModelScope.launch {
            socialRepo.toggleFollow(me, target, currently)
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun createStory(
        text: String,
        gradientKey: String,
        type: String = "text",
        mediaUrl: String = "",
        privacy: String = "followers",
        context: Context? = null,
        onSuccess: () -> Unit = {}
    ) {
        val me = _state.value.profile ?: return
        if (_state.value.isPublishingStory) return
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            _state.update { it.copy(isPublishingStory = true, storyError = null) }
            val uploadResult = if (type != "text" && mediaUrl.isNotBlank()) {
                resolveAndUploadMedia(
                    context = context,
                    rawMediaUrl = mediaUrl,
                    folder = "nenowa/stories",
                    resourceType = type
                )
            } else {
                Result.success(mediaUrl to null)
            }
            if (uploadResult.isFailure) {
                val msg = uploadResult.exceptionOrNull()?.message ?: "Status upload failed."
                _state.update { it.copy(isPublishingStory = false, storyError = msg, toastMessage = msg) }
                return@launch
            }
            val (resolvedUrl, provider) = uploadResult.getOrThrow()
            socialRepo.createStory(
                author = me,
                text = text,
                bgGradient = gradientKey,
                type = type,
                mediaUrl = resolvedUrl,
                privacy = privacy
            )
                .onSuccess {
                    _state.update {
                        it.copy(
                            isPublishingStory = false,
                            storyError = null,
                            toastMessage = if (provider != null) "Status uploaded to ${provider.label} (24h)" else "Status posted for 24h"
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    val msg = friendlyErrorMessage(err)
                    _state.update { it.copy(isPublishingStory = false, storyError = msg, toastMessage = msg) }
                }
        }
    }

    fun updateStory(
        storyId: String,
        text: String,
        privacy: String,
        bgGradient: String,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            socialRepo.updateStory(storyId, text, privacy, bgGradient)
                .onSuccess {
                    showToast("Status updated")
                    onComplete(true, null)
                }
                .onFailure { err ->
                    val msg = friendlyErrorMessage(err)
                    showToast(msg)
                    onComplete(false, msg)
                }
        }
    }

    fun deleteStory(storyId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            socialRepo.deleteStory(storyId)
                .onSuccess {
                    showToast("Status deleted")
                    onSuccess()
                }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun recordStoryView(story: Story) {
        val me = _state.value.profile ?: return
        if (story.authorId == me.uid) return
        viewModelScope.launch {
            socialRepo.recordStoryView(story, me)
        }
    }

    fun loadMutedStoryAuthors(context: Context) {
        val prefs = context.getSharedPreferences("nenowa_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getStringSet("muted_story_authors", emptySet()).orEmpty().toSet()
        _state.update { it.copy(mutedStoryAuthorIds = saved) }
    }

    fun toggleMuteStoryAuthor(authorId: String, authorName: String, context: Context) {
        if (authorId.isBlank()) return
        val current = _state.value.mutedStoryAuthorIds
        val next = if (authorId in current) current - authorId else current + authorId
        context.getSharedPreferences("nenowa_prefs", Context.MODE_PRIVATE)
            .edit()
            .putStringSet("muted_story_authors", next)
            .apply()
        _state.update { it.copy(mutedStoryAuthorIds = next) }
        showToast(
            if (authorId in next) "Muted statuses from $authorName"
            else "Unmuted statuses from $authorName"
        )
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { socialRepo.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        val unread = _state.value.notifications.filter { !it.read }.map { it.id }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            socialRepo.markAllNotificationsRead(unread)
                .onSuccess { showToast("All notifications marked read") }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        location: String,
        website: String,
        role: String,
        isPrivate: Boolean
    ) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            socialRepo.updateProfile(me.uid, displayName, username, bio, location, website, role, isPrivate)
                .onSuccess { showToast("Profile updated") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun uploadAndSaveProfilePhoto(
        rawMediaUrl: String,
        isCover: Boolean,
        context: Context
    ) {
        val me = _state.value.profile ?: return
        if (rawMediaUrl.isBlank()) return
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val uploadResult = resolveAndUploadMedia(
                context = context,
                rawMediaUrl = rawMediaUrl,
                folder = if (isCover) "nenowa/covers" else "nenowa/avatars",
                resourceType = "image"
            )
            if (uploadResult.isFailure) {
                showToast(uploadResult.exceptionOrNull()?.message ?: "Photo upload failed.")
                return@launch
            }
            val (resolvedUrl, _) = uploadResult.getOrThrow()
            socialRepo.updateProfileMedia(
                uid = me.uid,
                photoURL = if (isCover) null else resolvedUrl,
                coverURL = if (isCover) resolvedUrl else null
            )
                .onSuccess {
                    _state.update { cur ->
                        cur.copy(
                            profile = cur.profile?.let { p ->
                                if (isCover) p.copy(coverURL = resolvedUrl) else p.copy(photoURL = resolvedUrl)
                            },
                            toastMessage = if (isCover) "Cover banner updated" else "Profile photo updated"
                        )
                    }
                }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun updatePrivacy(
        messagingPrivacy: String,
        groupInvitePrivacy: String,
        showOnlineStatus: Boolean,
        showLastSeen: Boolean,
        showReadReceipts: Boolean
    ) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            socialRepo.updatePrivacySettings(me.uid, messagingPrivacy, groupInvitePrivacy, showOnlineStatus, showLastSeen, showReadReceipts)
                .onSuccess {
                    _state.update { s ->
                        s.copy(
                            userPrivate = s.userPrivate?.copy(
                                messagingPrivacy = messagingPrivacy,
                                groupInvitePrivacy = groupInvitePrivacy,
                                showOnlineStatus = showOnlineStatus,
                                showLastSeen = showLastSeen,
                                showReadReceipts = showReadReceipts
                            )
                        )
                    }
                    showToast("Privacy settings saved")
                }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    // ---- Ecosystem & Safety ----

    fun createEcosystemItem(
        category: String,
        title: String,
        subtitle: String,
        description: String,
        priceUGX: Long?,
        imageURL: String = "",
        context: Context? = null
    ) {
        val me = _state.value.profile ?: return
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val uploadResult = resolveAndUploadMedia(
                context = context,
                rawMediaUrl = imageURL,
                folder = "nenowa/ecosystem",
                resourceType = "image"
            )
            if (uploadResult.isFailure) {
                showToast(uploadResult.exceptionOrNull()?.message ?: "Listing image upload failed.")
                return@launch
            }
            val (resolvedImage, _) = uploadResult.getOrThrow()
            adminRepo.createEcosystemItem(me, category, title, subtitle, description, priceUGX, resolvedImage)
                .onSuccess { showToast("Listing published!") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun deleteEcosystemItem(itemId: String) {
        viewModelScope.launch {
            adminRepo.deleteEcosystemItem(itemId)
                .onSuccess { showToast("Listing deleted") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun toggleMembership(item: EcosystemItem) {
        val me = _state.value.profile ?: return
        val joined = item.id in _state.value.membershipIds
        viewModelScope.launch {
            adminRepo.toggleMembership(me.uid, item, joined)
                .onSuccess { showToast(if (joined) "Removed" else "Joined ${item.title}") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun placeOrder(item: EcosystemItem) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            adminRepo.placeOrder(me.uid, item)
                .onSuccess { showToast("Order created (awaiting payment provider)") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun clearMobiPayResult() {
        _state.update { it.copy(mobiPayResult = null) }
    }

    fun initiateMobiPayPayment(
        itemId: String,
        itemTitle: String,
        amountUGX: Long,
        phoneRaw: String,
        createOrderRecord: Boolean = true
    ) {
        val me = _state.value.profile ?: return
        if (_state.value.isProcessingPayment) return
        val amountErr = validateMobiPayAmount(amountUGX)
        if (amountErr != null) {
            _state.update { it.copy(mobiPayResult = MobiPayResult.Failed(amountErr)) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isProcessingPayment = true, mobiPayResult = null) }
            val result = mobiPayClient.requestCollection(
                phoneRaw = phoneRaw,
                amountUGX = amountUGX,
                description = itemTitle
            )
            if (result is MobiPayResult.Initiated && createOrderRecord) {
                adminRepo.placeOrder(
                    me.uid,
                    EcosystemItem(
                        id = itemId.ifBlank { "wallet_deposit" },
                        title = itemTitle.ifBlank { "MobiPay Payment" },
                        priceUGX = amountUGX
                    )
                ).onFailure { err ->
                    showToast(friendlyErrorMessage(err))
                }
            }
            _state.update {
                it.copy(
                    isProcessingPayment = false,
                    mobiPayResult = result,
                    toastMessage = when (result) {
                        is MobiPayResult.Initiated -> "MobiPay prompt sent. Approve on your phone."
                        is MobiPayResult.Failed -> result.message
                        is MobiPayResult.NotConfigured -> "Configure MobiPay secrets to send live requests."
                        is MobiPayResult.StatusUpdate -> result.message
                    }
                )
            }
        }
    }

    fun checkMobiPayStatus(reference: String) {
        if (_state.value.isProcessingPayment) return
        viewModelScope.launch {
            _state.update { it.copy(isProcessingPayment = true) }
            val result = mobiPayClient.checkPaymentStatus(reference)
            _state.update {
                it.copy(
                    isProcessingPayment = false,
                    mobiPayResult = result,
                    toastMessage = when (result) {
                        is MobiPayResult.StatusUpdate -> result.message
                        is MobiPayResult.Failed -> result.message
                        else -> null
                    }
                )
            }
        }
    }

    fun recordPendingMobiPayOrder(
        itemId: String,
        itemTitle: String,
        amountUGX: Long,
        onRecorded: () -> Unit = {}
    ) {
        val me = _state.value.profile ?: return
        val amountErr = validateMobiPayAmount(amountUGX)
        if (amountErr != null) {
            _state.update { it.copy(mobiPayResult = MobiPayResult.Failed(amountErr)) }
            return
        }
        viewModelScope.launch {
            adminRepo.placeOrder(
                me.uid,
                EcosystemItem(
                    id = itemId.ifBlank { "wallet_deposit" },
                    title = itemTitle.ifBlank { "MobiPay Payment" },
                    priceUGX = amountUGX
                )
            ).onSuccess {
                showToast("Saved as pending provider confirmation")
                onRecorded()
            }.onFailure { err ->
                showToast(friendlyErrorMessage(err))
            }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            adminRepo.submitReport(me.uid, targetType, targetId, reason)
                .onSuccess { showToast("Submitted for moderation review") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    // ---- Messaging ----

    fun startDirectChat(other: UserProfile, onOpened: (String) -> Unit) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            messagingRepo.getOrCreateDirectConversation(me, other)
                .onSuccess(onOpened)
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun createGroup(
        title: String,
        desc: String,
        visibility: String,
        members: List<UserProfile>,
        photoURL: String = "",
        context: Context? = null,
        onCreated: (String) -> Unit
    ) {
        val me = _state.value.profile ?: return
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val uploadResult = resolveAndUploadMedia(
                context = context,
                rawMediaUrl = photoURL,
                folder = "nenowa/group_icons",
                resourceType = "image"
            )
            if (uploadResult.isFailure) {
                showToast(uploadResult.exceptionOrNull()?.message ?: "Could not upload group icon.")
                return@launch
            }
            val (resolvedPhoto, provider) = uploadResult.getOrThrow()
            messagingRepo.createGroupConversation(me, title, desc, visibility, members, resolvedPhoto)
                .onSuccess {
                    showToast(if (provider != null) "Group created with ${provider.label} icon" else "Group created")
                    onCreated(it)
                }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun joinPublicGroup(conv: Conversation, onJoined: (String) -> Unit) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            messagingRepo.joinPublicGroup(conv, me)
                .onSuccess {
                    showToast("Joined ${conv.title}")
                    onJoined(conv.id)
                }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun shareToChat(convId: String, refData: InternalRefData) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            messagingRepo.shareInternalRef(convId, me, refData)
                .onSuccess { showToast("Shared to chat") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun sendTextMessage(
        convId: String,
        text: String,
        viewOnce: Boolean,
        replyTo: ChatMessage?,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val me = _state.value.profile ?: return
        val memberIds = _state.value.conversations.firstOrNull { it.id == convId }?.memberIds.orEmpty()
        viewModelScope.launch {
            messagingRepo.sendTextMessage(convId, me, text, viewOnce, replyTo, memberIds)
                .onSuccess { onComplete(true) }
                .onFailure {
                    showToast(friendlyErrorMessage(it))
                    onComplete(false)
                }
        }
    }

    fun sendImageMessage(
        convId: String,
        mediaUrl: String,
        caption: String = "",
        mediaName: String = "Photo",
        mediaMime: String = "image/jpeg",
        mediaSize: Long = 0L,
        replyTo: ChatMessage? = null,
        context: Context? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val me = _state.value.profile ?: return
        val memberIds = _state.value.conversations.firstOrNull { it.id == convId }?.memberIds.orEmpty()
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val uploadResult = resolveAndUploadMedia(
                context = context,
                rawMediaUrl = mediaUrl,
                folder = "nenowa/chat_media",
                resourceType = "image"
            )
            if (uploadResult.isFailure) {
                showToast(uploadResult.exceptionOrNull()?.message ?: "Photo upload failed.")
                onComplete(false)
                return@launch
            }
            val (resolvedUrl, _) = uploadResult.getOrThrow()
            messagingRepo.sendImageMessage(convId, me, resolvedUrl, caption, mediaName, mediaMime, mediaSize, replyTo, memberIds)
                .onSuccess { onComplete(true) }
                .onFailure {
                    showToast(friendlyErrorMessage(it))
                    onComplete(false)
                }
        }
    }

    fun sendMediaMessage(
        convId: String,
        type: String,
        mediaUrl: String,
        caption: String = "",
        mediaName: String = "",
        mediaMime: String = "",
        mediaSize: Long = 0L,
        mediaDuration: Double = 0.0,
        replyTo: ChatMessage? = null,
        context: Context? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val me = _state.value.profile ?: return
        val memberIds = _state.value.conversations.firstOrNull { it.id == convId }?.memberIds.orEmpty()
        val resourceType = when (type.lowercase()) {
            "video" -> "video"
            "image" -> "image"
            else -> "raw"
        }
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val uploadResult = resolveAndUploadMedia(
                context = context,
                rawMediaUrl = mediaUrl,
                folder = "nenowa/chat_media",
                resourceType = resourceType
            )
            if (uploadResult.isFailure) {
                showToast(uploadResult.exceptionOrNull()?.message ?: "Attachment upload failed.")
                onComplete(false)
                return@launch
            }
            val (resolvedUrl, _) = uploadResult.getOrThrow()
            messagingRepo.sendMediaMessage(
                conversationId = convId,
                sender = me,
                type = type,
                mediaUrl = resolvedUrl,
                caption = caption,
                mediaName = mediaName,
                mediaMime = mediaMime,
                mediaSize = mediaSize,
                mediaDuration = mediaDuration,
                replyTo = replyTo,
                memberIds = memberIds
            )
                .onSuccess { onComplete(true) }
                .onFailure {
                    showToast(friendlyErrorMessage(it))
                    onComplete(false)
                }
        }
    }

    fun markConversationRead(convId: String) {
        val uid = firebaseUser.uid
        viewModelScope.launch {
            messagingRepo.markConversationRead(convId, uid)
        }
    }

    fun editMessage(convId: String, messageId: String, newText: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            messagingRepo.editMessage(convId, messageId, newText)
                .onSuccess { onComplete(true) }
                .onFailure {
                    showToast(friendlyErrorMessage(it))
                    onComplete(false)
                }
        }
    }

    fun deleteMessage(convId: String, messageId: String) {
        viewModelScope.launch {
            messagingRepo.deleteMessage(convId, messageId)
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun markMessagesRead(convId: String, messageIds: List<String>) {
        if (messageIds.isEmpty()) return
        viewModelScope.launch {
            messagingRepo.markMessagesRead(convId, messageIds)
        }
    }

    fun updateGroupInfo(
        conv: Conversation,
        title: String,
        desc: String,
        visibility: String,
        photoURL: String? = null,
        context: Context? = null
    ) {
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val finalPhoto: String? = if (photoURL != null) {
                val uploadResult = resolveAndUploadMedia(
                    context = context,
                    rawMediaUrl = photoURL,
                    folder = "nenowa/group_icons",
                    resourceType = "image"
                )
                if (uploadResult.isFailure) {
                    showToast(uploadResult.exceptionOrNull()?.message ?: "Could not upload group icon.")
                    return@launch
                }
                uploadResult.getOrThrow().first
            } else null
            messagingRepo.updateGroupInfo(conv, title, desc, visibility, finalPhoto)
                .onSuccess { showToast("Group updated") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun addGroupMembers(conv: Conversation, members: List<UserProfile>) {
        viewModelScope.launch {
            messagingRepo.addGroupMembers(conv, members)
                .onSuccess { showToast("Members added") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun removeGroupMember(conv: Conversation, targetUid: String) {
        viewModelScope.launch {
            messagingRepo.removeGroupMember(conv, targetUid)
                .onSuccess { showToast("Member removed") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun toggleGroupAdmin(conv: Conversation, targetUid: String) {
        val isTargetAdmin = targetUid in conv.adminIds
        viewModelScope.launch {
            messagingRepo.toggleGroupAdmin(conv, targetUid)
                .onSuccess { showToast(if (isTargetAdmin) "Admin removed" else "Promoted to group admin") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun leaveGroup(conv: Conversation, onLeft: () -> Unit) {
        val myUid = _state.value.profile?.uid ?: return
        viewModelScope.launch {
            messagingRepo.leaveGroup(conv, myUid)
                .onSuccess {
                    showToast("Left group")
                    onLeft()
                }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun sendSticker(convId: String, id: String, emoji: String, label: String, color: String) {
        val me = _state.value.profile ?: return
        val memberIds = _state.value.conversations.firstOrNull { it.id == convId }?.memberIds.orEmpty()
        viewModelScope.launch {
            messagingRepo.sendStickerMessage(convId, me, id, emoji, label, color, memberIds)
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    // ---- Admin ----

    fun adminSaveSetting(key: String, value: String) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            adminRepo.adminWriteSetting(me, key, value)
                .onSuccess { showToast("Setting saved") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun adminTogglePage(pageId: String, enabled: Boolean) {
        val current = _state.value.disabledPages.toMutableSet()
        if (enabled) current.remove(pageId) else current.add(pageId)
        val arr = JSONArray().apply { current.sorted().forEach { put(it) } }
        adminSaveSetting("disabled_pages", arr.toString())
    }

    fun adminSetStorageProvider(provider: CloudStorageProvider) {
        adminSaveSetting("storage_provider", provider.key)
    }

    fun adminSaveHeroBanner(config: HeroBannerConfig, context: Context? = null) {
        val me = _state.value.profile ?: return
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val uploadResult = resolveAndUploadMedia(
                context = context,
                rawMediaUrl = config.imageUrl,
                folder = "nenowa/hero_banners",
                resourceType = "image"
            )
            if (uploadResult.isFailure) {
                showToast(uploadResult.exceptionOrNull()?.message ?: "Banner image upload failed.")
                return@launch
            }
            val (resolvedUrl, provider) = uploadResult.getOrThrow()
            val updated = config.copy(imageUrl = resolvedUrl)
            adminRepo.adminWriteSetting(me, "hero_banner", serializeHeroBanner(updated))
                .onSuccess {
                    showToast(
                        if (provider != null) "Hero banner uploaded to ${provider.label} & saved!"
                        else "Hero banner saved"
                    )
                }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun adminUpdateUser(target: UserProfile, verified: Boolean, suspended: Boolean, role: String) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            adminRepo.adminUpdateUser(me, target.uid, verified, suspended, role)
                .onSuccess { showToast("Updated ${target.displayName}") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun adminSetPostStatus(post: Post, status: String) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            adminRepo.adminSetPostStatus(me, post.id, status)
                .onSuccess { showToast("Post marked $status") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun adminUpdateReportStatus(reportId: String, status: String) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            adminRepo.adminUpdateReportStatus(me, reportId, status)
                .onSuccess { showToast("Report $status") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun adminUpdateOrderStatus(orderId: String, status: String) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            adminRepo.adminUpdateOrderStatus(me, orderId, status)
                .onSuccess { showToast("Order updated to $status") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun adminPublishStickerPack(name: String, emoji: String, label: String) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            adminRepo.adminPublishStickerPack(me, name, emoji, label)
                .onSuccess { showToast("Sticker pack published") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun adminBroadcast(title: String, body: String) {
        val me = _state.value.profile ?: return
        val ids = _state.value.users.map { it.uid }
        viewModelScope.launch {
            adminRepo.adminBroadcastNotification(me, ids, title, body)
                .onSuccess { showToast("Broadcast sent to ${ids.size} users") }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    // ---- Live Broadcasting ----

    fun startLiveBroadcast(
        title: String,
        description: String,
        category: String,
        streamUrl: String,
        coverUrl: String = "",
        context: Context? = null,
        onStarted: (LiveStream) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val me = _state.value.profile ?: run {
            onError("Sign in to go live.")
            return
        }
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val rawCover = coverUrl.trim().ifBlank { me.coverURL }
            val resolvedCover = if (isLocalMediaUri(rawCover) && context != null) {
                val up = resolveAndUploadMedia(
                    context = context,
                    rawMediaUrl = rawCover,
                    folder = "nenowa/live_covers",
                    resourceType = "image"
                )
                if (up.isFailure) {
                    val msg = up.exceptionOrNull()?.message ?: "Could not upload stream cover."
                    showToast(msg)
                    onError(msg)
                    return@launch
                }
                val candidate = up.getOrThrow().first
                if (candidate.startsWith("https://")) candidate else ""
            } else rawCover
            liveRepo.startBroadcast(
                host = me,
                title = title,
                description = description,
                category = category,
                streamUrl = streamUrl,
                coverUrl = resolvedCover
            ).onSuccess { stream ->
                showToast("You're live on NENOWA!")
                onStarted(stream)
            }.onFailure { err ->
                val msg = friendlyErrorMessage(err)
                showToast(msg)
                onError(msg)
            }
        }
    }

    fun endLiveBroadcast(streamId: String, onEnded: () -> Unit = {}) {
        viewModelScope.launch {
            liveRepo.endBroadcast(streamId)
                .onSuccess {
                    showToast("Broadcast ended")
                    onEnded()
                }
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun updateLiveControls(
        streamId: String,
        cameraMuted: Boolean? = null,
        micMuted: Boolean? = null,
        streamUrl: String? = null,
        pinnedMessage: String? = null,
        title: String? = null,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            liveRepo.updateControls(streamId, cameraMuted, micMuted, streamUrl, pinnedMessage, title)
                .onSuccess { onDone(true) }
                .onFailure {
                    showToast(friendlyErrorMessage(it))
                    onDone(false)
                }
        }
    }

    fun sendLiveChatMessage(
        streamId: String,
        text: String,
        type: String = "chat",
        onComplete: (Boolean) -> Unit = {}
    ) {
        val me = _state.value.profile ?: return
        viewModelScope.launch {
            liveRepo.sendLiveMessage(streamId, me, text, type)
                .onSuccess { onComplete(true) }
                .onFailure {
                    showToast(friendlyErrorMessage(it))
                    onComplete(false)
                }
        }
    }

    fun deleteLiveChatMessage(streamId: String, messageId: String) {
        viewModelScope.launch {
            liveRepo.deleteLiveMessage(streamId, messageId)
                .onFailure { showToast(friendlyErrorMessage(it)) }
        }
    }

    fun sendLiveLikeBurst(streamId: String, delta: Long = 1L) {
        viewModelScope.launch {
            liveRepo.sendLikeBurst(streamId, delta)
        }
    }
}
