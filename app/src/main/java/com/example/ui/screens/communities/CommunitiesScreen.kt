package com.example.ui.screens.communities

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CallSession
import com.example.data.model.Chat
import com.example.data.model.Community
import com.example.data.model.StatusItem
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberDecodedImageRequest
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunitiesScreen(
    currentUserId: String,
    communities: List<Community>,
    allChats: List<Chat>,
    directoryUsers: List<UserProfile> = emptyList(),
    onOpenChat: (Chat) -> Unit,
    onCreateCommunity: (name: String, description: String?, subgroups: List<String>) -> Unit,
    onCreateCommunityWithIcon: ((name: String, description: String?, iconUrl: String?, subgroups: List<String>) -> Unit)? = null,
    onJoinCommunity: (String) -> Unit,
    onShareCommunityInvite: (Community) -> Unit = {},
    onOpenJoinInvite: () -> Unit = {},
    onToggleCommunityAdmin: (communityId: String, targetUserId: String, makeAdmin: Boolean) -> Unit = { _, _, _ -> },
    onUpdateCommunityIcon: (communityId: String, iconUrl: String?) -> Unit = { _, _ -> },
    calls: List<CallSession> = emptyList(),
    onStartCommunityVoiceCall: ((Community) -> Unit)? = null,
    onStartCommunityVideoCall: ((Community) -> Unit)? = null,
    onJoinActiveCall: ((CallSession) -> Unit)? = null,
    onAddCommunitySubgroup: ((Community, String) -> Unit)? = null,
    onUpdateCommunitySettings: ((communityId: String, name: String, description: String?) -> Unit)? = null,
    statuses: List<StatusItem> = emptyList(),
    onPostCommunityStatus: ((community: Community, text: String?, mediaUrl: String?, backgroundColor: String?) -> Unit)? = null,
    onDeleteStatus: (String) -> Unit = {},
    onMarkStatusViewed: (String) -> Unit = {},
    openCreateDialogSignal: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    LaunchedEffect(openCreateDialogSignal) {
        if (openCreateDialogSignal > 0) {
            showCreateDialog = true
        }
    }
    var activeAdminsCommunityId by remember { mutableStateOf<String?>(null) }
    var activeIconCommunityId by remember { mutableStateOf<String?>(null) }
    var activeSettingsCommunityId by remember { mutableStateOf<String?>(null) }
    var settingsCommunityName by remember { mutableStateOf("") }
    var settingsCommunityDesc by remember { mutableStateOf("") }
    var activeAddSubgroupCommunity by remember { mutableStateOf<Community?>(null) }
    var newSubgroupTitle by remember { mutableStateOf("") }
    var pendingCommunityCallRequest by remember { mutableStateOf<Pair<Community, Boolean>?>(null) }
    var pendingJoinCallRequest by remember { mutableStateOf<CallSession?>(null) }

    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val pendingCommunity = pendingCommunityCallRequest
        val pendingJoin = pendingJoinCallRequest
        pendingCommunityCallRequest = null
        pendingJoinCallRequest = null

        val isVideo = pendingCommunity?.second ?: pendingJoin?.isVideoCall() ?: false
        val micOk = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        val camOk = !isVideo || (results[Manifest.permission.CAMERA]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED))

        if (micOk && camOk) {
            if (pendingCommunity != null) {
                val (community, video) = pendingCommunity
                if (video) onStartCommunityVideoCall?.invoke(community)
                else onStartCommunityVoiceCall?.invoke(community)
            } else if (pendingJoin != null) {
                onJoinActiveCall?.invoke(pendingJoin)
            }
        } else {
            Toast.makeText(
                context,
                if (isVideo) "Microphone and camera permissions are required for video calls."
                else "Microphone permission is required for voice calls.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val launchCommunityCall: (Community, Boolean) -> Unit = { community, isVideo ->
        val missing = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (missing.isEmpty()) {
            if (isVideo) onStartCommunityVideoCall?.invoke(community)
            else onStartCommunityVoiceCall?.invoke(community)
        } else {
            pendingCommunityCallRequest = community to isVideo
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val launchJoinActiveCall: (CallSession) -> Unit = { session ->
        val isVideo = session.isVideoCall()
        val missing = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (missing.isEmpty()) {
            onJoinActiveCall?.invoke(session)
        } else {
            pendingJoinCallRequest = session
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = SatElectricBlue,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.testTag("create_community_fab")
            ) {
                Icon(imageVector = Icons.Default.Groups, contentDescription = "New Community", modifier = Modifier.size(28.dp))
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SatNavyDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(SatElectricBlue.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = Icons.Default.Groups, contentDescription = null, tint = SatTeal, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SAT Communities",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Organize related group chat rooms together",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SatTeal
                                )
                            }
                            Surface(
                                onClick = onOpenJoinInvite,
                                shape = RoundedCornerShape(20.dp),
                                color = SatTeal.copy(alpha = 0.2f),
                                modifier = Modifier.testTag("communities_join_invite_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Link, contentDescription = "Join via Invite", tint = SatTeal, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Join Invite", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "My Communities (${communities.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (communities.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Groups, contentDescription = null, tint = SatTeal, modifier = Modifier.size(38.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Stay connected with a Community",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Communities bring related group chats under one roof, like engineering divisions, flight operations, or satellite payloads.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onOpenJoinInvite,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Join Invite")
                                }
                                Button(
                                    onClick = { showCreateDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("start_community_button")
                                ) {
                                    Text("Start a Community")
                                }
                            }
                        }
                    }
                }
            } else {
                items(communities, key = { it.id }) { community ->
                    val isMember = community.memberIds.contains(currentUserId)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .testTag("community_card_${community.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Community Header
                            val isCommunityAdmin = community.creatorId == currentUserId || community.adminIds.contains(currentUserId)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SatElectricBlue)
                                        .then(
                                            if (isCommunityAdmin) {
                                                Modifier.clickable { activeIconCommunityId = community.id }
                                            } else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val iconRequest = rememberDecodedImageRequest(community.iconUrl)
                                    if (iconRequest != null) {
                                        AsyncImage(
                                            model = iconRequest,
                                            contentDescription = community.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(imageVector = Icons.Default.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = community.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${community.memberIds.size} members • ${community.description ?: "Departmental Community"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onShareCommunityInvite(community) },
                                    modifier = Modifier.testTag("share_community_invite_${community.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share Community Invite Link",
                                        tint = SatElectricBlue
                                    )
                                }
                                if (!isMember) {
                                    Button(
                                        onClick = { onJoinCommunity(community.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SatTeal, contentColor = Color.Black),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text("Join", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isCommunityAdmin && onUpdateCommunitySettings != null) {
                                    OutlinedButton(
                                        onClick = {
                                            settingsCommunityName = community.name
                                            settingsCommunityDesc = community.description.orEmpty()
                                            activeSettingsCommunityId = community.id
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("community_settings_${community.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Community Settings",
                                            tint = SatElectricBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Settings", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                if (isCommunityAdmin) {
                                    OutlinedButton(
                                        onClick = { activeIconCommunityId = community.id },
                                        shape = RoundedCornerShape(18.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("community_edit_icon_${community.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PhotoCamera,
                                            contentDescription = "Edit Community Icon",
                                            tint = SatTeal,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Icon", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { activeAdminsCommunityId = community.id },
                                    shape = RoundedCornerShape(18.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("community_manage_admins_${community.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = "Manage Community Admins",
                                        tint = SatTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Admins", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            val ongoingCommunityCall = calls.firstOrNull { call ->
                                !call.isTerminal() &&
                                    call.isCommunityCall() &&
                                    call.communityId == community.id
                            }

                            if (isMember && (onStartCommunityVoiceCall != null || onStartCommunityVideoCall != null)) {
                                Spacer(modifier = Modifier.height(10.dp))
                                if (ongoingCommunityCall != null && onJoinActiveCall != null) {
                                    Surface(
                                        onClick = { launchJoinActiveCall(ongoingCommunityCall) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = SatOnlineGreen.copy(alpha = 0.16f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("community_join_call_banner_${community.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (ongoingCommunityCall.isVideoCall()) Icons.Default.Videocam else Icons.Default.Call,
                                                contentDescription = null,
                                                tint = SatOnlineGreen,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (ongoingCommunityCall.isVideoCall()) "Community Video Call Live" else "Community Voice Call Live",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SatOnlineGreen
                                                )
                                                val activeCount = ongoingCommunityCall.activeParticipantIds.size.coerceAtLeast(1)
                                                Text(
                                                    text = "$activeCount active • Tap to join",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = stringResource(R.string.call_join_active),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = SatOnlineGreen
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (onStartCommunityVoiceCall != null) {
                                            OutlinedButton(
                                                onClick = { launchCommunityCall(community, false) },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("community_voice_call_${community.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Call,
                                                    contentDescription = stringResource(R.string.call_community_voice_label),
                                                    tint = SatOnlineGreen,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Voice Call", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        if (onStartCommunityVideoCall != null) {
                                            OutlinedButton(
                                                onClick = { launchCommunityCall(community, true) },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("community_video_call_${community.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Videocam,
                                                    contentDescription = stringResource(R.string.call_community_video_label),
                                                    tint = SatElectricBlue,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Video Call", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }

                            if (isMember) {
                                Spacer(modifier = Modifier.height(10.dp))
                                ScopedStatusStrip(
                                    scopeType = StatusItem.STATUS_SCOPE_COMMUNITY,
                                    targetId = community.id,
                                    targetName = community.name,
                                    currentUserId = currentUserId,
                                    allStatuses = statuses,
                                    canPost = isCommunityAdmin && onPostCommunityStatus != null,
                                    isTargetAdmin = isCommunityAdmin,
                                    onPostStatus = { text, mediaUrl, bgColor ->
                                        onPostCommunityStatus?.invoke(community, text, mediaUrl, bgColor)
                                    },
                                    onDeleteStatus = onDeleteStatus,
                                    onMarkStatusViewed = onMarkStatusViewed
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Subgroup Chat Rooms:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SatTeal,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                                if (isCommunityAdmin && onAddCommunitySubgroup != null) {
                                    TextButton(
                                        onClick = {
                                            newSubgroupTitle = ""
                                            activeAddSubgroupCommunity = community
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("community_add_subgroup_${community.id}")
                                    ) {
                                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Subgroup", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            // Dedicated Announcements Room (synced in Firestore chatRooms)
                            val resolvedAnnouncementChat = remember(community.id, community.announcementsChatId, community.subgroupChatIds, allChats) {
                                val directById = community.announcementsChatId?.takeIf { it.isNotBlank() }?.let { annId ->
                                    allChats.firstOrNull { it.id == annId }
                                }
                                val matchInSubgroups = allChats.firstOrNull { chat ->
                                    chat.id in community.subgroupChatIds &&
                                        chat.name?.contains("Announcements", ignoreCase = true) == true
                                }
                                val realId = community.announcementsChatId?.takeIf { it.isNotBlank() }
                                    ?: directById?.id
                                    ?: matchInSubgroups?.id
                                directById ?: matchInSubgroups ?: realId?.let { id ->
                                    Chat(
                                        id = id,
                                        type = "group",
                                        name = "${community.name} - Announcements",
                                        memberIds = community.memberIds,
                                        adminIds = community.adminIds,
                                        createdBy = community.creatorId
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!isMember) {
                                            onJoinCommunity(community.id)
                                        }
                                        if (resolvedAnnouncementChat != null) {
                                            onOpenChat(resolvedAnnouncementChat)
                                        } else if (isCommunityAdmin && onAddCommunitySubgroup != null) {
                                            onAddCommunitySubgroup(community, "Announcements")
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                                    .testTag("community_announcements_${community.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(SatTeal.copy(alpha = 0.2f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.Campaign, contentDescription = null, tint = SatTeal, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(text = "📢 Announcements", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = resolvedAnnouncementChat?.lastMessageText?.takeIf { it.isNotBlank() }
                                            ?: "Official updates broadcast to community members",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Subgroup Rooms (excluding dedicated announcements room if separate)
                            community.subgroupChatIds
                                .filter { it.isNotBlank() && it != community.announcementsChatId }
                                .forEach { subroomId ->
                                    val linkedChat = allChats.firstOrNull { it.id == subroomId }
                                    val subroomName = linkedChat?.name?.takeIf { it.isNotBlank() } ?: "Community Group Room"

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (!isMember) {
                                                    onJoinCommunity(community.id)
                                                }
                                                linkedChat?.let { onOpenChat(it) }
                                                    ?: onOpenChat(
                                                        Chat(
                                                            id = subroomId,
                                                            type = "group",
                                                            name = subroomName,
                                                            memberIds = (community.memberIds + currentUserId).distinct(),
                                                            adminIds = community.adminIds,
                                                            createdBy = community.creatorId
                                                        )
                                                    )
                                            }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .background(SatElectricBlue.copy(alpha = 0.15f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(imageVector = Icons.Default.ChatBubbleOutline, contentDescription = null, tint = SatElectricBlue, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(text = subroomName, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = linkedChat?.lastMessageText ?: if (isMember) "Tap to open discussion" else "Tap to join community & chat",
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
                }
            }
        }
    }

        activeAdminsCommunityId?.let { cid ->
            communities.firstOrNull { it.id == cid }?.let { community ->
                BackHandler { activeAdminsCommunityId = null }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { activeAdminsCommunityId = null }
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CommunityAdminsCard(
                        community = community,
                        currentUserId = currentUserId,
                        directoryUsers = directoryUsers,
                        onToggleAdmin = { targetUserId, makeAdmin ->
                            onToggleCommunityAdmin(community.id, targetUserId, makeAdmin)
                        },
                        onDismiss = { activeAdminsCommunityId = null }
                    )
                }
            }
        }
        activeIconCommunityId?.let { cid ->
            communities.firstOrNull { it.id == cid }?.let { community ->
                BackHandler { activeIconCommunityId = null }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { activeIconCommunityId = null }
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CommunityIconEditorCard(
                        community = community,
                        onUpdateIcon = { iconUrl ->
                            onUpdateCommunityIcon(community.id, iconUrl)
                        },
                        onDismiss = { activeIconCommunityId = null }
                    )
                }
            }
        }
        activeSettingsCommunityId?.let { targetId ->
            communities.firstOrNull { it.id == targetId }?.let { targetCommunity ->
                val canManage = targetCommunity.creatorId == currentUserId ||
                    targetCommunity.adminIds.contains(currentUserId)
                if (canManage && onUpdateCommunitySettings != null) {
                    BackHandler { activeSettingsCommunityId = null }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable { activeSettingsCommunityId = null }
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
                                        text = "Community Settings",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(onClick = { activeSettingsCommunityId = null }) {
                                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = settingsCommunityName,
                                    onValueChange = { settingsCommunityName = it },
                                    label = { Text("Community Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("community_settings_name_input")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = settingsCommunityDesc,
                                    onValueChange = { settingsCommunityDesc = it },
                                    label = { Text("Community Description") },
                                    maxLines = 4,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("community_settings_description_input")
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            activeSettingsCommunityId = null
                                            activeIconCommunityId = targetCommunity.id
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Edit Icon")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            activeSettingsCommunityId = null
                                            activeAdminsCommunityId = targetCommunity.id
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(imageVector = Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Admins")
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    TextButton(
                                        onClick = { activeSettingsCommunityId = null },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            val cleanName = settingsCommunityName.trim()
                                            if (cleanName.isNotBlank()) {
                                                onUpdateCommunitySettings(
                                                    targetCommunity.id,
                                                    cleanName,
                                                    settingsCommunityDesc.trim().ifBlank { null }
                                                )
                                                activeSettingsCommunityId = null
                                            }
                                        },
                                        enabled = settingsCommunityName.trim().isNotBlank(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("community_settings_save_button")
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
        activeAddSubgroupCommunity?.let { targetCommunity ->
            BackHandler { activeAddSubgroupCommunity = null }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { activeAddSubgroupCommunity = null }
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
                        Text(
                            text = "Add Subgroup to ${targetCommunity.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = newSubgroupTitle,
                            onValueChange = { newSubgroupTitle = it },
                            label = { Text("Subgroup Room Name") },
                            placeholder = { Text("e.g. Hardware Team, Support") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_community_subgroup_input")
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = { activeAddSubgroupCommunity = null },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    val trimmed = newSubgroupTitle.trim()
                                    if (trimmed.isNotBlank()) {
                                        onAddCommunitySubgroup?.invoke(targetCommunity, trimmed)
                                        activeAddSubgroupCommunity = null
                                    }
                                },
                                enabled = newSubgroupTitle.trim().isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("confirm_add_community_subgroup_button")
                            ) {
                                Text("Create Room")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCommunityDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, desc, iconUrl, subgroups ->
                if (onCreateCommunityWithIcon != null) {
                    onCreateCommunityWithIcon(name, desc, iconUrl, subgroups)
                } else {
                    onCreateCommunity(name, desc, subgroups)
                }
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CommunityIconEditorCard(
    community: Community,
    onUpdateIcon: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isProcessing by remember { mutableStateOf(false) }

    val iconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessing = true
            coroutineScope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    MediaAttachmentHelper.encodeIconOrAvatarDataUrl(context, uri)
                }
                isProcessing = false
                if (encoded != null) {
                    onUpdateIcon(encoded)
                } else {
                    Toast.makeText(context, "Could not compress community icon under cloud size limit.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = false, onClick = {})
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Community Icon",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SatElectricBlue),
                contentAlignment = Alignment.Center
            ) {
                val dialogIconRequest = rememberDecodedImageRequest(community.iconUrl)
                if (dialogIconRequest != null) {
                    AsyncImage(
                        model = dialogIconRequest,
                        contentDescription = community.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(imageVector = Icons.Default.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = community.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    iconPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isProcessing,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("community_change_icon_button")
            ) {
                Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isProcessing) "Updating..." else "Change Community Icon")
            }

            if (!community.iconUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onUpdateIcon(null) },
                    enabled = !isProcessing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("community_remove_icon_button")
                ) {
                    Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = null, tint = SatErrorRed, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Remove Icon", color = SatErrorRed)
                }
            }
        }
    }
}

@Composable
private fun CommunityAdminsCard(
    community: Community,
    currentUserId: String,
    directoryUsers: List<UserProfile>,
    onToggleAdmin: (targetUserId: String, makeAdmin: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val callerIsAdmin = community.creatorId == currentUserId || community.adminIds.contains(currentUserId)
    val allMemberIds = remember(community.creatorId, community.adminIds, community.memberIds, directoryUsers) {
        (listOf(community.creatorId) + community.adminIds + community.memberIds + directoryUsers.map { it.userId })
            .filter { it.isNotBlank() }
            .distinct()
    }
    val candidates = remember(allMemberIds, directoryUsers, searchQuery, currentUserId) {
        allMemberIds.map { uid ->
            directoryUsers.firstOrNull { it.userId == uid } ?: UserProfile(
                userId = uid,
                displayName = if (uid == currentUserId) "You" else "SAT Member (${uid.take(6)})"
            )
        }.filter { user ->
            val q = searchQuery.trim()
            q.isBlank() ||
                user.displayName.contains(q, ignoreCase = true) ||
                user.email.contains(q, ignoreCase = true)
        }
    }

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
                    Column {
                        Text(
                            text = "Community Admins",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${community.name} • ${community.adminIds.size} admins",
                            style = MaterialTheme.typography.labelSmall,
                            color = SatTeal
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search members or colleagues...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    items(candidates, key = { it.userId }) { user ->
                        val isCreator = user.userId == community.creatorId
                        val isUserAdmin = isCreator || community.adminIds.contains(user.userId)
                        val isMember = community.memberIds.contains(user.userId)
                        val canToggle = callerIsAdmin && !isCreator

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            UserAvatar(
                                name = user.displayName,
                                avatarUrl = user.avatarUrl,
                                isOnline = user.isOnline,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (user.userId == currentUserId) "${user.displayName} (You)" else user.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isCreator -> "Community Creator"
                                        isUserAdmin -> "Community Admin"
                                        isMember -> "Member"
                                        else -> user.email.ifBlank { "SAT Colleague" }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUserAdmin) SatTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canToggle) {
                                TextButton(
                                    onClick = { onToggleAdmin(user.userId, !isUserAdmin) },
                                    modifier = Modifier.testTag("toggle_community_admin_${user.userId}")
                                ) {
                                    Text(
                                        text = if (isUserAdmin) "Dismiss" else "Make Admin",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUserAdmin) SatErrorRed else SatElectricBlue
                                    )
                                }
                            } else if (isCreator) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = SatTeal.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "Creator",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SatTeal,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done")
                }
            }
        }
}

@Composable
private fun CreateCommunityDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, desc: String?, iconUrl: String?, subgroups: List<String>) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var communityName by remember { mutableStateOf("") }
    var communityDesc by remember { mutableStateOf("") }
    var communityIconUrl by remember { mutableStateOf<String?>(null) }
    var newSubgroupName by remember { mutableStateOf("") }
    val subgroups = remember { mutableStateListOf("General Discussion", "Mission Operations") }

    val communityIconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    MediaAttachmentHelper.encodeIconOrAvatarDataUrl(context, uri)
                }
                if (encoded != null) {
                    communityIconUrl = encoded
                } else {
                    Toast.makeText(context, "Could not process selected community icon.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "New Community", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SatElectricBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        val previewIconRequest = rememberDecodedImageRequest(communityIconUrl)
                        if (previewIconRequest != null) {
                            AsyncImage(
                                model = previewIconRequest,
                                contentDescription = "Community Icon Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(imageVector = Icons.Default.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = {
                            communityIconPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("create_community_pick_icon_button")
                    ) {
                        Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (communityIconUrl != null) "Change Icon" else "Pick Community Icon")
                    }
                    if (communityIconUrl != null) {
                        IconButton(
                            onClick = { communityIconUrl = null },
                            modifier = Modifier.testTag("create_community_remove_icon_button")
                        ) {
                            Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = "Remove community icon", tint = SatErrorRed)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = communityName,
                    onValueChange = { communityName = it },
                    label = { Text("Community Name") },
                    placeholder = { Text("e.g. SAT Flight Software Division") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_community_name_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = communityDesc,
                    onValueChange = { communityDesc = it },
                    label = { Text("Description") },
                    placeholder = { Text("Purpose and guidelines for this community") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .testTag("create_community_desc_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(text = "Subgroup Chat Rooms:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))

                subgroups.forEach { group ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "• $group", style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { subgroups.remove(group) }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newSubgroupName,
                        onValueChange = { newSubgroupName = it },
                        placeholder = { Text("Add subgroup room...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("create_community_subgroup_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            val cleanSub = newSubgroupName.trim()
                            if (cleanSub.isNotBlank() && subgroups.none { it.equals(cleanSub, ignoreCase = true) }) {
                                subgroups.add(cleanSub)
                                newSubgroupName = ""
                            } else {
                                newSubgroupName = ""
                            }
                        },
                        enabled = newSubgroupName.trim().isNotBlank(),
                        modifier = Modifier.testTag("create_community_add_subgroup_button")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add", tint = SatElectricBlue)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        onCreate(
                            communityName.trim(),
                            communityDesc.trim().ifBlank { null },
                            communityIconUrl,
                            subgroups.toList()
                        )
                    },
                    enabled = communityName.trim().isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_community_submit_button")
                ) {
                    Text(
                        if (subgroups.isEmpty()) "Create Community"
                        else "Create Community (${subgroups.size} groups)"
                    )
                }
            }
        }
    }
}
