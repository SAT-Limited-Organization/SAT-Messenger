package com.example.ui.viewmodel

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.util.Base64
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.OfflineMessageQueue
import com.example.data.local.PendingMessageStatus
import com.example.data.local.PendingOutgoingMessage
import com.example.ui.components.ChatSummaryUiState
import com.example.ui.components.VoiceTranscriptUiState
import java.net.HttpURLConnection
import java.net.URL
import com.example.data.model.AvailabilityStatus
import com.example.data.model.BlockedUser
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.Chat
import com.example.data.model.Community
import com.example.data.model.ContactEntry
import com.example.data.model.CustomSticker
import com.example.data.model.FriendRequest
import com.example.data.model.InviteLink
import com.example.data.model.Message
import com.example.data.model.PrivacySettings
import com.example.data.model.StatusItem
import com.example.data.model.UserProfile
import com.example.BuildConfig
import com.example.calling.CallMediaController
import com.example.calling.CallMediaState
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.repository.AppUpdateRepository
import com.example.data.repository.AppUpdateUiState
import com.example.data.repository.AuthRepository
import com.example.data.repository.AuthUiState
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.DeviceContactInfo
import com.example.data.repository.DeviceContactMatch
import com.example.data.repository.DeviceContactsRepository
import com.example.data.repository.InviteRepository
import com.example.data.repository.GroundingSource
import com.example.data.repository.SatAiMessage
import com.example.data.repository.SatAiMode
import com.example.data.repository.SatAiRepository
import com.example.data.repository.SatAiUiState
import org.json.JSONArray
import org.json.JSONObject
import android.graphics.BitmapFactory
import com.example.data.repository.SocialFeaturesRepository
import com.example.data.repository.ThemePreferencesRepository
import com.example.data.repository.UserRepository
import com.example.data.service.ContactDiscoveryService
import com.example.data.service.FindFriendsDirectoryState
import com.example.notifications.AppNotificationManager
import com.example.notifications.BackgroundNotificationScheduler
import com.example.notifications.NotificationSyncPrefs
import com.example.notifications.SatBackgroundSyncService
import com.example.ui.theme.ChatMessageAnimationStyle
import com.example.ui.theme.ChatThemeCatalog
import com.example.ui.theme.ChatThemeConfig
import com.example.ui.theme.ThemeMode
import com.example.util.MediaAttachmentHelper
import com.example.util.SecondaryUsernameAvailability
import com.example.util.UsernamePolicy
import java.io.File
import java.io.FileOutputStream
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.ai.LiveTranslationManager
import com.example.ai.LiveTranslationVoiceState
import com.example.data.repository.findSupportedLanguageByCode
import com.example.ui.components.MessageTranslationUiState
import com.example.ui.screens.ai.LivePhraseTranslationState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.webrtc.EglBase
import org.webrtc.SurfaceViewRenderer
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

enum class ScreenState {
    CHATS,
    CONVERSATION,
    PROFILE,
    MANUAL,
    SAT_AI,
    FIND_FRIENDS,
    CHAT_THEME,
    VIDEO_TUTORIALS,
    TERMS_OF_SERVICE,
    LIVE_TRANSLATION
}

sealed interface AiChatThemeGenState {
    data object Idle : AiChatThemeGenState
    data object GeneratingPalette : AiChatThemeGenState
    data class GeneratingWallpaper(
        val partialConfig: ChatThemeConfig,
        val summary: String
    ) : AiChatThemeGenState
    data class Preview(
        val config: ChatThemeConfig,
        val summary: String
    ) : AiChatThemeGenState
    data class Error(val message: String) : AiChatThemeGenState
}

