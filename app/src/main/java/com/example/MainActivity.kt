package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Message
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notifications.AppNotificationManager
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.data.repository.AuthUiState
import com.example.data.repository.findSupportedLanguageByCode
import com.example.ui.screens.ai.LiveTranslationScreen
import com.example.ui.screens.ai.SatLimitedAiScreen
import com.example.ui.screens.auth.SignInScreen
import com.example.ui.screens.calls.ActiveCallScreen
import com.example.ui.screens.calls.IncomingCallOverlay
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.screens.chats.ChatListScreen
import com.example.ui.screens.chats.MainNavTab
import com.example.ui.screens.channels.ChannelFeedDialog
import com.example.ui.screens.contacts.FindFriendsScreen
import com.example.ui.screens.conversation.ConversationScreen
import com.example.ui.screens.dialogs.JoinInviteLinkDialog
import com.example.ui.screens.dialogs.NewChatDialog
import com.example.ui.screens.dialogs.ReportDialog
import com.example.ui.screens.dialogs.ShareInviteLinkDialog
import com.example.data.repository.AppUpdateUiState
import com.example.ui.screens.legal.TermsOfServiceScreen
import com.example.ui.screens.manual.AppManualScreen
import com.example.ui.screens.manual.VideoTutorialsScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.profile.UpdatePromptDialog
import com.example.ui.screens.search.UserSearchDialog
import com.example.ui.screens.theme.ChatThemeScreen
import com.example.ui.theme.ChatThemeCatalog
import com.example.ui.theme.SATMessengerTheme
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.MessengerViewModel
import com.example.ui.viewmodel.ScreenState
import com.example.util.configureAppCheck

class MainActivity : ComponentActivity() {

    private val pendingNotificationChatId = MutableStateFlow<String?>(null)
    private val pendingNotificationNavTab = MutableStateFlow<MainNavTab?>(null)
    private val pendingDeepLinkUri = MutableStateFlow<String?>(null)
    private val pendingCallIntent = MutableStateFlow<Pair<String, String?>?>(null)
    private val pendingSharedStickerUris = MutableStateFlow<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        pendingNotificationChatId.value = intent?.getStringExtra(AppNotificationManager.EXTRA_CHAT_ID)
            ?: intent?.getStringExtra("chatId")
        val navTabExtra = intent?.getStringExtra(AppNotificationManager.EXTRA_NAV_TAB)
            ?: intent?.getStringExtra("nav_tab")
        if (navTabExtra == AppNotificationManager.NAV_TAB_CONTACTS) {
            pendingNotificationNavTab.value = MainNavTab.CONTACTS
        }
        pendingDeepLinkUri.value = intent?.data?.toString()
        val initialCallId = intent?.getStringExtra(AppNotificationManager.EXTRA_CALL_ID)
            ?: intent?.getStringExtra("callId")
        initialCallId?.takeIf { it.isNotBlank() }?.let { callId ->
            pendingCallIntent.value = callId to intent?.getStringExtra(AppNotificationManager.EXTRA_CALL_ACTION)
        }
        extractSharedImageUris(intent).takeIf { it.isNotEmpty() }?.let { sharedUris ->
            pendingSharedStickerUris.value = sharedUris
        }

