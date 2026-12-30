package com.example.ui.screens.status

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Channel
import com.example.data.model.Chat
import com.example.data.model.Community
import com.example.data.model.StatusItem
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal

data class StatusTargetOption(
    val id: String,
    val name: String
)

fun statusScopeLabel(scopeType: String): String {
    return when (scopeType.trim().lowercase()) {
        StatusItem.STATUS_SCOPE_CHANNEL -> "Channel"
        StatusItem.STATUS_SCOPE_COMMUNITY -> "Community"
        StatusItem.STATUS_SCOPE_GROUP, "subgroup" -> "Group"
        else -> "Personal"
    }
}

fun statusScopeIcon(scopeType: String): ImageVector {
    return when (scopeType.trim().lowercase()) {
        StatusItem.STATUS_SCOPE_CHANNEL -> Icons.Default.Campaign
        StatusItem.STATUS_SCOPE_COMMUNITY -> Icons.Default.Groups
        StatusItem.STATUS_SCOPE_GROUP, "subgroup" -> Icons.Default.Forum
        else -> Icons.Default.Add
    }
}

fun isAdminForStatusTarget(
    status: StatusItem,
    currentUserId: String,
    communities: List<Community>,
    channels: List<Channel>
): Boolean {
    if (currentUserId.isBlank()) return false
    val targetId = status.targetId?.takeIf { it.isNotBlank() } ?: return false
    return when (status.resolvedScopeType()) {
        StatusItem.STATUS_SCOPE_CHANNEL -> {
            val ch = channels.firstOrNull { it.id == targetId }
            ch != null && (ch.creatorId == currentUserId || ch.adminIds.contains(currentUserId))
        }
        StatusItem.STATUS_SCOPE_COMMUNITY -> {
            val cm = communities.firstOrNull { it.id == targetId }
            cm != null && (cm.creatorId == currentUserId || cm.adminIds.contains(currentUserId))
        }
        else -> false
    }
}

@Composable
fun StatusScopePermissionBadge(
    isAdminOnly: Boolean,
    modifier: Modifier = Modifier
) {
    val badgeColor = if (isAdminOnly) SatElectricBlue else SatTeal
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = badgeColor.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = if (isAdminOnly) Icons.Default.AdminPanelSettings else Icons.Default.Forum,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (isAdminOnly) {
                    stringResource(R.string.status_admin_only_badge)
                } else {
                    stringResource(R.string.status_group_everyone_badge)
                },
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = badgeColor
            )
        }
    }
}

/**
 * Reusable strip for showing & posting 24h status updates directly inside a
 * Channel feed, Community card, or Group/Subgroup info screen.
 */
@Composable
fun ScopedStatusStrip(
    scopeType: String,
    targetId: String,
    targetName: String,
    currentUserId: String,
    allStatuses: List<StatusItem>,
    canPost: Boolean,
    isTargetAdmin: Boolean,
    onPostStatus: (text: String?, mediaUrl: String?, backgroundColor: String?) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onMarkStatusViewed: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAdminOnlyScope = scopeType == StatusItem.STATUS_SCOPE_CHANNEL ||
        scopeType == StatusItem.STATUS_SCOPE_COMMUNITY

    val scopedStatuses = remember(allStatuses, scopeType, targetId) {
        allStatuses.filter {
            it.resolvedScopeType() == scopeType && it.targetId == targetId
        }
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showViewer by remember { mutableStateOf(false) }
    var viewerStartIndex by remember { mutableIntStateOf(0) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            width = 1.dp,
            color = if (scopedStatuses.isNotEmpty()) {
                SatOnlineGreen.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("scoped_status_strip_${scopeType}_$targetId")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = statusScopeIcon(scopeType),
                        contentDescription = null,
                        tint = if (isAdminOnlyScope) SatElectricBlue else SatTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${statusScopeLabel(scopeType)} Status (${scopedStatuses.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusScopePermissionBadge(isAdminOnly = isAdminOnlyScope)
                }

                if (canPost) {
                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("post_scoped_status_${scopeType}_$targetId")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add ${statusScopeLabel(scopeType)} status",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.status_post_action),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (scopedStatuses.isEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isAdminOnlyScope && !canPost) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = when {
                            isAdminOnlyScope && !canPost -> "Only admins can post ${statusScopeLabel(scopeType).lowercase()} status updates."
                            scopeType == StatusItem.STATUS_SCOPE_GROUP -> "No status yet. Any member can post a 24h status update."
                            else -> "No active 24h status updates yet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(scopedStatuses, key = { _, item -> item.id }) { idx, status ->
                        val isViewed = status.viewerIds.contains(currentUserId)
                        val ringColor = if (isViewed) {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        } else {
                            SatOnlineGreen
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, ringColor),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable {
                                    viewerStartIndex = idx
                                    showViewer = true
                                    onMarkStatusViewed(status.id)
                                }
                                .testTag("scoped_status_chip_${status.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(ringColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.width(140.dp)) {
                                    Text(
                                        text = status.text?.takeIf { it.isNotBlank() } ?: "Media status",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "by ${status.userName} • ${status.viewerIds.size} views",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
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

    if (showCreateDialog) {
        Dialog(
            onDismissRequest = { showCreateDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                CreateStatusCard(
                    onDismiss = { showCreateDialog = false },
                    lockedScopeType = scopeType,
                    lockedTarget = StatusTargetOption(id = targetId, name = targetName),
                    onPost = { text, mediaUrl, bgColor, _, _, _ ->
                        onPostStatus(text, mediaUrl, bgColor)
                        showCreateDialog = false
                    }
                )
            }
        }
    }

    if (showViewer && scopedStatuses.isNotEmpty()) {
        StatusStoryViewerDialog(
            stories = scopedStatuses,
            initialIndex = viewerStartIndex.coerceIn(0, scopedStatuses.lastIndex),
            currentUserId = currentUserId,
            onDismiss = { showViewer = false },
            onMarkViewed = onMarkStatusViewed,
            canDeleteStatus = { st -> st.canDelete(currentUserId, isTargetAdmin) },
            onDeleteStatus = { deletedId ->
                onDeleteStatus(deletedId)
                if (scopedStatuses.size <= 1) {
                    showViewer = false
                }
            },
            onReply = { _, _ -> showViewer = false }
        )
    }
}
