package com.example.ui.screens.chat

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import com.example.data.local.PendingOutgoingMessage
import com.example.ui.components.ChatSummaryDialog
import com.example.ui.components.ChatSummaryUiState
import com.example.ui.components.PendingOutgoingMessageRow
import com.example.ui.components.PinnedMessageBanner
import com.example.ui.components.SmartReplyChipRow
import com.example.ui.components.VoiceTranscriptUiState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import java.io.ByteArrayOutputStream
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.RecordedAudioClip
import com.example.audio.VoicePlayerManager
import com.example.audio.VoiceRecorderManager
import com.example.audio.formatAudioDuration
import com.example.data.model.AvailabilityStatus
import com.example.data.model.CallSession
import com.example.data.model.Chat
import com.example.data.model.CustomSticker
import com.example.data.model.Message
import com.example.data.model.StatusItem
import com.example.data.model.UserProfile
import com.example.ui.components.ChatThemeBackdrop
import com.example.ui.components.CreatePollDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MessageBubble
import com.example.ui.components.MessageTranslationUiState
import com.example.ui.components.rememberDecodedImageRequest
import com.example.ui.components.MessageStatusIndicator
import com.example.ui.components.UserAvatar
import com.example.ui.components.VoicePreviewComposerBar
import com.example.ui.components.VoiceRecordingComposerBar
import com.example.ui.components.WhatsAppStickerImportDialog
import com.example.ui.components.availabilityColor
import com.example.ui.theme.ChatMessageAnimationStyle
import com.example.ui.theme.ChatThemeCatalog
import com.example.ui.theme.ChatThemeConfig
import com.example.ui.theme.ChatWallpaperPattern
import com.example.ui.theme.ResolvedChatTheme
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatIncomingBubbleDark
import com.example.ui.theme.SatIncomingBubbleLight
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatOutgoingBubble
import com.example.ui.theme.SatSlate400
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.SatTeal
import com.example.ui.theme.SatErrorRed
import androidx.compose.foundation.content.MediaType
import androidx.compose.foundation.content.ReceiveContentListener
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Keyboard
import com.example.media.StickerGifCatalog
import com.example.ui.components.StickerGifPickerTray
import com.example.util.MediaAttachmentHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun processImageUriToBase64(context: Context, uri: Uri): String {
    return MediaAttachmentHelper.encodeImageUriToDataUrl(context, uri) ?: uri.toString()
}