        setContent {
            val context = LocalContext.current
            val viewModel: MessengerViewModel = viewModel {
                MessengerViewModel(context.applicationContext)
            }
            val themeMode by viewModel.themeMode.collectAsState()
            val defaultChatTheme by viewModel.defaultChatTheme.collectAsState()
            val perChatThemes by viewModel.perChatThemes.collectAsState()
            val chatMessageAnimationStyle by viewModel.chatMessageAnimationStyle.collectAsState()
            val chatThemeTargetChatId by viewModel.chatThemeTargetChatId.collectAsState()
            val aiChatThemeState by viewModel.aiChatThemeState.collectAsState()
            val isSystemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val controller = WindowCompat.getInsetsController(this@MainActivity.window, view)
                    controller.isAppearanceLightStatusBars = !useDarkTheme
                    controller.isAppearanceLightNavigationBars = !useDarkTheme
                }
            }

            SATMessengerTheme(darkTheme = useDarkTheme) {
                val authState by viewModel.authState.collectAsState()
                val currentScreen by viewModel.currentScreen.collectAsState()
                val activeChat by viewModel.activeChat.collectAsState()
                val userProfile by viewModel.userProfile.collectAsState()
                val chats by viewModel.chats.collectAsState()
                val messages by viewModel.messages.collectAsState()
                val directoryUsers by viewModel.directoryUsers.collectAsState()
                val savedContacts by viewModel.savedContacts.collectAsState()
                val blockedUsers by viewModel.blockedUsers.collectAsState()
                val privacySettings by viewModel.privacySettings.collectAsState()
                val replyingTo by viewModel.replyingTo.collectAsState()
                val editingMessage by viewModel.editingMessage.collectAsState()
                val statuses by viewModel.statuses.collectAsState()
                val channels by viewModel.channels.collectAsState()
                val communities by viewModel.communities.collectAsState()
                val activeChannel by viewModel.activeChannel.collectAsState()
                val channelPosts by viewModel.channelPosts.collectAsState()
                val unreadCounts by viewModel.unreadCounts.collectAsState()
                val totalUnreadCount by viewModel.totalUnreadCount.collectAsState()
                val inAppNotification by viewModel.inAppNotification.collectAsState()
                val showUserSearchDialog by viewModel.showUserSearchDialog.collectAsState()
                val showNewChatDialog by viewModel.showNewChatDialog.collectAsState()
                val showReportDialog by viewModel.showReportDialog.collectAsState()
                val reportedTarget by viewModel.reportedTarget.collectAsState()
                val toastMessage by viewModel.toastMessage.collectAsState()
                val systemNotificationsEnabled by viewModel.systemNotificationsEnabled.collectAsState()
                val backgroundRunningEnabled by viewModel.backgroundRunningEnabled.collectAsState()
                val isBackgroundServiceActive by viewModel.isBackgroundServiceActive.collectAsState()
                val fcmRegistrationToken by viewModel.fcmRegistrationToken.collectAsState()
                val intentChatId by pendingNotificationChatId.collectAsState()
                val intentNavTab by pendingNotificationNavTab.collectAsState()
                val intentDeepLink by pendingDeepLinkUri.collectAsState()
                val activeInviteDialogLink by viewModel.activeInviteDialogLink.collectAsState()
                val showJoinInviteDialog by viewModel.showJoinInviteDialog.collectAsState()
                val joinInvitePrefill by viewModel.joinInvitePrefill.collectAsState()
                val pendingInvitePreview by viewModel.pendingInvitePreview.collectAsState()
                val inviteLookupError by viewModel.inviteLookupError.collectAsState()
                val isResolvingInvite by viewModel.isResolvingInvite.collectAsState()
                val isJoiningInvite by viewModel.isJoiningInvite.collectAsState()
                val satAiMessages by viewModel.satAiMessages.collectAsState()
                val satAiUiState by viewModel.satAiUiState.collectAsState()
                val satAiMode by viewModel.satAiMode.collectAsState()
                val satAiWebGroundingEnabled by viewModel.satAiWebGroundingEnabled.collectAsState()
                val preferredLanguageCode by viewModel.preferredLanguageCode.collectAsState()
                val autoTranslateMessages by viewModel.autoTranslateMessages.collectAsState()
                val messageTranslations by viewModel.messageTranslations.collectAsState()
                val pendingMessages by viewModel.pendingMessages.collectAsState()
                val chatSummaryState by viewModel.chatSummaryState.collectAsState()
                val smartReplies by viewModel.smartReplies.collectAsState()
                val isLoadingSmartReplies by viewModel.isLoadingSmartReplies.collectAsState()
                val voiceTranscripts by viewModel.voiceTranscripts.collectAsState()
                val liveTranslationVoiceState by viewModel.liveTranslationVoiceState.collectAsState()
                val liveLangACode by viewModel.liveLangACode.collectAsState()
                val liveLangBCode by viewModel.liveLangBCode.collectAsState()
                val livePhraseTranslationState by viewModel.livePhraseTranslationState.collectAsState()
                val appUpdateState by viewModel.appUpdateState.collectAsState()
                val showUpdatePromptDialog by viewModel.showUpdatePromptDialog.collectAsState()
                val friendRequests by viewModel.friendRequests.collectAsState()
                val deviceContactMatches by viewModel.deviceContactMatches.collectAsState()
                val isSyncingDeviceContacts by viewModel.isSyncingDeviceContacts.collectAsState()
                val hasDeviceContactsPermission by viewModel.hasDeviceContactsPermission.collectAsState()
                val deviceContactsScannedCount by viewModel.deviceContactsScannedCount.collectAsState()
                val findFriendsDirectoryState by viewModel.findFriendsDirectoryState.collectAsState()
                val secondaryUsernameFeedback by viewModel.secondaryUsernameFeedback.collectAsState()
                val isUpdatingSecondaryUsername by viewModel.isUpdatingSecondaryUsername.collectAsState()
                val secondaryUsernameAvailability by viewModel.secondaryUsernameAvailability.collectAsState()
                val isSyncingDirectory by viewModel.isSyncingDirectory.collectAsState()
                val isDirectoryFromCache by viewModel.isDirectoryFromCache.collectAsState()
                val directorySyncError by viewModel.directorySyncError.collectAsState()
                val calls by viewModel.calls.collectAsState()
                val activeCall by viewModel.activeCall.collectAsState()
                val incomingCall by viewModel.incomingCall.collectAsState()
                val callMediaState by viewModel.callMediaState.collectAsState()
                val customStickers by viewModel.customStickers.collectAsState()
                val isImportingStickers by viewModel.isImportingStickers.collectAsState()
                val intentCallAction by pendingCallIntent.collectAsState()
                val sharedStickerUris by pendingSharedStickerUris.collectAsState()

                val snackbarHostState = remember { SnackbarHostState() }
                val lifecycleOwner = LocalLifecycleOwner.current
                val notificationPrefs = remember {
                    context.getSharedPreferences("sat_notification_prefs", Context.MODE_PRIVATE)
                }

                var hasNotificationPermission by remember {
                    mutableStateOf(
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                var hasAudioPermission by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                var hasCameraPermission by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                var notificationBannerDismissed by remember { mutableStateOf(false) }
                var showPreAuthManual by remember { mutableStateOf(false) }
                var showPreAuthVideoTutorials by remember { mutableStateOf(false) }
                var showPreAuthTerms by remember { mutableStateOf(false) }
                var requestedOpenCreateCommunity by remember { mutableStateOf(false) }

                val openAppNotificationSettings: () -> Unit = {
                    val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    context.startActivity(settingsIntent)
                }

                val openAppDetailsSettings: () -> Unit = {
                    runCatching {
                        val settingsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(settingsIntent)
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "Unable to open Android App Settings.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                var isIgnoringBatteryOptimizations by remember {
                    mutableStateOf(
                        runCatching {
                            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                        }.getOrDefault(false)
                    )
                }

                val openBatteryOptimizationSettings: () -> Unit = {
                    runCatching {
                        val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(batteryIntent)
                    }.onFailure {
                        openAppDetailsSettings()
                    }
                }

                val openExternalUrl: (String) -> Unit = { url ->
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "Unable to open link in browser.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasNotificationPermission = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                    if (granted) {
                        notificationBannerDismissed = true
                        viewModel.setSystemNotificationsEnabled(true)
                    } else {
                        Toast.makeText(
                            context,
                            "Notification permission denied. You can enable it anytime in Profile or Settings.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                val contactsPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    viewModel.refreshDeviceContactsPermission()
                    if (granted) {
                        viewModel.syncDeviceContacts(context, silent = false)
                    } else {
                        Toast.makeText(
                            context,
                            "Contacts permission denied. Enable Contacts in Android App Settings to match device contacts.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                val audioPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasAudioPermission = granted
                    Toast.makeText(
                        context,
                        if (granted) {
                            "Microphone permission granted for voice clips and calls."
                        } else {
                            "Microphone permission denied. Enable Microphone in Android App Settings to record audio or make calls."
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }

                val cameraPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasCameraPermission = granted
                    Toast.makeText(
                        context,
                        if (granted) {
                            "Camera permission granted for video calls."
                        } else {
                            "Camera permission denied. Enable Camera in Android App Settings to stream video calls."
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }

                var pendingAcceptCallId by remember { mutableStateOf<String?>(null) }
                val acceptCallPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    hasAudioPermission = results[Manifest.permission.RECORD_AUDIO]
                        ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    hasCameraPermission = results[Manifest.permission.CAMERA]
                        ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                    val targetCallId = pendingAcceptCallId
                    pendingAcceptCallId = null
                    viewModel.acceptIncomingCall(targetCallId)
                }

                val requiredPermissionsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val notifGranted = results[Manifest.permission.POST_NOTIFICATIONS]
                            ?: (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED)
                        hasNotificationPermission = notifGranted
                        if (notifGranted) {
                            notificationBannerDismissed = true
                            viewModel.setSystemNotificationsEnabled(true)
                        }
                    }
                    hasAudioPermission = results[Manifest.permission.RECORD_AUDIO]
                        ?: (ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED)
                    hasCameraPermission = results[Manifest.permission.CAMERA]
                        ?: (ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED)
                    viewModel.refreshDeviceContactsPermission()
                    val allGrantedNow = hasNotificationPermission &&
                        hasAudioPermission &&
                        hasCameraPermission &&
                        (ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.READ_CONTACTS
                        ) == PackageManager.PERMISSION_GRANTED)
                    Toast.makeText(
                        context,
                        if (allGrantedNow) {
                            "All required permissions granted."
                        } else {
                            "Permissions updated. Any denied permissions can be enabled in Android App Settings."
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }

                val requestNotificationPermission: () -> Unit = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val alreadyAsked = notificationPrefs.getBoolean("asked_post_notifications", false)
                        val shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                        if (!alreadyAsked || shouldShowRationale) {
                            notificationPrefs.edit().putBoolean("asked_post_notifications", true).apply()
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppNotificationSettings()
                        }
                    }
                }

                val requestContactsPermission: () -> Unit = {
                    val isGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (isGranted) {
                        viewModel.syncDeviceContacts(context, silent = false)
                    } else {
                        val alreadyAsked = notificationPrefs.getBoolean("asked_read_contacts", false)
                        val shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                            this@MainActivity,
                            Manifest.permission.READ_CONTACTS
                        )
                        if (!alreadyAsked || shouldShowRationale) {
                            notificationPrefs.edit().putBoolean("asked_read_contacts", true).apply()
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        } else {
                            openAppDetailsSettings()
                        }
                    }
                }

                val requestAudioPermission: () -> Unit = {
                    val isGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (isGranted) {
                        hasAudioPermission = true
                        Toast.makeText(
                            context,
                            "Microphone permission is already active.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        val alreadyAsked = notificationPrefs.getBoolean("asked_record_audio", false)
                        val shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                            this@MainActivity,
                            Manifest.permission.RECORD_AUDIO
                        )
                        if (!alreadyAsked || shouldShowRationale) {
                            notificationPrefs.edit().putBoolean("asked_record_audio", true).apply()
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            openAppDetailsSettings()
                        }
                    }
                }

                val requestCameraPermission: () -> Unit = {
                    val isGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (isGranted) {
                        hasCameraPermission = true
                        Toast.makeText(
                            context,
                            "Camera permission is already active.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        val alreadyAsked = notificationPrefs.getBoolean("asked_camera", false)
                        val shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                            this@MainActivity,
                            Manifest.permission.CAMERA
                        )
                        if (!alreadyAsked || shouldShowRationale) {
                            notificationPrefs.edit().putBoolean("asked_camera", true).apply()
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        } else {
                            openAppDetailsSettings()
                        }
                    }
                }

                val requestAllMissingPermissions: () -> Unit = {
                    val missing = buildList {
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CONTACTS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            add(Manifest.permission.READ_CONTACTS)
                        }
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            add(Manifest.permission.RECORD_AUDIO)
                        }
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            add(Manifest.permission.CAMERA)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (missing.isEmpty()) {
                        Toast.makeText(
                            context,
                            "All required permissions are already granted.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        val canPromptAny = missing.any { perm ->
                            val key = when (perm) {
                                Manifest.permission.READ_CONTACTS -> "asked_read_contacts"
                                Manifest.permission.RECORD_AUDIO -> "asked_record_audio"
                                Manifest.permission.CAMERA -> "asked_camera"
                                Manifest.permission.POST_NOTIFICATIONS -> "asked_post_notifications"
                                else -> "asked_$perm"
                            }
                            !notificationPrefs.getBoolean(key, false) ||
                                ActivityCompat.shouldShowRequestPermissionRationale(this@MainActivity, perm)
                        }
                        if (canPromptAny) {
                            val editor = notificationPrefs.edit()
                            missing.forEach { perm ->
                                when (perm) {
                                    Manifest.permission.READ_CONTACTS -> editor.putBoolean("asked_read_contacts", true)
                                    Manifest.permission.RECORD_AUDIO -> editor.putBoolean("asked_record_audio", true)
                                    Manifest.permission.CAMERA -> editor.putBoolean("asked_camera", true)
                                    Manifest.permission.POST_NOTIFICATIONS -> editor.putBoolean("asked_post_notifications", true)
                                }
                            }
                            editor.apply()
                            requiredPermissionsLauncher.launch(missing.toTypedArray())
                        } else {
                            openAppDetailsSettings()
                        }
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> viewModel.setAppInForeground(true)
                            Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                            Lifecycle.Event.ON_RESUME -> {
                                hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                hasAudioPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                hasCameraPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                isIgnoringBatteryOptimizations = runCatching {
                                    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                                    pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                                }.getOrDefault(false)
                                viewModel.refreshDeviceContactsPermission()
                                viewModel.syncBackgroundRunningState()
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(authState) {
                    if (authState is AuthUiState.Authenticated) {
                        showPreAuthManual = false
                        showPreAuthVideoTutorials = false
                        showPreAuthTerms = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !hasNotificationPermission &&
                            !notificationPrefs.getBoolean("asked_post_notifications", false)
                        ) {
                            notificationPrefs.edit().putBoolean("asked_post_notifications", true).apply()
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                LaunchedEffect(intentChatId, authState) {
                    val targetId = intentChatId
                    if (targetId != null && authState is AuthUiState.Authenticated) {
                        viewModel.openNotificationChat(targetId)
                        pendingNotificationChatId.value = null
                    }
                }

                LaunchedEffect(intentDeepLink) {
                    val deepUri = intentDeepLink
                    if (!deepUri.isNullOrBlank()) {
                        viewModel.handleDeepLinkUri(deepUri)
                        pendingDeepLinkUri.value = null
                    }
                }

                LaunchedEffect(intentCallAction, authState) {
                    val callAction = intentCallAction
                    if (callAction != null && authState is AuthUiState.Authenticated) {
                        viewModel.handleCallNotificationIntent(callAction.first, callAction.second)
                        pendingCallIntent.value = null
                    }
                }

                LaunchedEffect(sharedStickerUris, authState) {
                    if (sharedStickerUris.isNotEmpty() && authState is AuthUiState.Authenticated) {
                        viewModel.importCustomStickersFromUris(sharedStickerUris, sourceType = "share")
                        pendingSharedStickerUris.value = emptyList()
                    }
                }

                LaunchedEffect(toastMessage) {
                    toastMessage?.let {
                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                        viewModel.clearToast()
                    }
                }

                if (authState is AuthUiState.Authenticated) {
                    val uid = (authState as AuthUiState.Authenticated).user.uid

                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .imePadding()
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            when (currentScreen) {
                                ScreenState.CHATS -> {
                                    ChatListScreen(
                                        currentUserId = uid,
                                        userProfile = userProfile,
                                        chats = chats,
                                        directoryUsers = directoryUsers,
                                        savedContacts = savedContacts,
                                        statuses = statuses,
                                        channels = channels,
                                        communities = communities,
                                        unreadCounts = unreadCounts,
                                        totalUnreadCount = totalUnreadCount,
                                        onChatClick = { chat -> viewModel.openChat(chat) },
                                        onDeleteChat = { chatId -> viewModel.deleteChat(chatId) },
                                        onClearChat = { chatId -> viewModel.clearChat(chatId) },
                                        onTogglePinChat = { chatId, isPinned -> viewModel.setChatPinned(chatId, isPinned) },
                                        onToggleMuteChat = { chatId, isMuted -> viewModel.setChatMuted(chatId, isMuted) },
                                        onProfileClick = { viewModel.navigateTo(ScreenState.PROFILE) },
                                        onNewChatClick = { viewModel.openNewChatDialog() },
                                        onManualClick = { viewModel.navigateTo(ScreenState.MANUAL) },
                                        onPostStatus = { text, mediaUrl, bgColor ->
                                            viewModel.postStatus(text, mediaUrl, bgColor)
                                        },
                                        onPostScopedStatus = { text, mediaUrl, bgColor, scopeType, targetId, targetName ->
                                            viewModel.postStatus(text, mediaUrl, bgColor, scopeType, targetId, targetName)
                                        },
                                        onDeleteStatus = { statusId ->
                                            viewModel.deleteStatus(statusId)
                                        },
                                        onMarkStatusViewed = { statusId ->
                                            viewModel.markStatusViewed(statusId)
                                        },
                                        onReplyToStatus = { authorId, text ->
                                            viewModel.replyToStatus(authorId, text)
                                        },
                                        onToggleFollowChannel = { channel ->
                                            viewModel.toggleFollowChannel(channel)
                                        },
                                        onCreateChannel = { name, desc, iconUrl, category, isPublic, allowFollowerPosts, allowReactions ->
                                            viewModel.createChannel(
                                                name = name,
                                                description = desc,
                                                iconUrl = iconUrl,
                                                category = category,
                                                isPublic = isPublic,
                                                allowFollowerPosts = allowFollowerPosts,
                                                allowReactions = allowReactions
                                            )
                                        },
                                        onOpenChannel = { channel ->
                                            viewModel.openChannel(channel)
                                        },
                                        onShareChannelInvite = { channel ->
                                            viewModel.openShareInviteDialog(
                                                targetType = "channel",
                                                targetId = channel.id,
                                                targetName = channel.name,
                                                targetDescription = channel.description,
                                                existingCode = channel.inviteCode
                                            )
                                        },
                                        onCreateCommunity = { name, desc, subgroups ->
                                            viewModel.createCommunity(name, desc, subgroups)
                                        },
                                        onCreateCommunityWithIcon = { name, desc, iconUrl, subgroups ->
                                            viewModel.createCommunity(name, desc, subgroups, iconUrl)
                                        },
                                        onJoinCommunity = { commId ->
                                            viewModel.joinCommunity(commId)
                                        },
                                        onShareCommunityInvite = { community ->
                                            viewModel.openShareInviteDialog(
                                                targetType = "community",
                                                targetId = community.id,
                                                targetName = community.name,
                                                targetDescription = community.description,
                                                existingCode = community.inviteCode
                                            )
                                        },
                                        onUpdateCommunityIcon = { communityId, iconUrl ->
                                            viewModel.updateCommunityIcon(communityId, iconUrl)
                                        },
                                        onOpenJoinInvite = {
                                            viewModel.openJoinInviteDialog()
                                        },
                                        onOpenUserSearch = {
                                            viewModel.openUserSearchDialog()
                                        },
                                        onDirectMessageUser = { targetUser ->
                                            viewModel.openDirectChatWithUser(targetUser)
                                        },
                                        onUpdateAvailability = { status ->
                                            viewModel.updateAvailabilityStatus(status)
                                        },
                                        onToggleFriendContact = { targetUser ->
                                            viewModel.toggleFriendContact(targetUser)
                                        },
                                        onOpenSatAi = {
                                            viewModel.openSatAi()
                                        },
                                        onToggleCommunityAdmin = { communityId, targetUserId, makeAdmin ->
                                            viewModel.setCommunityAdminRole(communityId, targetUserId, makeAdmin)
                                        },
                                        friendRequests = friendRequests,
                                        deviceContactMatches = deviceContactMatches,
                                        isSyncingDeviceContacts = isSyncingDeviceContacts,
                                        hasDeviceContactsPermission = hasDeviceContactsPermission,
                                        deviceContactsScannedCount = deviceContactsScannedCount,
                                        onSyncDeviceContacts = { viewModel.syncDeviceContacts(context, silent = false) },
                                        onOpenFindFriends = { viewModel.openFindFriends() },
                                        onSendFriendRequest = { targetUser -> viewModel.sendFriendRequest(targetUser) },
                                        onRespondToFriendRequest = { req, accept -> viewModel.respondToFriendRequest(req, accept) },
                                        onCancelOrRemoveFriend = { targetUser -> viewModel.cancelOrRemoveFriend(targetUser) },
                                        isSyncingDirectory = isSyncingDirectory,
                                        isDirectoryFromCache = isDirectoryFromCache,
                                        directorySyncError = directorySyncError,
                                        onRefreshDirectory = { viewModel.refreshDirectoryUsers(silent = false) },
                                        showNotificationPermissionBanner = !hasNotificationPermission && !notificationBannerDismissed,
                                        onEnableNotificationsClick = requestNotificationPermission,
                                        onDismissNotificationBanner = { notificationBannerDismissed = true },
                                        calls = calls,
                                        onStartVoiceCallWithUser = { targetUser ->
                                            viewModel.startVoiceCallWithUser(targetUser)
                                        },
                                        onStartVideoCallWithUser = { targetUser ->
                                            viewModel.startVideoCallWithUser(targetUser)
                                        },
                                        onDeleteCallLog = { callId ->
                                            viewModel.deleteCallLog(callId)
                                        },
                                        onStartCommunityVoiceCall = { community ->
                                            viewModel.startCommunityCall(community, isVideo = false)
                                        },
                                        onStartCommunityVideoCall = { community ->
                                            viewModel.startCommunityCall(community, isVideo = true)
                                        },
                                        onJoinActiveCall = { session ->
                                            viewModel.joinOngoingCall(session)
                                        },
                                        onAddCommunitySubgroup = { community, subgroupName ->
                                            viewModel.addCommunitySubgroup(community, subgroupName)
                                        },
                                        onRedialGroupOrCommunityCall = { session, isVideo ->
                                            if (!session.isTerminal()) {
                                                viewModel.joinOngoingCall(session)
                                            } else if (session.isCommunityCall()) {
                                                val targetComm = communities.firstOrNull {
                                                    it.id == (session.communityId ?: session.calleeId)
                                                } ?: com.example.data.model.Community(
                                                    id = session.communityId ?: session.calleeId,
                                                    name = session.displayTitle(uid),
                                                    iconUrl = session.calleeAvatarUrl,
                                                    memberIds = session.participantIds,
                                                    announcementsChatId = session.chatId
                                                )
                                                viewModel.startCommunityCall(targetComm, isVideo)
                                            } else {
                                                val targetChat = chats.firstOrNull {
                                                    it.id == (session.chatId ?: session.calleeId)
                                                } ?: com.example.data.model.Chat(
                                                    id = session.chatId ?: session.calleeId,
                                                    type = "group",
                                                    name = session.displayTitle(uid),
                                                    iconUrl = session.calleeAvatarUrl,
                                                    memberIds = session.participantIds
                                                )
                                                viewModel.startGroupCall(targetChat, isVideo)
                                            }
                                        },
                                        requestedNavTab = intentNavTab,
                                        onNavTabConsumed = { pendingNotificationNavTab.value = null },
                                        onUpdateCommunitySettings = { communityId, name, desc ->
                                            viewModel.updateCommunitySettings(communityId, name, desc)
                                        },
                                        requestedOpenCreateCommunity = requestedOpenCreateCommunity,
                                        onCreateCommunityRequestConsumed = {
                                            requestedOpenCreateCommunity = false
                                        },
                                        onOpenChatThemes = {
                                            viewModel.openChatThemeEditor(null, ScreenState.CHATS)
                                        },
                                        onOpenVideoTutorials = {
                                            viewModel.openVideoTutorials(ScreenState.CHATS)
                                        },
                                        onOpenTermsOfService = {
                                            viewModel.openTermsOfService(ScreenState.CHATS)
                                        },
                                        onOpenLiveTranslation = {
                                            viewModel.openLiveTranslation(ScreenState.CHATS)
                                        },
                                        satAiLastMessage = satAiMessages.lastOrNull()
                                    )
                                }

                                ScreenState.CONVERSATION -> {
                                    activeChat?.let { chat ->
                                        val activeRoomCall = if (chat.type == "group") {
                                            calls.firstOrNull { call ->
                                                !call.isTerminal() &&
                                                    call.isGroupOrCommunityCall() &&
                                                    call.chatId == chat.id &&
                                                    !call.activeParticipantIds.contains(uid)
                                            }
                                        } else null
                                        ChatScreen(
                                            chat = chat,
                                            currentUserId = uid,
                                            messages = messages,
                                            registeredUsers = directoryUsers,
                                            replyingTo = replyingTo,
                                            editingMessage = editingMessage,
                                            onBack = { viewModel.leaveChat() },
                                            onSendMessage = { text, type, attachmentUrl ->
                                                viewModel.sendMessage(text, type, attachmentUrl)
                                            },
                                            onSendMediaMessage = { caption, type, attachmentUrl, fileName, fileSize, durationSeconds ->
                                                viewModel.sendMediaMessage(caption, attachmentUrl, type, fileName, fileSize, durationSeconds)
                                            },
                                            onClearChat = { viewModel.clearChat(chat.id) },
                                            onDeleteChat = { viewModel.deleteChat(chat.id) },
                                            onSwitchUser = { targetUser ->
                                                viewModel.openDirectChatWithUser(targetUser)
                                            },
                                            onSetReplyingTo = { viewModel.setReplyingTo(it) },
                                            onSetEditingMessage = { viewModel.setEditingMessage(it) },
                                            onEditMessage = { targetMessage, updatedText ->
                                                viewModel.editMessage(targetMessage, updatedText)
                                            },
                                            onDeleteMessage = { viewModel.deleteMessage(it) },
                                            onBlockUser = { targetId, targetName ->
                                                viewModel.blockUser(targetId, targetName)
                                            },
                                            onReportUser = { targetId, targetName ->
                                                viewModel.openReportDialog(targetId, targetName)
                                            },
                                            onTyping = { isTyping ->
                                                viewModel.setTyping(isTyping)
                                            },
                                            onReactToMessage = { messageId, emoji ->
                                                viewModel.reactToMessage(messageId, emoji)
                                            },
                                            onShareGroupInvite = if (chat.type == "group") {
                                                {
                                                    viewModel.openShareInviteDialog(
                                                        targetType = "group",
                                                        targetId = chat.id,
                                                        targetName = chat.name ?: "Group Room",
                                                        targetDescription = chat.description,
                                                        existingCode = chat.inviteCode
                                                    )
                                                }
                                            } else null,
                                            onToggleGroupAdmin = if (chat.type == "group") {
                                                { targetUserId, makeAdmin ->
                                                    viewModel.setGroupAdminRole(chat.id, targetUserId, makeAdmin)
                                                }
                                            } else null,
                                            onUpdateGroupIcon = if (chat.type == "group") {
                                                { iconUrl ->
                                                    viewModel.updateGroupIcon(chat.id, iconUrl)
                                                }
                                            } else null,
                                            onUpdateGroupSettings = if (chat.type == "group") {
                                                { name, desc ->
                                                    viewModel.updateGroupSettings(chat.id, name, desc)
                                                }
                                            } else null,
                                            onTogglePinChat = { isPinned ->
                                                viewModel.setChatPinned(chat.id, isPinned)
                                            },
                                            onStartVoiceCall = { viewModel.startCallFromActiveChat(isVideo = false) },
                                            onStartVideoCall = { viewModel.startCallFromActiveChat(isVideo = true) },
                                            activeGroupCall = activeRoomCall,
                                            onJoinActiveCall = { session -> viewModel.joinOngoingCall(session) },
                                            onAddGroupMembers = if (chat.type == "group") { memberIds ->
                                                viewModel.addMembersToGroupChat(chat.id, memberIds)
                                            } else null,
                                            customStickers = customStickers,
                                            linkedPhoneNumber = userProfile?.phoneNumber,
                                            isImportingStickers = isImportingStickers,
                                            onLinkPhoneNumberForStickers = { rawPhone ->
                                                viewModel.linkPhoneNumberForStickers(rawPhone)
                                            },
                                            onImportWhatsAppStickers = { uris ->
                                                viewModel.importCustomStickersFromUris(uris, sourceType = "whatsapp")
                                            },
                                            onDeleteCustomSticker = { stickerId ->
                                                viewModel.deleteCustomSticker(stickerId)
                                            },
                                            onSyncWhatsAppStickerVault = {
                                                viewModel.syncWhatsAppStickerVault()
                                            },
                                            resolvedChatTheme = ChatThemeCatalog.resolve(
                                                perChatThemes[chat.id] ?: defaultChatTheme,
                                                useDarkTheme
                                            ),
                                            messageAnimationStyle = chatMessageAnimationStyle,
                                            onOpenChatTheme = {
                                                viewModel.openChatThemeEditor(chat.id, ScreenState.CONVERSATION)
                                            },
                                            onSendPoll = { question, options, allowMultiple ->
                                                viewModel.sendPoll(question, options, allowMultiple)
                                            },
                                            onVotePoll = { messageId, optionIndex ->
                                                viewModel.votePoll(messageId, optionIndex)
                                            },
                                            onClosePoll = { messageId ->
                                                viewModel.closePoll(messageId)
                                            },
                                            preferredLanguageName = findSupportedLanguageByCode(preferredLanguageCode).displayName,
                                            autoTranslateEnabled = autoTranslateMessages,
                                            onToggleAutoTranslate = { enabled ->
                                                viewModel.setAutoTranslateMessages(enabled)
                                            },
                                            messageTranslations = messageTranslations,
                                            onTranslateMessage = { msg ->
                                                viewModel.translateMessage(msg)
                                            },
                                            onToggleShowOriginalTranslation = { msgId ->
                                                viewModel.toggleShowOriginalTranslation(msgId)
                                            },
                                            onOpenLiveTranslation = {
                                                viewModel.openLiveTranslation(ScreenState.CONVERSATION)
                                            },
                                            statuses = statuses,
                                            onPostGroupStatus = if (chat.type == "group") {
                                                { text, mediaUrl, bgColor ->
                                                    viewModel.postStatus(
                                                        text = text,
                                                        mediaUrl = mediaUrl,
                                                        backgroundColor = bgColor,
                                                        scopeType = com.example.data.model.StatusItem.STATUS_SCOPE_GROUP,
                                                        targetId = chat.id,
                                                        targetName = chat.name?.takeIf { it.isNotBlank() } ?: "Group Room"
                                                    )
                                                }
                                            } else null,
                                            onDeleteStatus = { statusId -> viewModel.deleteStatus(statusId) },
                                            onMarkStatusViewed = { statusId -> viewModel.markStatusViewed(statusId) },
                                            readReceiptsEnabled = privacySettings.readReceipts,
                                            onToggleMuteChat = { isMuted -> viewModel.setChatMuted(chat.id, isMuted) },
                                            onSetDisappearingTimer = { seconds -> viewModel.setDisappearingTimer(chat.id, seconds) },
                                            onPinMessage = { msg -> viewModel.pinMessage(chat.id, msg) },
                                            onUnpinMessage = { viewModel.unpinMessage(chat.id) },
                                            pendingMessages = pendingMessages,
                                            onRetryPendingMessage = { localId -> viewModel.retryPendingMessage(localId) },
                                            onRemovePendingMessage = { localId -> viewModel.removePendingMessage(localId) },
                                            chatSummaryState = chatSummaryState,
                                            onSummarizeChat = { unreadOnly -> viewModel.summarizeActiveChat(unreadOnly) },
                                            onDismissChatSummary = { viewModel.clearChatSummary() },
                                            smartReplies = smartReplies,
                                            isLoadingSmartReplies = isLoadingSmartReplies,
                                            onDismissSmartReplies = { viewModel.dismissSmartReplies() },
                                            voiceTranscripts = voiceTranscripts,
                                            onTranscribeAudio = { msg -> viewModel.transcribeVoiceMessage(msg) }
                                        )
                                    } ?: run {
                                        viewModel.navigateTo(ScreenState.CHATS)
                                    }
                                }

                                ScreenState.PROFILE -> {
                                    ProfileScreen(
                                        userProfile = userProfile,
                                        privacySettings = privacySettings,
                                        blockedUsers = blockedUsers,
                                        onBack = { viewModel.navigateTo(ScreenState.CHATS) },
                                        onUpdateProfile = { name, status, phone ->
                                            viewModel.updateProfile(name, status, phone)
                                        },
                                        onUpdateAvatar = { avatarUrl ->
                                            viewModel.updateProfileAvatar(avatarUrl)
                                        },
                                        onUpdateSecondaryUsername = { rawUsername ->
                                            viewModel.updateSecondaryUsername(rawUsername)
                                        },
                                        secondaryUsernameFeedback = secondaryUsernameFeedback,
                                        isUpdatingSecondaryUsername = isUpdatingSecondaryUsername,
                                        secondaryUsernameAvailability = secondaryUsernameAvailability,
                                        onCheckSecondaryUsernameAvailability = { rawUsername ->
                                            viewModel.checkSecondaryUsernameAvailability(rawUsername)
                                        },
                                        onClearSecondaryUsername = {
                                            viewModel.clearSecondaryUsername()
                                        },
                                        onClearSecondaryUsernameFeedback = {
                                            viewModel.clearSecondaryUsernameFeedback()
                                        },
                                        onUpdateAvailability = { status ->
                                            viewModel.updateAvailabilityStatus(status)
                                        },
                                        onUpdatePrivacy = { readReceipts, lastSeenVisible ->
                                            viewModel.updatePrivacy(readReceipts, lastSeenVisible)
                                        },
                                        onUnblockUser = { blockedId ->
                                            viewModel.unblockUser(blockedId)
                                        },
                                        onSignOut = { viewModel.signOut() },
                                        onDeleteAccount = { viewModel.deleteAccount() },
                                        onManualClick = { viewModel.navigateTo(ScreenState.MANUAL) },
                                        systemNotificationsEnabled = systemNotificationsEnabled,
                                        hasNotificationPermission = hasNotificationPermission,
                                        onToggleSystemNotifications = { enabled ->
                                            viewModel.setSystemNotificationsEnabled(enabled)
                                        },
                                        onRequestNotificationPermission = requestNotificationPermission,
                                        onSendTestNotification = {
                                            if (hasNotificationPermission) {
                                                viewModel.sendTestSystemNotification()
                                            } else {
                                                requestNotificationPermission()
                                            }
                                        },
                                        appUpdateState = appUpdateState,
                                        onCheckForUpdates = { viewModel.checkForAppUpdates(userInitiated = true) },
                                        onOpenUpdatePrompt = { viewModel.openUpdatePromptDialog() },
                                        onDownloadUpdate = { release ->
                                            openExternalUrl(release.apkDownloadUrl ?: release.releasePageUrl)
                                        },
                                         hasContactsPermission = hasDeviceContactsPermission,
                                         hasMicrophonePermission = hasAudioPermission,
                                         hasCameraPermission = hasCameraPermission,
                                         onRequestContactsPermission = requestContactsPermission,
                                         onRequestMicrophonePermission = requestAudioPermission,
                                         onRequestCameraPermission = requestCameraPermission,
                                         onRequestAllRequiredPermissions = requestAllMissingPermissions,
                                         onOpenAppSettings = openAppDetailsSettings,
                                         selectedThemeMode = themeMode,
                                         onSelectThemeMode = { mode ->
                                             viewModel.setThemeMode(mode)
                                         },
                                         fcmToken = fcmRegistrationToken,
                                         onRefreshFcmToken = { viewModel.refreshFcmToken() },
                                         backgroundRunningEnabled = backgroundRunningEnabled,
                                         isBackgroundServiceActive = isBackgroundServiceActive,
                                         isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                                         onToggleBackgroundRunning = { enabled ->
                                             viewModel.setBackgroundRunningEnabled(enabled)
                                         },
                                         onOpenBatterySettings = openBatteryOptimizationSettings,
                                         onOpenChatThemes = {
                                             viewModel.openChatThemeEditor(null, ScreenState.PROFILE)
                                         },
                                         onOpenVideoTutorials = {
                                             viewModel.openVideoTutorials(ScreenState.PROFILE)
                                         },
                                         onOpenTermsOfService = {
                                             viewModel.openTermsOfService(ScreenState.PROFILE)
                                         },
                                         preferredLanguageCode = preferredLanguageCode,
                                         autoTranslateMessages = autoTranslateMessages,
                                         onSelectPreferredLanguage = { code ->
                                             viewModel.setPreferredLanguageCode(code)
                                         },
                                         onToggleAutoTranslateMessages = { enabled ->
                                             viewModel.setAutoTranslateMessages(enabled)
                                         },
                                         onOpenLiveTranslation = {
                                             viewModel.openLiveTranslation(ScreenState.PROFILE)
                                         }
                                     )
                                 }

                                ScreenState.MANUAL -> {
                                    AppManualScreen(
                                        onBack = { viewModel.navigateTo(ScreenState.CHATS) },
                                        onOpenVideoTutorials = {
                                            viewModel.openVideoTutorials(ScreenState.MANUAL)
                                        },
                                        onOpenTermsOfService = {
                                            viewModel.openTermsOfService(ScreenState.MANUAL)
                                        }
                                    )
                                }

                                ScreenState.VIDEO_TUTORIALS -> {
                                    VideoTutorialsScreen(
                                        onBack = { viewModel.closeVideoTutorials() },
                                        onOpenManual = { viewModel.navigateTo(ScreenState.MANUAL) }
                                    )
                                }

                                ScreenState.TERMS_OF_SERVICE -> {
                                    TermsOfServiceScreen(
                                        onBack = { viewModel.closeTermsOfService() },
                                        onOpenManual = { viewModel.navigateTo(ScreenState.MANUAL) }
                                    )
                                }

                                ScreenState.SAT_AI -> {
                                    SatLimitedAiScreen(
                                        messages = satAiMessages,
                                        uiState = satAiUiState,
                                        selectedMode = satAiMode,
                                        webGroundingEnabled = satAiWebGroundingEnabled,
                                        onBack = { viewModel.navigateTo(ScreenState.CHATS) },
                                        onSendPrompt = { prompt, bitmap, previewUri ->
                                            viewModel.sendSatAiPrompt(prompt, bitmap, previewUri)
                                        },
                                        onSelectMode = { mode -> viewModel.setSatAiMode(mode) },
                                        onToggleWebGrounding = { enabled -> viewModel.setSatAiWebGrounding(enabled) },
                                        onClearConversation = { viewModel.clearSatAiConversation() },
                                        onDismissError = { viewModel.dismissSatAiError() },
                                        onRetryLastPrompt = { viewModel.retryLastSatAiPrompt() },
                                        onCancelGeneration = { viewModel.cancelSatAiGeneration() },
                                        onRegenerateResponse = { messageId ->
                                            viewModel.regenerateSatAiResponse(messageId)
                                        },
                                        onEditPrompt = { messageId, newPrompt ->
                                            viewModel.editSatAiPrompt(messageId, newPrompt)
                                        },
                                        onOpenLiveTranslation = {
                                            viewModel.openLiveTranslation(ScreenState.SAT_AI)
                                        }
                                    )
                                }

                                ScreenState.LIVE_TRANSLATION -> {
                                    LiveTranslationScreen(
                                        languageACode = liveLangACode,
                                        languageBCode = liveLangBCode,
                                        voiceState = liveTranslationVoiceState,
                                        phraseState = livePhraseTranslationState,
                                        onSelectLanguageA = { code -> viewModel.setLiveLanguageA(code) },
                                        onSelectLanguageB = { code -> viewModel.setLiveLanguageB(code) },
                                        onSwapLanguages = { viewModel.swapLiveTranslationLanguages() },
                                        onStartVoiceSession = { viewModel.startLiveTranslationSession() },
                                        onStopVoiceSession = { viewModel.stopLiveTranslationSession() },
                                        onTranslatePhrase = { phrase -> viewModel.translateLivePhrase(phrase) },
                                        onBack = { viewModel.closeLiveTranslation() }
                                    )
                                }

                                ScreenState.FIND_FRIENDS -> {
                                    FindFriendsScreen(
                                        currentUserId = uid,
                                        directoryState = findFriendsDirectoryState,
                                        savedContacts = savedContacts,
                                        friendRequests = friendRequests,
                                        onBack = { viewModel.navigateTo(ScreenState.CHATS) },
                                        onScanContacts = { viewModel.syncDeviceContacts(context, silent = false) },
                                        onSendFriendRequest = { targetUser -> viewModel.sendFriendRequest(targetUser) },
                                        onRespondToFriendRequest = { req, accept -> viewModel.respondToFriendRequest(req, accept) },
                                        onCancelOrRemoveFriend = { targetUser -> viewModel.cancelOrRemoveFriend(targetUser) },
                                        onDirectMessageUser = { targetUser -> viewModel.openDirectChatWithUser(targetUser) }
                                    )
                                }

                                ScreenState.CHAT_THEME -> {
                                    val targetChat = chatThemeTargetChatId?.let { targetId ->
                                        chats.firstOrNull { it.id == targetId }
                                            ?: activeChat?.takeIf { it.id == targetId }
                                    }
                                    val targetChatTitle = targetChat?.let { chat ->
                                        if (chat.type == "group") {
                                            chat.name?.takeIf { it.isNotBlank() } ?: "Group Room"
                                        } else {
                                            val otherId = chat.memberIds.firstOrNull { it != uid }
                                            directoryUsers.firstOrNull { it.userId == otherId }?.displayName
                                                ?: chat.participantNames[otherId]
                                                ?: "this chat"
                                        }
                                    }
                                    val editingConfig = chatThemeTargetChatId?.let { perChatThemes[it] } ?: defaultChatTheme
                                    ChatThemeScreen(
                                        currentConfig = editingConfig,
                                        isDarkTheme = useDarkTheme,
                                        chatTitle = targetChatTitle,
                                        selectedAnimationStyle = chatMessageAnimationStyle,
                                        aiThemeState = aiChatThemeState,
                                        onBack = { viewModel.closeChatThemeEditor() },
                                        onSelectConfig = { newConfig ->
                                            viewModel.setChatTheme(chatThemeTargetChatId, newConfig)
                                        },
                                        onApplyToAllChats = { newConfig ->
                                            viewModel.applyChatThemeToAllChats(newConfig)
                                        },
                                        onResetToDefault = {
                                            viewModel.resetChatTheme(chatThemeTargetChatId)
                                        },
                                        onSelectAnimationStyle = { style ->
                                            viewModel.setChatMessageAnimationStyle(style)
                                        },
                                        onImportWallpaperUri = { uri, onSaved ->
                                            viewModel.importCustomWallpaperUri(uri, onSaved)
                                        },
                                        onGenerateAiTheme = { prompt, includeWallpaper ->
                                            viewModel.generateAiChatTheme(prompt, includeWallpaper)
                                        },
                                        onDismissAiThemeState = {
                                            viewModel.dismissAiThemeState()
                                        }
                                    )
                                }
                            }

                            // Modals
                            if (showUserSearchDialog) {
                                val acceptedFriendIds = (savedContacts
                                    .filter { it.relationship == "friend" }
                                    .map { it.contactUserId } +
                                    friendRequests
                                        .filter { it.status == "accepted" }
                                        .map { if (it.fromUserId == uid) it.toUserId else it.fromUserId })
                                    .toSet()
                                val pendingFriendIds = friendRequests
                                    .filter { it.status == "pending" && (it.fromUserId == uid || it.toUserId == uid) }
                                    .map { if (it.fromUserId == uid) it.toUserId else it.fromUserId }
                                    .toSet()
                                UserSearchDialog(
                                    users = directoryUsers,
                                    currentUserId = uid,
                                    onDismiss = { viewModel.closeUserSearchDialog() },
                                    onSelectUser = { targetUser ->
                                        viewModel.closeUserSearchDialog()
                                        viewModel.openDirectChatWithUser(targetUser)
                                    },
                                    friendIds = acceptedFriendIds,
                                    pendingFriendIds = pendingFriendIds,
                                    onAddFriend = { targetUser ->
                                        viewModel.sendFriendRequest(targetUser)
                                    },
                                    isSyncingDirectory = isSyncingDirectory,
                                    isDirectoryFromCache = isDirectoryFromCache,
                                    onRefreshDirectory = { viewModel.refreshDirectoryUsers(silent = false) }
                                )
                            }

                            activeChannel?.let { channel ->
                                ChannelFeedDialog(
                                    channel = channel,
                                    currentUserId = uid,
                                    posts = channelPosts,
                                    directoryUsers = directoryUsers,
                                    onDismiss = { viewModel.closeChannel() },
                                    onToggleFollow = { viewModel.toggleFollowChannel(it) },
                                    onPostMessage = { text, mediaUrl ->
                                        viewModel.postToChannel(text, mediaUrl)
                                    },
                                    onDeletePost = { postId ->
                                        viewModel.deleteChannelPost(channel.id, postId)
                                    },
                                    onUpdateChannelSettings = { name, desc, cat, isPublic, allowFollowerPosts, allowReactions ->
                                        viewModel.updateChannelSettings(
                                            channelId = channel.id,
                                            name = name,
                                            description = desc,
                                            category = cat,
                                            isPublic = isPublic,
                                            allowFollowerPosts = allowFollowerPosts,
                                            allowReactions = allowReactions,
                                            inviteCode = channel.inviteCode
                                        )
                                    },
                                    onUpdateChannelIcon = { iconUrl ->
                                        viewModel.updateChannelIcon(channel.id, iconUrl)
                                    },
                                    onToggleChannelAdmin = { targetUserId, makeAdmin ->
                                        viewModel.setChannelAdminRole(channel.id, targetUserId, makeAdmin)
                                    },
                                    onDeleteChannel = {
                                        viewModel.deleteChannel(channel)
                                    },
                                    onShareInvite = {
                                        viewModel.openShareInviteDialog(
                                            targetType = "channel",
                                            targetId = channel.id,
                                            targetName = channel.name,
                                            targetDescription = channel.description,
                                            existingCode = channel.inviteCode
                                        )
                                    },
                                    onReact = { postId, reactions, emoji ->
                                        viewModel.reactToChannelPost(postId, reactions, emoji)
                                    },
                                    statuses = statuses,
                                    onPostChannelStatus = { text, mediaUrl, bgColor ->
                                        viewModel.postStatus(
                                            text = text,
                                            mediaUrl = mediaUrl,
                                            backgroundColor = bgColor,
                                            scopeType = com.example.data.model.StatusItem.STATUS_SCOPE_CHANNEL,
                                            targetId = channel.id,
                                            targetName = channel.name
                                        )
                                    },
                                    onDeleteStatus = { statusId -> viewModel.deleteStatus(statusId) },
                                    onMarkStatusViewed = { statusId -> viewModel.markStatusViewed(statusId) }
                                )
                            }

                            if (showNewChatDialog) {
                                NewChatDialog(
                                    users = directoryUsers,
                                    onDismiss = { viewModel.closeNewChatDialog() },
                                    onSelectUser = { targetUser ->
                                        viewModel.openDirectChatWithUser(targetUser)
                                    },
                                    onCreateGroup = { groupName, memberIds, description ->
                                        viewModel.createGroupChat(groupName, memberIds, description)
                                    },
                                    onCreateGroupWithIcon = { groupName, memberIds, description, iconUrl ->
                                        viewModel.createGroupChat(groupName, memberIds, description, iconUrl)
                                    },
                                    onOpenJoinInvite = {
                                        viewModel.openJoinInviteDialog()
                                    },
                                    onOpenFindFriends = {
                                        viewModel.openFindFriends()
                                    },
                                    isSyncingDirectory = isSyncingDirectory,
                                    isDirectoryFromCache = isDirectoryFromCache,
                                    onRefreshDirectory = { viewModel.refreshDirectoryUsers(silent = false) },
                                    currentUserProfile = userProfile,
                                    onMessageYourself = { viewModel.openSelfChat() },
                                    onOpenUserSearch = { viewModel.openUserSearchDialog() },
                                    onOpenNewCommunity = { requestedOpenCreateCommunity = true }
                                )
                            }

                            if (showReportDialog && reportedTarget != null) {
                                ReportDialog(
                                    reportedUserName = reportedTarget!!.second,
                                    onDismiss = { viewModel.closeReportDialog() },
                                    onSubmit = { reason, details ->
                                        viewModel.submitReport(reason, details)
                                    }
                                )
                            }

                            activeInviteDialogLink?.let { invite ->
                                val canManage = invite.creatorId == uid
                                ShareInviteLinkDialog(
                                    invite = invite,
                                    canManage = canManage,
                                    onDismiss = { viewModel.closeShareInviteDialog() },
                                    onRegenerate = { viewModel.regenerateInviteLink(invite) }
                                )
                            }

                            if (showJoinInviteDialog) {
                                JoinInviteLinkDialog(
                                    initialInput = joinInvitePrefill,
                                    previewInvite = pendingInvitePreview,
                                    lookupError = inviteLookupError,
                                    isResolving = isResolvingInvite,
                                    isJoining = isJoiningInvite,
                                    onDismiss = { viewModel.closeJoinInviteDialog() },
                                    onLookup = { viewModel.lookupInviteCode(it) },
                                    onConfirmJoin = { viewModel.confirmJoinInvite(it) }
                                )
                            }

                            val availableUpdate = (appUpdateState as? AppUpdateUiState.UpdateAvailable)?.latestRelease
                            if (showUpdatePromptDialog && availableUpdate != null) {
                                UpdatePromptDialog(
                                    installedVersion = appUpdateState.installedVersion,
                                    release = availableUpdate,
                                    onDownloadUpdate = { release ->
                                        viewModel.dismissUpdatePromptDialog(rememberForThisVersion = false)
                                        openExternalUrl(release.apkDownloadUrl ?: release.releasePageUrl)
                                    },
                                    onOpenGitHubRelease = { release ->
                                        viewModel.dismissUpdatePromptDialog(rememberForThisVersion = false)
                                        openExternalUrl(release.releasePageUrl)
                                    },
                                    onDismiss = { rememberForVersion ->
                                        viewModel.dismissUpdatePromptDialog(rememberForThisVersion = rememberForVersion)
                                    }
                                )
                            }

                            // WhatsApp-style In-App Incoming Message Notification Banner
                            AnimatedVisibility(
                                visible = inAppNotification != null,
                                enter = slideInVertically(initialOffsetY = { -it }),
                                exit = slideOutVertically(targetOffsetY = { -it }),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .widthIn(max = 560.dp)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                inAppNotification?.let { notif ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.openNotificationChat(notif.first) }
                                            .testTag("in_app_notification_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Message,
                                                contentDescription = null,
                                                tint = SatTeal,
                                                modifier = Modifier.padding(end = 10.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = notif.second,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SatTeal
                                                )
                                                Text(
                                                    text = notif.third,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(onClick = { viewModel.dismissNotification() }) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Dismiss notification",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Full-Screen Active Voice / Video Call Screen
                            activeCall?.let { currentCall ->
                                ActiveCallScreen(
                                    call = currentCall,
                                    currentUserId = uid,
                                    mediaState = callMediaState,
                                    eglContext = viewModel.getCallEglContext(),
                                    onAttachLocalRenderer = { renderer ->
                                        viewModel.attachCallLocalRenderer(renderer)
                                    },
                                    onAttachRemoteRenderer = { renderer ->
                                        viewModel.attachCallRemoteRenderer(renderer)
                                    },
                                    onToggleMute = { viewModel.toggleCallMute() },
                                    onToggleSpeaker = { viewModel.toggleCallSpeaker() },
                                    onToggleCamera = { viewModel.toggleCallCamera() },
                                    onFlipCamera = { viewModel.switchCallCamera() },
                                    onEndCall = { viewModel.endActiveCall() }
                                )
                            }

                            // Full-Screen Incoming Call Overlay
                            if (activeCall == null && incomingCall != null) {
                                val ringingCall = incomingCall!!
                                IncomingCallOverlay(
                                    call = ringingCall,
                                    currentUserId = uid,
                                    onAccept = {
                                        val missing = buildList {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                                add(Manifest.permission.RECORD_AUDIO)
                                            }
                                            if (ringingCall.isVideoCall() && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                                add(Manifest.permission.CAMERA)
                                            }
                                        }
                                        if (missing.isEmpty()) {
                                            viewModel.acceptIncomingCall(ringingCall.id)
                                        } else {
                                            pendingAcceptCallId = ringingCall.id
                                            acceptCallPermissionLauncher.launch(missing.toTypedArray())
                                        }
                                    },
                                    onDecline = {
                                        viewModel.declineIncomingCall(ringingCall.id)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    if (showPreAuthTerms) {
                        TermsOfServiceScreen(
                            onBack = { showPreAuthTerms = false },
                            onOpenManual = {
                                showPreAuthTerms = false
                                showPreAuthManual = true
                            }
                        )
                    } else if (showPreAuthVideoTutorials) {
                        VideoTutorialsScreen(
                            onBack = { showPreAuthVideoTutorials = false },
                            onOpenManual = {
                                showPreAuthVideoTutorials = false
                                showPreAuthManual = true
                            }
                        )
                    } else if (showPreAuthManual) {
                        AppManualScreen(
                            onBack = { showPreAuthManual = false },
                            onOpenVideoTutorials = {
                                showPreAuthManual = false
                                showPreAuthVideoTutorials = true
                            },
                            onOpenTermsOfService = {
                                showPreAuthManual = false
                                showPreAuthTerms = true
                            }
                        )
                    } else {
                        SignInScreen(
                            authState = authState,
                            onGoogleSignInClick = { activity ->
                                viewModel.signInWithGoogle(activity)
                            },
                            onDismissError = {
                                viewModel.clearAuthError()
                            },
                            onOpenManual = {
                                showPreAuthManual = true
                            },
                            onOpenVideoTutorials = {
                                showPreAuthVideoTutorials = true
                            },
                            onOpenTermsOfService = {
                                showPreAuthTerms = true
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        val chatId = intent.getStringExtra(AppNotificationManager.EXTRA_CHAT_ID)
            ?: intent.getStringExtra("chatId")
        if (!chatId.isNullOrBlank()) {
            pendingNotificationChatId.value = chatId
        }
        val navTabExtra = intent.getStringExtra(AppNotificationManager.EXTRA_NAV_TAB)
            ?: intent.getStringExtra("nav_tab")
        if (navTabExtra == AppNotificationManager.NAV_TAB_CONTACTS) {
            pendingNotificationNavTab.value = MainNavTab.CONTACTS
        }
        val callId = intent.getStringExtra(AppNotificationManager.EXTRA_CALL_ID)
            ?: intent.getStringExtra("callId")
        if (!callId.isNullOrBlank()) {
            pendingCallIntent.value = callId to intent.getStringExtra(AppNotificationManager.EXTRA_CALL_ACTION)
        }
        val deepUri = intent.data?.toString()
        if (!deepUri.isNullOrBlank()) {
            pendingDeepLinkUri.value = deepUri
        }
        extractSharedImageUris(intent).takeIf { it.isNotEmpty() }?.let { sharedUris ->
            pendingSharedStickerUris.value = sharedUris
        }
    }

    private fun extractSharedImageUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val mime = intent.type.orEmpty().lowercase()
        if (mime.isNotBlank() && !mime.startsWith("image/") && mime != "*/*") {
            return emptyList()
        }
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                listOfNotNull(
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                )
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    .orEmpty()
            }
            else -> emptyList()
        }
    }
}