class MessengerViewModel(
    context: Context,
    private val authRepository: AuthRepository = AuthRepository(context),
    private val userRepository: UserRepository = UserRepository(context),
    private val chatRepository: ChatRepository = ChatRepository(context),
    private val socialRepository: SocialFeaturesRepository = SocialFeaturesRepository(context),
    private val inviteRepository: InviteRepository = InviteRepository(context),
    private val appNotificationManager: AppNotificationManager = AppNotificationManager(context),
    private val satAiRepository: SatAiRepository = SatAiRepository(),
    private val appUpdateRepository: AppUpdateRepository = AppUpdateRepository(),
    private val deviceContactsRepository: DeviceContactsRepository = DeviceContactsRepository(),
    private val contactDiscoveryService: ContactDiscoveryService = ContactDiscoveryService(),
    private val themePreferencesRepository: ThemePreferencesRepository = ThemePreferencesRepository(context),
    private val callRepository: CallRepository = CallRepository(context),
    private val callMediaController: CallMediaController = CallMediaController(context),
    private val liveTranslationManager: LiveTranslationManager = LiveTranslationManager()
) : ViewModel() {

    private val appContext = context.applicationContext
    private val notificationPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val authState: StateFlow<AuthUiState> = authRepository.authState

    val themeMode: StateFlow<ThemeMode> = themePreferencesRepository.themeModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ThemeMode.SYSTEM
        )

    val defaultChatTheme: StateFlow<ChatThemeConfig> = themePreferencesRepository.defaultChatThemeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ChatThemeConfig()
        )

    val perChatThemes: StateFlow<Map<String, ChatThemeConfig>> = themePreferencesRepository.perChatThemesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyMap()
        )

    val chatMessageAnimationStyle: StateFlow<ChatMessageAnimationStyle> =
        themePreferencesRepository.chatMessageAnimationStyleFlow
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ChatMessageAnimationStyle.SPRING_POP
            )

    val preferredLanguageCode: StateFlow<String> =
        themePreferencesRepository.preferredLanguageCodeFlow
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = "en"
            )

    val autoTranslateMessages: StateFlow<Boolean> =
        themePreferencesRepository.autoTranslateMessagesFlow
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = false
            )

    private val _messageTranslations = MutableStateFlow<Map<String, MessageTranslationUiState>>(emptyMap())
    val messageTranslations: StateFlow<Map<String, MessageTranslationUiState>> = _messageTranslations.asStateFlow()

    private val inFlightTranslations = mutableSetOf<String>()

    private val offlineMessageQueue = OfflineMessageQueue(appContext)
    private val _pendingMessages = MutableStateFlow<List<PendingOutgoingMessage>>(offlineMessageQueue.loadAll())
    val pendingMessages: StateFlow<List<PendingOutgoingMessage>> = _pendingMessages.asStateFlow()

    private val _chatSummaryState = MutableStateFlow<ChatSummaryUiState>(ChatSummaryUiState.Idle)
    val chatSummaryState: StateFlow<ChatSummaryUiState> = _chatSummaryState.asStateFlow()
    private var lastSummaryUnreadOnly = false
    private var chatSummaryJob: Job? = null

    private val _smartReplies = MutableStateFlow<List<String>>(emptyList())
    val smartReplies: StateFlow<List<String>> = _smartReplies.asStateFlow()

    private val _isLoadingSmartReplies = MutableStateFlow(false)
    val isLoadingSmartReplies: StateFlow<Boolean> = _isLoadingSmartReplies.asStateFlow()
    private var smartRepliesJob: Job? = null
    private var lastSmartReplySourceMsgId: String? = null

    private val _voiceTranscripts = MutableStateFlow<Map<String, VoiceTranscriptUiState>>(emptyMap())
    val voiceTranscripts: StateFlow<Map<String, VoiceTranscriptUiState>> = _voiceTranscripts.asStateFlow()
    private val inFlightTranscripts = mutableSetOf<String>()

    private val isFlushingOfflineQueue = AtomicBoolean(false)
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    val liveTranslationVoiceState: StateFlow<LiveTranslationVoiceState> = liveTranslationManager.state

    private val _liveLangACode = MutableStateFlow("en")
    val liveLangACode: StateFlow<String> = _liveLangACode.asStateFlow()

    private val _liveLangBCode = MutableStateFlow("es")
    val liveLangBCode: StateFlow<String> = _liveLangBCode.asStateFlow()

    private val _livePhraseTranslationState = MutableStateFlow<LivePhraseTranslationState>(LivePhraseTranslationState.Idle)
    val livePhraseTranslationState: StateFlow<LivePhraseTranslationState> = _livePhraseTranslationState.asStateFlow()

    private var liveTranslationJob: Job? = null

    private val _chatThemeTargetChatId = MutableStateFlow<String?>(null)
    val chatThemeTargetChatId: StateFlow<String?> = _chatThemeTargetChatId.asStateFlow()

    private val _chatThemeReturnScreen = MutableStateFlow(ScreenState.CHATS)
    private val _videoTutorialsReturnScreen = MutableStateFlow(ScreenState.CHATS)
    private val _termsReturnScreen = MutableStateFlow(ScreenState.CHATS)
    private val _liveTranslationReturnScreen = MutableStateFlow(ScreenState.CHATS)

    private val _aiChatThemeState = MutableStateFlow<AiChatThemeGenState>(AiChatThemeGenState.Idle)
    val aiChatThemeState: StateFlow<AiChatThemeGenState> = _aiChatThemeState.asStateFlow()

    private var aiThemeJob: Job? = null

    private val _currentScreen = MutableStateFlow(ScreenState.CHATS)
    val currentScreen: StateFlow<ScreenState> = _currentScreen.asStateFlow()

    private val _activeChat = MutableStateFlow<Chat?>(null)
    val activeChat: StateFlow<Chat?> = _activeChat.asStateFlow()

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _chats = MutableStateFlow<List<Chat>>(emptyList())
    val chats: StateFlow<List<Chat>> = _chats.asStateFlow()

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private val _directoryUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val directoryUsers: StateFlow<List<UserProfile>> = _directoryUsers.asStateFlow()

    private val _isSyncingDirectory = MutableStateFlow(false)
    val isSyncingDirectory: StateFlow<Boolean> = _isSyncingDirectory.asStateFlow()

    private val _isDirectoryFromCache = MutableStateFlow(false)
    val isDirectoryFromCache: StateFlow<Boolean> = _isDirectoryFromCache.asStateFlow()

    private val _directoryLastSyncedAtMs = MutableStateFlow<Long?>(null)
    val directoryLastSyncedAtMs: StateFlow<Long?> = _directoryLastSyncedAtMs.asStateFlow()

    private val _directorySyncError = MutableStateFlow<String?>(null)
    val directorySyncError: StateFlow<String?> = _directorySyncError.asStateFlow()

    private val _savedContacts = MutableStateFlow<List<ContactEntry>>(emptyList())
    val savedContacts: StateFlow<List<ContactEntry>> = _savedContacts.asStateFlow()

    private val _friendRequests = MutableStateFlow<List<FriendRequest>>(emptyList())
    val friendRequests: StateFlow<List<FriendRequest>> = _friendRequests.asStateFlow()

    private val _deviceContactMatches = MutableStateFlow<Map<String, DeviceContactMatch>>(emptyMap())
    val deviceContactMatches: StateFlow<Map<String, DeviceContactMatch>> = _deviceContactMatches.asStateFlow()

    private val _isSyncingDeviceContacts = MutableStateFlow(false)
    val isSyncingDeviceContacts: StateFlow<Boolean> = _isSyncingDeviceContacts.asStateFlow()

    private val _hasDeviceContactsPermission = MutableStateFlow(
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
    )
    val hasDeviceContactsPermission: StateFlow<Boolean> = _hasDeviceContactsPermission.asStateFlow()

    private val _deviceContactsScannedCount = MutableStateFlow(0)
    val deviceContactsScannedCount: StateFlow<Int> = _deviceContactsScannedCount.asStateFlow()

    val findFriendsDirectoryState: StateFlow<FindFriendsDirectoryState> =
        contactDiscoveryService.directoryState

    private val _secondaryUsernameFeedback = MutableStateFlow<Pair<Boolean, String>?>(null)
    val secondaryUsernameFeedback: StateFlow<Pair<Boolean, String>?> = _secondaryUsernameFeedback.asStateFlow()

    private val _isUpdatingSecondaryUsername = MutableStateFlow(false)
    val isUpdatingSecondaryUsername: StateFlow<Boolean> = _isUpdatingSecondaryUsername.asStateFlow()

    private val _secondaryUsernameAvailability =
        MutableStateFlow<SecondaryUsernameAvailability>(SecondaryUsernameAvailability.Idle)
    val secondaryUsernameAvailability: StateFlow<SecondaryUsernameAvailability> =
        _secondaryUsernameAvailability.asStateFlow()

    private val _statuses = MutableStateFlow<List<StatusItem>>(emptyList())
    val statuses: StateFlow<List<StatusItem>> = _statuses.asStateFlow()

    private val _channels = MutableStateFlow<List<Channel>>(emptyList())
    val channels: StateFlow<List<Channel>> = _channels.asStateFlow()

    private val _communities = MutableStateFlow<List<Community>>(emptyList())
    val communities: StateFlow<List<Community>> = _communities.asStateFlow()

    private val _activeChannel = MutableStateFlow<Channel?>(null)
    val activeChannel: StateFlow<Channel?> = _activeChannel.asStateFlow()

    private val _channelPosts = MutableStateFlow<List<ChannelPost>>(emptyList())
    val channelPosts: StateFlow<List<ChannelPost>> = _channelPosts.asStateFlow()

    private val _showUserSearchDialog = MutableStateFlow(false)
    val showUserSearchDialog: StateFlow<Boolean> = _showUserSearchDialog.asStateFlow()

    private val _blockedUsers = MutableStateFlow<List<BlockedUser>>(emptyList())
    val blockedUsers: StateFlow<List<BlockedUser>> = _blockedUsers.asStateFlow()

    private val _privacySettings = MutableStateFlow(PrivacySettings())
    val privacySettings: StateFlow<PrivacySettings> = _privacySettings.asStateFlow()

    private val _replyingTo = MutableStateFlow<Message?>(null)
    val replyingTo: StateFlow<Message?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<Message?>(null)
    val editingMessage: StateFlow<Message?> = _editingMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Dialog flags
    private val _showNewChatDialog = MutableStateFlow(false)
    val showNewChatDialog: StateFlow<Boolean> = _showNewChatDialog.asStateFlow()

    private val _showReportDialog = MutableStateFlow(false)
    val showReportDialog: StateFlow<Boolean> = _showReportDialog.asStateFlow()

    private val _reportedTarget = MutableStateFlow<Pair<String, String>?>(null)
    val reportedTarget: StateFlow<Pair<String, String>?> = _reportedTarget.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _unreadCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val unreadCounts: StateFlow<Map<String, Int>> = _unreadCounts.asStateFlow()

    private val _totalUnreadCount = MutableStateFlow(0)
    val totalUnreadCount: StateFlow<Int> = _totalUnreadCount.asStateFlow()

    private val _inAppNotification = MutableStateFlow<Triple<String, String, String>?>(null) // (chatId, senderName, previewText)
    val inAppNotification: StateFlow<Triple<String, String, String>?> = _inAppNotification.asStateFlow()

    private val _systemNotificationsEnabled = MutableStateFlow(
        notificationPrefs.getBoolean(KEY_SYSTEM_NOTIFICATIONS_ENABLED, true)
    )
    val systemNotificationsEnabled: StateFlow<Boolean> = _systemNotificationsEnabled.asStateFlow()

    private val _backgroundRunningEnabled = MutableStateFlow(
        NotificationSyncPrefs.isBackgroundRunningEnabled(appContext)
    )
    val backgroundRunningEnabled: StateFlow<Boolean> = _backgroundRunningEnabled.asStateFlow()

    val isBackgroundServiceActive: StateFlow<Boolean> = SatBackgroundSyncService.isRunning

    private val _fcmRegistrationToken = MutableStateFlow(
        NotificationSyncPrefs.getSavedFcmToken(appContext)
    )
    val fcmRegistrationToken: StateFlow<String?> = _fcmRegistrationToken.asStateFlow()

    private val _isAppInForeground = MutableStateFlow(true)
    private val _pendingNotificationChatId = MutableStateFlow<String?>(null)
    private val _pendingDeepLinkInviteCode = MutableStateFlow<String?>(null)
    private val notifiedMessageIds = mutableSetOf<String>()

    // Invite link states
    private val _activeInviteDialogLink = MutableStateFlow<InviteLink?>(null)
    val activeInviteDialogLink: StateFlow<InviteLink?> = _activeInviteDialogLink.asStateFlow()

    private val _showJoinInviteDialog = MutableStateFlow(false)
    val showJoinInviteDialog: StateFlow<Boolean> = _showJoinInviteDialog.asStateFlow()

    private val _joinInvitePrefill = MutableStateFlow("")
    val joinInvitePrefill: StateFlow<String> = _joinInvitePrefill.asStateFlow()

    private val _pendingInvitePreview = MutableStateFlow<InviteLink?>(null)
    val pendingInvitePreview: StateFlow<InviteLink?> = _pendingInvitePreview.asStateFlow()

    private val _inviteLookupError = MutableStateFlow<String?>(null)
    val inviteLookupError: StateFlow<String?> = _inviteLookupError.asStateFlow()

    private val _isResolvingInvite = MutableStateFlow(false)
    val isResolvingInvite: StateFlow<Boolean> = _isResolvingInvite.asStateFlow()

    private val _isJoiningInvite = MutableStateFlow(false)
    val isJoiningInvite: StateFlow<Boolean> = _isJoiningInvite.asStateFlow()

    // SAT Limited AI states
    private val _satAiMessages = MutableStateFlow<List<SatAiMessage>>(emptyList())
    val satAiMessages: StateFlow<List<SatAiMessage>> = _satAiMessages.asStateFlow()

    private val _satAiUiState = MutableStateFlow<SatAiUiState>(SatAiUiState.Idle)
    val satAiUiState: StateFlow<SatAiUiState> = _satAiUiState.asStateFlow()

    private val _satAiMode = MutableStateFlow(SatAiMode.SMART)
    val satAiMode: StateFlow<SatAiMode> = _satAiMode.asStateFlow()

    private val _satAiWebGroundingEnabled = MutableStateFlow(true)
    val satAiWebGroundingEnabled: StateFlow<Boolean> = _satAiWebGroundingEnabled.asStateFlow()

    // App Version Check & Update states
    private val _appUpdateState = MutableStateFlow<AppUpdateUiState>(
        AppUpdateUiState.Idle(BuildConfig.VERSION_NAME)
    )
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    private val _showUpdatePromptDialog = MutableStateFlow(false)
    val showUpdatePromptDialog: StateFlow<Boolean> = _showUpdatePromptDialog.asStateFlow()

    // Custom & WhatsApp Sticker Vault states
    private val _customStickers = MutableStateFlow<List<CustomSticker>>(emptyList())
    val customStickers: StateFlow<List<CustomSticker>> = _customStickers.asStateFlow()

    private val _isImportingStickers = MutableStateFlow(false)
    val isImportingStickers: StateFlow<Boolean> = _isImportingStickers.asStateFlow()

    // Voice & Video Calling states
    private val _calls = MutableStateFlow<List<CallSession>>(emptyList())
    val calls: StateFlow<List<CallSession>> = _calls.asStateFlow()

    private val _activeCall = MutableStateFlow<CallSession?>(null)
    val activeCall: StateFlow<CallSession?> = _activeCall.asStateFlow()

    private val _incomingCall = MutableStateFlow<CallSession?>(null)
    val incomingCall: StateFlow<CallSession?> = _incomingCall.asStateFlow()

    val callMediaState: StateFlow<CallMediaState> = callMediaController.mediaState

    private var messagesJob: Job? = null
    private var chatsJob: Job? = null
    private var profileJob: Job? = null
    private var activeChatJob: Job? = null
    private var directoryJob: Job? = null
    private var directoryRefreshJob: Job? = null
    private var usernameAvailabilityJob: Job? = null
    private var satAiJob: Job? = null
    private var updateCheckJob: Job? = null
    private var friendRequestsJob: Job? = null
    private var callsJob: Job? = null
    private var customStickersJob: Job? = null
    private var activeCallCandidatesJob: Job? = null
    private var callRingTimeoutJob: Job? = null
    private var pendingCallAction: Pair<String, String?>? = null
    private var lastNotifiedIncomingCallId: String? = null
    private var preparedCallMediaId: String? = null
    private var offerSentCallId: String? = null
    private var remoteAnswerAppliedCallId: String? = null
    private var answerSentCallId: String? = null
    private val chatMessageListeners = mutableMapOf<String, Job>()
    private val localPinOverrides = mutableMapOf<String, Boolean>()
    private var currentObservedUserId: String? = null

    init {
        viewModelScope.launch {
            authRepository.attemptAutoSignIn(viewModelScope)
        }

        viewModelScope.launch {
            authState.collectLatest { state ->
                if (state is AuthUiState.Authenticated) {
                    onUserAuthenticated(state.user)
                } else {
                    onUserSignedOut()
                }
            }
        }

        registerConnectivityCallback()
    }

    private fun onUserAuthenticated(user: FirebaseUser) {
        val uid = user.uid
        currentObservedUserId = uid
        loadSatAiSession(uid)
        NotificationSyncPrefs.setLastSignedInUserId(appContext, uid)
        if (_systemNotificationsEnabled.value) {
            BackgroundNotificationScheduler.schedulePeriodicSync(appContext)
        }
        if (_backgroundRunningEnabled.value) {
            SatBackgroundSyncService.startIfAllowed(appContext)
        }
        syncFcmTokenRegistration(uid)
        val resolvedEmail = user.email?.takeIf { it.isNotBlank() }
            ?: user.providerData.firstNotNullOfOrNull { it.email?.takeIf { e -> e.isNotBlank() } }
            ?: ""
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: resolvedEmail.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "SAT Member"

        // Setup or sync profile presence in Firestore
        viewModelScope.launch {
            userRepository.ensureProfileSynced(
                UserProfile(
                    userId = uid,
                    displayName = displayName,
                    email = resolvedEmail,
                    avatarUrl = user.photoUrl?.toString(),
                    availabilityStatus = AvailabilityStatus.AVAILABLE.label,
                    isOnline = true
                )
            )
        }

        if (_appUpdateState.value is AppUpdateUiState.Idle) {
            checkForAppUpdates(userInitiated = false)
        }

        // Observe own profile
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            userRepository.observeUserProfile(uid).collectLatest { profile ->
                _userProfile.value = profile
            }
        }

        // Observe chats
        chatsJob?.cancel()
        chatsJob = viewModelScope.launch {
            chatRepository.observeUserChats(uid).collectLatest { list ->
                val localPinned = loadLocalPinnedChatIds(uid)
                val resolvedList = list.map { chat ->
                    val overridePin = localPinOverrides[chat.id]
                    if (overridePin != null && overridePin == chat.isPinned) {
                        localPinOverrides.remove(chat.id)
                    }
                    val finalPinned = overridePin ?: (chat.isPinned || localPinned.contains(chat.id))
                    if (chat.isPinned && overridePin == null && !localPinned.contains(chat.id)) {
                        saveLocalPinnedChatIds(uid, localPinned + chat.id)
                    }
                    if (finalPinned != chat.isPinned) {
                        chat.copy(
                            isPinned = finalPinned,
                            pinnedAtMs = if (finalPinned) (chat.pinnedAtMs ?: System.currentTimeMillis()) else null
                        )
                    } else {
                        chat
                    }
                }.sortedWith(
                    compareByDescending<Chat> { it.isPinned }
                        .thenByDescending {
                            it.lastTimestamp?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: it.pinnedAtMs ?: 0L
                        }
                        .thenByDescending { it.pinnedAtMs ?: 0L }
                )

                _chats.value = resolvedList
                val activeId = _activeChat.value?.id
                if (activeId != null) {
                    resolvedList.firstOrNull { it.id == activeId }?.let { updated ->
                        _activeChat.value = updated
                    }
                }

                // Open pending chat from notification tap if available
                val pendingId = _pendingNotificationChatId.value
                if (pendingId != null) {
                    val target = resolvedList.firstOrNull { it.id == pendingId }
                    if (target != null) {
                        _pendingNotificationChatId.value = null
                        openChat(target)
                    }
                }

                // Manage unread message listeners
                val currentIds = resolvedList.map { it.id }.toSet()
                val removed = chatMessageListeners.keys - currentIds
                removed.forEach { id ->
                    chatMessageListeners[id]?.cancel()
                    chatMessageListeners.remove(id)
                    _unreadCounts.update { it - id }
                }

                for (chat in resolvedList) {
                    if (!chatMessageListeners.containsKey(chat.id)) {
                        chatMessageListeners[chat.id] = viewModelScope.launch {
                            var isInitialEmission = true
                            chatRepository.observeMessages(chat.id).collectLatest { rawMsgs ->
                                val nowMs = System.currentTimeMillis()
                                val msgs = rawMsgs.filter { !it.isExpired(nowMs) }
                                val latestChat = _chats.value.firstOrNull { it.id == chat.id } ?: chat
                                val isDirectNoReceipts = latestChat.type != "group" && !_privacySettings.value.readReceipts
                                val unread = msgs.count { msg ->
                                    if (msg.senderId == uid || msg.deleted) {
                                        false
                                    } else if (isDirectNoReceipts) {
                                        val msgTs = msg.createdAt?.toDate()?.time
                                        val localReadMs = latestChat.lastLocalReadAtMs
                                        if (localReadMs != null && msgTs != null) {
                                            msgTs > localReadMs
                                        } else {
                                            msg.readBy[uid] != true
                                        }
                                    } else {
                                        msg.readBy[uid] != true
                                    }
                                }
                                _unreadCounts.update { currentMap ->
                                    val updated = currentMap + (chat.id to unread)
                                    _totalUnreadCount.value = updated.values.sum()
                                    updated
                                }

                                val undeliveredIds = msgs
                                    .filter {
                                        it.senderId != uid &&
                                            !it.deleted &&
                                            it.deliveredBy[uid] != true &&
                                            it.readBy[uid] != true
                                    }
                                    .map { it.id }
                                if (undeliveredIds.isNotEmpty() && _activeChat.value?.id != chat.id) {
                                    viewModelScope.launch {
                                        chatRepository.markMessagesAsDelivered(chat.id, undeliveredIds)
                                    }
                                }

                                val latest = msgs.lastOrNull()
                                val isRecent = latest?.createdAt == null ||
                                    (System.currentTimeMillis() - latest.createdAt.toDate().time) < 60_000L

                                if (isInitialEmission) {
                                    isInitialEmission = false
                                    val toSeed = if (isRecent && latest != null) msgs.dropLast(1) else msgs
                                    val seedIds = toSeed.map { it.id }
                                    notifiedMessageIds.addAll(seedIds)
                                    NotificationSyncPrefs.markMessagesSeeded(appContext, uid, seedIds)
                                }

                                val shouldNotifyChat = !latestChat.isMuted &&
                                    (!_isAppInForeground.value || _activeChat.value?.id != chat.id)

                                if (latest != null &&
                                    latest.senderId != uid &&
                                    latest.readBy[uid] != true &&
                                    !latest.deleted &&
                                    shouldNotifyChat &&
                                    notifiedMessageIds.add(latest.id)
                                ) {
                                    val isNewSystemAlert = NotificationSyncPrefs.markMessageNotifiedIfNew(
                                        appContext,
                                        uid,
                                        latest.id
                                    )
                                    val preview = when (latest.type) {
                                        "image" -> if (latest.text.isNotBlank()) "📷 ${latest.text}" else "📷 Photo"
                                        "video" -> if (latest.text.isNotBlank()) "🎥 ${latest.text}" else "🎥 Video clip"
                                        "sticker" -> if (latest.text.isNotBlank()) "🎭 ${latest.text}" else "🎭 Sticker"
                                        "gif" -> if (latest.text.isNotBlank()) "🎞️ ${latest.text}" else "🎞️ GIF"
                                        "file" -> "📎 ${latest.fileName ?: "Document"}"
                                        "audio" -> "🎤 Voice message"
                                        "poll" -> "📊 Poll: ${latest.pollQuestion?.takeIf { it.isNotBlank() } ?: latest.text}"
                                        else -> latest.text
                                    }
                                    val resolvedSender = latest.senderName.takeIf { it.isNotBlank() }
                                        ?: _directoryUsers.value.firstOrNull { it.userId == latest.senderId }?.username
                                        ?: "Colleague"

                                    if (_isAppInForeground.value && _activeChat.value?.id != chat.id) {
                                        _inAppNotification.value = Triple(chat.id, resolvedSender, preview)
                                    }

                                    if (_systemNotificationsEnabled.value && isNewSystemAlert) {
                                        val chatTitle = latestChat.getDisplayNameOrUsername(
                                            currentUserId = uid,
                                            directoryUsers = _directoryUsers.value
                                        )
                                        appNotificationManager.showMessageNotification(
                                            chatId = chat.id,
                                            chatTitle = chatTitle,
                                            senderName = resolvedSender,
                                            messageText = preview,
                                            isGroup = latestChat.type == "group"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hydrate cached directory immediately so synced registered users remain visible offline
        val cachedUsers = userRepository.loadCachedDirectoryUsers(uid).filter { it.userId != uid }
        if (cachedUsers.isNotEmpty()) {
            _directoryUsers.value = cachedUsers
            _isDirectoryFromCache.value = true
            _directoryLastSyncedAtMs.value = userRepository.getLastDirectorySyncTimeMs(uid)
        }

        // Observe colleague & friend directory in real time (and keep cached users on offline/error)
        directoryJob?.cancel()
        directoryJob = viewModelScope.launch {
            userRepository.observeDirectoryUsers().collectLatest { event ->
                val filtered = event.users.filter { it.userId != uid }
                if (filtered.isNotEmpty() || (event.errorMessage == null && !event.isFromCache)) {
                    _directoryUsers.value = filtered
                    val recorrelated = contactDiscoveryService.recorrelateWithRegisteredUsers(
                        registeredUsers = filtered,
                        currentUserId = uid
                    )
                    if (recorrelated.isNotEmpty() || _deviceContactMatches.value.isNotEmpty()) {
                        _deviceContactMatches.value = recorrelated.associate { it.user.userId to it.toDeviceContactMatch() }
                    }
                }
                _isDirectoryFromCache.value = event.isFromCache
                _directorySyncError.value = event.errorMessage
                if (!event.isFromCache && event.errorMessage == null) {
                    _directoryLastSyncedAtMs.value = System.currentTimeMillis()
                }
            }
        }
        refreshDirectoryUsers(silent = true)

        // Observe saved contacts (friends / pinned colleagues)
        viewModelScope.launch {
            userRepository.observeSavedContacts(uid).collectLatest { contacts ->
                _savedContacts.value = contacts
            }
        }

        // Observe friend requests (incoming, outgoing, accepted) and notify on new incoming requests
        friendRequestsJob?.cancel()
        friendRequestsJob = viewModelScope.launch {
            var isInitialReqEmission = true
            userRepository.observeFriendRequests(uid).collectLatest { requests ->
                _friendRequests.value = requests
                val incomingPending = requests.filter { req ->
                    req.status == "pending" && req.toUserId == uid
                }
                val nowMs = System.currentTimeMillis()
                if (isInitialReqEmission) {
                    isInitialReqEmission = false
                    if (!NotificationSyncPrefs.isFriendRequestsSeeded(appContext, uid)) {
                        val staleKeys = incomingPending.mapNotNull { req ->
                            val reqTs = req.updatedAt?.toDate()?.time ?: req.createdAt?.toDate()?.time ?: 0L
                            val isVeryRecent = reqTs == 0L || (nowMs - reqTs) < 60_000L
                            if (!isVeryRecent) {
                                val resolvedId = req.id.ifBlank { FriendRequest.pairId(req.fromUserId, req.toUserId) }
                                "$resolvedId:$reqTs"
                            } else {
                                null
                            }
                        }
                        NotificationSyncPrefs.markFriendRequestsSeeded(appContext, uid, staleKeys)
                    }
                }
                for (req in incomingPending) {
                    val resolvedId = req.id.ifBlank { FriendRequest.pairId(req.fromUserId, req.toUserId) }
                    val reqTs = req.updatedAt?.toDate()?.time ?: req.createdAt?.toDate()?.time ?: 0L
                    val dedupKey = "$resolvedId:$reqTs"
                    if (NotificationSyncPrefs.markFriendRequestNotifiedIfNew(appContext, uid, dedupKey)) {
                        val senderName = req.fromUserName.ifBlank {
                            _directoryUsers.value.firstOrNull { it.userId == req.fromUserId }?.username
                                ?: "SAT Member"
                        }
                        if (_systemNotificationsEnabled.value) {
                            appNotificationManager.showFriendRequestNotification(
                                requestId = resolvedId,
                                fromUserId = req.fromUserId,
                                fromUserName = senderName
                            )
                        }
                        if (_isAppInForeground.value) {
                            _toastMessage.value = "New friend request from $senderName"
                        }
                    }
                }
            }
        }

        // Auto-sync device contacts quietly if permission is already granted
        val contactsPermGranted = contactDiscoveryService.hasReadContactsPermission(appContext)
        _hasDeviceContactsPermission.value = contactsPermGranted
        if (contactsPermGranted) {
            contactDiscoveryService.startObservingContacts(appContext) {
                syncDeviceContacts(appContext, silent = true)
            }
            syncDeviceContacts(appContext, silent = true)
        }

        // Observe privacy settings
        viewModelScope.launch {
            userRepository.observePrivacySettings(uid).collectLatest { settings ->
                _privacySettings.value = settings
            }
        }

        // Observe blocked users
        viewModelScope.launch {
            userRepository.observeBlockedUsers(uid).collectLatest { list ->
                _blockedUsers.value = list
            }
        }

        // Observe Statuses
        viewModelScope.launch {
            socialRepository.observeStatuses().collectLatest { list ->
                _statuses.value = list
            }
        }

        // Observe Channels
        viewModelScope.launch {
            socialRepository.observeChannels().collectLatest { list ->
                _channels.value = list
                val currentActive = _activeChannel.value
                if (currentActive != null) {
                    list.firstOrNull { it.id == currentActive.id }?.let { updated ->
                        _activeChannel.value = updated
                    }
                }
            }
        }

        // Observe Communities
        viewModelScope.launch {
            socialRepository.observeCommunities().collectLatest { list ->
                _communities.value = list
            }
        }

        // Observe Calls for real-time signaling & Call History
        callsJob?.cancel()
        callsJob = viewModelScope.launch {
            callRepository.observeUserCalls(uid).collectLatest { list ->
                _calls.value = list
                reconcileIncomingAndActiveCalls(uid, list)
            }
        }

        // Observe phone-number-linked WhatsApp / Custom Sticker Vault
        customStickersJob?.cancel()
        customStickersJob = viewModelScope.launch {
            userRepository.observeCustomStickers(uid).collectLatest { stickers ->
                _customStickers.value = stickers
            }
        }

        // Handle pending deep-link invite if received prior to auth
        _pendingDeepLinkInviteCode.value?.let { code ->
            _pendingDeepLinkInviteCode.value = null
            openJoinInviteDialog(code)
        }

        flushOfflineQueue()
    }

    private fun onUserSignedOut() {
        messagesJob?.cancel()
        chatsJob?.cancel()
        profileJob?.cancel()
        activeChatJob?.cancel()
        directoryJob?.cancel()
        directoryRefreshJob?.cancel()
        usernameAvailabilityJob?.cancel()
        satAiJob?.cancel()
        friendRequestsJob?.cancel()
        callsJob?.cancel()
        customStickersJob?.cancel()
        cleanupActiveCallMediaSession()
        chatMessageListeners.values.forEach { it.cancel() }
        chatMessageListeners.clear()
        notifiedMessageIds.clear()
        localPinOverrides.clear()
        _customStickers.value = emptyList()
        _isImportingStickers.value = false
        lastNotifiedIncomingCallId = null
        pendingCallAction = null
        contactDiscoveryService.stopObservingContacts()
        contactDiscoveryService.clear()
        BackgroundNotificationScheduler.cancelAll(appContext)
        SatBackgroundSyncService.stop(appContext)
        NotificationSyncPrefs.setAppInForeground(false)
        NotificationSyncPrefs.clearLastSignedInUserId(appContext)
        currentObservedUserId?.let { NotificationSyncPrefs.clearUser(appContext, it) }
        currentObservedUserId = null
        appNotificationManager.cancelAll()
        _unreadCounts.value = emptyMap()
        _totalUnreadCount.value = 0
        _inAppNotification.value = null
        _calls.value = emptyList()
        _activeCall.value = null
        _incomingCall.value = null
        _chats.value = emptyList()
        _messages.value = emptyList()
        _directoryUsers.value = emptyList()
        _isSyncingDirectory.value = false
        _isDirectoryFromCache.value = false
        _directoryLastSyncedAtMs.value = null
        _directorySyncError.value = null
        _savedContacts.value = emptyList()
        _friendRequests.value = emptyList()
        _deviceContactMatches.value = emptyMap()
        _deviceContactsScannedCount.value = 0
        _isSyncingDeviceContacts.value = false
        _secondaryUsernameFeedback.value = null
        _isUpdatingSecondaryUsername.value = false
        _secondaryUsernameAvailability.value = SecondaryUsernameAvailability.Idle
        _userProfile.value = null
        _activeChat.value = null
        _replyingTo.value = null
        _editingMessage.value = null
        _activeChannel.value = null
        _activeInviteDialogLink.value = null
        _showJoinInviteDialog.value = false
        _pendingInvitePreview.value = null
        _satAiMessages.value = emptyList()
        _satAiMode.value = SatAiMode.SMART
        _satAiWebGroundingEnabled.value = true
        _satAiUiState.value = SatAiUiState.Idle
        _currentScreen.value = ScreenState.CHATS
    }

    fun signInWithGoogle(activity: Activity) {
        authRepository.signInWithGoogle(activity, viewModelScope) { err ->
            _toastMessage.value = err
        }
    }

    fun clearAuthError() {
        authRepository.clearError()
    }

    fun signOut() {
        viewModelScope.launch {
            runCatching { FirebaseMessaging.getInstance().unsubscribeFromTopic(FCM_TOPIC_ANNOUNCEMENTS) }
            userRepository.disableFcmToken()
            userRepository.updatePresence(false)
            authRepository.signOut(viewModelScope)
        }
    }

    fun navigateTo(screen: ScreenState) {
        _currentScreen.value = screen
        if (screen == ScreenState.PROFILE) {
            clearSecondaryUsernameFeedback()
            if (_appUpdateState.value is AppUpdateUiState.Idle) {
                checkForAppUpdates(userInitiated = false)
            }
        }
    }

    fun openChat(chat: Chat) {
        _activeChat.value = chat
        _currentScreen.value = ScreenState.CONVERSATION
        _replyingTo.value = null
        _editingMessage.value = null
        if (_inAppNotification.value?.first == chat.id) {
            _inAppNotification.value = null
        }
        appNotificationManager.cancelChatNotification(chat.id)
        _unreadCounts.update { it + (chat.id to 0) }
        _totalUnreadCount.value = _unreadCounts.value.values.sum()

        activeChatJob?.cancel()
        activeChatJob = viewModelScope.launch {
            chatRepository.observeChat(chat.id).collectLatest { updatedChat ->
                if (updatedChat != null) {
                    val sessionMerged = _chats.value.firstOrNull { it.id == chat.id }
                    _activeChat.value = updatedChat.copy(
                        isPinned = sessionMerged?.isPinned ?: updatedChat.isPinned,
                        isMuted = sessionMerged?.isMuted ?: updatedChat.isMuted,
                        pinnedAtMs = sessionMerged?.pinnedAtMs ?: updatedChat.pinnedAtMs,
                        lastLocalReadAtMs = sessionMerged?.lastLocalReadAtMs ?: updatedChat.lastLocalReadAtMs
                    )
                }
            }
        }

        _smartReplies.value = emptyList()
        _isLoadingSmartReplies.value = false
        lastSmartReplySourceMsgId = null
        smartRepliesJob?.cancel()

        val shouldSendReceipts = chat.type == "group" || _privacySettings.value.readReceipts

        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            chatRepository.observeMessages(chat.id).collectLatest { rawList ->
                val list = rawList.filter { !it.isExpired() }
                _messages.value = list
                val myUid = _userProfile.value?.userId ?: authRepository.authState.value.let {
                    (it as? AuthUiState.Authenticated)?.user?.uid
                }
                val currentChat = _activeChat.value ?: chat
                val allowReceipts = currentChat.type == "group" || _privacySettings.value.readReceipts
                if (!myUid.isNullOrBlank() && list.any { it.senderId != myUid && it.readBy[myUid] != true && !it.deleted }) {
                    viewModelScope.launch {
                        chatRepository.markMessagesAsRead(chat.id, sendReceipts = allowReceipts)
                    }
                }
                val latestIncoming = list.lastOrNull {
                    it.senderId != myUid && !it.deleted && it.type == "text" && it.text.isNotBlank()
                }
                if (latestIncoming != null &&
                    list.lastOrNull()?.id == latestIncoming.id &&
                    latestIncoming.id != lastSmartReplySourceMsgId
                ) {
                    requestSmartRepliesForActiveChat(list)
                }
                if (autoTranslateMessages.value) {
                    list.takeLast(15).forEach { msg ->
                        if (msg.senderId != myUid &&
                            !msg.deleted &&
                            msg.type != "poll" &&
                            msg.text.isNotBlank() &&
                            !_messageTranslations.value.containsKey(msg.id)
                        ) {
                            translateMessage(msg, force = false)
                        }
                    }
                }
            }
        }

        // Mark messages as read (honoring WhatsApp reciprocal read receipt rule in direct chats)
        viewModelScope.launch {
            chatRepository.markMessagesAsRead(chat.id, sendReceipts = shouldSendReceipts)
        }
    }

    fun setTyping(isTyping: Boolean) {
        val chat = _activeChat.value ?: return
        viewModelScope.launch {
            chatRepository.setTyping(chat.id, isTyping)
        }
    }

    fun leaveChat() {
        val chat = _activeChat.value
        if (chat != null) {
            viewModelScope.launch {
                chatRepository.setTyping(chat.id, false)
            }
        }
        activeChatJob?.cancel()
        smartRepliesJob?.cancel()
        chatSummaryJob?.cancel()
        _smartReplies.value = emptyList()
        _isLoadingSmartReplies.value = false
        _chatSummaryState.value = ChatSummaryUiState.Idle
        lastSmartReplySourceMsgId = null
        _activeChat.value = null
        _replyingTo.value = null
        _editingMessage.value = null
        _currentScreen.value = ScreenState.CHATS
    }

    fun openDirectChatWithUser(targetUser: UserProfile) {
        val current = _userProfile.value ?: return
        val isSelf = targetUser.userId == current.userId
        val targetName = targetUser.displayName.takeIf { it.isNotBlank() }
            ?: targetUser.email.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "User"
        val currentName = current.displayName.takeIf { it.isNotBlank() }
            ?: current.email.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "User"

        viewModelScope.launch {
            val result = chatRepository.getOrCreateDirectChat(
                targetUserId = targetUser.userId,
                targetUserName = targetName,
                currentUserName = currentName
            )
            result.onSuccess { chatId ->
                val chat = Chat(
                    id = chatId,
                    type = "direct",
                    memberIds = if (isSelf) listOf(current.userId) else listOf(current.userId, targetUser.userId),
                    name = if (isSelf) "$currentName (You)" else targetName,
                    participantNames = if (isSelf) {
                        mapOf(current.userId to currentName)
                    } else {
                        mapOf(current.userId to currentName, targetUser.userId to targetName)
                    }
                )
                openChat(chat)
                closeNewChatDialog()
            }.onFailure {
                _toastMessage.value = "Failed to start conversation: ${it.localizedMessage}"
            }
        }
    }

    fun openSelfChat() {
        val current = _userProfile.value ?: return
        openDirectChatWithUser(current)
    }

    private fun resolveCurrentUserIdentity(): Triple<String, String, String?>? {
        val profile = _userProfile.value
        val authUser = authRepository.getCurrentUser()
        val uid = profile?.userId?.takeIf { it.isNotBlank() } ?: authUser?.uid ?: return null
        val displayName = profile?.username?.takeIf { it.isNotBlank() }
            ?: authUser?.displayName?.takeIf { it.isNotBlank() }
            ?: authUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "SAT Member"
        val avatarUrl = profile?.avatarUrl ?: authUser?.photoUrl?.toString()
        return Triple(uid, displayName, avatarUrl)
    }

    fun createGroupChat(
        name: String,
        selectedMemberIds: List<String>,
        description: String? = null,
        iconUrl: String? = null
    ) {
        val identity = resolveCurrentUserIdentity()
        if (identity == null) {
            _toastMessage.value = "Please sign in with Google before creating a group."
            return
        }
        val (uid, currentUserName, _) = identity
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) {
            _toastMessage.value = "Group room name cannot be empty"
            return
        }
        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val cleanMembers = selectedMemberIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        viewModelScope.launch {
            val result = chatRepository.createGroupRoom(
                name = cleanName,
                description = cleanDesc,
                selectedMemberIds = cleanMembers,
                currentUserName = currentUserName,
                iconUrl = iconUrl
            )
            result.onSuccess { roomId ->
                val chat = Chat(
                    id = roomId,
                    type = "group",
                    name = cleanName,
                    description = cleanDesc,
                    iconUrl = iconUrl,
                    memberIds = (cleanMembers + uid).distinct(),
                    adminIds = listOf(uid),
                    createdBy = uid
                )
                openChat(chat)
                closeNewChatDialog()
                _toastMessage.value = "Group \"$cleanName\" created."
            }.onFailure {
                _toastMessage.value = "Failed to create group room: ${it.localizedMessage}"
            }
        }
    }

    fun addMembersToGroupChat(chatId: String, memberIds: List<String>) {
        val cleanIds = memberIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return
        viewModelScope.launch {
            chatRepository.addMembersToGroup(chatId, cleanIds)
                .onSuccess {
                    if (_activeChat.value?.id == chatId) {
                        _activeChat.update { chat ->
                            chat?.copy(memberIds = (chat.memberIds + cleanIds).distinct())
                        }
                    }
                    _toastMessage.value = "Added ${cleanIds.size} member${if (cleanIds.size == 1) "" else "s"} to group."
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to add participants."
                }
        }
    }

    fun updateGroupIcon(chatId: String, iconUrl: String?) {
        val cleanIcon = iconUrl?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val result = chatRepository.updateGroupIcon(chatId, cleanIcon)
            result.onSuccess {
                if (_activeChat.value?.id == chatId) {
                    _activeChat.update { it?.copy(iconUrl = cleanIcon) }
                }
                _toastMessage.value = if (cleanIcon != null) "Group icon updated." else "Group icon removed."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update group icon."
            }
        }
    }

    fun updateGroupSettings(chatId: String, name: String, description: String?) {
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) {
            _toastMessage.value = "Group room name cannot be empty."
            return
        }
        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        viewModelScope.launch {
            val result = chatRepository.updateGroupSettings(chatId, cleanName, cleanDesc)
            result.onSuccess {
                if (_activeChat.value?.id == chatId) {
                    _activeChat.update { it?.copy(name = cleanName, description = cleanDesc) }
                }
                _toastMessage.value = "Group settings updated."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update group settings."
            }
        }
    }

    fun sendMessage(
        text: String,
        type: String = "text",
        attachmentUrl: String? = null,
        fileName: String? = null,
        fileSize: Long? = null,
        durationSeconds: Int? = null
    ) {
        val chat = _activeChat.value ?: return
        val current = _userProfile.value ?: return
        val reply = _replyingTo.value

        if (text.isBlank() && attachmentUrl == null) return
        _replyingTo.value = null
        _smartReplies.value = emptyList()
        _isLoadingSmartReplies.value = false

        val canQueueOffline = type == "text" && attachmentUrl == null && text.isNotBlank()
        if (canQueueOffline && !isDeviceOnline()) {
            val queued = PendingOutgoingMessage(
                localId = UUID.randomUUID().toString(),
                chatId = chat.id,
                text = text.trim(),
                type = type,
                replyToId = reply?.id,
                replyToText = reply?.let { if (it.deleted) "Deleted message" else it.text.take(120) },
                replyToSender = reply?.senderName,
                disappearingTimerSeconds = chat.disappearingTimerSeconds,
                status = PendingMessageStatus.QUEUED
            )
            _pendingMessages.value = offlineMessageQueue.enqueue(queued)
            _toastMessage.value = "Queued offline. Will send when back online."
            return
        }

        viewModelScope.launch {
            runCatching { chatRepository.setTyping(chat.id, false) }
            val result = chatRepository.sendMessage(
                chatId = chat.id,
                senderName = current.displayName,
                text = text,
                type = type,
                attachmentUrl = attachmentUrl,
                fileName = fileName,
                fileSize = fileSize,
                durationSeconds = durationSeconds,
                replyTo = reply,
                disappearingTimerSeconds = chat.disappearingTimerSeconds
            )
            result.onFailure { err ->
                if (canQueueOffline) {
                    val failedItem = PendingOutgoingMessage(
                        localId = UUID.randomUUID().toString(),
                        chatId = chat.id,
                        text = text.trim(),
                        type = type,
                        replyToId = reply?.id,
                        replyToText = reply?.let { if (it.deleted) "Deleted message" else it.text.take(120) },
                        replyToSender = reply?.senderName,
                        disappearingTimerSeconds = chat.disappearingTimerSeconds,
                        status = PendingMessageStatus.FAILED,
                        errorMessage = err.localizedMessage
                    )
                    _pendingMessages.value = offlineMessageQueue.enqueue(failedItem)
                    _toastMessage.value = "Send failed. Saved to offline retry queue."
                } else {
                    _toastMessage.value = err.localizedMessage ?: "Failed to send message."
                }
            }
        }
    }

    fun sendMediaMessage(
        caption: String,
        attachmentUrl: String,
        type: String = "image",
        fileName: String? = null,
        fileSize: Long? = null,
        durationSeconds: Int? = null
    ) {
        sendMessage(
            text = caption,
            type = type,
            attachmentUrl = attachmentUrl,
            fileName = fileName,
            fileSize = fileSize,
            durationSeconds = durationSeconds
        )
    }

    fun setReplyingTo(message: Message?) {
        _replyingTo.value = message
        if (message != null) {
            _editingMessage.value = null
        }
    }

    fun setEditingMessage(message: Message?) {
        _editingMessage.value = message
        if (message != null) {
            _replyingTo.value = null
        }
    }

    fun editMessage(message: Message, newText: String) {
        val chat = _activeChat.value ?: return
        val cleanText = newText.trim()
        if (cleanText.isBlank()) {
            _toastMessage.value = "Edited message cannot be empty."
            return
        }
        viewModelScope.launch {
            chatRepository.setTyping(chat.id, false)
            chatRepository.editMessage(chat.id, message.id, cleanText)
                .onSuccess {
                    _editingMessage.value = null
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to update message."
                }
        }
    }

    fun deleteMessage(message: Message) {
        val chat = _activeChat.value ?: return
        viewModelScope.launch {
            if (_editingMessage.value?.id == message.id) {
                _editingMessage.value = null
            }
            chatRepository.deleteMessage(chat.id, message.id)
        }
    }

    fun reactToMessage(messageId: String, emoji: String) {
        val chat = _activeChat.value ?: return
        viewModelScope.launch {
            val result = chatRepository.toggleMessageReaction(chat.id, messageId, emoji)
            result.onFailure {
                _toastMessage.value = "Failed to update reaction: ${it.localizedMessage}"
            }
        }
    }

    fun sendPoll(question: String, options: List<String>, allowMultiple: Boolean) {
        val chat = _activeChat.value ?: return
        val current = _userProfile.value ?: return
        val reply = _replyingTo.value
        val cleanQuestion = question.trim()
        val cleanOptions = options.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanQuestion.isBlank() || cleanOptions.size < 2) {
            _toastMessage.value = "Enter a poll question and at least 2 options."
            return
        }
        viewModelScope.launch {
            chatRepository.setTyping(chat.id, false)
            chatRepository.sendPollMessage(
                chatId = chat.id,
                senderName = current.displayName,
                question = cleanQuestion,
                options = cleanOptions,
                allowMultiple = allowMultiple,
                replyTo = reply,
                disappearingTimerSeconds = chat.disappearingTimerSeconds
            ).onSuccess {
                _replyingTo.value = null
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to create poll."
            }
        }
    }

    fun votePoll(messageId: String, optionIndex: Int) {
        val chat = _activeChat.value ?: return
        viewModelScope.launch {
            chatRepository.votePoll(chat.id, messageId, optionIndex)
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to submit vote."
                }
        }
    }

    fun closePoll(messageId: String) {
        val chat = _activeChat.value ?: return
        viewModelScope.launch {
            chatRepository.closePoll(chat.id, messageId)
                .onSuccess {
                    _toastMessage.value = "Poll closed."
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to close poll."
                }
        }
    }

    fun setPreferredLanguageCode(code: String) {
        val targetLang = findSupportedLanguageByCode(code)
        viewModelScope.launch {
            themePreferencesRepository.setPreferredLanguageCode(targetLang.code)
            _messageTranslations.value = emptyMap()
            inFlightTranslations.clear()
            _liveLangACode.value = targetLang.code
            if (_liveLangBCode.value == targetLang.code) {
                _liveLangBCode.value = if (targetLang.code == "en") "es" else "en"
            }
            if (autoTranslateMessages.value && _activeChat.value != null) {
                val myUid = _userProfile.value?.userId
                _messages.value.takeLast(12).forEach { msg ->
                    if (msg.senderId != myUid && !msg.deleted && msg.type != "poll" && msg.text.isNotBlank()) {
                        translateMessage(msg, force = true)
                    }
                }
            }
        }
    }

    fun setAutoTranslateMessages(enabled: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository.setAutoTranslateMessages(enabled)
            if (enabled && _activeChat.value != null) {
                val myUid = _userProfile.value?.userId
                _messages.value.takeLast(12).forEach { msg ->
                    if (msg.senderId != myUid &&
                        !msg.deleted &&
                        msg.type != "poll" &&
                        msg.text.isNotBlank() &&
                        !_messageTranslations.value.containsKey(msg.id)
                    ) {
                        translateMessage(msg, force = false)
                    }
                }
            }
        }
    }

    fun translateMessage(message: Message, force: Boolean = false) {
        if (message.deleted || message.type == "poll" || message.text.isBlank()) return
        val existing = _messageTranslations.value[message.id]
        if (!force && existing is MessageTranslationUiState.Translated) {
            _messageTranslations.update { current ->
                current + (message.id to existing.copy(showOriginal = false))
            }
            return
        }
        if (!inFlightTranslations.add(message.id)) return
        val targetLang = findSupportedLanguageByCode(preferredLanguageCode.value)
        _messageTranslations.update { current ->
            current + (message.id to MessageTranslationUiState.Loading)
        }
        viewModelScope.launch {
            try {
                val result = satAiRepository.translateMessageText(
                    text = message.text,
                    targetLanguageName = targetLang.displayName
                )
                result.onSuccess { translated ->
                    _messageTranslations.update { current ->
                        current + (
                            message.id to MessageTranslationUiState.Translated(
                                detectedSourceLanguage = translated.detectedLanguage,
                                targetLanguage = targetLang.displayName,
                                translatedText = translated.translatedText,
                                showOriginal = false
                            )
                            )
                    }
                }.onFailure { err ->
                    _messageTranslations.update { current ->
                        current + (
                            message.id to MessageTranslationUiState.Error(
                                err.localizedMessage ?: "Translation failed."
                            )
                            )
                    }
                }
            } finally {
                inFlightTranslations.remove(message.id)
            }
        }
    }

    fun toggleShowOriginalTranslation(messageId: String) {
        _messageTranslations.update { current ->
            val existing = current[messageId]
            if (existing is MessageTranslationUiState.Translated) {
                current + (messageId to existing.copy(showOriginal = !existing.showOriginal))
            } else {
                current
            }
        }
    }

    fun openLiveTranslation(fromScreen: ScreenState = _currentScreen.value) {
        if (fromScreen != ScreenState.LIVE_TRANSLATION) {
            _liveTranslationReturnScreen.value = fromScreen
        }
        val myCode = preferredLanguageCode.value
        _liveLangACode.value = myCode
        if (_liveLangBCode.value == myCode) {
            _liveLangBCode.value = if (myCode == "en") "es" else "en"
        }
        _currentScreen.value = ScreenState.LIVE_TRANSLATION
    }

    fun closeLiveTranslation() {
        stopLiveTranslationSession()
        _currentScreen.value = _liveTranslationReturnScreen.value
    }

    fun setLiveLanguageA(code: String) {
        _liveLangACode.value = findSupportedLanguageByCode(code).code
    }

    fun setLiveLanguageB(code: String) {
        _liveLangBCode.value = findSupportedLanguageByCode(code).code
    }

    fun swapLiveTranslationLanguages() {
        val oldA = _liveLangACode.value
        _liveLangACode.value = _liveLangBCode.value
        _liveLangBCode.value = oldA
    }

    fun startLiveTranslationSession() {
        val langA = findSupportedLanguageByCode(_liveLangACode.value).displayName
        val langB = findSupportedLanguageByCode(_liveLangBCode.value).displayName
        liveTranslationJob?.cancel()
        liveTranslationJob = viewModelScope.launch {
            liveTranslationManager.startSession(langA, langB)
        }
    }

    fun stopLiveTranslationSession() {
        liveTranslationJob?.cancel()
        liveTranslationJob = null
        liveTranslationManager.stopSession()
    }

    fun translateLivePhrase(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val sourceLang = findSupportedLanguageByCode(_liveLangACode.value)
        val targetLang = findSupportedLanguageByCode(_liveLangBCode.value)
        _livePhraseTranslationState.value = LivePhraseTranslationState.Loading
        viewModelScope.launch {
            satAiRepository.translateMessageText(
                text = clean,
                targetLanguageName = targetLang.displayName,
                sourceLanguageName = sourceLang.displayName
            ).onSuccess { result ->
                _livePhraseTranslationState.value = LivePhraseTranslationState.Success(
                    sourceLanguage = result.detectedLanguage,
                    targetLanguage = targetLang.displayName,
                    originalText = clean,
                    translatedText = result.translatedText
                )
            }.onFailure { err ->
                _livePhraseTranslationState.value = LivePhraseTranslationState.Error(
                    err.localizedMessage ?: "Phrase translation failed."
                )
            }
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            val result = chatRepository.deleteChat(chatId)
            result.onSuccess {
                if (_activeChat.value?.id == chatId) {
                    leaveChat()
                }
                _unreadCounts.update { it - chatId }
                _totalUnreadCount.value = _unreadCounts.value.values.sum()
                localPinOverrides.remove(chatId)
                val uid = _userProfile.value?.userId ?: Firebase.auth.currentUser?.uid
                if (!uid.isNullOrBlank()) {
                    saveLocalPinnedChatIds(uid, loadLocalPinnedChatIds(uid) - chatId)
                }
                _toastMessage.value = "Chat deleted successfully."
            }.onFailure {
                _toastMessage.value = "Failed to delete chat: ${it.localizedMessage}"
            }
        }
    }

    fun togglePinChat(chat: Chat) {
        setChatPinned(chat.id, !chat.isPinned)
    }

    fun setChatPinned(chatId: String, isPinned: Boolean) {
        val uid = _userProfile.value?.userId ?: Firebase.auth.currentUser?.uid ?: return
        val nowMs = System.currentTimeMillis()
        localPinOverrides[chatId] = isPinned

        val updatedPrefs = if (isPinned) {
            loadLocalPinnedChatIds(uid) + chatId
        } else {
            loadLocalPinnedChatIds(uid) - chatId
        }
        saveLocalPinnedChatIds(uid, updatedPrefs)

        _chats.update { current ->
            current.map { chat ->
                if (chat.id == chatId) {
                    chat.copy(
                        isPinned = isPinned,
                        pinnedAtMs = if (isPinned) nowMs else null
                    )
                } else {
                    chat
                }
            }.sortedWith(
                compareByDescending<Chat> { it.isPinned }
                    .thenByDescending {
                        it.lastTimestamp?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: it.pinnedAtMs ?: 0L
                    }
                    .thenByDescending { it.pinnedAtMs ?: 0L }
            )
        }
        _activeChat.update { current ->
            if (current?.id == chatId) {
                current.copy(
                    isPinned = isPinned,
                    pinnedAtMs = if (isPinned) nowMs else null
                )
            } else {
                current
            }
        }
        _toastMessage.value = if (isPinned) "Chat pinned to top." else "Chat unpinned."

        viewModelScope.launch {
            val result = chatRepository.setChatPinned(chatId, isPinned)
            result.onSuccess {
                localPinOverrides.remove(chatId)
            }
        }
    }

    private fun loadLocalPinnedChatIds(uid: String): Set<String> {
        return notificationPrefs.getStringSet("$KEY_PINNED_CHATS_PREFIX$uid", emptySet())
            ?.toSet()
            ?: emptySet()
    }

    private fun saveLocalPinnedChatIds(uid: String, ids: Set<String>) {
        notificationPrefs.edit()
            .putStringSet("$KEY_PINNED_CHATS_PREFIX$uid", ids)
            .apply()
    }

    fun setChatMuted(chatId: String, isMuted: Boolean) {
        _chats.update { list ->
            list.map { if (it.id == chatId) it.copy(isMuted = isMuted) else it }
        }
        _activeChat.update { current ->
            if (current?.id == chatId) current.copy(isMuted = isMuted) else current
        }
        _toastMessage.value = if (isMuted) "Notifications muted." else "Notifications unmuted."
        viewModelScope.launch {
            chatRepository.setChatMuted(chatId, isMuted).onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update mute setting."
            }
        }
    }

    fun setDisappearingTimer(chatId: String, timerSeconds: Long) {
        _chats.update { list ->
            list.map { if (it.id == chatId) it.copy(disappearingTimerSeconds = timerSeconds) else it }
        }
        _activeChat.update { current ->
            if (current?.id == chatId) current.copy(disappearingTimerSeconds = timerSeconds) else current
        }
        val label = when (timerSeconds) {
            86400L -> "24 hours"
            604800L -> "7 days"
            7776000L -> "90 days"
            else -> "Off"
        }
        _toastMessage.value = "Disappearing messages: $label"
        viewModelScope.launch {
            chatRepository.setDisappearingTimer(chatId, timerSeconds).onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update timer."
            }
        }
    }

    fun pinMessage(chatId: String, message: Message) {
        val preview = when {
            message.deleted -> "Deleted message"
            message.type == "poll" -> "📊 ${message.pollQuestion?.takeIf { it.isNotBlank() } ?: message.text}"
            message.type == "audio" -> "🎤 Voice message"
            message.type == "image" -> if (message.text.isNotBlank()) "📷 ${message.text}" else "📷 Photo"
            message.type == "video" -> if (message.text.isNotBlank()) "🎬 ${message.text}" else "🎬 Video"
            message.type == "file" -> "📎 ${message.fileName ?: message.text.ifBlank { "Attachment" }}"
            else -> message.text.ifBlank { message.type }
        }.take(300)
        val sender = message.senderName.ifBlank { "Member" }.take(100)
        _activeChat.update { current ->
            if (current?.id == chatId) {
                current.copy(
                    pinnedMessageId = message.id,
                    pinnedMessageText = preview,
                    pinnedMessageSender = sender
                )
            } else {
                current
            }
        }
        viewModelScope.launch {
            chatRepository.setPinnedMessage(chatId, message)
                .onSuccess { _toastMessage.value = "Message pinned." }
                .onFailure { err -> _toastMessage.value = err.localizedMessage ?: "Failed to pin message." }
        }
    }

    fun unpinMessage(chatId: String) {
        _activeChat.update { current ->
            if (current?.id == chatId) {
                current.copy(
                    pinnedMessageId = null,
                    pinnedMessageText = null,
                    pinnedMessageSender = null
                )
            } else {
                current
            }
        }
        viewModelScope.launch {
            chatRepository.setPinnedMessage(chatId, null)
                .onSuccess { _toastMessage.value = "Message unpinned." }
                .onFailure { err -> _toastMessage.value = err.localizedMessage ?: "Failed to unpin message." }
        }
    }

    fun summarizeActiveChat(unreadOnly: Boolean = lastSummaryUnreadOnly) {
        val chat = _activeChat.value ?: return
        val uid = _userProfile.value?.userId ?: Firebase.auth.currentUser?.uid
        lastSummaryUnreadOnly = unreadOnly
        val allVisible = _messages.value.filter { !it.deleted && !it.isExpired() }
        val targetMessages = if (unreadOnly && !uid.isNullOrBlank()) {
            allVisible.filter { it.senderId != uid && it.readBy[uid] != true }.ifEmpty { allVisible.takeLast(25) }
        } else {
            allVisible.takeLast(35)
        }
        val lines = targetMessages.map { msg ->
            val who = if (msg.senderId == uid) "You" else msg.senderName.ifBlank { "Member" }
            val body = when (msg.type) {
                "poll" -> "Poll: ${msg.pollQuestion?.takeIf { it.isNotBlank() } ?: msg.text}"
                "audio" -> _voiceTranscripts.value[msg.id]?.let { state ->
                    if (state is VoiceTranscriptUiState.Ready) "Voice note: ${state.transcript}" else "Voice message"
                } ?: "Voice message"
                "image" -> if (msg.text.isNotBlank()) "[Photo] ${msg.text}" else "[Photo]"
                "video" -> if (msg.text.isNotBlank()) "[Video] ${msg.text}" else "[Video]"
                "file" -> "[File] ${msg.fileName ?: msg.text}"
                else -> msg.text
            }
            "$who: $body"
        }
        if (lines.isEmpty()) {
            _chatSummaryState.value = ChatSummaryUiState.Error("No messages available to summarize.")
            return
        }
        chatSummaryJob?.cancel()
        _chatSummaryState.value = ChatSummaryUiState.Loading
        val chatTitle = chat.getDisplayNameOrUsername(
            currentUserId = uid.orEmpty(),
            directoryUsers = _directoryUsers.value
        )
        chatSummaryJob = viewModelScope.launch {
            satAiRepository.summarizeChatMessages(
                chatTitle = chatTitle,
                transcriptLines = lines,
                unreadOnly = unreadOnly
            ).onSuccess { result ->
                _chatSummaryState.value = ChatSummaryUiState.Ready(result)
            }.onFailure { err ->
                _chatSummaryState.value = ChatSummaryUiState.Error(
                    err.localizedMessage ?: "Couldn't summarize chat right now."
                )
            }
        }
    }

    fun clearChatSummary() {
        chatSummaryJob?.cancel()
        _chatSummaryState.value = ChatSummaryUiState.Idle
    }

    fun requestSmartRepliesForActiveChat(messages: List<Message>) {
        val uid = _userProfile.value?.userId ?: Firebase.auth.currentUser?.uid ?: return
        val visible = messages.filter { !it.deleted && !it.isExpired() }.takeLast(8)
        val latest = visible.lastOrNull() ?: return
        if (latest.senderId == uid || latest.type != "text" || latest.text.isBlank()) {
            return
        }
        if (latest.id == lastSmartReplySourceMsgId) return
        lastSmartReplySourceMsgId = latest.id
        val lines = visible.map { msg ->
            val who = if (msg.senderId == uid) "Me" else msg.senderName.ifBlank { "Them" }
            "$who: ${msg.text}"
        }
        smartRepliesJob?.cancel()
        _isLoadingSmartReplies.value = true
        smartRepliesJob = viewModelScope.launch {
            satAiRepository.generateSmartReplies(lines)
                .onSuccess { replies ->
                    _smartReplies.value = replies
                }
                .onFailure {
                    _smartReplies.value = emptyList()
                }
            _isLoadingSmartReplies.value = false
        }
    }

    fun dismissSmartReplies() {
        smartRepliesJob?.cancel()
        _smartReplies.value = emptyList()
        _isLoadingSmartReplies.value = false
    }

    fun transcribeVoiceMessage(message: Message) {
        val url = message.attachmentUrl?.takeIf { it.isNotBlank() } ?: return
        if (!inFlightTranscripts.add(message.id)) return
        _voiceTranscripts.update { it + (message.id to VoiceTranscriptUiState.Loading) }
        viewModelScope.launch {
            try {
                val (bytes, mimeType) = withContext(Dispatchers.IO) {
                    loadAudioBytesForTranscription(url)
                }
                satAiRepository.transcribeAudioMessage(bytes, mimeType)
                    .onSuccess { transcript ->
                        _voiceTranscripts.update { it + (message.id to VoiceTranscriptUiState.Ready(transcript)) }
                    }
                    .onFailure { err ->
                        _voiceTranscripts.update {
                            it + (message.id to VoiceTranscriptUiState.Error(
                                err.localizedMessage ?: "Couldn't transcribe voice message."
                            ))
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _voiceTranscripts.update {
                    it + (message.id to VoiceTranscriptUiState.Error(
                        e.localizedMessage ?: "Failed to load audio for transcription."
                    ))
                }
            } finally {
                inFlightTranscripts.remove(message.id)
            }
        }
    }

    private fun loadAudioBytesForTranscription(sourceUrl: String): Pair<ByteArray, String> {
        if (sourceUrl.startsWith("data:", ignoreCase = true)) {
            val commaIdx = sourceUrl.indexOf(',')
            require(commaIdx > 0) { "Invalid audio data URI." }
            val header = sourceUrl.substring(5, commaIdx)
            val mime = header.substringBefore(';').ifBlank { "audio/mp4" }
            val b64 = sourceUrl.substring(commaIdx + 1)
            return Base64.decode(b64, Base64.DEFAULT) to mime
        }
        val conn = (URL(sourceUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            requestMethod = "GET"
        }
        return try {
            val mime = conn.contentType?.substringBefore(';')?.ifBlank { "audio/mp4" } ?: "audio/mp4"
            val bytes = conn.inputStream.use { it.readBytes() }
            bytes to mime
        } finally {
            conn.disconnect()
        }
    }

    fun retryPendingMessage(localId: String) {
        val target = _pendingMessages.value.firstOrNull { it.localId == localId } ?: return
        _pendingMessages.value = offlineMessageQueue.updateStatus(localId, PendingMessageStatus.QUEUED, null)
        flushOfflineQueue(onlyLocalId = target.localId)
    }

    fun removePendingMessage(localId: String) {
        _pendingMessages.value = offlineMessageQueue.remove(localId)
    }

    fun flushOfflineQueue(onlyLocalId: String? = null) {
        val senderName = _userProfile.value?.displayName
            ?: Firebase.auth.currentUser?.displayName
            ?: "SAT Member"
        if (authState.value !is AuthUiState.Authenticated) return
        if (!isDeviceOnline()) return
        if (!isFlushingOfflineQueue.compareAndSet(false, true)) return

        viewModelScope.launch {
            try {
                val items = offlineMessageQueue.loadAll().filter {
                    (onlyLocalId == null && it.status == PendingMessageStatus.QUEUED) ||
                        it.localId == onlyLocalId
                }
                for (item in items) {
                    _pendingMessages.value = offlineMessageQueue.updateStatus(
                        item.localId,
                        PendingMessageStatus.SENDING,
                        null
                    )
                    val replyStub = if (!item.replyToId.isNullOrBlank()) {
                        Message(
                            id = item.replyToId,
                            text = item.replyToText.orEmpty(),
                            senderName = item.replyToSender.orEmpty()
                        )
                    } else {
                        null
                    }
                    val result = chatRepository.sendMessage(
                        chatId = item.chatId,
                        senderName = senderName,
                        text = item.text,
                        type = item.type,
                        replyTo = replyStub,
                        disappearingTimerSeconds = item.disappearingTimerSeconds
                    )
                    result.onSuccess {
                        _pendingMessages.value = offlineMessageQueue.remove(item.localId)
                    }.onFailure { err ->
                        _pendingMessages.value = offlineMessageQueue.updateStatus(
                            item.localId,
                            PendingMessageStatus.FAILED,
                            err.localizedMessage
                        )
                    }
                }
            } finally {
                isFlushingOfflineQueue.set(false)
            }
        }
    }

    private fun isDeviceOnline(): Boolean {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun registerConnectivityCallback() {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModelScope.launch {
                    delay(400L)
                    flushOfflineQueue()
                }
            }
        }
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            connectivityManager = cm
            networkCallback = callback
        }
    }

    fun clearChat(chatId: String) {
        viewModelScope.launch {
            val result = chatRepository.clearChat(chatId)
            result.onSuccess {
                _unreadCounts.update { it + (chatId to 0) }
                _totalUnreadCount.value = _unreadCounts.value.values.sum()
                _toastMessage.value = "Chat history cleared."
            }.onFailure {
                _toastMessage.value = "Failed to clear chat: ${it.localizedMessage}"
            }
        }
    }

    fun dismissNotification() {
        _inAppNotification.value = null
    }

    fun openNotificationChat(chatId: String) {
        val chat = _chats.value.firstOrNull { it.id == chatId }
        if (chat != null) {
            _pendingNotificationChatId.value = null
            openChat(chat)
        } else {
            _pendingNotificationChatId.value = chatId
        }
        dismissNotification()
    }

    fun setAppInForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
        NotificationSyncPrefs.setAppInForeground(inForeground)
        if (authState.value is AuthUiState.Authenticated) {
            viewModelScope.launch {
                userRepository.updatePresence(inForeground)
            }
            if (inForeground) {
                refreshDirectoryUsers(silent = true)
                if (_systemNotificationsEnabled.value) {
                    BackgroundNotificationScheduler.schedulePeriodicSync(appContext)
                }
                if (_backgroundRunningEnabled.value) {
                    SatBackgroundSyncService.startIfAllowed(appContext)
                }
            } else {
                if (_systemNotificationsEnabled.value) {
                    BackgroundNotificationScheduler.schedulePeriodicSync(appContext)
                    BackgroundNotificationScheduler.scheduleBackgroundFollowUp(appContext, delaySeconds = 15L)
                }
                if (_backgroundRunningEnabled.value) {
                    SatBackgroundSyncService.startIfAllowed(appContext)
                }
            }
        }
    }

    fun refreshDirectoryUsers(silent: Boolean = false) {
        val currentUser = (authState.value as? AuthUiState.Authenticated)?.user ?: Firebase.auth.currentUser
        val uid = currentUser?.uid ?: return
        directoryRefreshJob?.cancel()
        directoryRefreshJob = viewModelScope.launch {
            _isSyncingDirectory.value = true
            try {
                val resolvedEmail = currentUser.email?.takeIf { it.isNotBlank() }
                    ?: currentUser.providerData.firstNotNullOfOrNull { it.email?.takeIf { e -> e.isNotBlank() } }
                    ?: ""
                val displayName = currentUser.displayName?.takeIf { it.isNotBlank() }
                    ?: resolvedEmail.substringBefore("@").takeIf { it.isNotBlank() }
                    ?: "SAT Member"
                userRepository.ensureProfileSynced(
                    UserProfile(
                        userId = uid,
                        displayName = displayName,
                        email = resolvedEmail,
                        avatarUrl = currentUser.photoUrl?.toString(),
                        availabilityStatus = AvailabilityStatus.AVAILABLE.label,
                        isOnline = true
                    )
                )
                val fetched = userRepository.fetchAllDirectoryUsers(preferServer = true)
                val filtered = fetched.filter { it.userId != uid }
                if (filtered.isNotEmpty()) {
                    _directoryUsers.value = filtered
                    val recorrelated = contactDiscoveryService.recorrelateWithRegisteredUsers(
                        registeredUsers = filtered,
                        currentUserId = uid
                    )
                    if (recorrelated.isNotEmpty() || _deviceContactMatches.value.isNotEmpty()) {
                        _deviceContactMatches.value = recorrelated.associate { it.user.userId to it.toDeviceContactMatch() }
                    }
                }
                val lastSynced = userRepository.getLastDirectorySyncTimeMs(uid)
                if (lastSynced != null) {
                    _directoryLastSyncedAtMs.value = lastSynced
                    _isDirectoryFromCache.value = false
                    _directorySyncError.value = null
                } else if (filtered.isNotEmpty()) {
                    _isDirectoryFromCache.value = true
                }
                if (!silent) {
                    _toastMessage.value = if (filtered.isNotEmpty()) {
                        "Synced ${filtered.size} registered user(s)."
                    } else {
                        "Directory synced. No other registered users found yet."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _directorySyncError.value = e.localizedMessage
                if (!silent) {
                    _toastMessage.value = if (_directoryUsers.value.isNotEmpty()) {
                        "Offline: showing ${_directoryUsers.value.size} synced user(s)."
                    } else {
                        "Could not sync registered users right now."
                    }
                }
            } finally {
                _isSyncingDirectory.value = false
            }
        }
    }

    fun setSystemNotificationsEnabled(enabled: Boolean) {
        _systemNotificationsEnabled.value = enabled
        notificationPrefs.edit().putBoolean(KEY_SYSTEM_NOTIFICATIONS_ENABLED, enabled).apply()
        if (!enabled) {
            BackgroundNotificationScheduler.cancelAll(appContext)
            appNotificationManager.cancelAll()
            runCatching { FirebaseMessaging.getInstance().unsubscribeFromTopic(FCM_TOPIC_ANNOUNCEMENTS) }
            viewModelScope.launch { userRepository.setFcmNotificationsEnabled(false) }
        } else if (authState.value is AuthUiState.Authenticated) {
            BackgroundNotificationScheduler.schedulePeriodicSync(appContext)
            (authState.value as? AuthUiState.Authenticated)?.user?.uid?.let { uid ->
                syncFcmTokenRegistration(uid, forceSync = true)
            }
        }
        _toastMessage.value = if (enabled) {
            "System notifications enabled."
        } else {
            "System notifications muted."
        }
    }

    fun setBackgroundRunningEnabled(enabled: Boolean) {
        _backgroundRunningEnabled.value = enabled
        NotificationSyncPrefs.setBackgroundRunningEnabled(appContext, enabled)
        if (enabled) {
            if (_systemNotificationsEnabled.value) {
                BackgroundNotificationScheduler.schedulePeriodicSync(appContext)
            }
            if (authState.value is AuthUiState.Authenticated) {
                SatBackgroundSyncService.startIfAllowed(appContext)
            }
            _toastMessage.value = "Background running enabled."
        } else {
            SatBackgroundSyncService.stop(appContext)
            _toastMessage.value = "Background running paused."
        }
    }

    fun syncBackgroundRunningState() {
        _backgroundRunningEnabled.value = NotificationSyncPrefs.isBackgroundRunningEnabled(appContext)
    }

    fun refreshFcmToken() {
        val uid = (authState.value as? AuthUiState.Authenticated)?.user?.uid ?: return
        syncFcmTokenRegistration(uid, forceSync = true, showFeedback = true)
    }

    fun sendTestSystemNotification(): Boolean {
        val posted = appNotificationManager.sendTestNotification()
        if (posted) {
            _toastMessage.value = "Notification sent to your Notification Center."
        } else {
            _toastMessage.value = "Enable notification permission in Android Settings first."
        }
        return posted
    }

    fun hasNotificationPermission(): Boolean = appNotificationManager.hasNotificationPermission()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openNewChatDialog() {
        _showNewChatDialog.value = true
        refreshDirectoryUsers(silent = true)
    }

    fun closeNewChatDialog() {
        _showNewChatDialog.value = false
    }

    fun openReportDialog(userId: String, userName: String) {
        _reportedTarget.value = Pair(userId, userName)
        _showReportDialog.value = true
    }

    fun closeReportDialog() {
        _showReportDialog.value = false
        _reportedTarget.value = null
    }

    fun submitReport(reason: String, details: String) {
        val target = _reportedTarget.value ?: return
        viewModelScope.launch {
            val result = userRepository.reportUser(target.first, reason, details)
            if (result.isSuccess) {
                _toastMessage.value = "Report submitted securely to SAT Compliance."
                closeReportDialog()
            } else {
                _toastMessage.value = "Failed to submit report."
            }
        }
    }

    fun blockUser(userId: String, userName: String) {
        viewModelScope.launch {
            val result = userRepository.blockUser(userId, userName)
            if (result.isSuccess) {
                _toastMessage.value = "User blocked."
                if (_currentScreen.value == ScreenState.CONVERSATION) {
                    _currentScreen.value = ScreenState.CHATS
                }
            }
        }
    }

    fun unblockUser(userId: String) {
        viewModelScope.launch {
            userRepository.unblockUser(userId)
            _toastMessage.value = "User unblocked."
        }
    }

    fun openUserSearchDialog() {
        _showUserSearchDialog.value = true
        refreshDirectoryUsers(silent = true)
    }

    fun closeUserSearchDialog() {
        _showUserSearchDialog.value = false
    }

    fun updateProfile(displayName: String, statusMessage: String, phoneNumber: String? = null) {
        val current = _userProfile.value ?: return
        viewModelScope.launch {
            userRepository.saveProfile(
                current.copy(
                    displayName = displayName.trim(),
                    statusMessage = statusMessage.trim(),
                    phoneNumber = phoneNumber?.trim()
                )
            )
            _toastMessage.value = "Profile updated."
        }
    }

    fun updateProfileAvatar(avatarUrl: String?) {
        val cleanAvatar = avatarUrl?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val result = userRepository.updateProfileAvatar(cleanAvatar)
            result.onSuccess {
                _userProfile.update { it?.copy(avatarUrl = cleanAvatar) }
                _toastMessage.value = if (cleanAvatar != null) "Profile photo updated." else "Profile photo removed."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update profile photo."
            }
        }
    }

    fun linkPhoneNumberForStickers(rawPhone: String) {
        val trimmed = rawPhone.trim()
        val normalized = if (trimmed.isBlank()) {
            null
        } else {
            val cleaned = trimmed.filter { it.isDigit() || it == '+' || it == '-' || it == ' ' || it == '(' || it == ')' }.take(30)
            val digitCount = cleaned.count { it.isDigit() }
            if (digitCount < 6) {
                _toastMessage.value = "Enter a valid phone number (at least 6 digits) to link your Sticker Vault."
                return
            }
            cleaned
        }
        viewModelScope.launch {
            val result = userRepository.updateLinkedPhoneNumber(normalized)
            result.onSuccess { savedPhone ->
                _userProfile.update { it?.copy(phoneNumber = savedPhone) }
                _toastMessage.value = if (savedPhone != null) {
                    "Sticker Vault linked to $savedPhone."
                } else {
                    "Phone number unlinked from Sticker Vault."
                }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update linked phone number."
            }
        }
    }

    fun importCustomStickersFromUris(
        uris: List<Uri>,
        sourceType: String = "whatsapp"
    ) {
        if (uris.isEmpty()) return
        val uid = currentObservedUserId ?: Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _toastMessage.value = "Sign in to save stickers to your Sticker Vault."
            return
        }
        viewModelScope.launch {
            _isImportingStickers.value = true
            try {
                val linkedPhone = _userProfile.value?.phoneNumber?.takeIf { it.isNotBlank() }
                var importedCount = 0
                var failedCount = 0
                var lastError: String? = null
                for (uri in uris.take(24)) {
                    val encoded = withContext(Dispatchers.IO) {
                        MediaAttachmentHelper.encodeCustomSticker(appContext, uri)
                    }
                    if (encoded.errorMessage == null && encoded.dataUrlOrUri.isNotBlank()) {
                        val label = MediaAttachmentHelper.readableStickerLabel(
                            displayName = encoded.fileName,
                            fallback = if (sourceType == "whatsapp") "WhatsApp Sticker" else "Custom Sticker"
                        )
                        val saved = userRepository.saveCustomSticker(
                            label = label,
                            imageUrl = encoded.dataUrlOrUri,
                            sourceType = sourceType,
                            linkedPhoneNumber = linkedPhone
                        )
                        if (saved.isSuccess) {
                            importedCount++
                        } else {
                            failedCount++
                            lastError = saved.exceptionOrNull()?.localizedMessage
                        }
                    } else {
                        failedCount++
                        lastError = encoded.errorMessage
                    }
                }
                _toastMessage.value = when {
                    importedCount > 0 && failedCount == 0 -> {
                        val suffix = linkedPhone?.let { " (synced to $it)" }.orEmpty()
                        if (importedCount == 1) "Saved 1 sticker to your vault$suffix."
                        else "Saved $importedCount stickers to your vault$suffix."
                    }
                    importedCount > 0 -> {
                        "Saved $importedCount stickers ($failedCount skipped: ${lastError ?: "size limit"})."
                    }
                    else -> {
                        lastError ?: "Could not import selected stickers."
                    }
                }
            } finally {
                _isImportingStickers.value = false
            }
        }
    }

    fun deleteCustomSticker(stickerId: String) {
        if (stickerId.isBlank()) return
        viewModelScope.launch {
            val result = userRepository.deleteCustomSticker(stickerId)
            result.onSuccess {
                _toastMessage.value = "Sticker removed from your vault."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to remove sticker."
            }
        }
    }

    fun syncWhatsAppStickerVault() {
        val uid = currentObservedUserId ?: return
        customStickersJob?.cancel()
        customStickersJob = viewModelScope.launch {
            userRepository.observeCustomStickers(uid).collectLatest { stickers ->
                _customStickers.value = stickers
            }
        }
        val phone = _userProfile.value?.phoneNumber?.takeIf { it.isNotBlank() }
        val count = _customStickers.value.size
        _toastMessage.value = if (phone != null) {
            "Synced $count vault sticker(s) linked to $phone."
        } else {
            "Synced $count vault sticker(s)."
        }
    }

    fun checkSecondaryUsernameAvailability(rawUsername: String) {
        usernameAvailabilityJob?.cancel()
        val normalized = UsernamePolicy.normalize(rawUsername)
        if (normalized.isBlank()) {
            _secondaryUsernameAvailability.value = SecondaryUsernameAvailability.Idle
            return
        }
        if (!UsernamePolicy.isValidFormat(normalized)) {
            _secondaryUsernameAvailability.value = SecondaryUsernameAvailability.Invalid(
                "Use 3–30 chars: letters, numbers, '.' or '_' (no '..' and cannot start/end with '.' or '_')."
            )
            return
        }
        val currentHandle = _userProfile.value?.secondaryUsername?.trim()
        if (currentHandle != null && currentHandle == normalized) {
            _secondaryUsernameAvailability.value = SecondaryUsernameAvailability.Current(normalized)
            return
        }
        _secondaryUsernameAvailability.value = SecondaryUsernameAvailability.Checking(normalized)
        usernameAvailabilityJob = viewModelScope.launch {
            delay(320L)
            val result = userRepository.checkSecondaryUsernameAvailability(normalized)
            result.onSuccess { available ->
                _secondaryUsernameAvailability.value = if (available) {
                    SecondaryUsernameAvailability.Available(normalized)
                } else {
                    SecondaryUsernameAvailability.Taken(normalized)
                }
            }.onFailure {
                _secondaryUsernameAvailability.value =
                    SecondaryUsernameAvailability.UnverifiedOffline(normalized)
            }
        }
    }

    fun updateSecondaryUsername(rawUsername: String) {
        if (_isUpdatingSecondaryUsername.value) return
        _secondaryUsernameFeedback.value = null
        _isUpdatingSecondaryUsername.value = true
        viewModelScope.launch {
            try {
                val result = userRepository.updateSecondaryUsername(rawUsername)
                result.onSuccess { eval ->
                    _userProfile.update { current ->
                        current?.copy(
                            secondaryUsername = eval.normalizedUsername,
                            secondaryUsernameLower = eval.normalizedLower,
                            secondaryUsernameDayKey = eval.nextDayKey,
                            secondaryUsernameChangesInDay = eval.nextChangesInDay,
                            secondaryUsernameLastChangedAtMs = eval.nextLastChangedAtMs
                                ?: current.secondaryUsernameLastChangedAtMs
                        )
                    }
                    _secondaryUsernameAvailability.value =
                        SecondaryUsernameAvailability.Current(eval.normalizedUsername)
                    val remainingNote = if (eval.nextLastChangedAtMs == null) {
                        "Secondary username @${eval.normalizedUsername} claimed! You can change it up to 3 times on an active change day (10-day cooldown between change windows)."
                    } else {
                        "Secondary username updated to @${eval.normalizedUsername}. ${eval.remainingChangesTodayAfterSave} change(s) remaining today."
                    }
                    _secondaryUsernameFeedback.value = true to remainingNote
                    _toastMessage.value = "Username updated to @${eval.normalizedUsername}."
                    refreshDirectoryUsers(silent = true)
                }.onFailure { err ->
                    val message = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not update secondary username."
                    _secondaryUsernameFeedback.value = false to message
                    _toastMessage.value = message
                }
            } finally {
                _isUpdatingSecondaryUsername.value = false
            }
        }
    }

    fun clearSecondaryUsername() {
        if (_isUpdatingSecondaryUsername.value) return
        _secondaryUsernameFeedback.value = null
        _isUpdatingSecondaryUsername.value = true
        viewModelScope.launch {
            try {
                val result = userRepository.clearSecondaryUsername()
                result.onSuccess {
                    _userProfile.update { current ->
                        current?.copy(
                            secondaryUsername = null,
                            secondaryUsernameLower = null
                        )
                    }
                    _secondaryUsernameAvailability.value = SecondaryUsernameAvailability.Idle
                    _secondaryUsernameFeedback.value = true to "Secondary username removed and released."
                    _toastMessage.value = "Secondary username removed."
                    refreshDirectoryUsers(silent = true)
                }.onFailure { err ->
                    val message = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not remove secondary username."
                    _secondaryUsernameFeedback.value = false to message
                    _toastMessage.value = message
                }
            } finally {
                _isUpdatingSecondaryUsername.value = false
            }
        }
    }

    fun clearSecondaryUsernameFeedback() {
        _secondaryUsernameFeedback.value = null
    }

    fun openFindFriends() {
        _currentScreen.value = ScreenState.FIND_FRIENDS
        refreshDirectoryUsers(silent = true)
        if (contactDiscoveryService.hasReadContactsPermission(appContext)) {
            syncDeviceContacts(appContext, silent = true)
        }
    }

    fun refreshDeviceContactsPermission() {
        val granted = contactDiscoveryService.hasReadContactsPermission(appContext)
        val wasGranted = _hasDeviceContactsPermission.value
        _hasDeviceContactsPermission.value = granted
        if (granted && !wasGranted) {
            syncDeviceContacts(appContext, silent = true)
        }
    }

    fun syncDeviceContacts(context: Context = appContext, silent: Boolean = false) {
        val granted = contactDiscoveryService.hasReadContactsPermission(context)
        _hasDeviceContactsPermission.value = granted
        if (!granted) {
            if (!silent) {
                _toastMessage.value = "Contacts permission is needed to find registered device contacts."
            }
            return
        }

        contactDiscoveryService.startObservingContacts(appContext) {
            syncDeviceContacts(appContext, silent = true)
        }

        viewModelScope.launch {
            _isSyncingDeviceContacts.value = true
            try {
                val uid = _userProfile.value?.userId ?: Firebase.auth.currentUser?.uid.orEmpty()
                val directoryState = contactDiscoveryService.scanAndPopulateDirectory(
                    context = context,
                    directoryUsers = _directoryUsers.value,
                    currentUserId = uid,
                    fetchUsersFallback = { userRepository.fetchAllDirectoryUsers() }
                )
                val matches = directoryState.entries.associate { it.user.userId to it.toDeviceContactMatch() }
                _deviceContactsScannedCount.value = directoryState.scannedContactCount
                _deviceContactMatches.value = matches
                if (!silent) {
                    _toastMessage.value = when {
                        !directoryState.errorMessage.isNullOrBlank() -> directoryState.errorMessage
                        matches.isNotEmpty() -> "Find Friends ready: ${matches.size} registered SAT Messenger user(s) matched."
                        else -> "Scanned ${directoryState.scannedContactCount} device contacts; no registered users matched yet."
                    }
                }
            } finally {
                _isSyncingDeviceContacts.value = false
            }
        }
    }

    fun updateAvailabilityStatus(status: AvailabilityStatus) {
        viewModelScope.launch {
            val result = userRepository.updateAvailabilityStatus(status)
            result.onSuccess {
                _toastMessage.value = "Availability set to ${status.label}."
            }.onFailure { err ->
                _toastMessage.value = "Failed to update availability: ${err.localizedMessage}"
            }
        }
    }

    fun sendFriendRequest(targetUser: UserProfile) {
        val authUser = Firebase.auth.currentUser
        val current = _userProfile.value ?: authUser?.let {
            UserProfile(
                userId = it.uid,
                displayName = it.displayName?.takeIf { n -> n.isNotBlank() }
                    ?: it.email?.substringBefore("@") ?: "SAT Member",
                email = it.email.orEmpty(),
                avatarUrl = it.photoUrl?.toString()
            )
        } ?: return

        viewModelScope.launch {
            val result = userRepository.sendFriendRequest(targetUser, current)
            result.onSuccess { outcome ->
                _toastMessage.value = when (outcome) {
                    "already_friends" -> "You are already friends with ${targetUser.username}."
                    "accepted" -> "Accepted ${targetUser.username}'s friend request!"
                    else -> "Friend request sent to ${targetUser.username}."
                }
            }.onFailure { err ->
                _toastMessage.value = "Could not send friend request: ${err.localizedMessage}"
            }
        }
    }

    fun respondToFriendRequest(request: FriendRequest, accept: Boolean) {
        viewModelScope.launch {
            val result = userRepository.respondToFriendRequest(request, accept)
            result.onSuccess {
                _toastMessage.value = if (accept) {
                    "You and ${request.fromUserName.ifBlank { "user" }} are now friends!"
                } else {
                    "Friend request declined."
                }
            }.onFailure { err ->
                _toastMessage.value = "Failed to respond to request: ${err.localizedMessage}"
            }
        }
    }

    fun cancelOrRemoveFriend(targetUser: UserProfile) {
        viewModelScope.launch {
            val result = userRepository.cancelOrRemoveFriend(targetUser.userId)
            result.onSuccess {
                _toastMessage.value = "Removed ${targetUser.username} from Friends."
            }.onFailure { err ->
                _toastMessage.value = "Failed to update friend status: ${err.localizedMessage}"
            }
        }
    }

    fun toggleFriendContact(targetUser: UserProfile) {
        val uid = _userProfile.value?.userId ?: Firebase.auth.currentUser?.uid.orEmpty()
        val existingRequest = _friendRequests.value.firstOrNull { req ->
            (req.fromUserId == targetUser.userId && req.toUserId == uid) ||
                (req.fromUserId == uid && req.toUserId == targetUser.userId)
        }
        val isSavedFriend = _savedContacts.value.any {
            it.contactUserId == targetUser.userId && it.relationship == "friend"
        }

        when {
            existingRequest?.status == "pending" && existingRequest.toUserId == uid -> {
                respondToFriendRequest(existingRequest, accept = true)
            }
            existingRequest?.status == "accepted" || isSavedFriend || existingRequest?.status == "pending" -> {
                cancelOrRemoveFriend(targetUser)
            }
            else -> {
                sendFriendRequest(targetUser)
            }
        }
    }

    // Status Actions
    fun postStatus(
        text: String?,
        mediaUrl: String?,
        backgroundColor: String?,
        scopeType: String = StatusItem.STATUS_SCOPE_PERSONAL,
        targetId: String? = null,
        targetName: String? = null
    ) {
        val trimmedText = text?.trim()?.takeIf { it.isNotBlank() }
        val trimmedMedia = mediaUrl?.trim()?.takeIf { it.isNotBlank() }
        if (trimmedText == null && trimmedMedia == null) {
            _toastMessage.value = "Add text or pick a photo/video before sharing a status."
            return
        }

        val authUser = Firebase.auth.currentUser
        val current = _userProfile.value
        val uid = current?.userId?.takeIf { it.isNotBlank() } ?: authUser?.uid
        if (uid.isNullOrBlank()) {
            _toastMessage.value = "Please sign in before posting a status."
            return
        }

        val normalizedScope = when (scopeType.trim().lowercase()) {
            "group", "subgroup" -> StatusItem.STATUS_SCOPE_GROUP
            "community" -> StatusItem.STATUS_SCOPE_COMMUNITY
            "channel" -> StatusItem.STATUS_SCOPE_CHANNEL
            else -> StatusItem.STATUS_SCOPE_PERSONAL
        }
        val cleanTargetId = targetId?.trim()?.takeIf { it.isNotBlank() }
        var resolvedTargetName = targetName?.trim()?.takeIf { it.isNotBlank() }

        when (normalizedScope) {
            StatusItem.STATUS_SCOPE_CHANNEL -> {
                val channel = _channels.value.firstOrNull { it.id == cleanTargetId }
                if (cleanTargetId == null || channel == null) {
                    _toastMessage.value = "Select a channel before sharing status."
                    return
                }
                if (channel.creatorId != uid && !channel.adminIds.contains(uid)) {
                    _toastMessage.value = "Only channel admins can add a channel status."
                    return
                }
                resolvedTargetName = resolvedTargetName ?: channel.name
            }
            StatusItem.STATUS_SCOPE_COMMUNITY -> {
                val community = _communities.value.firstOrNull { it.id == cleanTargetId }
                if (cleanTargetId == null || community == null) {
                    _toastMessage.value = "Select a community before sharing status."
                    return
                }
                if (community.creatorId != uid && !community.adminIds.contains(uid)) {
                    _toastMessage.value = "Only community admins can add a community status."
                    return
                }
                resolvedTargetName = resolvedTargetName ?: community.name
            }
            StatusItem.STATUS_SCOPE_GROUP -> {
                val room = _chats.value.firstOrNull { it.id == cleanTargetId && it.type == "group" }
                if (cleanTargetId == null || room == null) {
                    _toastMessage.value = "Select a group or subgroup before sharing status."
                    return
                }
                if (!room.memberIds.contains(uid)) {
                    _toastMessage.value = "Join this group or subgroup before posting a status."
                    return
                }
                resolvedTargetName = resolvedTargetName ?: room.name?.takeIf { it.isNotBlank() } ?: "Group Room"
            }
        }

        val resolvedName = current?.displayName?.takeIf { it.isNotBlank() }
            ?: current?.resolvedPrimaryUsername?.takeIf { it.isNotBlank() }
            ?: authUser?.displayName?.takeIf { it.isNotBlank() }
            ?: authUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "SAT Member"
        val resolvedAvatar = current?.avatarUrl ?: authUser?.photoUrl?.toString()

        viewModelScope.launch {
            val result = socialRepository.postStatus(
                userName = resolvedName,
                userAvatarUrl = resolvedAvatar,
                text = trimmedText,
                mediaUrl = trimmedMedia,
                backgroundColor = backgroundColor,
                scopeType = normalizedScope,
                targetId = cleanTargetId,
                targetName = resolvedTargetName
            )
            if (result.isSuccess) {
                val targetLabel = when (normalizedScope) {
                    StatusItem.STATUS_SCOPE_CHANNEL -> "${resolvedTargetName ?: "Channel"} status"
                    StatusItem.STATUS_SCOPE_COMMUNITY -> "${resolvedTargetName ?: "Community"} status"
                    StatusItem.STATUS_SCOPE_GROUP -> "${resolvedTargetName ?: "Group"} status"
                    else -> "Status"
                }
                _toastMessage.value = "$targetLabel updated (expires in 24 hours)."
            } else {
                _toastMessage.value = "Failed to post status: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            val result = socialRepository.deleteStatus(statusId)
            if (result.isSuccess) {
                _toastMessage.value = "Status removed."
            } else {
                _toastMessage.value = "Failed to delete status: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun markStatusViewed(statusId: String) {
        viewModelScope.launch {
            socialRepository.markStatusViewed(statusId)
        }
    }

    fun replyToStatus(authorId: String, text: String, authorName: String = "") {
        val replyBody = text.trim()
        if (replyBody.isBlank()) return

        val authUser = Firebase.auth.currentUser
        val current = _userProfile.value
        val currentUid = current?.userId?.takeIf { it.isNotBlank() } ?: authUser?.uid ?: return
        val currentName = current?.displayName?.takeIf { it.isNotBlank() }
            ?: current?.resolvedPrimaryUsername?.takeIf { it.isNotBlank() }
            ?: authUser?.displayName?.takeIf { it.isNotBlank() }
            ?: authUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "SAT Member"

        viewModelScope.launch {
            val author = _directoryUsers.value.firstOrNull { it.userId == authorId }
                ?: userRepository.getUserProfile(authorId)
                ?: UserProfile(userId = authorId, displayName = authorName.ifBlank { "SAT Member" })
            val targetName = author.displayName.takeIf { it.isNotBlank() }
                ?: author.email.substringBefore("@").takeIf { it.isNotBlank() }
                ?: authorName.ifBlank { "User" }

            val chatResult = chatRepository.getOrCreateDirectChat(
                targetUserId = author.userId,
                targetUserName = targetName,
                currentUserName = currentName
            )
            chatResult.onSuccess { chatId ->
                val chat = Chat(
                    id = chatId,
                    type = "direct",
                    memberIds = listOf(currentUid, author.userId),
                    name = targetName,
                    participantNames = mapOf(currentUid to currentName, author.userId to targetName)
                )
                openChat(chat)
                val sendResult = chatRepository.sendMessage(
                    chatId = chatId,
                    senderName = currentName,
                    text = "Replying to status: $replyBody"
                )
                sendResult.onSuccess {
                    _toastMessage.value = "Status reply sent to $targetName."
                }.onFailure { err ->
                    _toastMessage.value = "Opened chat, but reply failed: ${err.localizedMessage}"
                }
            }.onFailure { err ->
                _toastMessage.value = "Failed to send status reply: ${err.localizedMessage}"
            }
        }
    }

    // Channel Actions
    fun createChannel(
        name: String,
        description: String?,
        iconUrl: String?,
        category: String = "General",
        isPublic: Boolean = true,
        allowFollowerPosts: Boolean = false,
        allowReactions: Boolean = true
    ) {
        viewModelScope.launch {
            val result = socialRepository.createChannel(
                name = name,
                description = description,
                iconUrl = iconUrl,
                category = category,
                isPublic = isPublic,
                allowFollowerPosts = allowFollowerPosts,
                allowReactions = allowReactions
            )
            if (result.isSuccess) {
                _toastMessage.value = "Channel '$name' created."
            } else {
                _toastMessage.value = "Failed to create channel: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun updateChannelSettings(
        channelId: String,
        name: String,
        description: String?,
        category: String,
        isPublic: Boolean,
        allowFollowerPosts: Boolean,
        allowReactions: Boolean,
        inviteCode: String? = null
    ) {
        viewModelScope.launch {
            val result = socialRepository.updateChannelSettings(
                channelId = channelId,
                name = name,
                description = description,
                category = category,
                isPublic = isPublic,
                allowFollowerPosts = allowFollowerPosts,
                allowReactions = allowReactions,
                inviteCode = inviteCode
            )
            result.onSuccess {
                _toastMessage.value = "Channel settings updated."
            }.onFailure {
                _toastMessage.value = "Failed to update channel: ${it.localizedMessage}"
            }
        }
    }

    fun updateChannelIcon(channelId: String, iconUrl: String?) {
        val cleanIcon = iconUrl?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val result = socialRepository.updateChannelIcon(channelId, cleanIcon)
            result.onSuccess {
                if (_activeChannel.value?.id == channelId) {
                    _activeChannel.update { it?.copy(iconUrl = cleanIcon) }
                }
                _toastMessage.value = if (cleanIcon != null) "Channel icon updated." else "Channel icon removed."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update channel icon."
            }
        }
    }

    fun deleteChannel(channel: Channel) {
        viewModelScope.launch {
            val result = socialRepository.deleteChannel(channel.id, channel.inviteCode)
            result.onSuccess {
                if (_activeChannel.value?.id == channel.id) {
                    closeChannel()
                }
                _toastMessage.value = "Channel '${channel.name}' deleted."
            }.onFailure {
                _toastMessage.value = "Failed to delete channel: ${it.localizedMessage}"
            }
        }
    }

    fun toggleFollowChannel(channel: Channel) {
        viewModelScope.launch {
            val result = socialRepository.toggleFollowChannel(channel)
            result.onSuccess { followed ->
                _toastMessage.value = if (followed) "Following ${channel.name}" else "Unfollowed ${channel.name}"
            }
        }
    }

    private var channelPostsJob: Job? = null

    fun openChannel(channel: Channel) {
        _activeChannel.value = channel
        channelPostsJob?.cancel()
        channelPostsJob = viewModelScope.launch {
            socialRepository.observeChannelPosts(channel.id).collectLatest { posts ->
                _channelPosts.value = posts
            }
        }
    }

    fun closeChannel() {
        _activeChannel.value = null
        channelPostsJob?.cancel()
        _channelPosts.value = emptyList()
    }

    fun postToChannel(text: String, mediaUrl: String? = null) {
        val channel = _activeChannel.value ?: return
        val current = _userProfile.value ?: return
        if (text.isBlank() && mediaUrl.isNullOrBlank()) return
        viewModelScope.launch {
            val result = socialRepository.postToChannel(channel.id, current.displayName, text, mediaUrl)
            result.onFailure {
                _toastMessage.value = "Failed to post update: ${it.localizedMessage}"
            }
        }
    }

    fun deleteChannelPost(channelId: String, postId: String) {
        viewModelScope.launch {
            val result = socialRepository.deleteChannelPost(channelId, postId)
            result.onSuccess {
                _toastMessage.value = "Post deleted."
            }.onFailure {
                _toastMessage.value = "Failed to delete post: ${it.localizedMessage}"
            }
        }
    }

    fun reactToChannelPost(postId: String, currentReactions: Map<String, Int>, emoji: String) {
        val channel = _activeChannel.value ?: return
        if (!channel.allowReactions) return
        viewModelScope.launch {
            socialRepository.reactToPost(channel.id, postId, currentReactions, emoji)
        }
    }

    // Invite Link Actions
    fun openShareInviteDialog(
        targetType: String,
        targetId: String,
        targetName: String,
        targetDescription: String? = null,
        existingCode: String? = null
    ) {
        viewModelScope.launch {
            val result = inviteRepository.getOrCreateInviteLink(
                targetType = targetType,
                targetId = targetId,
                targetName = targetName,
                targetDescription = targetDescription,
                existingCode = existingCode
            )
            result.onSuccess { link ->
                _activeInviteDialogLink.value = link
                // Refresh active chat / channel reference if needed
                if (targetType == "group" && _activeChat.value?.id == targetId) {
                    _activeChat.update { it?.copy(inviteCode = link.code) }
                }
            }.onFailure {
                _toastMessage.value = "Could not load invite link: ${it.localizedMessage}"
            }
        }
    }

    fun closeShareInviteDialog() {
        _activeInviteDialogLink.value = null
    }

    fun regenerateInviteLink(invite: InviteLink) {
        viewModelScope.launch {
            val result = inviteRepository.regenerateInviteLink(
                targetType = invite.targetType,
                targetId = invite.targetId,
                targetName = invite.targetName,
                targetDescription = invite.targetDescription,
                oldCode = invite.code
            )
            result.onSuccess { newInvite ->
                _activeInviteDialogLink.value = newInvite
                if (invite.targetType == "group" && _activeChat.value?.id == invite.targetId) {
                    _activeChat.update { it?.copy(inviteCode = newInvite.code) }
                }
                _toastMessage.value = "Invite link reset. Previous link is now revoked."
            }.onFailure {
                _toastMessage.value = "Failed to reset invite link: ${it.localizedMessage}"
            }
        }
    }

    fun openJoinInviteDialog(prefillCodeOrUrl: String = "") {
        _joinInvitePrefill.value = prefillCodeOrUrl
        _pendingInvitePreview.value = null
        _inviteLookupError.value = null
        _showJoinInviteDialog.value = true
        if (prefillCodeOrUrl.isNotBlank()) {
            lookupInviteCode(prefillCodeOrUrl)
        }
    }

    fun closeJoinInviteDialog() {
        _showJoinInviteDialog.value = false
        _pendingInvitePreview.value = null
        _inviteLookupError.value = null
        _joinInvitePrefill.value = ""
    }

    fun lookupInviteCode(rawInput: String) {
        viewModelScope.launch {
            _isResolvingInvite.value = true
            _inviteLookupError.value = null
            _pendingInvitePreview.value = null
            val result = inviteRepository.resolveInviteLink(rawInput)
            _isResolvingInvite.value = false
            result.onSuccess { invite ->
                _pendingInvitePreview.value = invite
            }.onFailure { err ->
                _inviteLookupError.value = err.localizedMessage ?: "Invite link not found or revoked."
            }
        }
    }

    fun confirmJoinInvite(invite: InviteLink) {
        viewModelScope.launch {
            _isJoiningInvite.value = true
            val result = inviteRepository.redeemInviteLink(invite)
            _isJoiningInvite.value = false
            result.onSuccess { joined ->
                closeJoinInviteDialog()
                _toastMessage.value = "Joined ${joined.targetName}!"
                when (joined.targetType) {
                    "group" -> {
                        val existingChat = _chats.value.firstOrNull { it.id == joined.targetId }
                        val uid = _userProfile.value?.userId
                        val targetChat = existingChat ?: Chat(
                            id = joined.targetId,
                            type = "group",
                            name = joined.targetName,
                            description = joined.targetDescription,
                            inviteCode = joined.code,
                            memberIds = if (uid != null) listOf(uid) else emptyList()
                        )
                        openChat(targetChat)
                    }
                    "channel" -> {
                        val existingChannel = _channels.value.firstOrNull { it.id == joined.targetId }
                        val uid = _userProfile.value?.userId
                        val targetChannel = existingChannel ?: Channel(
                            id = joined.targetId,
                            name = joined.targetName,
                            description = joined.targetDescription,
                            inviteCode = joined.code,
                            subscriberIds = if (uid != null) listOf(uid) else emptyList(),
                            followerCount = 1
                        )
                        openChannel(targetChannel)
                    }
                }
            }.onFailure { err ->
                _inviteLookupError.value = "Could not join: ${err.localizedMessage}"
            }
        }
    }

    fun handleDeepLinkUri(uriString: String?) {
        val code = InviteRepository.extractInviteCode(uriString ?: "")
        if (code.isBlank()) return
        if (authState.value is AuthUiState.Authenticated) {
            openJoinInviteDialog(code)
        } else {
            _pendingDeepLinkInviteCode.value = code
        }
    }

    // Community Actions
    fun createCommunity(
        name: String,
        description: String?,
        subgroups: List<String>,
        iconUrl: String? = null
    ) {
        val identity = resolveCurrentUserIdentity()
        if (identity == null) {
            _toastMessage.value = "Please sign in with Google before creating a community."
            return
        }
        val (_, currentUserName, _) = identity
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) {
            _toastMessage.value = "Community name cannot be empty."
            return
        }
        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val cleanSubgroups = subgroups
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals("Announcements", ignoreCase = true) }
            .distinct()
            .take(20)

        viewModelScope.launch {
            // Create dedicated Announcements room first so every community has a real synced hub
            val announcementsName = "$cleanName - Announcements".take(100)
            val announcementsResult = chatRepository.createGroupRoom(
                name = announcementsName,
                description = "Official announcements for $cleanName".take(500),
                selectedMemberIds = emptyList(),
                currentUserName = currentUserName,
                iconUrl = iconUrl
            )
            val announcementsId = announcementsResult.getOrNull()
            if (announcementsId == null) {
                val err = announcementsResult.exceptionOrNull()
                _toastMessage.value = "Failed to create community: ${err?.localizedMessage ?: "Unable to initialize community hub."}"
                return@launch
            }

            // Create custom subgroup rooms
            val createdSubroomIds = mutableListOf<String>()
            for (subgroup in cleanSubgroups) {
                val roomName = "$cleanName - $subgroup".take(100)
                val roomResult = chatRepository.createGroupRoom(
                    name = roomName,
                    description = "Subgroup room for $cleanName community".take(500),
                    selectedMemberIds = emptyList(),
                    currentUserName = currentUserName,
                    iconUrl = iconUrl
                )
                roomResult.onSuccess { id -> createdSubroomIds.add(id) }
            }

            val result = socialRepository.createCommunity(
                name = cleanName,
                description = cleanDesc,
                iconUrl = iconUrl,
                subgroupChatIds = createdSubroomIds,
                announcementsChatId = announcementsId
            )
            if (result.isSuccess) {
                _toastMessage.value = "Community '$cleanName' created with ${createdSubroomIds.size} subgroup${if (createdSubroomIds.size == 1) "" else "s"}."
            } else {
                _toastMessage.value = "Failed to create community: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun addCommunitySubgroup(community: Community, subgroupName: String) {
        val identity = resolveCurrentUserIdentity()
        if (identity == null) {
            _toastMessage.value = "Please sign in first."
            return
        }
        val (_, currentUserName, _) = identity
        val cleanSub = subgroupName.trim().take(60)
        if (cleanSub.isBlank()) {
            _toastMessage.value = "Subgroup name cannot be empty."
            return
        }
        val cleanCommunityName = community.name.trim().ifBlank { "Community" }
        val roomName = "$cleanCommunityName - $cleanSub".take(100)
        viewModelScope.launch {
            val roomResult = chatRepository.createGroupRoom(
                name = roomName,
                description = "Subgroup room for $cleanCommunityName community".take(500),
                selectedMemberIds = community.memberIds,
                currentUserName = currentUserName,
                iconUrl = community.iconUrl
            )
            roomResult.onSuccess { newRoomId ->
                socialRepository.addSubgroupToCommunity(community.id, newRoomId)
                    .onSuccess {
                        _toastMessage.value = "Added \"$cleanSub\" subgroup to $cleanCommunityName."
                    }
                    .onFailure { err ->
                        _toastMessage.value = err.localizedMessage ?: "Created room but failed to link subgroup."
                    }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to create subgroup room."
            }
        }
    }

    fun updateCommunityIcon(communityId: String, iconUrl: String?) {
        val cleanIcon = iconUrl?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val result = socialRepository.updateCommunityIcon(communityId, cleanIcon)
            result.onSuccess {
                _toastMessage.value = if (cleanIcon != null) "Community icon updated." else "Community icon removed."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update community icon."
            }
        }
    }

    fun updateCommunitySettings(communityId: String, name: String, description: String?) {
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) {
            _toastMessage.value = "Community name cannot be empty."
            return
        }
        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        viewModelScope.launch {
            val result = socialRepository.updateCommunitySettings(communityId, cleanName, cleanDesc)
            result.onSuccess {
                _toastMessage.value = "Community settings updated."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update community settings."
            }
        }
    }

    fun joinCommunity(communityId: String) {
        viewModelScope.launch {
            val result = socialRepository.joinCommunity(communityId)
            result.onSuccess {
                _toastMessage.value = "Joined community and its rooms."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not join community."
            }
        }
    }

    fun updatePrivacy(readReceipts: Boolean, lastSeenVisible: Boolean) {
        val current = _userProfile.value ?: return
        viewModelScope.launch {
            userRepository.updatePrivacySettings(
                PrivacySettings(
                    userId = current.userId,
                    readReceipts = readReceipts,
                    lastSeenVisible = lastSeenVisible
                )
            )
            _toastMessage.value = "Privacy settings updated."
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            val result = userRepository.deleteAccount()
            if (result.isSuccess) {
                authRepository.signOut(viewModelScope)
            } else {
                _toastMessage.value = "Account deletion failed."
            }
        }
    }

    fun setGroupAdminRole(chatId: String, targetUserId: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            val result = chatRepository.setGroupAdminRole(chatId, targetUserId, makeAdmin)
            result.onSuccess {
                if (_activeChat.value?.id == chatId) {
                    _activeChat.update { current ->
                        current?.let { chat ->
                            val updatedAdmins = if (makeAdmin) {
                                (chat.adminIds + targetUserId + chat.createdBy).filter { it.isNotBlank() }.distinct()
                            } else {
                                chat.adminIds.filterNot { it == targetUserId }
                            }
                            chat.copy(adminIds = updatedAdmins)
                        }
                    }
                }
                _toastMessage.value = if (makeAdmin) {
                    "Member promoted to Group Admin."
                } else {
                    "Group Admin role removed."
                }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update group admin role."
            }
        }
    }

    fun setChannelAdminRole(channelId: String, targetUserId: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            val result = socialRepository.setChannelAdminRole(channelId, targetUserId, makeAdmin)
            result.onSuccess {
                _toastMessage.value = if (makeAdmin) {
                    "Member promoted to Channel Admin."
                } else {
                    "Channel Admin role removed."
                }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update channel admin role."
            }
        }
    }

    fun setCommunityAdminRole(communityId: String, targetUserId: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            val result = socialRepository.setCommunityAdminRole(communityId, targetUserId, makeAdmin)
            result.onSuccess {
                _toastMessage.value = if (makeAdmin) {
                    "Member promoted to Community Admin."
                } else {
                    "Community Admin role removed."
                }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update community admin role."
            }
        }
    }

    // SAT Limited AI Actions
    fun openSatAi() {
        _currentScreen.value = ScreenState.SAT_AI
    }

    fun setSatAiMode(mode: SatAiMode) {
        _satAiMode.value = mode
        persistSatAiSettings()
    }

    fun setSatAiWebGrounding(enabled: Boolean) {
        _satAiWebGroundingEnabled.value = enabled
        persistSatAiSettings()
    }

    fun dismissSatAiError() {
        if (_satAiUiState.value is SatAiUiState.Error) {
            _satAiUiState.value = SatAiUiState.Idle
        }
    }

    private var lastSatAiBitmap: Bitmap? = null

    fun clearSatAiConversation() {
        satAiJob?.cancel()
        lastSatAiBitmap = null
        _satAiMessages.value = emptyList()
        _satAiUiState.value = SatAiUiState.Idle
        persistSatAiMessages()
    }

    fun cancelSatAiGeneration() {
        satAiJob?.cancel()
        satAiJob = null
        _satAiUiState.value = SatAiUiState.Idle
    }

    fun regenerateSatAiResponse(modelMessageId: String) {
        val current = _satAiMessages.value
        val modelIndex = current.indexOfFirst { it.id == modelMessageId && it.role == "model" }
        if (modelIndex <= 0) return
        val precedingUser = current.subList(0, modelIndex).lastOrNull { it.role == "user" } ?: return
        val userIndex = current.subList(0, modelIndex).lastIndexOf(precedingUser)
        val historyBeforeUser = current.take(userIndex)
        _satAiMessages.value = historyBeforeUser
        persistSatAiMessages()
        sendSatAiPrompt(
            prompt = precedingUser.text,
            attachedImage = if (userIndex == current.indexOfLast { it.role == "user" }) lastSatAiBitmap else null,
            attachmentPreviewUri = precedingUser.attachmentPreviewUri
        )
    }

    fun editSatAiPrompt(userMessageId: String, newPrompt: String) {
        val trimmed = newPrompt.trim()
        if (trimmed.isBlank()) return
        val current = _satAiMessages.value
        val userIndex = current.indexOfFirst { it.id == userMessageId && it.role == "user" }
        if (userIndex < 0) return
        val originalUserMsg = current[userIndex]
        val historyBeforeUser = current.take(userIndex)
        _satAiMessages.value = historyBeforeUser
        persistSatAiMessages()
        sendSatAiPrompt(
            prompt = trimmed,
            attachedImage = null,
            attachmentPreviewUri = originalUserMsg.attachmentPreviewUri
        )
    }

    fun retryLastSatAiPrompt() {
        val currentMessages = _satAiMessages.value
        val lastUserMsg = currentMessages.lastOrNull { it.role == "user" } ?: return
        val historyBeforeLastUser = currentMessages.dropLastWhile { it.role == "user" }
        _satAiMessages.value = historyBeforeLastUser
        persistSatAiMessages()
        sendSatAiPrompt(
            prompt = lastUserMsg.text,
            attachedImage = lastSatAiBitmap,
            attachmentPreviewUri = lastUserMsg.attachmentPreviewUri
        )
    }

    fun sendSatAiPrompt(
        prompt: String,
        attachedImage: Bitmap? = null,
        attachmentPreviewUri: String? = null
    ) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank() && attachedImage == null) return

        lastSatAiBitmap = attachedImage
        val priorHistory = _satAiMessages.value
        val displayPrompt = trimmed.ifBlank { "Analyze attached image" }
        val userMessage = SatAiMessage(
            id = UUID.randomUUID().toString(),
            role = "user",
            text = displayPrompt,
            attachmentPreviewUri = attachmentPreviewUri
        )

        val selectedMode = _satAiMode.value
        val groundingEnabled = _satAiWebGroundingEnabled.value
        _satAiMessages.value = priorHistory + userMessage
        persistSatAiMessages()
        _satAiUiState.value = SatAiUiState.Loading

        satAiJob?.cancel()
        satAiJob = viewModelScope.launch {
            try {
                val result = satAiRepository.sendMessageStreaming(
                    historyMessages = priorHistory,
                    userPrompt = trimmed,
                    attachedImage = attachedImage,
                    mode = selectedMode,
                    webGroundingEnabled = groundingEnabled,
                    onPartialText = { partial ->
                        _satAiUiState.value = SatAiUiState.Streaming(partial)
                    }
                )
                result.onSuccess { response ->
                    val aiMessage = SatAiMessage(
                        id = UUID.randomUUID().toString(),
                        role = "model",
                        text = response.fullText,
                        modelLabel = selectedMode.label,
                        webSearchQueries = response.webSearchQueries,
                        groundingSources = response.groundingSources
                    )
                    _satAiMessages.value = _satAiMessages.value + aiMessage
                    persistSatAiMessages()
                    _satAiUiState.value = SatAiUiState.Success
                }.onFailure { err ->
                    val message = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "SAT Limited AI could not complete the request. Please verify connectivity and try again."
                    _satAiUiState.value = SatAiUiState.Error(message)
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun loadSatAiSession(uid: String) {
        val modeId = notificationPrefs.getString("$KEY_SAT_AI_MODE_PREFIX$uid", null)
        _satAiMode.value = SatAiMode.entries.firstOrNull { it.id == modeId } ?: SatAiMode.SMART
        _satAiWebGroundingEnabled.value = notificationPrefs.getBoolean("$KEY_SAT_AI_GROUNDING_PREFIX$uid", true)

        val rawJson = notificationPrefs.getString("$KEY_SAT_AI_HISTORY_PREFIX$uid", null)
        if (rawJson.isNullOrBlank()) {
            _satAiMessages.value = emptyList()
            return
        }
        val restored = runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val role = obj.optString("role")
                    val text = obj.optString("text")
                    if (role.isBlank() || text.isBlank()) continue
                    val queries = buildList {
                        val qArr = obj.optJSONArray("webSearchQueries")
                        if (qArr != null) {
                            for (qIdx in 0 until qArr.length()) {
                                val q = qArr.optString(qIdx)
                                if (q.isNotBlank()) add(q)
                            }
                        }
                    }
                    val sources = buildList {
                        val sArr = obj.optJSONArray("groundingSources")
                        if (sArr != null) {
                            for (sIdx in 0 until sArr.length()) {
                                val sObj = sArr.optJSONObject(sIdx) ?: continue
                                val title = sObj.optString("title")
                                val uri = sObj.optString("uri")
                                if (uri.isNotBlank()) {
                                    add(
                                        GroundingSource(
                                            title = title.ifBlank { uri },
                                            uri = uri,
                                            domain = sObj.optString("domain").takeIf { it.isNotBlank() }
                                        )
                                    )
                                }
                            }
                        }
                    }
                    add(
                        SatAiMessage(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            role = role,
                            text = text,
                            modelLabel = obj.optString("modelLabel"),
                            webSearchQueries = queries,
                            groundingSources = sources,
                            timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
        _satAiMessages.value = restored
    }

    private fun persistSatAiMessages() {
        val uid = currentObservedUserId ?: return
        val recent = _satAiMessages.value.takeLast(40)
        val array = JSONArray()
        recent.forEach { msg ->
            val obj = JSONObject().apply {
                put("id", msg.id)
                put("role", msg.role)
                put("text", msg.text)
                put("modelLabel", msg.modelLabel)
                put("timestampMs", msg.timestampMs)
                put("webSearchQueries", JSONArray(msg.webSearchQueries))
                put(
                    "groundingSources",
                    JSONArray().apply {
                        msg.groundingSources.forEach { src ->
                            put(
                                JSONObject().apply {
                                    put("title", src.title)
                                    put("uri", src.uri)
                                    src.domain?.let { put("domain", it) }
                                }
                            )
                        }
                    }
                )
            }
            array.put(obj)
        }
        notificationPrefs.edit()
            .putString("$KEY_SAT_AI_HISTORY_PREFIX$uid", array.toString())
            .apply()
    }

    private fun persistSatAiSettings() {
        val uid = currentObservedUserId ?: return
        notificationPrefs.edit()
            .putString("$KEY_SAT_AI_MODE_PREFIX$uid", _satAiMode.value.id)
            .putBoolean("$KEY_SAT_AI_GROUNDING_PREFIX$uid", _satAiWebGroundingEnabled.value)
            .apply()
    }

    fun checkForAppUpdates(userInitiated: Boolean = true) {
        if (_appUpdateState.value is AppUpdateUiState.Checking) return
        val installed = BuildConfig.VERSION_NAME
        _appUpdateState.value = AppUpdateUiState.Checking(installedVersion = installed)

        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            val resultState = appUpdateRepository.checkForUpdate(
                installedVersion = installed,
                isDebugBuild = BuildConfig.DEBUG
            )
            _appUpdateState.value = resultState

            when (resultState) {
                is AppUpdateUiState.UpdateAvailable -> {
                    val dismissedTag = notificationPrefs.getString(KEY_DISMISSED_UPDATE_TAG, null)
                    if (userInitiated || dismissedTag != resultState.latestRelease.tagName) {
                        _showUpdatePromptDialog.value = true
                    }
                }
                is AppUpdateUiState.UpToDate -> {
                    if (userInitiated) {
                        _toastMessage.value = "You are on the latest version (v$installed)."
                    }
                }
                is AppUpdateUiState.Error -> {
                    if (userInitiated) {
                        _toastMessage.value = resultState.message
                    }
                }
                else -> Unit
            }
        }
    }

    fun openUpdatePromptDialog() {
        if (_appUpdateState.value is AppUpdateUiState.UpdateAvailable) {
            _showUpdatePromptDialog.value = true
        }
    }

    fun dismissUpdatePromptDialog(rememberForThisVersion: Boolean = true) {
        _showUpdatePromptDialog.value = false
        val currentState = _appUpdateState.value
        if (rememberForThisVersion && currentState is AppUpdateUiState.UpdateAvailable) {
            notificationPrefs.edit()
                .putString(KEY_DISMISSED_UPDATE_TAG, currentState.latestRelease.tagName)
                .apply()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferencesRepository.setThemeMode(mode)
        }
    }

    fun openChatThemeEditor(chatId: String?, returnScreen: ScreenState = _currentScreen.value) {
        _chatThemeTargetChatId.value = chatId
        _chatThemeReturnScreen.value = if (returnScreen == ScreenState.CHAT_THEME) {
            if (chatId != null && _activeChat.value != null) ScreenState.CONVERSATION else ScreenState.CHATS
        } else {
            returnScreen
        }
        _aiChatThemeState.value = AiChatThemeGenState.Idle
        _currentScreen.value = ScreenState.CHAT_THEME
    }

    fun closeChatThemeEditor() {
        aiThemeJob?.cancel()
        _aiChatThemeState.value = AiChatThemeGenState.Idle
        val returnTarget = _chatThemeReturnScreen.value
        _currentScreen.value = if (returnTarget == ScreenState.CONVERSATION && _activeChat.value == null) {
            ScreenState.CHATS
        } else {
            returnTarget
        }
    }

    fun openVideoTutorials(returnScreen: ScreenState = _currentScreen.value) {
        _videoTutorialsReturnScreen.value = if (returnScreen == ScreenState.VIDEO_TUTORIALS) {
            ScreenState.CHATS
        } else {
            returnScreen
        }
        _currentScreen.value = ScreenState.VIDEO_TUTORIALS
    }

    fun closeVideoTutorials() {
        val returnTarget = _videoTutorialsReturnScreen.value
        _currentScreen.value = if (returnTarget == ScreenState.CONVERSATION && _activeChat.value == null) {
            ScreenState.CHATS
        } else {
            returnTarget
        }
    }

    fun openTermsOfService(returnScreen: ScreenState = _currentScreen.value) {
        _termsReturnScreen.value = if (returnScreen == ScreenState.TERMS_OF_SERVICE) {
            ScreenState.CHATS
        } else {
            returnScreen
        }
        _currentScreen.value = ScreenState.TERMS_OF_SERVICE
    }

    fun closeTermsOfService() {
        val returnTarget = _termsReturnScreen.value
        _currentScreen.value = if (returnTarget == ScreenState.CONVERSATION && _activeChat.value == null) {
            ScreenState.CHATS
        } else {
            returnTarget
        }
    }

    fun setChatTheme(chatId: String?, config: ChatThemeConfig) {
        viewModelScope.launch {
            if (chatId.isNullOrBlank()) {
                themePreferencesRepository.setDefaultChatTheme(config)
            } else {
                themePreferencesRepository.setChatThemeForChat(chatId, config)
            }
        }
    }

    fun applyChatThemeToAllChats(config: ChatThemeConfig) {
        viewModelScope.launch {
            themePreferencesRepository.applyChatThemeToAllChats(config)
            _toastMessage.value = "Applied chat theme to all chats."
        }
    }

    fun resetChatTheme(chatId: String?) {
        viewModelScope.launch {
            if (chatId.isNullOrBlank()) {
                themePreferencesRepository.setDefaultChatTheme(ChatThemeConfig())
            } else {
                themePreferencesRepository.clearChatThemeForChat(chatId)
            }
            _toastMessage.value = "Chat theme reset to default."
        }
    }

    fun setChatMessageAnimationStyle(style: ChatMessageAnimationStyle) {
        viewModelScope.launch {
            themePreferencesRepository.setChatMessageAnimationStyle(style)
        }
    }

    fun importCustomWallpaperUri(uri: Uri, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(appContext.filesDir, "chat_wallpapers").apply { mkdirs() }
                    val outFile = File(dir, "wp_${UUID.randomUUID()}.jpg")
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val decoded = BitmapFactory.decodeStream(stream) ?: return@runCatching null
                        val maxDim = 1280
                        val scale = minOf(
                            1f,
                            maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1)
                        )
                        val scaled = if (scale < 0.99f) {
                            Bitmap.createScaledBitmap(
                                decoded,
                                (decoded.width * scale).toInt().coerceAtLeast(1),
                                (decoded.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else {
                            decoded
                        }
                        FileOutputStream(outFile).use { fos ->
                            scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                        }
                        if (scaled !== decoded) scaled.recycle()
                        decoded.recycle()
                        "file://${outFile.absolutePath}"
                    }
                }.getOrNull()
            }
            if (!savedPath.isNullOrBlank()) {
                onSaved(savedPath)
            } else {
                _toastMessage.value = "Unable to load selected wallpaper image."
            }
        }
    }

    fun generateAiChatTheme(prompt: String, includeWallpaperImage: Boolean) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            _aiChatThemeState.value = AiChatThemeGenState.Error("Describe the vibe, colors, or scenery for your AI theme.")
            return
        }
        aiThemeJob?.cancel()
        aiThemeJob = viewModelScope.launch {
            _aiChatThemeState.value = AiChatThemeGenState.GeneratingPalette
            val paletteResult = satAiRepository.generateChatThemePalette(cleanPrompt)
            val palette = paletteResult.getOrElse { err ->
                _aiChatThemeState.value = AiChatThemeGenState.Error(
                    err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "AI theme generation failed. Please retry."
                )
                return@launch
            }

            val paletteConfig = ChatThemeConfig(
                presetId = ChatThemeCatalog.AI_CUSTOM_PRESET_ID,
                customOutgoingHex = palette.outgoingBubbleHex,
                customIncomingHex = palette.incomingBubbleHex,
                aiThemeName = palette.name,
                aiBackgroundStartHex = palette.backgroundStartHex,
                aiBackgroundEndHex = palette.backgroundEndHex,
                aiPattern = palette.pattern,
                wallpaperDimAlpha = 0.14f
            )

            if (!includeWallpaperImage) {
                _aiChatThemeState.value = AiChatThemeGenState.Preview(
                    config = paletteConfig,
                    summary = palette.summary
                )
                return@launch
            }

            _aiChatThemeState.value = AiChatThemeGenState.GeneratingWallpaper(
                partialConfig = paletteConfig,
                summary = palette.summary
            )
            val wallpaperResult = satAiRepository.generateChatWallpaperBitmap(cleanPrompt)
            val bitmap = wallpaperResult.getOrElse { err ->
                _aiChatThemeState.value = AiChatThemeGenState.Error(
                    err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "AI wallpaper generation failed."
                )
                return@launch
            }

            val savedFileUri = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(appContext.filesDir, "chat_wallpapers").apply { mkdirs() }
                    val outFile = File(dir, "ai_${UUID.randomUUID()}.jpg")
                    FileOutputStream(outFile).use { fos ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                    }
                    bitmap.recycle()
                    "file://${outFile.absolutePath}"
                }.getOrNull()
            }

            if (savedFileUri.isNullOrBlank()) {
                _aiChatThemeState.value = AiChatThemeGenState.Error("Failed to store generated AI wallpaper.")
                return@launch
            }

            _aiChatThemeState.value = AiChatThemeGenState.Preview(
                config = paletteConfig.copy(
                    customWallpaperUri = savedFileUri,
                    wallpaperDimAlpha = 0.22f
                ),
                summary = palette.summary
            )
        }
    }

    fun dismissAiThemeState() {
        aiThemeJob?.cancel()
        _aiChatThemeState.value = AiChatThemeGenState.Idle
    }

    // Voice & Video Calling Actions
    fun getCallEglContext(): EglBase.Context? = callMediaController.getEglContext()

    fun attachCallLocalRenderer(renderer: SurfaceViewRenderer?) {
        callMediaController.attachLocalRenderer(renderer)
    }

    fun attachCallRemoteRenderer(renderer: SurfaceViewRenderer?) {
        callMediaController.attachRemoteRenderer(renderer)
    }

    fun startVoiceCallWithUser(targetUser: UserProfile, chatId: String? = null) {
        startCallWithUser(targetUser = targetUser, isVideo = false, chatId = chatId)
    }

    fun startVideoCallWithUser(targetUser: UserProfile, chatId: String? = null) {
        startCallWithUser(targetUser = targetUser, isVideo = true, chatId = chatId)
    }

    fun startCallFromActiveChat(isVideo: Boolean) {
        val uid = authRepository.getCurrentUser()?.uid ?: return
        val chat = _activeChat.value ?: return
        if (chat.type == "group") {
            startGroupCall(chat = chat, isVideo = isVideo)
            return
        }
        val peerId = chat.memberIds.firstOrNull { it != uid }
        if (peerId.isNullOrBlank()) {
            _toastMessage.value = "No recipient found in this conversation."
            return
        }
        val dirUser = _directoryUsers.value.firstOrNull { it.userId == peerId }
        val fallbackName = chat.participantNames[peerId]?.takeIf { it.isNotBlank() } ?: "Colleague"
        val peerProfile = dirUser ?: UserProfile(userId = peerId, displayName = fallbackName)
        startCallWithUser(targetUser = peerProfile, isVideo = isVideo, chatId = chat.id)
    }

    fun startGroupCall(chat: Chat, isVideo: Boolean) {
        val identity = resolveCurrentUserIdentity() ?: return
        val (uid, callerName, callerAvatar) = identity
        if (_activeCall.value != null) {
            _toastMessage.value = "You are already on a call."
            return
        }
        // If there is already an ongoing call in this group chat, join it directly
        val ongoingCall = _calls.value.firstOrNull { call ->
            !call.isTerminal() &&
                call.isGroupOrCommunityCall() &&
                call.chatId == chat.id
        }
        if (ongoingCall != null) {
            joinOngoingCall(ongoingCall)
            return
        }

        val groupTitle = chat.name?.takeIf { it.isNotBlank() } ?: "Group Chat"
        val participants = (chat.memberIds + uid).distinct()
        viewModelScope.launch {
            val result = callRepository.startGroupOrCommunityCall(
                targetId = chat.id,
                targetTitle = groupTitle,
                targetAvatarUrl = chat.iconUrl,
                participantIds = participants,
                callerName = callerName,
                callerAvatarUrl = callerAvatar,
                callType = if (isVideo) CallType.VIDEO else CallType.AUDIO,
                callScope = "group",
                chatId = chat.id
            )
            result.onSuccess { session ->
                _incomingCall.value = null
                _activeCall.value = session
                callMediaController.startOutgoingRingback()
                prepareAndSignalCall(session, isCaller = true, currentUserId = uid)
                if (_systemNotificationsEnabled.value) {
                    appNotificationManager.showOngoingCallNotification(
                        callId = session.id,
                        peerName = session.displayTitle(uid),
                        isVideoCall = isVideo
                    )
                }
                startRingTimeout(session.id)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Unable to start group call."
            }
        }
    }

    fun startCommunityCall(community: Community, isVideo: Boolean) {
        val identity = resolveCurrentUserIdentity() ?: return
        val (uid, callerName, callerAvatar) = identity
        if (_activeCall.value != null) {
            _toastMessage.value = "You are already on a call."
            return
        }
        val ongoingCall = _calls.value.firstOrNull { call ->
            !call.isTerminal() &&
                call.isCommunityCall() &&
                call.communityId == community.id
        }
        if (ongoingCall != null) {
            joinOngoingCall(ongoingCall)
            return
        }

        val title = community.name.takeIf { it.isNotBlank() } ?: "Community Call"
        val participants = (community.memberIds + uid).distinct()
        viewModelScope.launch {
            val result = callRepository.startGroupOrCommunityCall(
                targetId = community.id,
                targetTitle = title,
                targetAvatarUrl = community.iconUrl,
                participantIds = participants,
                callerName = callerName,
                callerAvatarUrl = callerAvatar,
                callType = if (isVideo) CallType.VIDEO else CallType.AUDIO,
                callScope = "community",
                chatId = community.announcementsChatId ?: community.subgroupChatIds.firstOrNull(),
                communityId = community.id
            )
            result.onSuccess { session ->
                _incomingCall.value = null
                _activeCall.value = session
                callMediaController.startOutgoingRingback()
                prepareAndSignalCall(session, isCaller = true, currentUserId = uid)
                if (_systemNotificationsEnabled.value) {
                    appNotificationManager.showOngoingCallNotification(
                        callId = session.id,
                        peerName = session.displayTitle(uid),
                        isVideoCall = isVideo
                    )
                }
                startRingTimeout(session.id)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Unable to start community call."
            }
        }
    }

    fun joinOngoingCall(call: CallSession) {
        val uid = authRepository.getCurrentUser()?.uid ?: return
        if (call.isTerminal()) return
        if (_activeCall.value != null && _activeCall.value?.id != call.id) {
            _toastMessage.value = "End your current call before joining another."
            return
        }
        acceptIncomingCall(call.id)
    }

    private fun startCallWithUser(
        targetUser: UserProfile,
        isVideo: Boolean,
        chatId: String? = null
    ) {
        val currentUser = authRepository.getCurrentUser() ?: return
        val uid = currentUser.uid
        if (targetUser.userId.isBlank() || targetUser.userId == uid) {
            _toastMessage.value = "Select another colleague to call."
            return
        }
        if (_activeCall.value != null) {
            _toastMessage.value = "You are already on a call."
            return
        }

        val myProfile = _userProfile.value
        val callerName = myProfile?.username?.takeIf { it.isNotBlank() }
            ?: currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "SAT Member"
        val callerAvatar = myProfile?.avatarUrl ?: currentUser.photoUrl?.toString()
        val resolvedChatId = chatId ?: _chats.value.firstOrNull { chat ->
            chat.type != "group" && chat.memberIds.containsAll(listOf(uid, targetUser.userId))
        }?.id

        viewModelScope.launch {
            val result = callRepository.startCall(
                calleeId = targetUser.userId,
                calleeName = targetUser.username,
                calleeAvatarUrl = targetUser.avatarUrl,
                callerName = callerName,
                callerAvatarUrl = callerAvatar,
                callType = if (isVideo) CallType.VIDEO else CallType.AUDIO,
                chatId = resolvedChatId
            )
            result.onSuccess { session ->
                _incomingCall.value = null
                _activeCall.value = session
                callMediaController.startOutgoingRingback()
                prepareAndSignalCall(session, isCaller = true, currentUserId = uid)
                if (_systemNotificationsEnabled.value) {
                    appNotificationManager.showOngoingCallNotification(
                        callId = session.id,
                        peerName = session.peerName(uid),
                        isVideoCall = isVideo
                    )
                }
                startRingTimeout(session.id)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Unable to place call."
            }
        }
    }

    fun acceptIncomingCall(callId: String? = null) {
        val uid = authRepository.getCurrentUser()?.uid ?: return
        val target = callId?.let { id ->
            _calls.value.firstOrNull { it.id == id } ?: _incomingCall.value?.takeIf { it.id == id }
        } ?: _incomingCall.value ?: return

        callMediaController.stopRingtones()
        appNotificationManager.cancelCallNotification(target.id)
        _incomingCall.value = null
        val isMulti = target.isGroupOrCommunityCall()
        val updatedActiveParticipants = if (isMulti) {
            (target.activeParticipantIds + uid).distinct()
        } else {
            target.activeParticipantIds
        }
        _activeCall.value = target.copy(
            status = CallStatus.ACTIVE.raw,
            activeParticipantIds = updatedActiveParticipants
        )

        if (_systemNotificationsEnabled.value) {
            appNotificationManager.showOngoingCallNotification(
                callId = target.id,
                peerName = target.displayTitle(uid),
                isVideoCall = target.isVideoCall()
            )
        }

        prepareAndSignalCall(target, isCaller = false, currentUserId = uid)

        val acceptSent = AtomicBoolean(false)
        val offerSdp = target.offerSdp
        suspend fun commitAccept(sdp: String?) {
            if (isMulti) {
                callRepository.joinGroupCall(target.id, sdp)
            } else {
                callRepository.acceptCall(target.id, sdp)
            }
        }

        if (!offerSdp.isNullOrBlank() && answerSentCallId != target.id) {
            answerSentCallId = target.id
            callMediaController.setRemoteOfferAndCreateAnswer(offerSdp) { answerSdp ->
                if (acceptSent.compareAndSet(false, true)) {
                    viewModelScope.launch { commitAccept(answerSdp) }
                }
            }
            // Fallback in case WebRTC native engine is unavailable or slow
            viewModelScope.launch {
                delay(1200L)
                if (acceptSent.compareAndSet(false, true)) {
                    commitAccept(null)
                }
            }
        } else {
            if (acceptSent.compareAndSet(false, true)) {
                viewModelScope.launch { commitAccept(null) }
            }
        }
    }

    fun declineIncomingCall(callId: String? = null) {
        val target = callId?.let { id ->
            _calls.value.firstOrNull { it.id == id } ?: _incomingCall.value?.takeIf { it.id == id }
        } ?: _incomingCall.value ?: return

        callMediaController.stopRingtones()
        appNotificationManager.cancelCallNotification(target.id)
        if (_incomingCall.value?.id == target.id) {
            _incomingCall.value = null
        }
        viewModelScope.launch {
            if (target.isGroupOrCommunityCall()) {
                callRepository.declineGroupCall(target.id)
            } else {
                callRepository.declineCall(target.id)
            }
        }
    }

    fun endActiveCall() {
        val current = _activeCall.value ?: return
        val status = current.resolvedStatus()
        val elapsedSeconds = if (status == CallStatus.ACTIVE) {
            val answeredMs = current.answeredAt?.toDate()?.time
            if (answeredMs != null) {
                ((System.currentTimeMillis() - answeredMs) / 1000L).toInt().coerceAtLeast(1)
            } else {
                1
            }
        } else {
            0
        }
        cleanupActiveCallMediaSession()
        appNotificationManager.cancelCallNotification(current.id)
        _activeCall.value = null

        viewModelScope.launch {
            if (current.isGroupOrCommunityCall()) {
                callRepository.leaveOrEndGroupCall(
                    callId = current.id,
                    call = current,
                    durationSeconds = elapsedSeconds
                )
            } else {
                callRepository.endCall(
                    callId = current.id,
                    finalStatus = CallStatus.ENDED,
                    durationSeconds = elapsedSeconds
                )
            }
        }
    }

    fun toggleCallMute() {
        val nextMuted = !callMediaController.mediaState.value.isMuted
        callMediaController.setMuted(nextMuted)
        val activeId = _activeCall.value?.id ?: return
        viewModelScope.launch {
            callRepository.setParticipantMediaState(activeId, isMuted = nextMuted)
        }
    }

    fun toggleCallSpeaker() {
        val nextSpeaker = !callMediaController.mediaState.value.isSpeakerOn
        callMediaController.setSpeakerEnabled(nextSpeaker)
    }

    fun toggleCallCamera() {
        val nextEnabled = !callMediaController.mediaState.value.isCameraEnabled
        callMediaController.setCameraEnabled(nextEnabled)
        val activeId = _activeCall.value?.id ?: return
        viewModelScope.launch {
            callRepository.setParticipantMediaState(activeId, isVideoDisabled = !nextEnabled)
        }
    }

    fun switchCallCamera() {
        callMediaController.switchCamera()
    }

    fun deleteCallLog(callId: String) {
        viewModelScope.launch {
            callRepository.deleteCallHistoryEntry(callId).onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Cannot delete an active call."
            }
        }
    }

    fun handleCallNotificationIntent(callId: String, action: String?) {
        val uid = authRepository.getCurrentUser()?.uid
        if (uid == null) {
            pendingCallAction = callId to action
            return
        }
        val known = _calls.value.firstOrNull { it.id == callId }
        if (known == null) {
            pendingCallAction = callId to action
            return
        }
        when (action) {
            AppNotificationManager.ACTION_ACCEPT_CALL -> acceptIncomingCall(callId)
            AppNotificationManager.ACTION_DECLINE_CALL -> declineIncomingCall(callId)
            AppNotificationManager.ACTION_END_CALL -> {
                if (_activeCall.value?.id == callId) {
                    endActiveCall()
                }
            }
            else -> {
                if (known.shouldRingFor(uid)) {
                    _incomingCall.value = known
                } else if (!known.isTerminal()) {
                    _activeCall.value = known
                }
            }
        }
    }

    private fun prepareAndSignalCall(
        session: CallSession,
        isCaller: Boolean,
        currentUserId: String
    ) {
        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasCam = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val role = if (isCaller) "caller" else "callee"

        if (preparedCallMediaId != session.id) {
            preparedCallMediaId = session.id
            callMediaController.prepareCallMedia(
                callId = session.id,
                isVideoCall = session.isVideoCall(),
                hasMicPermission = hasMic,
                hasCameraPermission = hasCam
            ) { sdpMid, sdpMLineIndex, candidate ->
                viewModelScope.launch {
                    callRepository.addIceCandidate(
                        callId = session.id,
                        role = role,
                        sdpMid = sdpMid,
                        sdpMLineIndex = sdpMLineIndex,
                        candidate = candidate,
                        participantIds = session.participantIds
                    )
                }
            }
        }

        if (isCaller && offerSentCallId != session.id) {
            offerSentCallId = session.id
            callMediaController.createOffer { offerSdp ->
                viewModelScope.launch {
                    callRepository.updateOfferSdp(session.id, offerSdp)
                }
            }
        }

        activeCallCandidatesJob?.cancel()
        activeCallCandidatesJob = viewModelScope.launch {
            callRepository.observeIceCandidates(session.id, currentUserId).collectLatest { candidates ->
                callMediaController.applyRemoteCandidates(candidates, currentUserId)
            }
        }
    }

    private fun startRingTimeout(
        callId: String,
        timeoutMs: Long = CallSession.CALL_NO_RESPONSE_TIMEOUT_MS
    ) {
        callRingTimeoutJob?.cancel()
        callRingTimeoutJob = viewModelScope.launch {
            delay(timeoutMs.coerceAtLeast(0L))
            val active = _activeCall.value
            if (active != null && active.id == callId && active.resolvedStatus() == CallStatus.RINGING) {
                endCallForNoResponse(active)
            }
        }
    }

    private suspend fun endCallForNoResponse(active: CallSession) {
        val uid = authRepository.getCurrentUser()?.uid ?: ""
        val title = active.displayTitle(uid)
        cleanupActiveCallMediaSession()
        appNotificationManager.cancelCallNotification(active.id)
        _activeCall.value = null
        if (active.isGroupOrCommunityCall()) {
            callRepository.leaveOrEndGroupCall(
                callId = active.id,
                call = active,
                durationSeconds = 0
            )
        } else {
            callRepository.endCall(active.id, CallStatus.MISSED, 0)
        }
        _toastMessage.value = "Call ended after 5 minutes with no response from $title."
    }

    private fun reconcileIncomingAndActiveCalls(uid: String, list: List<CallSession>) {
        // Process any pending call notification intent once call list is hydrated
        pendingCallAction?.let { (callId, action) ->
            if (list.any { it.id == callId }) {
                pendingCallAction = null
                handleCallNotificationIntent(callId, action)
            }
        }

        val currentActive = _activeCall.value
        if (currentActive != null) {
            val updated = list.firstOrNull { it.id == currentActive.id }
            val leftGroupCall = updated != null &&
                updated.isGroupOrCommunityCall() &&
                updated.resolvedStatus() == CallStatus.ACTIVE &&
                updated.activeParticipantIds.isNotEmpty() &&
                !updated.activeParticipantIds.contains(uid)
            if (updated == null || updated.isTerminal() || leftGroupCall) {
                val remoteStatus = updated?.resolvedStatus()
                val title = currentActive.displayTitle(uid)
                cleanupActiveCallMediaSession()
                appNotificationManager.cancelCallNotification(currentActive.id)
                _activeCall.value = null
                if (remoteStatus == CallStatus.DECLINED && currentActive.callerId == uid) {
                    _toastMessage.value = "$title declined the call."
                } else if (remoteStatus == CallStatus.MISSED && currentActive.callerId == uid) {
                    _toastMessage.value = "Call ended after 5 minutes with no response from $title."
                } else if (remoteStatus == CallStatus.ENDED && updated.endedBy != uid) {
                    _toastMessage.value = "$title ended the call."
                }
            } else if (updated.resolvedStatus() == CallStatus.RINGING && updated.hasExceededNoResponseTimeout()) {
                viewModelScope.launch {
                    endCallForNoResponse(updated)
                }
            } else {
                _activeCall.value = updated
                if (updated.resolvedStatus() == CallStatus.RINGING && callRingTimeoutJob == null) {
                    startRingTimeout(updated.id, updated.remainingNoResponseTimeoutMs())
                } else if (updated.resolvedStatus() == CallStatus.ACTIVE) {
                    callRingTimeoutJob?.cancel()
                    callRingTimeoutJob = null
                    callMediaController.stopRingtones()
                    if (updated.callerId == uid &&
                        !updated.answerSdp.isNullOrBlank() &&
                        remoteAnswerAppliedCallId != updated.id
                    ) {
                        remoteAnswerAppliedCallId = updated.id
                        callMediaController.setRemoteAnswer(updated.answerSdp)
                    }
                }
            }
        }

        val activeId = _activeCall.value?.id
        val ringingIncoming = list.firstOrNull {
            it.shouldRingFor(uid) &&
                !it.hasExceededNoResponseTimeout() &&
                it.id != activeId
        }

        if (_activeCall.value == null && ringingIncoming != null) {
            val previousId = _incomingCall.value?.id
            _incomingCall.value = ringingIncoming
            if (previousId != ringingIncoming.id) {
                callMediaController.startIncomingRingtone()
                if (lastNotifiedIncomingCallId != ringingIncoming.id &&
                    _systemNotificationsEnabled.value &&
                    NotificationSyncPrefs.markCallNotifiedIfNew(appContext, uid, ringingIncoming.id)
                ) {
                    lastNotifiedIncomingCallId = ringingIncoming.id
                    appNotificationManager.showIncomingCallNotification(
                        callId = ringingIncoming.id,
                        callerName = ringingIncoming.displayTitle(uid),
                        isVideoCall = ringingIncoming.isVideoCall()
                    )
                }
            }
        } else if (_incomingCall.value != null) {
            val prevIncoming = _incomingCall.value!!
            callMediaController.stopRingtones()
            appNotificationManager.cancelCallNotification(prevIncoming.id)
            _incomingCall.value = null
        }
    }

    private fun cleanupActiveCallMediaSession() {
        callRingTimeoutJob?.cancel()
        callRingTimeoutJob = null
        activeCallCandidatesJob?.cancel()
        activeCallCandidatesJob = null
        preparedCallMediaId = null
        offerSentCallId = null
        answerSentCallId = null
        remoteAnswerAppliedCallId = null
        callMediaController.endMediaSession()
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    @Suppress("DEPRECATION")
    private fun syncFcmTokenRegistration(
        uid: String,
        forceSync: Boolean = false,
        showFeedback: Boolean = false
    ) {
        viewModelScope.launch {
            if (_systemNotificationsEnabled.value) {
                runCatching { FirebaseMessaging.getInstance().subscribeToTopic(FCM_TOPIC_ANNOUNCEMENTS) }
            }
            val token = runCatching { FirebaseMessaging.getInstance().token.await() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: NotificationSyncPrefs.getSavedFcmToken(appContext)

            if (token.isNullOrBlank()) {
                if (showFeedback) {
                    _toastMessage.value = "FCM token unavailable yet; Play Services will retry."
                }
                return@launch
            }

            _fcmRegistrationToken.value = token
            NotificationSyncPrefs.saveFcmToken(appContext, token)
            if (!forceSync && NotificationSyncPrefs.isFcmTokenSynced(appContext, uid, token)) {
                if (showFeedback) {
                    _toastMessage.value = "FCM push token is already synced."
                }
                return@launch
            }

            val saved = userRepository.saveFcmToken(
                token = token,
                appVersion = BuildConfig.VERSION_NAME
            )
            if (saved.isSuccess) {
                NotificationSyncPrefs.markFcmTokenSynced(appContext, uid, token)
                if (!_systemNotificationsEnabled.value) {
                    userRepository.setFcmNotificationsEnabled(false)
                }
                if (showFeedback) {
                    _toastMessage.value = "FCM push token synced to Firebase."
                }
            } else {
                BackgroundNotificationScheduler.enqueueTokenSync(appContext, token)
                if (showFeedback) {
                    _toastMessage.value = "Token queued for background FCM sync."
                }
            }
        }
    }

    override fun onCleared() {
        NotificationSyncPrefs.setAppInForeground(false)
        if (authState.value is AuthUiState.Authenticated) {
            if (_systemNotificationsEnabled.value) {
                BackgroundNotificationScheduler.schedulePeriodicSync(appContext)
                BackgroundNotificationScheduler.scheduleBackgroundFollowUp(appContext, delaySeconds = 15L)
            }
            if (_backgroundRunningEnabled.value) {
                SatBackgroundSyncService.startIfAllowed(appContext)
            }
        }
        liveTranslationJob?.cancel()
        smartRepliesJob?.cancel()
        chatSummaryJob?.cancel()
        liveTranslationManager.stopSession()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        callMediaController.release()
        contactDiscoveryService.stopObservingContacts()
        super.onCleared()
    }

    private companion object {
        const val PREFS_NAME = "sat_notification_prefs"
        const val KEY_SYSTEM_NOTIFICATIONS_ENABLED = "system_notifications_enabled"
        const val KEY_DISMISSED_UPDATE_TAG = "dismissed_update_tag"
        const val KEY_PINNED_CHATS_PREFIX = "pinned_chat_ids_"
        const val KEY_SAT_AI_HISTORY_PREFIX = "sat_ai_history_"
        const val KEY_SAT_AI_MODE_PREFIX = "sat_ai_mode_"
        const val KEY_SAT_AI_GROUNDING_PREFIX = "sat_ai_grounding_"
        const val FCM_TOPIC_ANNOUNCEMENTS = "sat_announcements"
    }
}
