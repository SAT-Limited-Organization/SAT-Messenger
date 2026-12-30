package com.example.ui.screens.status

import android.net.Uri
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Channel
import com.example.data.model.Chat
import com.example.data.model.Community
import com.example.data.model.StatusItem
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberDecodedImageRequest
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatErrorRed
import com.example.ui.theme.SatNavyDark
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import com.example.util.MediaAttachmentHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatusScreen(
    currentUserId: String,
    currentUserProfile: UserProfile?,
    statuses: List<StatusItem>,
    onPostStatus: (text: String?, mediaUrl: String?, backgroundColor: String?) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onMarkStatusViewed: (String) -> Unit,
    onReplyToStatus: (authorId: String, text: String) -> Unit,
    chats: List<Chat> = emptyList(),
    communities: List<Community> = emptyList(),
    channels: List<Channel> = emptyList(),
    onPostScopedStatus: ((
        text: String?,
        mediaUrl: String?,
        backgroundColor: String?,
        scopeType: String,
        targetId: String?,
        targetName: String?
    ) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeStoryGroup by remember { mutableStateOf<List<StatusItem>?>(null) }
    var activeStoryStartIndex by remember { mutableIntStateOf(0) }
    var selectedScopeFilter by remember { mutableStateOf("all") }

    val memberGroups = remember(chats, currentUserId) {
        chats
            .filter { it.type == "group" && it.memberIds.contains(currentUserId) }
            .map { StatusTargetOption(id = it.id, name = it.name?.takeIf { n -> n.isNotBlank() } ?: "Group Room") }
    }
    val adminCommunities = remember(communities, currentUserId) {
        communities
            .filter { it.creatorId == currentUserId || it.adminIds.contains(currentUserId) }
            .map { StatusTargetOption(id = it.id, name = it.name) }
    }
    val adminChannels = remember(channels, currentUserId) {
        channels
            .filter { it.creatorId == currentUserId || it.adminIds.contains(currentUserId) }
            .map { StatusTargetOption(id = it.id, name = it.name) }
    }

    val personalStatuses = remember(statuses) {
        statuses.filter { it.resolvedScopeType() == StatusItem.STATUS_SCOPE_PERSONAL }
    }
    val myStatuses = remember(personalStatuses, currentUserId) {
        personalStatuses.filter { it.userId == currentUserId }
    }
    val contactStatuses = remember(personalStatuses, currentUserId) {
        personalStatuses.filter { it.userId != currentUserId }
    }
    val contactStatusesByAuthor = remember(contactStatuses) {
        contactStatuses.groupBy { it.userId }
    }
    val channelStatuses = remember(statuses) {
        statuses.filter { it.resolvedScopeType() == StatusItem.STATUS_SCOPE_CHANNEL }
    }
    val communityStatuses = remember(statuses) {
        statuses.filter { it.resolvedScopeType() == StatusItem.STATUS_SCOPE_COMMUNITY }
    }
    val groupStatuses = remember(statuses) {
        statuses.filter { it.resolvedScopeType() == StatusItem.STATUS_SCOPE_GROUP }
    }
    val channelStatusesByTarget = remember(channelStatuses) { channelStatuses.groupBy { it.targetId ?: it.id } }
    val communityStatusesByTarget = remember(communityStatuses) { communityStatuses.groupBy { it.targetId ?: it.id } }
    val groupStatusesByTarget = remember(groupStatuses) { groupStatuses.groupBy { it.targetId ?: it.id } }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            floatingActionButton = {
                Column(horizontalAlignment = Alignment.End) {
                    FloatingActionButton(
                        onClick = { showCreateDialog = true },
                        containerColor = SatTeal,
                        contentColor = Color.Black,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("create_text_status_fab")
                    ) {
                        Icon(imageVector = Icons.Default.Edit, contentDescription = "Text Status", modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    FloatingActionButton(
                        onClick = { showCreateDialog = true },
                        containerColor = SatElectricBlue,
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.testTag("create_status_fab")
                    ) {
                        Icon(imageVector = Icons.Default.CameraAlt, contentDescription = "Add Status", modifier = Modifier.size(26.dp))
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp)
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                // Scope Filter Chips
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("status_scope_filter_row")
                    ) {
                        val filters = listOf(
                            "all" to R.string.status_scope_all,
                            StatusItem.STATUS_SCOPE_PERSONAL to R.string.status_scope_personal,
                            StatusItem.STATUS_SCOPE_GROUP to R.string.status_scope_group,
                            StatusItem.STATUS_SCOPE_COMMUNITY to R.string.status_scope_community,
                            StatusItem.STATUS_SCOPE_CHANNEL to R.string.status_scope_channel
                        )
                        items(filters, key = { it.first }) { (scopeKey, labelRes) ->
                            FilterChip(
                                selected = selectedScopeFilter == scopeKey,
                                onClick = { selectedScopeFilter = scopeKey },
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("status_filter_chip_$scopeKey")
                            )
                        }
                    }
                }

                // My Status Row (personal)
                if (selectedScopeFilter == "all" || selectedScopeFilter == StatusItem.STATUS_SCOPE_PERSONAL) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (myStatuses.isNotEmpty()) {
                                        activeStoryGroup = myStatuses
                                        activeStoryStartIndex = 0
                                    } else {
                                        showCreateDialog = true
                                    }
                                }
                                .padding(vertical = 8.dp)
                                .testTag("my_status_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(56.dp)) {
                                UserAvatar(
                                    name = currentUserProfile?.displayName?.ifBlank { currentUserProfile.username } ?: "Me",
                                    avatarUrl = currentUserProfile?.avatarUrl,
                                    isOnline = false,
                                    size = 52.dp
                                )
                                if (myStatuses.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .border(2.5.dp, SatTeal, CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .background(SatElectricBlue, CircleShape)
                                            .align(Alignment.BottomEnd),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Status", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "My Status",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (myStatuses.isNotEmpty()) {
                                        val latest = myStatuses.first()
                                        val time = formatStatusTime(latest.createdAt?.toDate())
                                        val countLabel = if (myStatuses.size > 1) "${myStatuses.size} updates • " else ""
                                        "$countLabel$time • ${latest.viewerIds.size} views"
                                    } else {
                                        "Tap to add status update (24 hours)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (myStatuses.isNotEmpty()) {
                                IconButton(
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier.testTag("add_more_status_button")
                                ) {
                                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add another status", tint = SatTeal)
                                }
                                IconButton(
                                    onClick = { onDeleteStatus(myStatuses.first().id) },
                                    modifier = Modifier.testTag("delete_latest_status_button")
                                ) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete latest status", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    }
                }

                // Channel Statuses Section (Admin only)
                if ((selectedScopeFilter == "all" || selectedScopeFilter == StatusItem.STATUS_SCOPE_CHANNEL) &&
                    (channelStatuses.isNotEmpty() || selectedScopeFilter == StatusItem.STATUS_SCOPE_CHANNEL)
                ) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = "${stringResource(R.string.status_section_channels)} (${channelStatuses.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = SatElectricBlue,
                                fontWeight = FontWeight.Bold
                            )
                            StatusScopePermissionBadge(isAdminOnly = true)
                        }
                    }
                    if (channelStatuses.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.status_no_admin_channels),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                        }
                    } else {
                        items(channelStatuses, key = { "ch_${it.id}" }) { status ->
                            val isViewed = status.viewerIds.contains(currentUserId)
                            val group = channelStatusesByTarget[status.targetId ?: status.id] ?: listOf(status)
                            val startIdx = group.indexOfFirst { it.id == status.id }.coerceAtLeast(0)
                            ScopedStatusListRow(
                                status = status,
                                isViewed = isViewed,
                                onClick = {
                                    activeStoryGroup = group
                                    activeStoryStartIndex = startIdx
                                    onMarkStatusViewed(status.id)
                                }
                            )
                        }
                    }
                }

                // Community Statuses Section (Admin only)
                if ((selectedScopeFilter == "all" || selectedScopeFilter == StatusItem.STATUS_SCOPE_COMMUNITY) &&
                    (communityStatuses.isNotEmpty() || selectedScopeFilter == StatusItem.STATUS_SCOPE_COMMUNITY)
                ) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = "${stringResource(R.string.status_section_communities)} (${communityStatuses.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = SatElectricBlue,
                                fontWeight = FontWeight.Bold
                            )
                            StatusScopePermissionBadge(isAdminOnly = true)
                        }
                    }
                    if (communityStatuses.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.status_no_admin_communities),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                        }
                    } else {
                        items(communityStatuses, key = { "cm_${it.id}" }) { status ->
                            val isViewed = status.viewerIds.contains(currentUserId)
                            val group = communityStatusesByTarget[status.targetId ?: status.id] ?: listOf(status)
                            val startIdx = group.indexOfFirst { it.id == status.id }.coerceAtLeast(0)
                            ScopedStatusListRow(
                                status = status,
                                isViewed = isViewed,
                                onClick = {
                                    activeStoryGroup = group
                                    activeStoryStartIndex = startIdx
                                    onMarkStatusViewed(status.id)
                                }
                            )
                        }
                    }
                }

                // Group & Subgroup Statuses Section (Everyone)
                if ((selectedScopeFilter == "all" || selectedScopeFilter == StatusItem.STATUS_SCOPE_GROUP) &&
                    (groupStatuses.isNotEmpty() || selectedScopeFilter == StatusItem.STATUS_SCOPE_GROUP)
                ) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = "${stringResource(R.string.status_section_groups)} (${groupStatuses.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = SatTeal,
                                fontWeight = FontWeight.Bold
                            )
                            StatusScopePermissionBadge(isAdminOnly = false)
                        }
                    }
                    if (groupStatuses.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.status_no_member_groups),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                        }
                    } else {
                        items(groupStatuses, key = { "gr_${it.id}" }) { status ->
                            val isViewed = status.viewerIds.contains(currentUserId)
                            val group = groupStatusesByTarget[status.targetId ?: status.id] ?: listOf(status)
                            val startIdx = group.indexOfFirst { it.id == status.id }.coerceAtLeast(0)
                            ScopedStatusListRow(
                                status = status,
                                isViewed = isViewed,
                                onClick = {
                                    activeStoryGroup = group
                                    activeStoryStartIndex = startIdx
                                    onMarkStatusViewed(status.id)
                                }
                            )
                        }
                    }
                }

                // Recent Updates Header (personal contact updates)
                if (selectedScopeFilter == "all" || selectedScopeFilter == StatusItem.STATUS_SCOPE_PERSONAL) {
                    item {
                        Text(
                            text = "Recent Updates (${contactStatuses.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = SatTeal,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                if (contactStatuses.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                Text(
                                    text = "No Recent Contact Updates",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "When colleagues at SAT Limited post photos or announcements, their updates will appear here for 24 hours.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(contactStatuses, key = { it.id }) { status ->
                        val isViewed = status.viewerIds.contains(currentUserId)
                        val ringColor = if (isViewed) MaterialTheme.colorScheme.outline.copy(alpha = 0.5f) else SatOnlineGreen
                        val authorGroup = contactStatusesByAuthor[status.userId] ?: listOf(status)
                        val startIdx = authorGroup.indexOfFirst { it.id == status.id }.coerceAtLeast(0)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeStoryGroup = authorGroup
                                    activeStoryStartIndex = startIdx
                                    onMarkStatusViewed(status.id)
                                }
                                .padding(vertical = 10.dp)
                                .testTag("status_item_${status.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .border(2.5.dp, ringColor, CircleShape)
                                    .padding(3.dp)
                            ) {
                                UserAvatar(
                                    name = status.userName,
                                    avatarUrl = status.userAvatarUrl,
                                    isOnline = false,
                                    size = 48.dp
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = status.userName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = formatStatusTime(status.createdAt?.toDate()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!status.text.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.padding(end = 4.dp)
                                ) {
                                    Text(
                                        text = status.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                            modifier = Modifier.padding(start = 70.dp)
                        )
                    }
                }
                }
            }
            }
        }

        // Interactive Multi-Story Full-Screen Status Viewer
        activeStoryGroup?.takeIf { it.isNotEmpty() }?.let { group ->
            StatusStoryViewerDialog(
                stories = group,
                initialIndex = activeStoryStartIndex.coerceIn(0, group.lastIndex),
                currentUserId = currentUserId,
                onDismiss = { activeStoryGroup = null },
                onMarkViewed = onMarkStatusViewed,
                canDeleteStatus = { st ->
                    st.canDelete(
                        currentUserId = currentUserId,
                        isTargetAdmin = isAdminForStatusTarget(st, currentUserId, communities, channels)
                    )
                },
                onDeleteStatus = { deletedId ->
                    onDeleteStatus(deletedId)
                    val remaining = group.filterNot { it.id == deletedId }
                    if (remaining.isEmpty()) {
                        activeStoryGroup = null
                    } else {
                        activeStoryGroup = remaining
                        activeStoryStartIndex = 0
                    }
                },
                onReply = { authorId, text ->
                    onReplyToStatus(authorId, text)
                    activeStoryGroup = null
                }
            )
        }

        // Create Status Overlay Sheet
        if (showCreateDialog) {
            BackHandler { showCreateDialog = false }
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { showCreateDialog = false }
                )
                Box(modifier = Modifier.padding(20.dp)) {
                    CreateStatusCard(
                        onDismiss = { showCreateDialog = false },
                        groupOptions = memberGroups,
                        adminCommunityOptions = adminCommunities,
                        adminChannelOptions = adminChannels,
                        onPost = { text, mediaUrl, bgColor, scopeType, targetId, targetName ->
                            if (onPostScopedStatus != null) {
                                onPostScopedStatus(text, mediaUrl, bgColor, scopeType, targetId, targetName)
                            } else {
                                onPostStatus(text, mediaUrl, bgColor)
                            }
                            showCreateDialog = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopedStatusListRow(
    status: StatusItem,
    isViewed: Boolean,
    onClick: () -> Unit
) {
    val scope = status.resolvedScopeType()
    val ringColor = if (isViewed) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    } else if (scope == StatusItem.STATUS_SCOPE_GROUP) {
        SatTeal
    } else {
        SatElectricBlue
    }
    val displayTitle = status.targetName?.takeIf { it.isNotBlank() } ?: "${statusScopeLabel(scope)} Status"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag("status_item_${status.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .border(2.5.dp, ringColor, CircleShape)
                .background(ringColor.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = statusScopeIcon(scope),
                contentDescription = displayTitle,
                tint = ringColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "by ${status.userName} • ${formatStatusTime(status.createdAt?.toDate())} • ${status.viewerIds.size} views",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!status.text.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    text = status.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
        modifier = Modifier.padding(start = 66.dp)
    )
}

@Composable
internal fun StatusStoryViewerDialog(
    stories: List<StatusItem>,
    initialIndex: Int,
    currentUserId: String,
    onDismiss: () -> Unit,
    onMarkViewed: (String) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onReply: (authorId: String, text: String) -> Unit,
    canDeleteStatus: (StatusItem) -> Boolean = { it.userId == currentUserId }
) {
    var currentIndex by remember(stories) {
        mutableIntStateOf(initialIndex.coerceIn(0, stories.lastIndex))
    }
    val status = stories[currentIndex.coerceIn(0, stories.lastIndex)]
    var progressFraction by remember(status.id) { mutableFloatStateOf(0f) }
    var isPaused by remember { mutableStateOf(false) }
    var replyText by remember(status.id) { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val viewerContext = LocalContext.current
    val isVideoMedia = remember(status.mediaUrl) {
        !status.mediaUrl.isNullOrBlank() && MediaAttachmentHelper.isVideoUrlOrMime(status.mediaUrl)
    }
    val durationMs = if (isVideoMedia) 15_000L else 7_000L

    val bgColor = remember(status.backgroundColor) {
        try {
            Color(android.graphics.Color.parseColor(status.backgroundColor ?: "#0A2540"))
        } catch (_: Exception) {
            SatNavyDark
        }
    }

    LaunchedEffect(status.id) {
        if (status.userId != currentUserId) {
            onMarkViewed(status.id)
        }
        progressFraction = 0f
    }

    val effectivePaused = isPaused || replyText.isNotBlank() || showDeleteConfirm

    LaunchedEffect(status.id, effectivePaused) {
        if (effectivePaused) return@LaunchedEffect
        val stepMs = 50L
        while (progressFraction < 1f) {
            delay(stepMs)
            progressFraction = (progressFraction + stepMs.toFloat() / durationMs.toFloat()).coerceAtMost(1f)
        }
        if (currentIndex < stories.lastIndex) {
            currentIndex += 1
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
        ) {
            if (!status.mediaUrl.isNullOrBlank()) {
                if (isVideoMedia) {
                    val playableUri = remember(status.mediaUrl) {
                        MediaAttachmentHelper.resolvePlayableVideoUri(viewerContext, status.mediaUrl)
                    }
                    if (playableUri != null) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    setVideoURI(playableUri)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            update = { videoView ->
                                if (effectivePaused && videoView.isPlaying) {
                                    videoView.pause()
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    val statusImageRequest = rememberDecodedImageRequest(status.mediaUrl, crossfade = false)
                    AsyncImage(
                        model = statusImageRequest ?: status.mediaUrl,
                        contentDescription = "Status Media",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Segmented Progress Bars at Top
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    stories.forEachIndexed { idx, _ ->
                        val segmentProgress = when {
                            idx < currentIndex -> 1f
                            idx == currentIndex -> progressFraction
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { segmentProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = SatTeal,
                            trackColor = Color.White.copy(alpha = 0.3f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Author Header + Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = status.userName,
                        avatarUrl = status.userAvatarUrl,
                        isOnline = false,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (status.isScopedStatus()) {
                                status.targetName?.takeIf { it.isNotBlank() }
                                    ?: "${statusScopeLabel(status.resolvedScopeType())} Status"
                            } else {
                                status.userName
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                if (status.isScopedStatus()) {
                                    append("${statusScopeLabel(status.resolvedScopeType())} • by ${status.userName} • ")
                                }
                                append(formatStatusTime(status.createdAt?.toDate()))
                                if (stories.size > 1) append(" • ${currentIndex + 1}/${stories.size}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { isPaused = !isPaused },
                        modifier = Modifier.testTag("status_viewer_pause_button")
                    ) {
                        Icon(
                            imageVector = if (effectivePaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (effectivePaused) "Resume" else "Pause",
                            tint = Color.White
                        )
                    }

                    if (canDeleteStatus(status)) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("status_viewer_delete_button")
                        ) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Status", tint = Color.White)
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("status_viewer_close_button")
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                // Story Stage + Navigation Arrows
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (!status.text.isNullOrBlank()) {
                        Text(
                            text = status.text,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 36.dp)
                        )
                    }

                    if (stories.size > 1) {
                        if (currentIndex > 0) {
                            IconButton(
                                onClick = { currentIndex -= 1 },
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                                    .testTag("status_prev_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Previous status",
                                    tint = Color.White
                                )
                            }
                        }
                        if (currentIndex < stories.lastIndex) {
                            IconButton(
                                onClick = { currentIndex += 1 },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                                    .testTag("status_next_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Next status",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Viewer Count or Reply Bar
                if (status.userId == currentUserId) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Visibility, contentDescription = null, tint = SatTeal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${status.viewerIds.size} views",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            placeholder = { Text("Reply to ${status.userName}...", color = Color.White.copy(alpha = 0.6f)) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = SatTeal,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("status_reply_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (replyText.isNotBlank()) {
                                    onReply(status.userId, replyText)
                                }
                            },
                            enabled = replyText.isNotBlank(),
                            modifier = Modifier.testTag("status_reply_send_button")
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send Reply", tint = SatTeal)
                        }
                    }
                }
            }

            if (showDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = false },
                    title = { Text("Delete Status?") },
                    text = { Text("This status update will be removed for all colleagues.") },
                    confirmButton = {
                        Button(
                            onClick = {
                                showDeleteConfirm = false
                                onDeleteStatus(status.id)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SatErrorRed)
                        ) {
                            Text("Delete")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirm = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@Composable
internal fun CreateStatusCard(
    onDismiss: () -> Unit,
    groupOptions: List<StatusTargetOption> = emptyList(),
    adminCommunityOptions: List<StatusTargetOption> = emptyList(),
    adminChannelOptions: List<StatusTargetOption> = emptyList(),
    lockedScopeType: String? = null,
    lockedTarget: StatusTargetOption? = null,
    onPost: (
        text: String?,
        mediaUrl: String?,
        bgColor: String,
        scopeType: String,
        targetId: String?,
        targetName: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusText by remember { mutableStateOf("") }
    var mediaUrl by remember { mutableStateOf("") }
    var pickedMediaDataUrl by remember { mutableStateOf<String?>(null) }
    var pickedMediaPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var pickedMediaIsVideo by remember { mutableStateOf(false) }
    var pickedMediaName by remember { mutableStateOf<String?>(null) }
    var isEncodingMedia by remember { mutableStateOf(false) }

    var selectedScope by remember(lockedScopeType) {
        mutableStateOf(lockedScopeType ?: StatusItem.STATUS_SCOPE_PERSONAL)
    }
    var selectedTarget by remember(lockedTarget, selectedScope, groupOptions, adminCommunityOptions, adminChannelOptions) {
        mutableStateOf(
            when {
                lockedTarget != null -> lockedTarget
                selectedScope == StatusItem.STATUS_SCOPE_GROUP -> groupOptions.firstOrNull()
                selectedScope == StatusItem.STATUS_SCOPE_COMMUNITY -> adminCommunityOptions.firstOrNull()
                selectedScope == StatusItem.STATUS_SCOPE_CHANNEL -> adminChannelOptions.firstOrNull()
                else -> null
            }
        )
    }

    val colorPresets = listOf("#0A2540", "#008080", "#2E7D32", "#6A1B9A", "#C2185B", "#E65100")
    var selectedColor by remember { mutableStateOf(colorPresets[0]) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isEncodingMedia = true
                val encoded = withContext(Dispatchers.IO) {
                    MediaAttachmentHelper.encodeVisualMedia(context, uri)
                }
                isEncodingMedia = false
                if (encoded.errorMessage != null) {
                    Toast.makeText(context, encoded.errorMessage, Toast.LENGTH_LONG).show()
                } else {
                    pickedMediaDataUrl = encoded.dataUrlOrUri
                    pickedMediaPreviewUri = uri
                    pickedMediaIsVideo = encoded.type == "video"
                    pickedMediaName = encoded.fileName
                }
            }
        }
    }

    val effectiveMedia = pickedMediaDataUrl?.takeIf { it.isNotBlank() } ?: mediaUrl.trim().takeIf { it.isNotBlank() }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (lockedTarget != null) {
                        "${statusScopeLabel(selectedScope)} Status"
                    } else {
                        "New Status Update"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (lockedScopeType != null && lockedTarget != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lockedTarget.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatusScopePermissionBadge(
                        isAdminOnly = selectedScope == StatusItem.STATUS_SCOPE_CHANNEL ||
                            selectedScope == StatusItem.STATUS_SCOPE_COMMUNITY
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            } else {
                Text(
                    text = stringResource(R.string.status_post_target_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("create_status_scope_row")
                ) {
                    val scopes = listOf(
                        StatusItem.STATUS_SCOPE_PERSONAL to R.string.status_scope_personal,
                        StatusItem.STATUS_SCOPE_GROUP to R.string.status_scope_group,
                        StatusItem.STATUS_SCOPE_COMMUNITY to R.string.status_scope_community,
                        StatusItem.STATUS_SCOPE_CHANNEL to R.string.status_scope_channel
                    )
                    items(scopes, key = { it.first }) { (scopeKey, labelRes) ->
                        FilterChip(
                            selected = selectedScope == scopeKey,
                            onClick = { selectedScope = scopeKey },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("create_status_scope_$scopeKey")
                        )
                    }
                }
                if (selectedScope != StatusItem.STATUS_SCOPE_PERSONAL) {
                    val options = when (selectedScope) {
                        StatusItem.STATUS_SCOPE_GROUP -> groupOptions
                        StatusItem.STATUS_SCOPE_COMMUNITY -> adminCommunityOptions
                        StatusItem.STATUS_SCOPE_CHANNEL -> adminChannelOptions
                        else -> emptyList()
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (options.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("status_scope_permission_notice")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (selectedScope) {
                                    StatusItem.STATUS_SCOPE_CHANNEL -> stringResource(R.string.status_no_admin_channels)
                                    StatusItem.STATUS_SCOPE_COMMUNITY -> stringResource(R.string.status_no_admin_communities)
                                    else -> stringResource(R.string.status_no_member_groups)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Text(
                                text = "Posting to:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusScopePermissionBadge(
                                isAdminOnly = selectedScope == StatusItem.STATUS_SCOPE_CHANNEL ||
                                    selectedScope == StatusItem.STATUS_SCOPE_COMMUNITY
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(options, key = { it.id }) { target ->
                                FilterChip(
                                    selected = selectedTarget?.id == target.id,
                                    onClick = { selectedTarget = target },
                                    label = { Text(target.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("create_status_target_${target.id}")
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = statusText,
                onValueChange = { statusText = it },
                label = { Text("What's on your mind?") },
                placeholder = { Text("e.g. Deploying satellite software payload today 🚀") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .testTag("status_input_text")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    mediaPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                enabled = !isEncodingMedia,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_pick_media_button")
            ) {
                if (isEncodingMedia) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Preparing media...")
                } else {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        tint = SatTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pick Photo or Video")
                }
            }

            if (pickedMediaPreviewUri != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SatNavyDark)
                ) {
                    if (pickedMediaIsVideo) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = "Selected video",
                                tint = SatTeal,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = pickedMediaName ?: "Video Clip Ready",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        AsyncImage(
                            model = pickedMediaPreviewUri,
                            contentDescription = "Selected status photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    IconButton(
                        onClick = {
                            pickedMediaDataUrl = null
                            pickedMediaPreviewUri = null
                            pickedMediaIsVideo = false
                            pickedMediaName = null
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(28.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                            .testTag("status_clear_media_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove selected media",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = mediaUrl,
                onValueChange = { mediaUrl = it },
                label = { Text("Photo / Media URL (Optional)") },
                placeholder = { Text("https://example.com/photo.jpg") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_media_url_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Background Color",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                colorPresets.forEach { hex ->
                    val color = Color(android.graphics.Color.parseColor(hex))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { selectedColor = hex }
                            .border(
                                width = if (selectedColor == hex) 3.dp else 1.dp,
                                color = if (selectedColor == hex) Color.White else Color.Transparent,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedColor == hex) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val hasValidTarget = selectedScope == StatusItem.STATUS_SCOPE_PERSONAL || selectedTarget != null
            Button(
                onClick = {
                    onPost(
                        statusText.ifBlank { null },
                        effectiveMedia,
                        selectedColor,
                        selectedScope,
                        if (selectedScope == StatusItem.STATUS_SCOPE_PERSONAL) null else selectedTarget?.id,
                        if (selectedScope == StatusItem.STATUS_SCOPE_PERSONAL) null else selectedTarget?.name
                    )
                },
                enabled = !isEncodingMedia && hasValidTarget && (statusText.isNotBlank() || !effectiveMedia.isNullOrBlank()),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("submit_status_button")
            ) {
                Text(
                    when (selectedScope) {
                        StatusItem.STATUS_SCOPE_CHANNEL -> "Share Channel Status (24h)"
                        StatusItem.STATUS_SCOPE_COMMUNITY -> "Share Community Status (24h)"
                        StatusItem.STATUS_SCOPE_GROUP -> "Share Group Status (24h)"
                        else -> "Share to My Status (24h)"
                    }
                )
            }
        }
    }
}

private fun formatStatusTime(date: Date?): String {
    if (date == null) return "Just now"
    val diffMs = System.currentTimeMillis() - date.time
    val hours = diffMs / (60 * 60 * 1000)
    val minutes = diffMs / (60 * 1000)
    return when {
        minutes < 2 -> "Just now"
        minutes < 60 -> "$minutes minutes ago"
        hours < 24 -> "$hours hours ago"
        else -> SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(date)
    }
}