private fun getFileMetadata(context: Context, uri: Uri): Pair<String, Long> {
    var name = "Document"
    var size = 0L
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIndex != -1) name = cursor.getString(nameIndex) ?: name
                if (sizeIndex != -1) size = cursor.getLong(sizeIndex)
            }
        }
    } catch (e: Exception) {}
    return Pair(name, size)
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes.toFloat() / (1024 * 1024))
        bytes >= 1024 -> "${bytes / 1024} KB"
        else -> "$bytes B"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    chat: Chat,
    currentUserId: String,
    messages: List<Message>,
    registeredUsers: List<UserProfile>,
    replyingTo: Message?,
    editingMessage: Message? = null,
    onBack: () -> Unit,
    onSendMessage: (text: String, type: String, attachmentUrl: String?) -> Unit,
    onSendMediaMessage: ((caption: String, type: String, attachmentUrl: String, fileName: String?, fileSize: Long?, durationSeconds: Int?) -> Unit)? = null,
    onClearChat: (() -> Unit)? = null,
    onDeleteChat: (() -> Unit)? = null,
    onSwitchUser: (UserProfile) -> Unit,
    onSetReplyingTo: (Message?) -> Unit,
    onSetEditingMessage: (Message?) -> Unit = {},
    onEditMessage: (Message, String) -> Unit = { _, _ -> },
    onDeleteMessage: (Message) -> Unit,
    onBlockUser: (String, String) -> Unit,
    onReportUser: (String, String) -> Unit,
    onTyping: (Boolean) -> Unit = {},
    onReactToMessage: (messageId: String, emoji: String) -> Unit = { _, _ -> },
    onShareGroupInvite: (() -> Unit)? = null,
    onToggleGroupAdmin: ((targetUserId: String, makeAdmin: Boolean) -> Unit)? = null,
    onUpdateGroupIcon: ((String?) -> Unit)? = null,
    onUpdateGroupSettings: ((name: String, description: String?) -> Unit)? = null,
    onTogglePinChat: ((Boolean) -> Unit)? = null,
    onStartVoiceCall: (() -> Unit)? = null,
    onStartVideoCall: (() -> Unit)? = null,
    activeGroupCall: CallSession? = null,
    onJoinActiveCall: ((CallSession) -> Unit)? = null,
    onAddGroupMembers: ((List<String>) -> Unit)? = null,
    customStickers: List<CustomSticker> = emptyList(),
    linkedPhoneNumber: String? = null,
    isImportingStickers: Boolean = false,
    onLinkPhoneNumberForStickers: (String) -> Unit = {},
    onImportWhatsAppStickers: (List<Uri>) -> Unit = {},
    onDeleteCustomSticker: (String) -> Unit = {},
    onSyncWhatsAppStickerVault: () -> Unit = {},
    resolvedChatTheme: ResolvedChatTheme? = null,
    messageAnimationStyle: ChatMessageAnimationStyle = ChatMessageAnimationStyle.SPRING_POP,
    onOpenChatTheme: (() -> Unit)? = null,
    onSendPoll: ((question: String, options: List<String>, allowMultiple: Boolean) -> Unit)? = null,
    onVotePoll: ((messageId: String, optionIndex: Int) -> Unit)? = null,
    onClosePoll: ((messageId: String) -> Unit)? = null,
    preferredLanguageName: String = "English",
    autoTranslateEnabled: Boolean = false,
    onToggleAutoTranslate: ((Boolean) -> Unit)? = null,
    messageTranslations: Map<String, MessageTranslationUiState> = emptyMap(),
    onTranslateMessage: ((Message) -> Unit)? = null,
    onToggleShowOriginalTranslation: ((String) -> Unit)? = null,
    onOpenLiveTranslation: (() -> Unit)? = null,
    statuses: List<StatusItem> = emptyList(),
    onPostGroupStatus: ((text: String?, mediaUrl: String?, backgroundColor: String?) -> Unit)? = null,
    onDeleteStatus: (String) -> Unit = {},
    onMarkStatusViewed: (String) -> Unit = {},
    readReceiptsEnabled: Boolean = true,
    onToggleMuteChat: ((Boolean) -> Unit)? = null,
    onSetDisappearingTimer: ((Long) -> Unit)? = null,
    onPinMessage: ((Message) -> Unit)? = null,
    onUnpinMessage: (() -> Unit)? = null,
    pendingMessages: List<PendingOutgoingMessage> = emptyList(),
    onRetryPendingMessage: ((String) -> Unit)? = null,
    onRemovePendingMessage: ((String) -> Unit)? = null,
    chatSummaryState: ChatSummaryUiState = ChatSummaryUiState.Idle,
    onSummarizeChat: ((Boolean) -> Unit)? = null,
    onDismissChatSummary: (() -> Unit)? = null,
    smartReplies: List<String> = emptyList(),
    isLoadingSmartReplies: Boolean = false,
    onDismissSmartReplies: (() -> Unit)? = null,
    voiceTranscripts: Map<String, VoiceTranscriptUiState> = emptyMap(),
    onTranscribeAudio: ((Message) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var showRegisteredBar by remember { mutableStateOf(true) }
    var showParticipantsDialog by remember { mutableStateOf(false) }
    var showChatDetails by remember { mutableStateOf(false) }
    var openDetailsGroupSettings by remember { mutableStateOf(false) }
    var showClearChatDialog by remember { mutableStateOf(false) }
    var showDeleteChatDialog by remember { mutableStateOf(false) }
    var fullScreenImageUri by remember { mutableStateOf<String?>(null) }
    var fullScreenVideoUri by remember { mutableStateOf<String?>(null) }
    var showStickerGifPicker by remember(chat.id) { mutableStateOf(false) }
    var showWhatsAppImportDialog by remember(chat.id) { mutableStateOf(false) }
    var showCreatePollDialog by remember(chat.id) { mutableStateOf(false) }
    var messageInfoTarget by remember(chat.id) { mutableStateOf<Message?>(null) }

    // In-chat keyword search state
    var isMessageSearchActive by remember(chat.id) { mutableStateOf(false) }
    var messageSearchQuery by remember(chat.id) { mutableStateOf("") }
    var activeSearchMatchIndex by remember(chat.id) { mutableIntStateOf(0) }

    // Pending call type while requesting microphone/camera permissions
    var pendingCallType by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editingMessage?.id) {
        if (editingMessage != null) {
            inputText = editingMessage.text
            showStickerGifPicker = false
        }
    }

    BackHandler {
        when {
            messageInfoTarget != null -> messageInfoTarget = null
            editingMessage != null -> {
                onSetEditingMessage(null)
                inputText = ""
            }
            showStickerGifPicker -> showStickerGifPicker = false
            isMessageSearchActive -> {
                isMessageSearchActive = false
                messageSearchQuery = ""
            }
            else -> onBack()
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val requestedType = pendingCallType
        pendingCallType = null
        val micGranted = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        if (!micGranted) {
            Toast.makeText(
                context,
                "Microphone permission is required to place calls.",
                Toast.LENGTH_LONG
            ).show()
            return@rememberLauncherForActivityResult
        }
        when (requestedType) {
            "video" -> onStartVideoCall?.invoke()
            "audio" -> onStartVoiceCall?.invoke()
            "join_video", "join_audio" -> activeGroupCall?.let { onJoinActiveCall?.invoke(it) }
        }
    }

    val launchCallWithPermissions: (String) -> Unit = { callType ->
        val needsCamera = callType == "video" || callType == "join_video"
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasCam = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val missing = buildList {
            if (!hasMic) add(Manifest.permission.RECORD_AUDIO)
            if (needsCamera && !hasCam) add(Manifest.permission.CAMERA)
        }
        if (missing.isEmpty()) {
            when (callType) {
                "video" -> onStartVideoCall?.invoke()
                "audio" -> onStartVoiceCall?.invoke()
                "join_video", "join_audio" -> activeGroupCall?.let { onJoinActiveCall?.invoke(it) }
            }
        } else {
            pendingCallType = callType
            callPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    // Voice recorder & playback controllers
    val voiceRecorder = remember(context) { VoiceRecorderManager(context) }
    val voicePlayer = remember(context) { VoicePlayerManager(context) }
    val audioPlaybackState by voicePlayer.playbackState.collectAsState()
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var amplitudeBars by remember { mutableStateOf(List(18) { 0.15f }) }
    var recordedPreviewClip by remember { mutableStateOf<RecordedAudioClip?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.release()
            voicePlayer.release()
        }
    }

    val sendRecordedClip: (RecordedAudioClip) -> Unit = { clip ->
        voicePlayer.stop()
        recordedPreviewClip = null
        if (onSendMediaMessage != null) {
            onSendMediaMessage(
                "Voice message",
                "audio",
                clip.dataUri,
                clip.fileName,
                clip.fileSizeBytes,
                clip.durationSeconds
            )
        } else {
            onSendMessage("Voice message", "audio", clip.dataUri)
        }
    }

    val stopRecordingToPreview: () -> Unit = {
        val result = voiceRecorder.stopAndEncode()
        isRecordingAudio = false
        result.onSuccess { clip ->
            recordedPreviewClip = clip
        }.onFailure { err ->
            Toast.makeText(
                context,
                err.localizedMessage ?: "Recording discarded.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val stopAndSendVoiceNow: () -> Unit = {
        val result = voiceRecorder.stopAndEncode()
        isRecordingAudio = false
        result.onSuccess { clip ->
            sendRecordedClip(clip)
        }.onFailure { err ->
            Toast.makeText(
                context,
                err.localizedMessage ?: "Voice clip too short.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val beginVoiceRecording: () -> Unit = {
        voicePlayer.stop()
        recordedPreviewClip = null
        val started = voiceRecorder.startRecording(
            onMaxDurationReached = {
                stopRecordingToPreview()
                Toast.makeText(
                    context,
                    "Maximum voice note length (90s) reached.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
        if (started) {
            isRecordingAudio = true
            recordingSeconds = 0
            amplitudeBars = List(18) { 0.15f }
        } else {
            Toast.makeText(
                context,
                "Unable to access device microphone.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LaunchedEffect(isRecordingAudio) {
        if (isRecordingAudio) {
            val startedAt = System.currentTimeMillis()
            while (isRecordingAudio) {
                recordingSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
                val nextAmp = voiceRecorder.getMaxAmplitudeNormalized()
                amplitudeBars = (amplitudeBars.drop(1) + nextAmp)
                delay(90)
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginVoiceRecording()
        } else {
            Toast.makeText(
                context,
                "Microphone permission is required to record voice clips. Enable it in Profile > App Permissions or Settings.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val requestOrStartVoiceRecording: () -> Unit = {
        val hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMicPermission) {
            beginVoiceRecording()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Media attachment state
    var pendingMediaUri by remember { mutableStateOf<Uri?>(null) }
    var pendingMediaType by remember { mutableStateOf("image") }
    var pendingMediaName by remember { mutableStateOf<String?>(null) }
    var pendingMediaSize by remember { mutableStateOf<Long?>(null) }
    var pendingEncodedPayload by remember { mutableStateOf<String?>(null) }
    var showMediaPreviewDialog by remember { mutableStateOf(false) }
    var mediaCaption by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val encodedResult = MediaAttachmentHelper.encodeVisualMedia(context, uri)
            if (encodedResult.errorMessage != null) {
                Toast.makeText(context, encodedResult.errorMessage, Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            pendingMediaUri = uri
            pendingMediaType = encodedResult.type
            pendingMediaName = encodedResult.fileName
            pendingMediaSize = encodedResult.fileSizeBytes
            pendingEncodedPayload = encodedResult.dataUrlOrUri
            mediaCaption = ""
            showMediaPreviewDialog = true
        }
    }

    val customStickerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val encodedResult = MediaAttachmentHelper.encodeCustomSticker(context, uri)
            if (encodedResult.errorMessage != null) {
                Toast.makeText(context, encodedResult.errorMessage, Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            showStickerGifPicker = false
            pendingMediaUri = uri
            pendingMediaType = encodedResult.type
            pendingMediaName = encodedResult.fileName
            pendingMediaSize = encodedResult.fileSizeBytes
            pendingEncodedPayload = encodedResult.dataUrlOrUri
            mediaCaption = ""
            showMediaPreviewDialog = true
        }
    }

    val deviceGifPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val encodedResult = MediaAttachmentHelper.encodeVisualMedia(context, uri)
            if (encodedResult.errorMessage != null) {
                Toast.makeText(context, encodedResult.errorMessage, Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            showStickerGifPicker = false
            pendingMediaUri = uri
            pendingMediaType = encodedResult.type
            pendingMediaName = encodedResult.fileName
            pendingMediaSize = encodedResult.fileSizeBytes
            pendingEncodedPayload = encodedResult.dataUrlOrUri
            mediaCaption = ""
            showMediaPreviewDialog = true
        }
    }

    val whatsappStickerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            onImportWhatsAppStickers(uris)
        }
    }

    // Native keyboard (Gboard / IME) rich GIF & sticker commitContent receiver
    val imeContentReceiver = remember(context) {
        ReceiveContentListener { transferableContent ->
            if (!transferableContent.hasMediaType(MediaType.Image)) {
                return@ReceiveContentListener transferableContent
            }
            var handledAny = false
            val remaining = transferableContent.consume { item ->
                val uri = item.uri
                if (uri != null && !handledAny) {
                    val encodedResult = MediaAttachmentHelper.encodeVisualMedia(context, uri)
                    if (encodedResult.errorMessage == null && encodedResult.dataUrlOrUri.isNotBlank()) {
                        handledAny = true
                        showStickerGifPicker = false
                        pendingMediaUri = uri
                        pendingMediaType = encodedResult.type
                        pendingMediaName = encodedResult.fileName
                        pendingMediaSize = encodedResult.fileSizeBytes
                        pendingEncodedPayload = encodedResult.dataUrlOrUri
                        mediaCaption = ""
                        showMediaPreviewDialog = true
                        true
                    } else {
                        if (encodedResult.errorMessage != null) {
                            Toast.makeText(context, encodedResult.errorMessage, Toast.LENGTH_LONG).show()
                        }
                        false
                    }
                } else {
                    false
                }
            }
            remaining
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val encodedResult = MediaAttachmentHelper.encodeDocumentOrFile(context, uri)
            if (encodedResult.errorMessage != null) {
                Toast.makeText(context, encodedResult.errorMessage, Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            pendingMediaUri = uri
            pendingMediaType = encodedResult.type
            pendingMediaName = encodedResult.fileName
            pendingMediaSize = encodedResult.fileSizeBytes
            pendingEncodedPayload = encodedResult.dataUrlOrUri
            mediaCaption = ""
            showMediaPreviewDialog = true
        }
    }

    val listState = rememberLazyListState()
    val initialMessageIds = remember(chat.id) { messages.map { it.id }.toSet() }
    val showScrollToBottom by remember {
        derivedStateOf { listState.canScrollForward }
    }

    val visibleMessages = remember(messages) { messages.filter { !it.isExpired() } }
    val trimmedSearchQuery = messageSearchQuery.trim()
    val filteredMessages = remember(visibleMessages, isMessageSearchActive, trimmedSearchQuery) {
        if (!isMessageSearchActive || trimmedSearchQuery.isBlank()) {
            visibleMessages
        } else {
            visibleMessages.filter { msg -> messageMatchesSearchQuery(msg, trimmedSearchQuery) }
        }
    }
    val unreadIncomingCount = remember(visibleMessages, currentUserId) {
        visibleMessages.count { it.senderId != currentUserId && !it.deleted && it.readBy[currentUserId] != true }
    }
    val safeSearchMatchIndex = if (filteredMessages.isNotEmpty()) {
        activeSearchMatchIndex.coerceIn(0, filteredMessages.lastIndex)
    } else {
        0
    }
    val activeMatchedMessageId = if (isMessageSearchActive && trimmedSearchQuery.isNotBlank() && filteredMessages.isNotEmpty()) {
        filteredMessages[safeSearchMatchIndex].id
    } else {
        null
    }

    LaunchedEffect(isMessageSearchActive, trimmedSearchQuery, filteredMessages.size) {
        activeSearchMatchIndex = (filteredMessages.size - 1).coerceAtLeast(0)
    }

    LaunchedEffect(activeSearchMatchIndex, isMessageSearchActive, trimmedSearchQuery) {
        if (isMessageSearchActive && trimmedSearchQuery.isNotBlank() && filteredMessages.isNotEmpty()) {
            val targetPos = (safeSearchMatchIndex + 1).coerceAtMost(filteredMessages.size)
            runCatching { listState.animateScrollToItem(targetPos) }
        }
    }

    val activeMessageInfo = messageInfoTarget
    if (activeMessageInfo != null) {
        val liveMessage = messages.firstOrNull { it.id == activeMessageInfo.id } ?: activeMessageInfo
        val isDark = androidx.compose.foundation.isSystemInDarkTheme() ||
            MaterialTheme.colorScheme.background.value == 0xFF070F1EUL
        val infoTheme = resolvedChatTheme ?: ChatThemeCatalog.resolve(ChatThemeConfig(), isDark)
        MessageInfoScreen(
            message = liveMessage,
            chat = chat,
            directoryUsers = registeredUsers,
            resolvedChatTheme = infoTheme,
            readReceiptsEnabled = readReceiptsEnabled,
            onBack = { messageInfoTarget = null }
        )
        return
    }

    if (showChatDetails) {
        ChatDetailsScreen(
            chat = chat,
            currentUserId = currentUserId,
            messages = messages,
            directoryUsers = registeredUsers,
            onBack = {
                openDetailsGroupSettings = false
                showChatDetails = false
            },
            onDirectMessageUser = { user ->
                openDetailsGroupSettings = false
                showChatDetails = false
                onSwitchUser(user)
            },
            onBlockUser = { targetId, targetName ->
                openDetailsGroupSettings = false
                showChatDetails = false
                onBlockUser(targetId, targetName)
            },
            onReportUser = { targetId, targetName ->
                openDetailsGroupSettings = false
                showChatDetails = false
                onReportUser(targetId, targetName)
            },
            onClearChat = onClearChat,
            onDeleteChat = onDeleteChat,
            onAddGroupMembers = onAddGroupMembers,
            onShareGroupInvite = onShareGroupInvite,
            onToggleGroupAdmin = onToggleGroupAdmin,
            onUpdateGroupIcon = onUpdateGroupIcon,
            onUpdateGroupSettings = onUpdateGroupSettings,
            onStartVoiceCall = onStartVoiceCall?.let {
                {
                    openDetailsGroupSettings = false
                    showChatDetails = false
                    launchCallWithPermissions("audio")
                }
            },
            onStartVideoCall = onStartVideoCall?.let {
                {
                    openDetailsGroupSettings = false
                    showChatDetails = false
                    launchCallWithPermissions("video")
                }
            },
            onSearchMessages = {
                openDetailsGroupSettings = false
                showChatDetails = false
                isMessageSearchActive = true
            },
            onOpenChatTheme = onOpenChatTheme?.let { openTheme ->
                {
                    openDetailsGroupSettings = false
                    showChatDetails = false
                    openTheme()
                }
            },
            statuses = statuses,
            onPostGroupStatus = onPostGroupStatus,
            onDeleteStatus = onDeleteStatus,
            onMarkStatusViewed = onMarkStatusViewed,
            initialOpenGroupSettings = openDetailsGroupSettings,
            onToggleMute = onToggleMuteChat,
            onSetDisappearingTimer = onSetDisappearingTimer
        )
        return
    }

    val isGroup = chat.type == "group"
    val isSelfChat = !isGroup && chat.memberIds.isNotEmpty() && chat.memberIds.all { it == currentUserId }
    val otherUserId = if (isSelfChat) currentUserId else chat.memberIds.firstOrNull { it != currentUserId }
    val otherUser = registeredUsers.firstOrNull { it.userId == otherUserId }

    val otherNameOrUsername = when {
        isSelfChat -> {
            val selfBase = otherUser?.displayName?.takeIf { it.isNotBlank() }
                ?: chat.participantNames[currentUserId]?.takeIf { it.isNotBlank() }
                ?: "You"
            if (selfBase.endsWith("(You)")) selfBase else "$selfBase (You)"
        }
        otherUser != null && otherUser.displayName.isNotBlank() -> otherUser.displayName
        otherUser != null && otherUser.email.isNotBlank() -> otherUser.email.substringBefore("@")
        !otherUserId.isNullOrBlank() && !chat.participantNames[otherUserId].isNullOrBlank() -> chat.participantNames[otherUserId]!!
        chat.lastSenderId == otherUserId && !chat.lastSenderName.isNullOrBlank() -> chat.lastSenderName
        !otherUserId.isNullOrBlank() -> "User_${otherUserId.take(6)}"
        else -> "User"
    }

    val title = if (isGroup) chat.name?.takeIf { it.isNotBlank() } ?: "Group Room" else otherNameOrUsername
    val isOnline = if (isSelfChat) false else otherUser?.isOnline == true

    // Real-time detection of other people typing in this chat
    val typingUsers = remember(chat.isTyping, registeredUsers, currentUserId) {
        chat.isTyping.filter { it.key != currentUserId && it.value }.keys.mapNotNull { uid ->
            val u = registeredUsers.firstOrNull { it.userId == uid }
            when {
                u != null && u.displayName.isNotBlank() -> u.displayName
                u != null && u.email.isNotBlank() -> u.email.substringBefore("@")
                else -> "User_${uid.take(6)}"
            }
        }
    }
    val isSomeoneTyping = typingUsers.isNotEmpty()
    val typingStatusText = when {
        typingUsers.size == 1 -> "${typingUsers.first()} is typing..."
        typingUsers.size == 2 -> "${typingUsers[0]} and ${typingUsers[1]} are typing..."
        typingUsers.size > 2 -> "Multiple people are typing..."
        else -> ""
    }

    // Reset typing status when leaving screen
    DisposableEffect(Unit) {
        onDispose {
            onTyping(false)
        }
    }

    // Debounced typing indicator updater for current user
    LaunchedEffect(inputText) {
        if (inputText.isNotBlank()) {
            onTyping(true)
            delay(2500)
            onTyping(false)
        } else {
            onTyping(false)
        }
    }

    val otherUsernameHandle = otherUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }?.let { "@$it" }
        ?: otherUserId?.let { "@user_${it.take(6)}" }

    val otherAvailability = otherUser?.resolvedAvailability() ?: AvailabilityStatus.OFFLINE

    val statusSubtitle = if (isGroup) {
        "${chat.memberIds.size} registered members"
    } else if (isSelfChat) {
        "Message yourself"
    } else {
        val handlePrefix = if (otherUsernameHandle != null) "$otherUsernameHandle • " else ""
        if (otherAvailability != AvailabilityStatus.OFFLINE) {
            "${handlePrefix}${otherAvailability.label}"
        } else {
            val lastSeenDate = otherUser?.lastSeen?.toDate()
            if (lastSeenDate != null) "${handlePrefix}Last seen ${formatMessageTime(lastSeenDate)}" else "${handlePrefix}Offline"
        }
    }

    // Scroll to latest message smoothly on arrival
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showChatDetails = true }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                                .testTag("chat_header_details_button")
                        ) {
                            UserAvatar(
                                name = title,
                                avatarUrl = if (isGroup) chat.iconUrl else otherUser?.avatarUrl,
                                isOnline = isOnline,
                                availabilityStatus = if (isGroup) null else otherAvailability,
                                isGroup = isGroup,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isSomeoneTyping) {
                                        val typingPulse = rememberInfiniteTransition(label = "header_typing_dot")
                                        val dotScale by typingPulse.animateFloat(
                                            initialValue = 0.8f,
                                            targetValue = 1.35f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(durationMillis = 550),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "header_typing_scale"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .graphicsLayer {
                                                    scaleX = dotScale
                                                    scaleY = dotScale
                                                }
                                                .background(SatElectricBlue, CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                    } else if (!isGroup && otherAvailability != AvailabilityStatus.OFFLINE) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .background(availabilityColor(otherAvailability), CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                    }
                                    Text(
                                        text = if (isSomeoneTyping) typingStatusText else statusSubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSomeoneTyping) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSomeoneTyping) SatElectricBlue else if (!isGroup && otherAvailability != AvailabilityStatus.OFFLINE) availabilityColor(otherAvailability) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (chat.disappearingTimerSeconds > 0L) {
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Icon(
                                            imageVector = Icons.Default.Timer,
                                            contentDescription = stringResource(R.string.disappearing_title),
                                            tint = SatTeal,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .testTag("chat_header_disappearing_icon")
                                        )
                                    }
                                    if (chat.isMuted) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Default.NotificationsOff,
                                            contentDescription = stringResource(R.string.chat_muted_status),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .testTag("chat_header_muted_icon")
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        if ((isGroup || otherUserId != null) && onStartVoiceCall != null) {
                            IconButton(
                                onClick = { launchCallWithPermissions("audio") },
                                modifier = Modifier.testTag("chat_voice_call_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = stringResource(
                                        if (isGroup) R.string.call_group_voice_label else R.string.call_voice_label
                                    ),
                                    tint = SatElectricBlue
                                )
                            }
                        }

                        if ((isGroup || otherUserId != null) && onStartVideoCall != null) {
                            IconButton(
                                onClick = { launchCallWithPermissions("video") },
                                modifier = Modifier.testTag("chat_video_call_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = stringResource(
                                        if (isGroup) R.string.call_group_video_label else R.string.call_video_label
                                    ),
                                    tint = SatTeal
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                isMessageSearchActive = !isMessageSearchActive
                                if (!isMessageSearchActive) {
                                    messageSearchQuery = ""
                                }
                            },
                            modifier = Modifier.testTag("chat_search_button")
                        ) {
                            Icon(
                                imageVector = if (isMessageSearchActive) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = stringResource(R.string.chat_search_messages),
                                tint = if (isMessageSearchActive) SatTeal else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isGroup) {
                            IconButton(
                                onClick = { showParticipantsDialog = true },
                                modifier = Modifier.testTag("view_group_participants_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = "View Room Participants",
                                    tint = SatElectricBlue
                                )
                            }
                        }

                        IconButton(
                            onClick = { showMenu = !showMenu },
                            modifier = Modifier.testTag("chat_menu_button")
                        ) {
                            Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Options")
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_search_messages)) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = SatTeal)
                                },
                                onClick = {
                                    showMenu = false
                                    isMessageSearchActive = true
                                },
                                modifier = Modifier.testTag("menu_search_messages")
                            )

                            if (onSummarizeChat != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.ai_summarize_chat)) },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = SatElectricBlue)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onSummarizeChat(unreadIncomingCount > 0)
                                    },
                                    modifier = Modifier.testTag("menu_summarize_chat")
                                )
                            }

                            DropdownMenuItem(
                                text = { Text(if (showRegisteredBar) "Hide Colleagues Bar" else "Show Colleagues Bar") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Default.People, contentDescription = null, tint = SatElectricBlue)
                                },
                                onClick = {
                                    showMenu = false
                                    showRegisteredBar = !showRegisteredBar
                                },
                                modifier = Modifier.testTag("toggle_registered_users_button")
                            )

                            DropdownMenuItem(
                                text = { Text(if (isGroup) "Group Details" else "Contact Info") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = SatElectricBlue)
                                },
                                onClick = {
                                    showMenu = false
                                    openDetailsGroupSettings = false
                                    showChatDetails = true
                                },
                                modifier = Modifier.testTag("menu_chat_details")
                            )

                            if (onOpenChatTheme != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_theme_menu_label)) },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.Palette, contentDescription = null, tint = SatTeal)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onOpenChatTheme()
                                    },
                                    modifier = Modifier.testTag("menu_chat_theme")
                                )
                            }

                            if (onToggleAutoTranslate != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.translate_auto_toggle_label, preferredLanguageName) +
                                                if (autoTranslateEnabled) " ✓" else ""
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.Translate, contentDescription = null, tint = SatElectricBlue)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onToggleAutoTranslate(!autoTranslateEnabled)
                                    },
                                    modifier = Modifier.testTag("menu_toggle_auto_translate")
                                )
                            }

                            if (onOpenLiveTranslation != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.live_translation_menu_label)) },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.Translate, contentDescription = null, tint = SatTeal)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onOpenLiveTranslation()
                                    },
                                    modifier = Modifier.testTag("menu_live_translation")
                                )
                            }

                            val isCallerGroupAdmin = isGroup && (
                                chat.createdBy == currentUserId ||
                                    chat.adminIds.contains(currentUserId) ||
                                    (chat.adminIds.isEmpty() && chat.createdBy.isBlank() && chat.memberIds.contains(currentUserId))
                                )
                            if (isCallerGroupAdmin && (onUpdateGroupSettings != null || onUpdateGroupIcon != null)) {
                                DropdownMenuItem(
                                    text = { Text("Group Settings") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.Edit, contentDescription = null, tint = SatTeal)
                                    },
                                    onClick = {
                                        showMenu = false
                                        openDetailsGroupSettings = true
                                        showChatDetails = true
                                    },
                                    modifier = Modifier.testTag("menu_group_settings")
                                )
                            }

                            if (onTogglePinChat != null) {
                                DropdownMenuItem(
                                    text = { Text(if (chat.isPinned) "Unpin Chat" else "Pin Chat to Top") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.PushPin, contentDescription = null, tint = SatElectricBlue)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onTogglePinChat(!chat.isPinned)
                                    },
                                    modifier = Modifier.testTag("menu_toggle_pin_chat")
                                )
                            }

                            if (isGroup && onShareGroupInvite != null) {
                                DropdownMenuItem(
                                    text = { Text("Group Invite Link") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.Link, contentDescription = null, tint = SatTeal)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onShareGroupInvite()
                                    },
                                    modifier = Modifier.testTag("menu_group_invite_link")
                                )
                            }

                            if (onClearChat != null) {
                                DropdownMenuItem(
                                    text = { Text("Clear Chat") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.DeleteSweep, contentDescription = null, tint = SatErrorRed)
                                    },
                                    onClick = {
                                        showMenu = false
                                        showClearChatDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_clear_chat")
                                )
                            }

                            if (onDeleteChat != null) {
                                DropdownMenuItem(
                                    text = { Text(if (isGroup) "Delete Group Room" else "Delete Chat") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null, tint = SatErrorRed)
                                    },
                                    onClick = {
                                        showMenu = false
                                        showDeleteChatDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_delete_chat")
                                )
                            }

                            if (!isGroup && otherUserId != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                DropdownMenuItem(
                                    text = { Text("Block Contact") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.Block, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onBlockUser(otherUserId, title)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Report to SAT Compliance") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.Report, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onReportUser(otherUserId, title)
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )

                // Active Auto-Translation Indicator Strip
                AnimatedVisibility(
                    visible = autoTranslateEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_translate_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.translate_auto_active_banner, preferredLanguageName),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            if (onToggleAutoTranslate != null) {
                                TextButton(
                                    onClick = { onToggleAutoTranslate(false) },
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .testTag("auto_translate_banner_off")
                                ) {
                                    Text(
                                        text = "Off",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Collapsible In-Chat Message Keyword Search Bar
                AnimatedVisibility(
                    visible = isMessageSearchActive,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    InChatMessageSearchBar(
                        query = messageSearchQuery,
                        onQueryChange = { messageSearchQuery = it },
                        matchCount = filteredMessages.size,
                        activeIndex = safeSearchMatchIndex,
                        onPreviousMatch = {
                            if (filteredMessages.isNotEmpty()) {
                                activeSearchMatchIndex =
                                    (safeSearchMatchIndex - 1 + filteredMessages.size) % filteredMessages.size
                            }
                        },
                        onNextMatch = {
                            if (filteredMessages.isNotEmpty()) {
                                activeSearchMatchIndex = (safeSearchMatchIndex + 1) % filteredMessages.size
                            }
                        },
                        onClear = { messageSearchQuery = "" },
                        onClose = {
                            isMessageSearchActive = false
                            messageSearchQuery = ""
                        }
                    )
                }

                // Pinned Message Banner (WhatsApp-style)
                val pinnedPreview = chat.pinnedMessageText
                if (!pinnedPreview.isNullOrBlank()) {
                    PinnedMessageBanner(
                        senderName = chat.pinnedMessageSender,
                        previewText = pinnedPreview,
                        onClick = {
                            val pinnedId = chat.pinnedMessageId
                            if (!pinnedId.isNullOrBlank()) {
                                val targetIdx = filteredMessages.indexOfFirst { it.id == pinnedId }
                                if (targetIdx >= 0) {
                                    coroutineScope.launch {
                                        runCatching { listState.animateScrollToItem(targetIdx + 1) }
                                    }
                                }
                            }
                        },
                        onUnpin = { onUnpinMessage?.invoke() }
                    )
                }

                // Compact AI Unread Summary chip when multiple unread messages are waiting
                if (onSummarizeChat != null && unreadIncomingCount > 2) {
                    Surface(
                        onClick = { onSummarizeChat(true) },
                        color = SatElectricBlue.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unread_summary_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = SatElectricBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Summarize $unreadIncomingCount unread messages",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = SatElectricBlue
                            )
                        }
                    }
                }

                // Real-time Registered Colleagues Carousel for Instant Switching
                AnimatedVisibility(visible = showRegisteredBar && !isMessageSearchActive) {
                    RegisteredColleaguesBar(
                        registeredUsers = registeredUsers,
                        selectedUserId = otherUserId,
                        onSelectUser = onSwitchUser
                    )
                }

                // Live ongoing Group Call banner when a call is active in this group room
                AnimatedVisibility(visible = isGroup && activeGroupCall != null && onJoinActiveCall != null) {
                    activeGroupCall?.let { liveCall ->
                        val activeCount = liveCall.activeParticipantIds.size.coerceAtLeast(1)
                        Surface(
                            color = SatOnlineGreen.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_active_group_call_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (liveCall.isVideoCall()) Icons.Default.Videocam else Icons.Default.Call,
                                    contentDescription = null,
                                    tint = SatOnlineGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${if (liveCall.isVideoCall()) "Group Video" else "Group Voice"} Call Live • $activeCount in call",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = SatOnlineGreen,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        launchCallWithPermissions(
                                            if (liveCall.isVideoCall()) "join_video" else "join_audio"
                                        )
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SatOnlineGreen,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("chat_join_group_call_button")
                                ) {
                                    Text(stringResource(R.string.call_join_active), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 880.dp)
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Editing Message Banner
                    AnimatedVisibility(
                        visible = editingMessage != null,
                        enter = expandVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val activeEdit = editingMessage
                        if (activeEdit != null) {
                            Surface(
                                color = SatElectricBlue.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editing_message_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = SatElectricBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Editing message",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = SatElectricBlue
                                        )
                                        Text(
                                            text = activeEdit.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onSetEditingMessage(null)
                                            inputText = ""
                                        },
                                        modifier = Modifier.testTag("cancel_edit_message_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cancel edit",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Reply Preview Bar
                AnimatedVisibility(
                    visible = replyingTo != null,
                    enter = expandVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    val activeReply = replyingTo
                    if (activeReply != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    tint = SatElectricBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Replying to ${activeReply.senderName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SatElectricBlue
                                    )
                                    Text(
                                        text = if (activeReply.deleted) "Deleted message" else activeReply.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onSetReplyingTo(null) }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel reply",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (editingMessage == null && !isRecordingAudio && recordedPreviewClip == null) {
                    SmartReplyChipRow(
                        suggestions = smartReplies,
                        isLoading = isLoadingSmartReplies,
                        onSelectSuggestion = { reply ->
                            inputText = reply
                            onDismissSmartReplies?.invoke()
                        },
                        onDismiss = { onDismissSmartReplies?.invoke() }
                    )
                }

                // Chat Input / Voice Recording / Voice Preview Row
                when {
                    isRecordingAudio -> {
                        VoiceRecordingComposerBar(
                            recordingSeconds = recordingSeconds,
                            amplitudeBars = amplitudeBars,
                            onCancel = {
                                voiceRecorder.cancel()
                                isRecordingAudio = false
                            },
                            onStopToPreview = stopRecordingToPreview,
                            onSendNow = stopAndSendVoiceNow
                        )
                    }
                    recordedPreviewClip != null -> {
                        val previewClip = recordedPreviewClip!!
                        val isPreviewPlaying =
                            audioPlaybackState.activeMessageId == "__preview__" && audioPlaybackState.isPlaying
                        VoicePreviewComposerBar(
                            durationSeconds = previewClip.durationSeconds,
                            isPlaying = isPreviewPlaying,
                            onDiscard = {
                                voicePlayer.stop()
                                recordedPreviewClip = null
                            },
                            onTogglePlay = {
                                voicePlayer.togglePlayPause(
                                    messageId = "__preview__",
                                    attachmentUrl = previewClip.dataUri,
                                    fallbackDurationSec = previewClip.durationSeconds,
                                    scope = coroutineScope
                                )
                            },
                            onSend = { sendRecordedClip(previewClip) }
                        )
                    }
                    else -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isNarrowPhone = maxWidth < 360.dp
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = if (isNarrowPhone) 6.dp else 10.dp,
                                        vertical = 8.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (editingMessage == null) {
                                    Box {
                                        IconButton(
                                            onClick = { showAttachmentMenu = !showAttachmentMenu },
                                            modifier = Modifier.testTag("chat_attachment_button")
                                        ) {
                                    Icon(
                                        imageVector = Icons.Default.AttachFile,
                                        contentDescription = "Attach file or photo",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                DropdownMenu(
                                    expanded = showAttachmentMenu,
                                    onDismissRequest = { showAttachmentMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Stickers & GIFs") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Default.EmojiEmotions, contentDescription = null, tint = SatElectricBlue)
                                        },
                                        onClick = {
                                            showAttachmentMenu = false
                                            showStickerGifPicker = true
                                        },
                                        modifier = Modifier.testTag("pick_sticker_gif_menu_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Photo & Video") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Default.Image, contentDescription = null, tint = SatElectricBlue)
                                        },
                                        onClick = {
                                            showAttachmentMenu = false
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                            )
                                        },
                                        modifier = Modifier.testTag("pick_photo_menu_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Document & Files") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Default.Description, contentDescription = null, tint = SatTeal)
                                        },
                                        onClick = {
                                            showAttachmentMenu = false
                                            documentPickerLauncher.launch(arrayOf("*/*"))
                                        },
                                        modifier = Modifier.testTag("pick_doc_menu_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Record Voice Clip") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Default.Mic, contentDescription = null, tint = SatErrorRed)
                                        },
                                        onClick = {
                                            showAttachmentMenu = false
                                            requestOrStartVoiceRecording()
                                        },
                                        modifier = Modifier.testTag("pick_voice_menu_item")
                                    )
                                    if (onSendPoll != null) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.create_poll)) },
                                            leadingIcon = {
                                                Icon(imageVector = Icons.Default.Poll, contentDescription = null, tint = SatElectricBlue)
                                            },
                                            onClick = {
                                                showAttachmentMenu = false
                                                showCreatePollDialog = true
                                            },
                                            modifier = Modifier.testTag("pick_poll_menu_item")
                                        )
                                    }
                                }
                            }

                                if (!isNarrowPhone) {
                                    IconButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                            )
                                        },
                                        modifier = Modifier.testTag("quick_media_picker_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Image,
                                            contentDescription = "Send Photo or Video",
                                            tint = SatTeal
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        text = if (editingMessage != null) {
                                            "Edit your message..."
                                        } else {
                                            "Message $title..."
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                trailingIcon = if (editingMessage == null) {
                                    {
                                        IconButton(
                                            onClick = { showStickerGifPicker = !showStickerGifPicker },
                                            modifier = Modifier.testTag("sticker_gif_picker_button")
                                        ) {
                                            Icon(
                                                imageVector = if (showStickerGifPicker) Icons.Default.Keyboard else Icons.Default.EmojiEmotions,
                                                contentDescription = stringResource(R.string.sticker_gif_picker_cd),
                                                tint = if (showStickerGifPicker) SatElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else null,
                                maxLines = 4,
                                shape = RoundedCornerShape(22.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SatElectricBlue,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .contentReceiver(imeContentReceiver)
                                    .testTag("message_input_field")
                            )

                            Spacer(modifier = Modifier.width(if (isNarrowPhone) 6.dp else 8.dp))

                            AnimatedContent(
                                targetState = editingMessage != null || inputText.isNotBlank(),
                                transitionSpec = {
                                    (scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(150)))
                                        .togetherWith(scaleOut(targetScale = 0.78f, animationSpec = tween(120)) + fadeOut(tween(120)))
                                },
                                label = "send_or_mic_button"
                            ) { showSendOrSave ->
                                if (showSendOrSave) {
                                    val activeEdit = editingMessage
                                    val canSubmit = inputText.isNotBlank()
                                    IconButton(
                                        onClick = {
                                            if (!canSubmit) return@IconButton
                                            showStickerGifPicker = false
                                            if (activeEdit != null) {
                                                onEditMessage(activeEdit, inputText)
                                            } else {
                                                onSendMessage(inputText, "text", null)
                                            }
                                            inputText = ""
                                        },
                                        enabled = canSubmit,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .background(
                                                if (canSubmit) SatElectricBlue else MaterialTheme.colorScheme.surfaceVariant,
                                                CircleShape
                                            )
                                            .testTag("send_message_button")
                                    ) {
                                        Icon(
                                            imageVector = if (activeEdit != null) Icons.Default.Check else Icons.AutoMirrored.Filled.Send,
                                            contentDescription = if (activeEdit != null) "Save Edited Message" else "Send Message",
                                            tint = if (canSubmit) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            showStickerGifPicker = false
                                            requestOrStartVoiceRecording()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .background(SatTeal, CircleShape)
                                            .testTag("voice_record_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Record voice clip",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }
                }

                // Expandable Sticker & GIF Picker Tray
                AnimatedVisibility(
                    visible = showStickerGifPicker && !isRecordingAudio && recordedPreviewClip == null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    StickerGifPickerTray(
                        onSelectSticker = { sticker ->
                            showStickerGifPicker = false
                            if (onSendMediaMessage != null) {
                                onSendMediaMessage("", "sticker", sticker.uri, sticker.label, null, null)
                            } else {
                                onSendMessage("", "sticker", sticker.uri)
                            }
                        },
                        onSelectGif = { gif ->
                            showStickerGifPicker = false
                            if (onSendMediaMessage != null) {
                                onSendMediaMessage("", "gif", gif.uri, gif.label, null, null)
                            } else {
                                onSendMessage("", "gif", gif.uri)
                            }
                        },
                        onPickCustomSticker = {
                            customStickerPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPickDeviceGif = {
                            deviceGifPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        customStickers = customStickers,
                        onSelectCustomSticker = { customSticker ->
                            showStickerGifPicker = false
                            if (onSendMediaMessage != null) {
                                onSendMediaMessage("", "sticker", customSticker.imageUrl, customSticker.label, null, null)
                            } else {
                                onSendMessage("", "sticker", customSticker.imageUrl)
                            }
                        },
                        onDeleteCustomSticker = { customSticker ->
                            onDeleteCustomSticker(customSticker.id)
                        },
                        onOpenWhatsAppImport = {
                            showWhatsAppImportDialog = true
                        },
                        onClose = { showStickerGifPicker = false }
                    )
                }
            }

            if (showCreatePollDialog && onSendPoll != null) {
                CreatePollDialog(
                    onDismiss = { showCreatePollDialog = false },
                    onCreatePoll = { question, options, allowMultiple ->
                        showCreatePollDialog = false
                        onSendPoll(question, options, allowMultiple)
                    }
                )
            }

            if (showWhatsAppImportDialog) {
                WhatsAppStickerImportDialog(
                    linkedPhoneNumber = linkedPhoneNumber,
                    customStickers = customStickers,
                    isImporting = isImportingStickers,
                    onSavePhoneNumber = onLinkPhoneNumberForStickers,
                    onSyncVault = onSyncWhatsAppStickerVault,
                    onImportStickerFiles = {
                        whatsappStickerPickerLauncher.launch(
                            arrayOf("image/webp", "image/png", "image/gif", "image/*")
                        )
                    },
                    onSelectSticker = { customSticker ->
                        showWhatsAppImportDialog = false
                        showStickerGifPicker = false
                        if (onSendMediaMessage != null) {
                            onSendMediaMessage("", "sticker", customSticker.imageUrl, customSticker.label, null, null)
                        } else {
                            onSendMessage("", "sticker", customSticker.imageUrl)
                        }
                    },
                    onDeleteSticker = { customSticker ->
                        onDeleteCustomSticker(customSticker.id)
                    },
                    onDismiss = { showWhatsAppImportDialog = false }
                )
            }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        val isSystemOrAppDark = isSystemInDarkTheme() || MaterialTheme.colorScheme.background.value == 0xFF070F1EUL
        val activeTheme = resolvedChatTheme ?: ChatThemeCatalog.resolve(ChatThemeConfig(), isSystemOrAppDark)
        val hasCustomBackdrop = !activeTheme.customWallpaperUri.isNullOrBlank() ||
            activeTheme.wallpaperDrawableRes != null ||
            activeTheme.patternStyle != ChatWallpaperPattern.NONE ||
            activeTheme.id != ChatThemeCatalog.DEFAULT_PRESET_ID

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ChatThemeBackdrop(
                theme = activeTheme,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("chat_theme_backdrop")
            )

            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (hasCustomBackdrop) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    ) {
                        EmptyStateView(
                            icon = Icons.Default.People,
                            title = "Start the Conversation",
                            message = "Connected to $title in real time via Cloud Firestore. Send a message to begin.",
                            actionLabel = "Say Hello 👋",
                            onAction = {
                                onSendMessage("Hello! Connecting from SAT Limited.", "text", null)
                            }
                        )
                    }
                }
            } else if (isMessageSearchActive && trimmedSearchQuery.isNotBlank() && filteredMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_search_empty_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (hasCustomBackdrop) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    ) {
                        EmptyStateView(
                            icon = Icons.Default.Search,
                            title = stringResource(R.string.chat_search_no_results),
                            message = "No messages matching \"$trimmedSearchQuery\" were found in this chat.",
                            actionLabel = "Clear Search",
                            onAction = { messageSearchQuery = "" }
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 880.dp)
                            .padding(horizontal = 12.dp)
                    ) {
                        item {
                            Spacer(modifier = Modifier.height(10.dp))
                            RealtimeSecurityBadge(elevatedOverWallpaper = hasCustomBackdrop)
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        items(filteredMessages, key = { it.id }) { message ->
                            val isOutgoingMsg = message.senderId == currentUserId
                            val shouldAnimateEntrance = remember(message.id) {
                                !initialMessageIds.contains(message.id)
                            }
                            val entranceProgress = remember(message.id) {
                                Animatable(if (shouldAnimateEntrance) 0f else 1f)
                            }
                            LaunchedEffect(message.id, messageAnimationStyle) {
                                if (shouldAnimateEntrance && entranceProgress.value < 1f) {
                                    when (messageAnimationStyle) {
                                        ChatMessageAnimationStyle.SPRING_POP -> {
                                            entranceProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                        ChatMessageAnimationStyle.SLIDE_GLIDE -> {
                                            entranceProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(durationMillis = 250)
                                            )
                                        }
                                        ChatMessageAnimationStyle.FADE_MINIMAL -> {
                                            entranceProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(durationMillis = 190)
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .animateItem()
                                    .graphicsLayer {
                                        val p = entranceProgress.value
                                        val slideSign = if (isOutgoingMsg) 1f else -1f
                                        alpha = p.coerceIn(0f, 1f)
                                        when (messageAnimationStyle) {
                                            ChatMessageAnimationStyle.SPRING_POP -> {
                                                translationX = slideSign * (1f - p) * 44f
                                                translationY = (1f - p) * 18f
                                                val s = 0.90f + (0.10f * p)
                                                scaleX = s
                                                scaleY = s
                                            }
                                            ChatMessageAnimationStyle.SLIDE_GLIDE -> {
                                                translationX = slideSign * (1f - p) * 56f
                                                val s = 0.97f + (0.03f * p)
                                                scaleX = s
                                                scaleY = s
                                            }
                                            ChatMessageAnimationStyle.FADE_MINIMAL -> {
                                                translationY = (1f - p) * 10f
                                            }
                                        }
                                    }
                            ) {
                                MessageBubble(
                                    message = message,
                                    currentUserId = currentUserId,
                                    registeredUsers = registeredUsers,
                                    isOutgoing = isOutgoingMsg,
                                    isGroup = isGroup,
                                    onReply = { onSetReplyingTo(message) },
                                    onCopy = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Message", message.text))
                                        Toast.makeText(context, "Message copied to clipboard", Toast.LENGTH_SHORT).show()
                                    },
                                    onEdit = { onSetEditingMessage(message) },
                                    onDelete = { onDeleteMessage(message) },
                                    onReport = {
                                        onReportUser(message.senderId, message.senderName)
                                    },
                                    onReact = { emoji -> onReactToMessage(message.id, emoji) },
                                    onImageClick = { fullScreenImageUri = it },
                                    onVideoClick = { fullScreenVideoUri = it },
                                    audioPlaybackState = audioPlaybackState,
                                    onToggleAudioPlay = { msg ->
                                        msg.attachmentUrl?.let { url ->
                                            voicePlayer.togglePlayPause(
                                                messageId = msg.id,
                                                attachmentUrl = url,
                                                fallbackDurationSec = msg.durationSeconds,
                                                scope = coroutineScope
                                            )
                                        }
                                    },
                                    onSeekAudio = { msg, posMs ->
                                        voicePlayer.seekTo(msg.id, posMs)
                                    },
                                    highlightQuery = if (isMessageSearchActive) trimmedSearchQuery else "",
                                    isSearchHighlighted = (message.id == activeMatchedMessageId),
                                    outgoingBubbleColor = activeTheme.outgoingBubbleColor,
                                    outgoingTextColor = activeTheme.outgoingTextColor,
                                    incomingBubbleColor = activeTheme.incomingBubbleColor,
                                    incomingTextColor = activeTheme.incomingTextColor,
                                    onVotePoll = onVotePoll?.let { cb -> { idx -> cb(message.id, idx) } },
                                    onClosePoll = onClosePoll?.let { cb -> { cb(message.id) } },
                                    translationState = messageTranslations[message.id],
                                    preferredLanguageName = preferredLanguageName,
                                    onTranslate = onTranslateMessage?.let { cb -> { cb(message) } },
                                    onToggleShowOriginal = onToggleShowOriginalTranslation?.let { cb -> { cb(message.id) } },
                                    onShowMessageInfo = if (isOutgoingMsg) {
                                        { messageInfoTarget = message }
                                    } else null,
                                    onPin = if (!message.deleted && (onPinMessage != null || onUnpinMessage != null)) {
                                        {
                                            if (chat.pinnedMessageId == message.id) {
                                                onUnpinMessage?.invoke()
                                            } else {
                                                onPinMessage?.invoke(message)
                                            }
                                        }
                                    } else null,
                                    isPinnedMessage = chat.pinnedMessageId == message.id,
                                    readReceiptsEnabled = readReceiptsEnabled,
                                    voiceTranscriptState = voiceTranscripts[message.id],
                                    onTranscribeAudio = if (message.type == "audio" && !message.attachmentUrl.isNullOrBlank() && onTranscribeAudio != null) {
                                        { onTranscribeAudio(message) }
                                    } else null
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }

                        val chatPending = pendingMessages.filter { it.chatId == chat.id }
                        if (chatPending.isNotEmpty()) {
                            items(chatPending, key = { "pending_${it.localId}" }) { pendingItem ->
                                PendingOutgoingMessageRow(
                                    item = pendingItem,
                                    onRetry = { onRetryPendingMessage?.invoke(pendingItem.localId) },
                                    onRemove = { onRemovePendingMessage?.invoke(pendingItem.localId) }
                                )
                            }
                        }

                        if (isSomeoneTyping) {
                            item(key = "typing_bubble") {
                                TypingIndicatorBubble(
                                    typingUserNames = typingUsers,
                                    bubbleColor = activeTheme.incomingBubbleColor,
                                    textColor = activeTheme.incomingTextColor,
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(bottom = 6.dp)
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    AnimatedVisibility(
                        visible = showScrollToBottom,
                        enter = fadeIn() + scaleIn(initialScale = 0.8f),
                        exit = fadeOut() + scaleOut(targetScale = 0.8f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 14.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                coroutineScope.launch {
                                    val target = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                    listState.animateScrollToItem(target)
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = SatElectricBlue,
                            shape = CircleShape,
                            modifier = Modifier.testTag("scroll_to_bottom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Scroll to latest message"
                            )
                        }
                    }
                }
            }
        }
    }

    if (chatSummaryState !is ChatSummaryUiState.Idle && onDismissChatSummary != null) {
        ChatSummaryDialog(
            chatTitle = title,
            state = chatSummaryState,
            onRetry = { onSummarizeChat?.invoke(unreadIncomingCount > 0) },
            onDismiss = onDismissChatSummary
        )
    }

    if (showParticipantsDialog) {
        GroupParticipantsDialog(
            chat = chat,
            registeredUsers = registeredUsers,
            currentUserId = currentUserId,
            onToggleAdmin = onToggleGroupAdmin,
            onDismiss = { showParticipantsDialog = false }
        )
    }

    // Media Preview Dialog Before Sending
    if (showMediaPreviewDialog && pendingMediaUri != null) {
        Dialog(onDismissRequest = { showMediaPreviewDialog = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when (pendingMediaType) {
                            "image" -> "Send Photo"
                            "gif" -> "Send Animated GIF"
                            "sticker" -> "Send Custom Sticker"
                            "video" -> "Send Video Clip"
                            else -> "Send Document"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    when (pendingMediaType) {
                        "image", "gif", "sticker" -> {
                            AsyncImage(
                                model = pendingMediaUri,
                                contentDescription = "Preview",
                                contentScale = if (pendingMediaType == "sticker") ContentScale.Fit else ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        "video" -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF0A2540),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(16.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = "Selected Video Clip",
                                        tint = SatTeal,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = pendingMediaName ?: "Video Clip",
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    pendingMediaSize?.let {
                                        Text(
                                            text = formatFileSize(it),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SatTeal
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.InsertDriveFile,
                                        contentDescription = null,
                                        tint = SatElectricBlue,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = pendingMediaName ?: "Document",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        pendingMediaSize?.let {
                                            Text(
                                                text = formatFileSize(it),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = mediaCaption,
                        onValueChange = { mediaCaption = it },
                        placeholder = { Text("Add a caption...") },
                        modifier = Modifier.fillMaxWidth().testTag("media_caption_input"),
                        shape = RoundedCornerShape(12.dp),
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showMediaPreviewDialog = false }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val uri = pendingMediaUri
                                val payload = pendingEncodedPayload
                                if (uri != null || !payload.isNullOrBlank()) {
                                    showMediaPreviewDialog = false
                                    val encoded = payload?.takeIf { it.isNotBlank() } ?: when (pendingMediaType) {
                                        "image" -> processImageUriToBase64(context, uri!!)
                                        else -> uri?.toString().orEmpty()
                                    }
                                    if (onSendMediaMessage != null) {
                                        onSendMediaMessage(
                                            mediaCaption,
                                            pendingMediaType,
                                            encoded,
                                            pendingMediaName,
                                            pendingMediaSize,
                                            null
                                        )
                                    } else {
                                        onSendMessage(mediaCaption, pendingMediaType, encoded)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("confirm_send_media_button")
                        ) {
                            Text("Send")
                        }
                    }
                }
            }
        }
    }

    // Full Screen Image Viewer Modal
    if (fullScreenImageUri != null) {
        Dialog(onDismissRequest = { fullScreenImageUri = null }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .clickable { fullScreenImageUri = null },
                contentAlignment = Alignment.Center
            ) {
                val fullScreenRequest = rememberDecodedImageRequest(fullScreenImageUri, crossfade = false)
                AsyncImage(
                    model = fullScreenRequest ?: fullScreenImageUri,
                    contentDescription = "Full Screen Media",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { fullScreenImageUri = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }

    // Full Screen Video Player Modal
    if (fullScreenVideoUri != null) {
        val playableVideoUri = remember(fullScreenVideoUri) {
            MediaAttachmentHelper.resolvePlayableVideoUri(context, fullScreenVideoUri!!)
        }
        Dialog(onDismissRequest = { fullScreenVideoUri = null }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f)),
                contentAlignment = Alignment.Center
            ) {
                if (playableVideoUri != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(playableVideoUri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    )
                } else {
                    Text(
                        text = "Unable to decode video clip for playback.",
                        color = Color.White
                    )
                }
                IconButton(
                    onClick = { fullScreenVideoUri = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close video", tint = Color.White)
                }
            }
        }
    }

    // Clear Chat Confirmation Dialog
    if (showClearChatDialog) {
        AlertDialog(
            onDismissRequest = { showClearChatDialog = false },
            title = { Text("Clear Chat History?") },
            text = { Text("Are you sure you want to clear all messages in this conversation? Messages will be deleted for all participants.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearChatDialog = false
                        onClearChat?.invoke()
                    }
                ) {
                    Text("Clear", color = SatErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Chat Confirmation Dialog
    if (showDeleteChatDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteChatDialog = false },
            title = { Text(if (isGroup) "Delete Group Room?" else "Delete Chat?") },
            text = { Text("Are you sure you want to delete this ${if (isGroup) "group room" else "chat"}? All messages and records will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteChatDialog = false
                        onDeleteChat?.invoke()
                        onBack()
                    }
                ) {
                    Text("Delete", color = SatErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteChatDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun RegisteredColleaguesBar(
    registeredUsers: List<UserProfile>,
    selectedUserId: String?,
    onSelectUser: (UserProfile) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            Text(
                text = "REGISTERED ON SAT MESSENGER (${registeredUsers.size})",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(registeredUsers, key = { it.userId }) { user ->
                    val isSelected = user.userId == selectedUserId
                    val nameOrUser = user.displayName.takeIf { it.isNotBlank() }
                        ?: user.email.substringBefore("@").takeIf { it.isNotBlank() }
                        ?: "User"

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) SatElectricBlue.copy(alpha = 0.15f)
                                else Color.Transparent
                            )
                            .clickable { onSelectUser(user) }
                            .padding(4.dp)
                            .testTag("registered_user_${user.userId}")
                    ) {
                        Box {
                            UserAvatar(
                                name = nameOrUser,
                                avatarUrl = user.avatarUrl,
                                isOnline = user.isOnline,
                                size = 42.dp
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .border(2.dp, SatElectricBlue, CircleShape)
                                        .padding(2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = nameOrUser.split(" ").firstOrNull() ?: nameOrUser,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 60.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        }
    }
}



@Composable
private fun RealtimeSecurityBadge(elevatedOverWallpaper: Boolean = false) {
    Surface(
        color = if (elevatedOverWallpaper) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "⚡ Real-Time Cloud Firestore Sync",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Live updates with registered SAT Limited colleagues.",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatMessageTime(date: Date?): String {
    if (date == null) return ""
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

@Composable
fun TypingIndicatorBubble(
    typingUserNames: List<String>,
    bubbleColor: Color? = null,
    textColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.value == 0xFF070F1EUL
    val resolvedBubbleColor = bubbleColor ?: if (isDark) SatIncomingBubbleDark else SatIncomingBubbleLight
    val resolvedTextColor = textColor?.copy(alpha = 0.78f) ?: MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = resolvedBubbleColor),
            modifier = Modifier.testTag("typing_indicator_bubble")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = typingUserNames.firstOrNull()?.let { "$it is typing" } ?: "Typing",
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 12.sp,
                    color = resolvedTextColor
                )
                Spacer(modifier = Modifier.width(8.dp))
                TypingDotsAnimation()
            }
        }
    }
}

@Composable
fun TypingDotsAnimation() {
    val infiniteTransition = rememberInfiniteTransition(label = "typing_dots")
    val dots = (0..2).map { index ->
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -6f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 1000
                    0f at 0
                    -6f at (index * 150 + 200)
                    0f at (index * 150 + 400)
                    0f at 1000
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "dot_$index"
        )
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        dots.forEach { anim ->
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer { translationY = anim.value }
                    .background(SatElectricBlue, CircleShape)
            )
        }
    }
}

@Composable
fun GroupParticipantsDialog(
    chat: Chat,
    registeredUsers: List<UserProfile>,
    currentUserId: String,
    onToggleAdmin: ((targetUserId: String, makeAdmin: Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val participants = remember(chat.memberIds, registeredUsers) {
        chat.memberIds.map { memberId ->
            registeredUsers.firstOrNull { it.userId == memberId }
                ?: UserProfile(
                    userId = memberId,
                    displayName = if (memberId == currentUserId) "You" else chat.participantNames[memberId] ?: "User_${memberId.take(6)}"
                )
        }
    }
    val callerCanManageAdmins = chat.createdBy == currentUserId || chat.adminIds.contains(currentUserId)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = chat.name ?: "Group Chat Room",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${participants.size} Active Members • SAT Limited",
                            style = MaterialTheme.typography.labelSmall,
                            color = SatTeal
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_participants_dialog_button")
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 350.dp)
                ) {
                    items(participants, key = { it.userId }) { member ->
                        val isSelf = member.userId == currentUserId
                        val isCreator = chat.createdBy.isNotBlank() && chat.createdBy == member.userId
                        val isAdmin = isCreator || chat.adminIds.contains(member.userId)
                        val canToggle = callerCanManageAdmins &&
                            onToggleAdmin != null &&
                            !isCreator &&
                            !(isSelf && chat.adminIds.size <= 1)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            UserAvatar(
                                name = member.displayName,
                                avatarUrl = member.avatarUrl,
                                isOnline = member.isOnline,
                                size = 42.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = member.displayName + if (isSelf) " (You)" else "",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (isCreator) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = SatTeal.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "CREATOR",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SatTeal,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    } else if (isAdmin) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = SatElectricBlue.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "ADMIN",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SatElectricBlue,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (member.isOnline) "Active Now" else member.statusMessage ?: member.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (member.isOnline) SatOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canToggle) {
                                TextButton(
                                    onClick = { onToggleAdmin?.invoke(member.userId, !isAdmin) },
                                    modifier = Modifier.testTag("dialog_toggle_group_admin_${member.userId}")
                                ) {
                                    Text(
                                        text = if (isAdmin) "Dismiss" else "Make Admin",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAdmin) SatErrorRed else SatElectricBlue
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("done_participants_button")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

private fun messageMatchesSearchQuery(message: Message, query: String): Boolean {
    if (query.isBlank()) return true
    if (message.deleted) return false
    return message.text.contains(query, ignoreCase = true) ||
        message.senderName.contains(query, ignoreCase = true) ||
        (message.fileName?.contains(query, ignoreCase = true) == true) ||
        (message.replyToText?.contains(query, ignoreCase = true) == true) ||
        (message.replyToSender?.contains(query, ignoreCase = true) == true) ||
        (message.pollQuestion?.contains(query, ignoreCase = true) == true) ||
        message.pollOptions.any { it.contains(query, ignoreCase = true) }
}

@Composable
private fun InChatMessageSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    activeIndex: Int,
    onPreviousMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    val trimmed = query.trim()
    val countLabel = when {
        trimmed.isBlank() -> ""
        matchCount == 0 -> "0/0"
        else -> "${activeIndex + 1}/$matchCount"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(stringResource(R.string.chat_search_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = SatTeal)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = onClear,
                                modifier = Modifier.testTag("chat_search_clear_button")
                            ) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_search_input")
                )

                if (countLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (matchCount > 0) SatElectricBlue.copy(alpha = 0.16f) else SatErrorRed.copy(alpha = 0.15f),
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("chat_search_match_count")
                    ) {
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (matchCount > 0) SatElectricBlue else SatErrorRed,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onPreviousMatch,
                    enabled = matchCount > 0,
                    modifier = Modifier.testTag("chat_search_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Previous match"
                    )
                }

                IconButton(
                    onClick = onNextMatch,
                    enabled = matchCount > 0,
                    modifier = Modifier.testTag("chat_search_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Next match"
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("chat_search_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close search"
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        }
    }
}
