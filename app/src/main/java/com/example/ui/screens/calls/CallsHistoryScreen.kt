package com.example.ui.screens.calls

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatErrorRed
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CallHistoryFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    VIDEO("Video")
}

@Composable
fun CallsHistoryScreen(
    currentUserId: String,
    calls: List<CallSession>,
    directoryUsers: List<UserProfile>,
    onStartVoiceCall: (UserProfile) -> Unit,
    onStartVideoCall: (UserProfile) -> Unit,
    onDeleteCallLog: ((String) -> Unit)? = null,
    onRedialGroupOrCommunityCall: ((CallSession, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(CallHistoryFilter.ALL) }
    var pendingCallRequest by remember { mutableStateOf<Pair<UserProfile, Boolean>?>(null) }
    var pendingGroupCallRequest by remember { mutableStateOf<Pair<CallSession, Boolean>?>(null) }

    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val pending = pendingCallRequest
        val pendingGroup = pendingGroupCallRequest
        pendingCallRequest = null
        pendingGroupCallRequest = null
        if (pending != null) {
            val (user, isVideo) = pending
            val micOk = results[Manifest.permission.RECORD_AUDIO]
                ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            val camOk = !isVideo || (results[Manifest.permission.CAMERA]
                ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED))
            if (micOk && camOk) {
                if (isVideo) onStartVideoCall(user) else onStartVoiceCall(user)
            } else {
                Toast.makeText(
                    context,
                    if (isVideo) "Microphone and camera permissions are required for video calls."
                    else "Microphone permission is required for voice calls.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else if (pendingGroup != null) {
            val (session, isVideo) = pendingGroup
            val micOk = results[Manifest.permission.RECORD_AUDIO]
                ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            val camOk = !isVideo || (results[Manifest.permission.CAMERA]
                ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED))
            if (micOk && camOk) {
                onRedialGroupOrCommunityCall?.invoke(session, isVideo)
            } else {
                Toast.makeText(
                    context,
                    if (isVideo) "Microphone and camera permissions are required for video calls."
                    else "Microphone permission is required for voice calls.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val launchRedial: (UserProfile, Boolean) -> Unit = { user, isVideo ->
        val missing = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (missing.isEmpty()) {
            if (isVideo) onStartVideoCall(user) else onStartVoiceCall(user)
        } else {
            pendingCallRequest = user to isVideo
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val launchGroupRedial: (CallSession, Boolean) -> Unit = { session, isVideo ->
        val missing = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (missing.isEmpty()) {
            onRedialGroupOrCommunityCall?.invoke(session, isVideo)
        } else {
            pendingGroupCallRequest = session to isVideo
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val isMissedForUser: (CallSession) -> Boolean = { session ->
        val st = session.resolvedStatus()
        if (session.isGroupOrCommunityCall()) {
            session.callerId != currentUserId &&
                !session.activeParticipantIds.contains(currentUserId) &&
                (st == CallStatus.MISSED || st == CallStatus.DECLINED || session.declinedParticipantIds.contains(currentUserId))
        } else {
            session.calleeId == currentUserId && (st == CallStatus.MISSED || st == CallStatus.DECLINED)
        }
    }

    val missedCount = remember(calls, currentUserId) {
        calls.count { isMissedForUser(it) }
    }
    val videoCount = remember(calls) {
        calls.count { it.isVideoCall() }
    }

    val filteredCalls = remember(calls, selectedFilter, currentUserId) {
        calls.filter { session ->
            when (selectedFilter) {
                CallHistoryFilter.ALL -> true
                CallHistoryFilter.MISSED -> isMissedForUser(session)
                CallHistoryFilter.VIDEO -> session.isVideoCall()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(CallHistoryFilter.entries) { filter ->
                val count = when (filter) {
                    CallHistoryFilter.ALL -> calls.size
                    CallHistoryFilter.MISSED -> missedCount
                    CallHistoryFilter.VIDEO -> videoCount
                }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text("${filter.label} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (filter == CallHistoryFilter.MISSED) SatErrorRed else SatElectricBlue,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("calls_filter_${filter.name.lowercase()}")
                )
            }
        }

        if (filteredCalls.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.Call,
                title = when (selectedFilter) {
                    CallHistoryFilter.MISSED -> "No Missed Calls"
                    CallHistoryFilter.VIDEO -> "No Video Calls Yet"
                    CallHistoryFilter.ALL -> "No Call History Yet"
                },
                message = "Start a voice or video call from any conversation, Contact card, or colleague profile.",
                actionLabel = if (selectedFilter != CallHistoryFilter.ALL) "Show All Calls" else null,
                onAction = if (selectedFilter != CallHistoryFilter.ALL) {
                    { selectedFilter = CallHistoryFilter.ALL }
                } else null,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("calls_empty_state")
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("calls_history_list"),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredCalls, key = { it.id }) { session ->
                    val isGroupOrComm = session.isGroupOrCommunityCall()
                    val peerId = session.peerId(currentUserId)
                    val directoryUser = if (isGroupOrComm) null else directoryUsers.firstOrNull { it.userId == peerId }
                    val peerName = if (isGroupOrComm) {
                        session.displayTitle(currentUserId)
                    } else {
                        directoryUser?.username?.takeIf { it.isNotBlank() }
                            ?: session.peerName(currentUserId)
                    }
                    val peerAvatar = if (isGroupOrComm) {
                        session.calleeAvatarUrl
                    } else {
                        directoryUser?.avatarUrl ?: session.peerAvatarUrl(currentUserId)
                    }
                    val peerProfile = directoryUser ?: UserProfile(
                        userId = peerId,
                        displayName = peerName,
                        avatarUrl = peerAvatar
                    )
                    val isOutgoing = session.callerId == currentUserId
                    val missed = isMissedForUser(session)
                    val status = session.resolvedStatus()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .testTag("call_history_item_${session.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = peerName,
                            avatarUrl = peerAvatar,
                            isOnline = directoryUser?.isOnline ?: false,
                            availabilityStatus = directoryUser?.resolvedAvailability(),
                            isGroup = isGroupOrComm,
                            size = 48.dp
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = peerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (missed) SatErrorRed else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isGroupOrComm) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = SatElectricBlue.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = if (session.isCommunityCall()) "Community" else "Group",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = SatElectricBlue,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (session.isVideoCall()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = SatTeal.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "Video",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = SatTeal,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(3.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when {
                                        missed -> Icons.AutoMirrored.Filled.CallMissed
                                        isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                        else -> Icons.AutoMirrored.Filled.CallReceived
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        missed -> SatErrorRed
                                        isOutgoing -> SatTeal
                                        else -> SatOnlineGreen
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                val detailText = buildString {
                                    append(
                                        when {
                                            status == CallStatus.RINGING -> if (isOutgoing) "Calling" else "Incoming"
                                            status == CallStatus.ACTIVE -> "In progress"
                                            missed -> "Missed"
                                            status == CallStatus.DECLINED -> "Declined"
                                            isOutgoing -> "Outgoing"
                                            else -> "Incoming"
                                        }
                                    )
                                    if (session.durationSeconds > 0) {
                                        append(" • ")
                                        append(formatCallDuration(session.durationSeconds))
                                    }
                                    val timeLabel = formatCallTimestamp(
                                        session.startedAt?.toDate() ?: session.createdAt?.toDate()
                                    )
                                    if (timeLabel.isNotBlank()) {
                                        append(" • ")
                                        append(timeLabel)
                                    }
                                }
                                Text(
                                    text = detailText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (isGroupOrComm) {
                                    launchGroupRedial(session, false)
                                } else {
                                    launchRedial(peerProfile, false)
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("call_history_voice_button_${session.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = stringResource(R.string.call_voice_label),
                                tint = SatOnlineGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (isGroupOrComm) {
                                    launchGroupRedial(session, true)
                                } else {
                                    launchRedial(peerProfile, true)
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("call_history_video_button_${session.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = stringResource(R.string.call_video_label),
                                tint = SatElectricBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (onDeleteCallLog != null) {
                            IconButton(
                                onClick = { onDeleteCallLog(session.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("call_history_delete_button_${session.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete call entry",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
                        modifier = Modifier.padding(start = 60.dp)
                    )
                }
            }
        }
    }
}

fun formatCallDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}

private fun formatCallTimestamp(date: Date?): String {
    if (date == null) return ""
    val diffMs = System.currentTimeMillis() - date.time
    val oneDayMs = 24 * 60 * 60 * 1000L
    return when {
        diffMs < oneDayMs -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        diffMs < 7 * oneDayMs -> SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}
