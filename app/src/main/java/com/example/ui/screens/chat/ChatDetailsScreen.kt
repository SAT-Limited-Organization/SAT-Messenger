package com.example.ui.screens.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.RadioButton
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.audio.formatAudioDuration
import com.example.data.model.AvailabilityStatus
import com.example.data.model.Chat
import com.example.data.model.Message
import com.example.data.model.StatusItem
import com.example.data.model.UserProfile
import com.example.ui.components.AvailabilityStatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.screens.status.ScopedStatusStrip
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatErrorRed
import com.example.ui.theme.SatNavyDark
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import com.example.util.MediaAttachmentHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatDetailsScreen(
    chat: Chat,
    currentUserId: String,
    messages: List<Message>,
    directoryUsers: List<UserProfile>,
    onBack: () -> Unit,
    onDirectMessageUser: (UserProfile) -> Unit,
    onBlockUser: (String, String) -> Unit,
    onReportUser: (String, String) -> Unit,
    onClearChat: (() -> Unit)? = null,
    onDeleteChat: (() -> Unit)? = null,
    onAddParticipants: (() -> Unit)? = null,
    onAddGroupMembers: ((List<String>) -> Unit)? = null,
    onShareGroupInvite: (() -> Unit)? = null,
    onToggleGroupAdmin: ((targetUserId: String, makeAdmin: Boolean) -> Unit)? = null,
    onUpdateGroupIcon: ((String?) -> Unit)? = null,
    onUpdateGroupSettings: ((name: String, description: String?) -> Unit)? = null,
    onStartVoiceCall: (() -> Unit)? = null,
    onStartVideoCall: (() -> Unit)? = null,
    onSearchMessages: (() -> Unit)? = null,
    onOpenChatTheme: (() -> Unit)? = null,
    statuses: List<StatusItem> = emptyList(),
    onPostGroupStatus: ((text: String?, mediaUrl: String?, backgroundColor: String?) -> Unit)? = null,
    onDeleteStatus: (String) -> Unit = {},
    onMarkStatusViewed: (String) -> Unit = {},
    initialOpenGroupSettings: Boolean = false,
    onToggleMute: ((Boolean) -> Unit)? = null,
    onSetDisappearingTimer: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isGroup = chat.type == "group"
    val callerCanManageAdmins = isGroup &&
        (chat.createdBy == currentUserId || chat.adminIds.contains(currentUserId))
    val isLegacyAdminFallback = isGroup &&
        chat.adminIds.isEmpty() && chat.createdBy.isBlank() && chat.memberIds.contains(currentUserId)
    val canEditGroupIcon = isGroup && onUpdateGroupIcon != null &&
        (callerCanManageAdmins || isLegacyAdminFallback)
    val canEditGroupSettings = isGroup && onUpdateGroupSettings != null &&
        (callerCanManageAdmins || isLegacyAdminFallback)

    var isProcessingGroupIcon by remember { mutableStateOf(false) }
    val groupIconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && onUpdateGroupIcon != null) {
            isProcessingGroupIcon = true
            coroutineScope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    MediaAttachmentHelper.encodeIconOrAvatarDataUrl(context, uri)
                }
                isProcessingGroupIcon = false
                if (encoded != null) {
                    onUpdateGroupIcon(encoded)
                } else {
                    Toast.makeText(
                        context,
                        "Selected group icon could not be compressed under cloud size limit.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val isSelfChat = !isGroup && chat.memberIds.isNotEmpty() && chat.memberIds.all { it == currentUserId }
    val otherMemberId = if (isSelfChat) currentUserId else chat.memberIds.firstOrNull { it != currentUserId }
    val otherUser = directoryUsers.firstOrNull { it.userId == otherMemberId }

    val otherNameOrUsername = when {
        isSelfChat -> {
            val selfBase = otherUser?.displayName?.takeIf { it.isNotBlank() }
                ?: chat.participantNames[currentUserId]?.takeIf { it.isNotBlank() }
                ?: "You"
            if (selfBase.endsWith("(You)")) selfBase else "$selfBase (You)"
        }
        otherUser != null && otherUser.displayName.isNotBlank() -> otherUser.displayName
        otherUser != null && otherUser.email.isNotBlank() -> otherUser.email.substringBefore("@")
        !otherMemberId.isNullOrBlank() && !chat.participantNames[otherMemberId].isNullOrBlank() -> chat.participantNames[otherMemberId]!!
        chat.lastSenderId == otherMemberId && !chat.lastSenderName.isNullOrBlank() -> chat.lastSenderName
        !otherMemberId.isNullOrBlank() -> "User_${otherMemberId.take(6)}"
        else -> "User"
    }

    val otherUsernameHandle = if (!isGroup) {
        otherUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: otherMemberId?.let { "@user_${it.take(6)}" }
    } else null

    val title = if (isGroup) chat.name?.takeIf { it.isNotBlank() } ?: "Group Room" else otherNameOrUsername
    val isOnline = otherUser?.isOnline ?: false
    val otherAvailability = otherUser?.resolvedAvailability() ?: AvailabilityStatus.OFFLINE

    var isMuted by remember(chat.id, chat.isMuted) { mutableStateOf(chat.isMuted) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var participantSearch by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddMembersDialog by remember { mutableStateOf(false) }
    var showEditGroupSettingsDialog by remember(chat.id, initialOpenGroupSettings) {
        mutableStateOf(initialOpenGroupSettings && canEditGroupSettings)
    }
    var editedGroupName by remember(chat.id, chat.name) { mutableStateOf(chat.name.orEmpty()) }
    var editedGroupDesc by remember(chat.id, chat.description) { mutableStateOf(chat.description.orEmpty()) }
    var addMembersQuery by remember { mutableStateOf("") }
    val selectedNewMemberIds = remember { mutableStateListOf<String>() }

    val sharedMedia = remember(messages) {
        messages.filter { !it.attachmentUrl.isNullOrBlank() || it.type == "image" }
    }

    val groupMembers = remember(chat.memberIds, directoryUsers, participantSearch) {
        val members = chat.memberIds.map { id ->
            directoryUsers.firstOrNull { it.userId == id } ?: UserProfile(
                userId = id,
                displayName = if (id == currentUserId) "You" else chat.participantNames[id] ?: "User_${id.take(6)}",
                email = if (id == currentUserId) "me@satlimited.com" else ""
            )
        }
        if (participantSearch.isBlank()) members
        else members.filter {
            it.displayName.contains(participantSearch, ignoreCase = true) ||
                    it.email.contains(participantSearch, ignoreCase = true) ||
                    (it.phoneNumber?.contains(participantSearch, ignoreCase = true) == true)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_details_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = if (isGroup) "Group Info" else "Contact Info",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = {
                        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                android.content.Intent.EXTRA_TEXT,
                                "Contact: $title\nEmail: ${otherUser?.email ?: "N/A"}\nPhone: ${otherUser?.phoneNumber ?: "N/A"}"
                            )
                        }
                        context.startActivity(android.content.Intent.createChooser(shareIntent, "Share Contact"))
                    }) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = "Share")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("chat_details_lazy_column")
        ) {
            // Hero Header Card
            item {
                Card(
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = SatNavyDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 16.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomEnd,
                            modifier = if (canEditGroupIcon) {
                                Modifier
                                    .clip(CircleShape)
                                    .clickable(enabled = !isProcessingGroupIcon) {
                                        groupIconPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                            } else {
                                Modifier
                            }
                        ) {
                            UserAvatar(
                                name = title,
                                avatarUrl = if (isGroup) chat.iconUrl else otherUser?.avatarUrl,
                                isOnline = if (isGroup) false else isOnline,
                                availabilityStatus = if (isGroup) null else otherAvailability,
                                isGroup = isGroup,
                                size = 96.dp
                            )
                            if (canEditGroupIcon) {
                                Surface(
                                    shape = CircleShape,
                                    color = SatTeal,
                                    shadowElevation = 3.dp,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .border(2.dp, SatNavyDark, CircleShape)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Default.PhotoCamera,
                                            contentDescription = "Change group icon",
                                            tint = Color.Black,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        if (otherUsernameHandle != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = otherUsernameHandle,
                                style = MaterialTheme.typography.titleMedium,
                                color = SatTeal,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        if (!isGroup) {
                            AvailabilityStatusPill(
                                status = otherAvailability,
                                lastSeen = otherUser?.lastSeen,
                                showOfflineLastSeen = true
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (!isGroup && otherUser?.phoneNumber != null) {
                            Text(
                                text = otherUser.phoneNumber,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SatElectricBlue,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                        }

                        if (isGroup) {
                            Text(
                                text = "Group Room • ${chat.memberIds.size} participants",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            if (canEditGroupIcon || canEditGroupSettings) {
                                Spacer(modifier = Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (canEditGroupSettings) {
                                        OutlinedButton(
                                            onClick = {
                                                editedGroupName = chat.name.orEmpty()
                                                editedGroupDesc = chat.description.orEmpty()
                                                showEditGroupSettingsDialog = true
                                            },
                                            shape = RoundedCornerShape(20.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SatElectricBlue),
                                            modifier = Modifier.testTag("group_edit_settings_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Edit Settings")
                                        }
                                    }
                                    if (canEditGroupIcon) {
                                        OutlinedButton(
                                            onClick = {
                                                groupIconPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            enabled = !isProcessingGroupIcon,
                                            shape = RoundedCornerShape(20.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SatTeal),
                                            modifier = Modifier.testTag("group_change_icon_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PhotoCamera,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (isProcessingGroupIcon) "Updating..." else "Change Group Icon")
                                        }
                                        if (!chat.iconUrl.isNullOrBlank()) {
                                            TextButton(
                                                onClick = { onUpdateGroupIcon?.invoke(null) },
                                                enabled = !isProcessingGroupIcon,
                                                modifier = Modifier.testTag("group_remove_icon_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = SatErrorRed,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Remove Icon", color = SatErrorRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // WhatsApp Action Buttons (Audio, Video, Search)
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            QuickActionPill(
                                icon = Icons.Default.Message,
                                label = "Chat",
                                onClick = onBack
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            QuickActionPill(
                                icon = Icons.Default.Call,
                                label = "Audio",
                                onClick = {
                                    if (onStartVoiceCall != null) {
                                        onStartVoiceCall()
                                    } else {
                                        Toast.makeText(context, "Voice calling is unavailable right now.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            QuickActionPill(
                                icon = Icons.Default.Videocam,
                                label = "Video",
                                onClick = {
                                    if (onStartVideoCall != null) {
                                        onStartVideoCall()
                                    } else {
                                        Toast.makeText(context, "Video calling is unavailable right now.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            QuickActionPill(
                                icon = Icons.Default.Search,
                                label = "Search",
                                onClick = {
                                    if (onSearchMessages != null) {
                                        onSearchMessages()
                                    } else {
                                        onBack()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (isGroup) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    ScopedStatusStrip(
                        scopeType = StatusItem.STATUS_SCOPE_GROUP,
                        targetId = chat.id,
                        targetName = title,
                        currentUserId = currentUserId,
                        allStatuses = statuses,
                        canPost = chat.memberIds.contains(currentUserId) && onPostGroupStatus != null,
                        isTargetAdmin = callerCanManageAdmins,
                        onPostStatus = { text, mediaUrl, bgColor ->
                            onPostGroupStatus?.invoke(text, mediaUrl, bgColor)
                        },
                        onDeleteStatus = onDeleteStatus,
                        onMarkStatusViewed = onMarkStatusViewed,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // About / Status Message Section
            if (!isGroup) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "About and Phone Number",
                                style = MaterialTheme.typography.labelMedium,
                                color = SatTeal,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = otherUser?.statusMessage ?: "Available for SAT Limited operations",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Enterprise Status",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 12.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )

                            // Phone Number row
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        otherUser?.phoneNumber?.let { num ->
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Phone Number", num))
                                            Toast.makeText(context, "Phone number copied to clipboard", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(SatElectricBlue.copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.Phone, contentDescription = null, tint = SatElectricBlue, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = otherUser?.phoneNumber ?: "Not specified",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Phone (Tap to copy)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (otherUser?.phoneNumber != null) {
                                    Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copy", tint = SatTeal, modifier = Modifier.size(18.dp))
                                }
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 12.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )

                            // Email row
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(SatTeal.copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.Email, contentDescription = null, tint = SatTeal, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = otherUser?.email?.takeIf { it.isNotBlank() }
                                            ?: otherMemberId?.let { "${it.take(6)}@satlimited.com" }
                                            ?: "user@satlimited.com",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "SAT Corporate Email",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Group Description & Invite Link Section
            if (isGroup) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            if (!chat.description.isNullOrBlank()) {
                                Text(
                                    text = "Group Topic & Charter",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SatTeal,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = chat.description,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (onShareGroupInvite != null) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                    )
                                }
                            }

                            if (onShareGroupInvite != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onShareGroupInvite() }
                                        .testTag("details_group_invite_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .background(SatElectricBlue.copy(alpha = 0.16f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Link,
                                            contentDescription = "Group Invite Link",
                                            tint = SatElectricBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Invite via Link",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (!chat.inviteCode.isNullOrBlank()) {
                                                "Code: ${chat.inviteCode} • Tap to copy or share"
                                            } else {
                                                "Generate a shareable invite link for this group"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SatTeal
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share Group Invite",
                                        tint = SatElectricBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Shared Media Section
            if (sharedMedia.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Media, Links and Docs",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${sharedMedia.size} items",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SatTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                items(sharedMedia) { msg ->
                                    Box(
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SatNavyDark)
                                    ) {
                                        when {
                                            msg.type == "audio" -> {
                                                Column(
                                                    modifier = Modifier.align(Alignment.Center),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Mic,
                                                        contentDescription = "Voice clip",
                                                        tint = SatTeal,
                                                        modifier = Modifier.size(26.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = formatAudioDuration(msg.durationSeconds ?: 0),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                            msg.type == "video" -> {
                                                Column(
                                                    modifier = Modifier.align(Alignment.Center),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Videocam,
                                                        contentDescription = "Video clip",
                                                        tint = SatElectricBlue,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = "Video",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                            msg.type == "file" -> {
                                                Icon(
                                                    imageVector = Icons.Default.InsertDriveFile,
                                                    contentDescription = "Document",
                                                    tint = Color.White,
                                                    modifier = Modifier.align(Alignment.Center)
                                                )
                                            }
                                            !msg.attachmentUrl.isNullOrBlank() -> {
                                                AsyncImage(
                                                    model = msg.attachmentUrl,
                                                    contentDescription = "Shared Attachment",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            else -> {
                                                Icon(
                                                    imageVector = Icons.Default.Info,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.align(Alignment.Center)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Group Members List
            if (isGroup) {
                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("chat_details_group_members_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${chat.memberIds.size} Participants",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (onAddGroupMembers != null || onAddParticipants != null) {
                                    IconButton(
                                        onClick = {
                                            if (onAddGroupMembers != null) {
                                                selectedNewMemberIds.clear()
                                                addMembersQuery = ""
                                                showAddMembersDialog = true
                                            } else {
                                                onAddParticipants?.invoke()
                                            }
                                        },
                                        modifier = Modifier.testTag("details_add_participants_button")
                                    ) {
                                        Icon(imageVector = Icons.Default.PersonAdd, contentDescription = "Add participants", tint = SatElectricBlue)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            OutlinedTextField(
                                value = participantSearch,
                                onValueChange = { participantSearch = it },
                                placeholder = { Text("Search members by name, email, or phone...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            groupMembers.forEach { member ->
                                val isCreator = chat.createdBy.isNotBlank() && chat.createdBy == member.userId
                                val isAdmin = isCreator || chat.adminIds.contains(member.userId)
                                val canToggleMemberAdmin = callerCanManageAdmins &&
                                    onToggleGroupAdmin != null &&
                                    !isCreator &&
                                    !(member.userId == currentUserId && chat.adminIds.size <= 1)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (member.userId != currentUserId) {
                                                onDirectMessageUser(member)
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        name = member.displayName,
                                        avatarUrl = member.avatarUrl,
                                        isOnline = member.isOnline,
                                        size = 40.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (member.userId == currentUserId) "You" else member.displayName,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = member.phoneNumber ?: member.statusMessage ?: member.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (isCreator) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = SatElectricBlue.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = "Creator",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SatElectricBlue,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (isAdmin) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = SatTeal.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = "Group Admin",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SatTeal,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (canToggleMemberAdmin) {
                                            TextButton(
                                                onClick = { onToggleGroupAdmin?.invoke(member.userId, !isAdmin) },
                                                modifier = Modifier.testTag("toggle_group_admin_${member.userId}")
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
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                            }
                        }
                    }
                }
            }

            // Settings & Security Card
            item {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Default.NotificationsOff else Icons.Default.Notifications,
                                contentDescription = null,
                                tint = if (isMuted) MaterialTheme.colorScheme.onSurfaceVariant else SatElectricBlue
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = stringResource(R.string.mute_notifications_title), fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (isMuted) stringResource(R.string.chat_muted_status) else "Silence alerts for incoming messages",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isMuted,
                                onCheckedChange = { checked ->
                                    isMuted = checked
                                    onToggleMute?.invoke(checked)
                                },
                                modifier = Modifier.testTag("details_mute_switch")
                            )
                        }

                        if (onSetDisappearingTimer != null) {
                            val currentTimerLabel = when (chat.disappearingTimerSeconds) {
                                86400L -> stringResource(R.string.disappearing_24h)
                                604800L -> stringResource(R.string.disappearing_7d)
                                7776000L -> stringResource(R.string.disappearing_90d)
                                else -> stringResource(R.string.disappearing_off)
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showDisappearingDialog = true }
                                    .padding(vertical = 8.dp)
                                    .testTag("details_disappearing_timer_row")
                            ) {
                                Icon(imageVector = Icons.Default.Timer, contentDescription = null, tint = SatTeal)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = stringResource(R.string.disappearing_title), fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = currentTimerLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (chat.disappearingTimerSeconds > 0L) SatTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (onOpenChatTheme != null) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenChatTheme() }
                                    .padding(vertical = 6.dp)
                                    .testTag("details_chat_theme_button")
                            ) {
                                Icon(imageVector = Icons.Default.Palette, contentDescription = null, tint = SatElectricBlue)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = "Chat Theme & Wallpaper", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Customize bubbles, wallpapers, AI themes & message animations",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = SatTeal)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(text = "Zero-Trust Encryption", fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Messages and calls are secured with SAT Limited enterprise authentication rules.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Danger & Safety Actions
            item {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        if (!isGroup && otherUser != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onBlockUser(otherUser.userId, otherUser.displayName) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.Block, contentDescription = null, tint = SatErrorRed)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = "Block ${otherUser.displayName}", color = SatErrorRed, fontWeight = FontWeight.SemiBold)
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onReportUser(otherUser.userId, otherUser.displayName) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.Report, contentDescription = null, tint = SatErrorRed)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = "Report ${otherUser.displayName} to SAT Compliance", color = SatErrorRed, fontWeight = FontWeight.SemiBold)
                            }
                        } else if (isGroup) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onBack() }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.ExitToApp, contentDescription = null, tint = SatErrorRed)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = "Exit Group Room", color = SatErrorRed, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (onClearChat != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showClearConfirm = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("details_clear_chat_button"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.DeleteSweep, contentDescription = null, tint = SatErrorRed)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = "Clear Chat History", color = SatErrorRed, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (onDeleteChat != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDeleteConfirm = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("details_delete_chat_button"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null, tint = SatErrorRed)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (isGroup) "Delete Group Room" else "Delete Chat",
                                    color = SatErrorRed,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(28.dp))
            }
        }

        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text("Clear Chat History?") },
                text = { Text("Are you sure you want to clear all messages in this conversation? Messages will be removed for participants.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showClearConfirm = false
                            onClearChat?.invoke()
                            onBack()
                        }
                    ) {
                        Text("Clear", color = SatErrorRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text(if (isGroup) "Delete Group Room?" else "Delete Chat?") },
                text = { Text("Are you sure you want to delete this ${if (isGroup) "group room" else "chat"}? All messages and chat records will be permanently removed.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirm = false
                            onDeleteChat?.invoke()
                            onBack()
                        }
                    ) {
                        Text("Delete", color = SatErrorRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showDisappearingDialog && onSetDisappearingTimer != null) {
            val presets = listOf(
                0L to stringResource(R.string.disappearing_off),
                86400L to stringResource(R.string.disappearing_24h),
                604800L to stringResource(R.string.disappearing_7d),
                7776000L to stringResource(R.string.disappearing_90d)
            )
            AlertDialog(
                onDismissRequest = { showDisappearingDialog = false },
                title = { Text(stringResource(R.string.disappearing_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.disappearing_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        presets.forEach { (seconds, label) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        showDisappearingDialog = false
                                        onSetDisappearingTimer(seconds)
                                    }
                                    .padding(vertical = 4.dp)
                                    .testTag("disappearing_option_$seconds")
                            ) {
                                RadioButton(
                                    selected = chat.disappearingTimerSeconds == seconds,
                                    onClick = {
                                        showDisappearingDialog = false
                                        onSetDisappearingTimer(seconds)
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = label, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showDisappearingDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        if (showAddMembersDialog && onAddGroupMembers != null) {
            val candidateUsers = remember(directoryUsers, chat.memberIds, currentUserId, addMembersQuery) {
                directoryUsers
                    .filter { it.userId != currentUserId && !chat.memberIds.contains(it.userId) }
                    .filter { u ->
                        val q = addMembersQuery.trim()
                        q.isBlank() ||
                            u.displayName.contains(q, ignoreCase = true) ||
                            u.email.contains(q, ignoreCase = true) ||
                            (u.phoneNumber?.contains(q, ignoreCase = true) == true)
                    }
            }
            BackHandler { showAddMembersDialog = false }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showAddMembersDialog = false }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false, onClick = {})
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Add Participants",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showAddMembersDialog = false }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = addMembersQuery,
                            onValueChange = { addMembersQuery = it },
                            placeholder = { Text("Search colleagues...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (candidateUsers.isEmpty()) {
                            Text(
                                text = "All available directory colleagues are already in this group.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                            ) {
                                items(candidateUsers, key = { it.userId }) { user ->
                                    val checked = selectedNewMemberIds.contains(user.userId)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (checked) selectedNewMemberIds.remove(user.userId)
                                                else selectedNewMemberIds.add(user.userId)
                                            }
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isChecked ->
                                                if (isChecked) {
                                                    if (!selectedNewMemberIds.contains(user.userId)) {
                                                        selectedNewMemberIds.add(user.userId)
                                                    }
                                                } else {
                                                    selectedNewMemberIds.remove(user.userId)
                                                }
                                            }
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        UserAvatar(
                                            name = user.username,
                                            avatarUrl = user.avatarUrl,
                                            isOnline = user.isOnline,
                                            size = 36.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = user.username,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = user.email,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = { showAddMembersDialog = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    val ids = selectedNewMemberIds.toList()
                                    showAddMembersDialog = false
                                    if (ids.isNotEmpty()) {
                                        onAddGroupMembers(ids)
                                    }
                                },
                                enabled = selectedNewMemberIds.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Add (${selectedNewMemberIds.size})")
                            }
                        }
                    }
                }
            }
        }
    }

        if (showEditGroupSettingsDialog && canEditGroupSettings) {
            BackHandler { showEditGroupSettingsDialog = false }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showEditGroupSettingsDialog = false }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false, onClick = {})
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Edit Group Settings",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showEditGroupSettingsDialog = false }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = editedGroupName,
                            onValueChange = { editedGroupName = it },
                            label = { Text("Group Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_settings_name_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = editedGroupDesc,
                            onValueChange = { editedGroupDesc = it },
                            label = { Text("Group Topic & Charter") },
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_settings_description_input")
                        )
                        if (canEditGroupIcon) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        groupIconPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isProcessingGroupIcon,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isProcessingGroupIcon) "Updating..." else "Change Icon")
                                }
                                if (onShareGroupInvite != null) {
                                    OutlinedButton(
                                        onClick = {
                                            showEditGroupSettingsDialog = false
                                            onShareGroupInvite()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(imageVector = Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Invite Link")
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = { showEditGroupSettingsDialog = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    val cleanName = editedGroupName.trim()
                                    if (cleanName.isNotBlank()) {
                                        onUpdateGroupSettings?.invoke(
                                            cleanName,
                                            editedGroupDesc.trim().ifBlank { null }
                                        )
                                        showEditGroupSettingsDialog = false
                                    }
                                },
                                enabled = editedGroupName.trim().isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("group_settings_save_button")
                            ) {
                                Text("Save Settings")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f),
        modifier = Modifier.size(width = 72.dp, height = 56.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = SatTeal, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}
