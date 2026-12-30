package com.example.ui.screens.calls

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.calling.CallMediaState
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatErrorRed
import com.example.ui.theme.SatNavyDark
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import java.util.Locale

@Composable
fun IncomingCallOverlay(
    call: CallSession,
    currentUserId: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onDecline() }

    val isGroupCall = call.isGroupOrCommunityCall()
    val peerName = call.displayTitle(currentUserId)
    val peerAvatar = call.peerAvatarUrl(currentUserId)
    val isVideo = call.isVideoCall()

    val infiniteTransition = rememberInfiniteTransition(label = "incoming_call_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SatNavyDark,
                        Color(0xFF0E1D34),
                        Color(0xFF0A1424)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .testTag("incoming_call_overlay")
    ) {
        Column(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SatTeal.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, SatTeal.copy(alpha = 0.4f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (isGroupCall) Icons.Default.Groups else if (isVideo) Icons.Default.Videocam else Icons.Default.Call,
                        contentDescription = null,
                        tint = SatTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            call.isCommunityCall() && isVideo -> "Incoming ${stringResource(R.string.call_community_video_label)}"
                            call.isCommunityCall() -> "Incoming ${stringResource(R.string.call_community_voice_label)}"
                            isGroupCall && isVideo -> "Incoming ${stringResource(R.string.call_group_video_label)}"
                            isGroupCall -> "Incoming ${stringResource(R.string.call_group_voice_label)}"
                            isVideo -> "Incoming SAT Video Call"
                            else -> "Incoming SAT Voice Call"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = SatTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(SatElectricBlue.copy(alpha = 0.2f))
                )
                UserAvatar(
                    name = peerName,
                    avatarUrl = peerAvatar,
                    isOnline = true,
                    isGroup = isGroupCall,
                    size = 112.dp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = peerName,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("incoming_call_peer_name")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isGroupCall) {
                    val starter = call.callerName.takeIf { it.isNotBlank() } ?: "Colleague"
                    "Started by $starter • ${call.participantIds.size.coerceAtLeast(1)} members"
                } else if (isVideo) {
                    stringResource(R.string.call_video_label)
                } else {
                    stringResource(R.string.call_voice_label)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = onDecline,
                    shape = CircleShape,
                    color = SatErrorRed,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(68.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("incoming_call_decline_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = stringResource(R.string.call_decline),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.call_decline),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = onAccept,
                    shape = CircleShape,
                    color = SatOnlineGreen,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(68.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("incoming_call_accept_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = if (isVideo) Icons.Default.Videocam else Icons.Default.Call,
                            contentDescription = stringResource(R.string.call_accept),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.call_accept),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    call: CallSession,
    currentUserId: String,
    mediaState: CallMediaState,
    eglContext: EglBase.Context?,
    onAttachLocalRenderer: (SurfaceViewRenderer?) -> Unit,
    onAttachRemoteRenderer: (SurfaceViewRenderer?) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEndConfirmDialog by remember { mutableStateOf(false) }
    BackHandler { showEndConfirmDialog = true }

    val isGroupCall = call.isGroupOrCommunityCall()
    val peerId = call.peerId(currentUserId)
    val peerName = call.displayTitle(currentUserId)
    val peerAvatar = call.peerAvatarUrl(currentUserId)
    val isVideoCall = call.isVideoCall()
    val status = call.resolvedStatus()
    val isPeerMuted = !isGroupCall && call.isParticipantMuted(peerId)
    val isPeerVideoOff = !isGroupCall && call.isParticipantVideoDisabled(peerId)
    val activeCount = call.activeParticipantIds.size.coerceAtLeast(1)
    val showLeaveLabel = isGroupCall && call.activeParticipantIds.count { it != currentUserId } >= 1

    var elapsedSeconds by remember(call.id, status) { mutableIntStateOf(0) }
    var ringingElapsedSeconds by remember(call.id, status) { mutableIntStateOf(0) }
    LaunchedEffect(call.id, status) {
        if (status == CallStatus.ACTIVE) {
            ringingElapsedSeconds = 0
            val answeredMs = call.answeredAt?.toDate()?.time ?: System.currentTimeMillis()
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - answeredMs) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                delay(1000L)
            }
        } else if (status == CallStatus.RINGING && call.callerId == currentUserId) {
            elapsedSeconds = 0
            val startedMs = call.ringStartTimeMs() ?: System.currentTimeMillis()
            val maxSeconds = (CallSession.CALL_NO_RESPONSE_TIMEOUT_MS / 1000L).toInt()
            while (true) {
                ringingElapsedSeconds = ((System.currentTimeMillis() - startedMs) / 1000L)
                    .toInt()
                    .coerceIn(0, maxSeconds)
                delay(1000L)
            }
        } else {
            elapsedSeconds = 0
            ringingElapsedSeconds = 0
        }
    }

    val statusText = when (status) {
        CallStatus.RINGING -> if (call.callerId == currentUserId) {
            "Ringing... ${formatCallElapsed(ringingElapsedSeconds)} / 5:00"
        } else {
            "Incoming..."
        }
        CallStatus.ACTIVE -> if (mediaState.connectionStateLabel == "Connected") {
            "Connected"
        } else {
            mediaState.connectionStateLabel
        }
        CallStatus.ENDED -> "Call Ended"
        CallStatus.DECLINED -> "Call Declined"
        CallStatus.MISSED -> "No Answer"
    }

    DisposableEffect(call.id) {
        onDispose {
            onAttachLocalRenderer(null)
            onAttachRemoteRenderer(null)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SatNavyDark,
                        Color(0xFF0E1D34),
                        Color(0xFF091220)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("active_call_screen")
    ) {
        // Remote Video Surface (when video call and peer camera active + EGL context available)
        if (isVideoCall && eglContext != null && !isPeerVideoOff && status == CallStatus.ACTIVE) {
            WebRtcVideoRenderer(
                eglContext = eglContext,
                mirror = false,
                onAttach = onAttachRemoteRenderer,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("active_call_remote_video")
            )
        }

        // Center Avatar / Audio Mode Presentation
        if (!isVideoCall || eglContext == null || isPeerVideoOff || !mediaState.hasRemoteVideo || status != CallStatus.ACTIVE) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    name = peerName,
                    avatarUrl = peerAvatar,
                    isOnline = true,
                    isGroup = isGroupCall,
                    size = 112.dp
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("active_call_peer_name")
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (isGroupCall) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SatTeal.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SatTeal.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("active_call_participants_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = SatTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "$activeCount/${call.participantIds.size.coerceAtLeast(activeCount)} participants connected",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (isPeerMuted && status == CallStatus.ACTIVE) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MicOff,
                                contentDescription = null,
                                tint = SatTeal,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$peerName is muted",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Top Call Info Bar
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.35f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = SatTeal,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            call.isCommunityCall() && isVideoCall -> "SAT ${stringResource(R.string.call_community_video_label)}"
                            call.isCommunityCall() -> "SAT ${stringResource(R.string.call_community_voice_label)}"
                            isGroupCall && isVideoCall -> "SAT ${stringResource(R.string.call_group_video_label)}"
                            isGroupCall -> "SAT ${stringResource(R.string.call_group_voice_label)}"
                            isVideoCall -> "SAT Video Call"
                            else -> "SAT Voice Call"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium,
                color = if (status == CallStatus.ACTIVE) SatTeal else Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("active_call_status")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = formatCallElapsed(elapsedSeconds),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("active_call_timer")
            )
        }

        // Local Video PiP Preview
        if (isVideoCall && mediaState.isCameraEnabled && eglContext != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 136.dp)
                    .size(width = 104.dp, height = 148.dp)
                    .testTag("active_call_local_pip")
            ) {
                WebRtcVideoRenderer(
                    eglContext = eglContext,
                    mirror = mediaState.isFrontCamera,
                    onAttach = onAttachLocalRenderer,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Bottom Call Controls Bar
        Surface(
            color = Color.Black.copy(alpha = 0.45f),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallControlActionButton(
                    icon = if (mediaState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    label = if (mediaState.isMuted) stringResource(R.string.call_unmute) else stringResource(R.string.call_mute),
                    active = mediaState.isMuted,
                    onClick = onToggleMute,
                    tag = "call_mute_button"
                )

                CallControlActionButton(
                    icon = if (mediaState.isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                    label = stringResource(R.string.call_speaker),
                    active = mediaState.isSpeakerOn,
                    onClick = onToggleSpeaker,
                    tag = "call_speaker_button"
                )

                if (isVideoCall) {
                    CallControlActionButton(
                        icon = if (mediaState.isCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        label = stringResource(R.string.call_camera),
                        active = mediaState.isCameraEnabled,
                        onClick = onToggleCamera,
                        tag = "call_camera_toggle_button"
                    )

                    if (mediaState.isCameraEnabled) {
                        CallControlActionButton(
                            icon = Icons.Default.Cameraswitch,
                            label = stringResource(R.string.call_flip_camera),
                            active = false,
                            onClick = onFlipCamera,
                            tag = "call_flip_camera_button"
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        onClick = onEndCall,
                        shape = CircleShape,
                        color = SatErrorRed,
                        modifier = Modifier
                            .size(56.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("call_end_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Default.CallEnd,
                                contentDescription = stringResource(R.string.call_end),
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(if (showLeaveLabel) R.string.call_leave else R.string.call_end),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                }
            }
        }
    }

    if (showEndConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEndConfirmDialog = false },
            title = { Text(if (showLeaveLabel) "Leave Active Call?" else "End Active Call?") },
            text = {
                Text(
                    if (showLeaveLabel) "Do you want to leave the call in $peerName? Other participants can stay connected."
                    else "Do you want to hang up your call with $peerName?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEndConfirmDialog = false
                        onEndCall()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SatErrorRed)
                ) {
                    Text(stringResource(if (showLeaveLabel) R.string.call_leave else R.string.call_end))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndConfirmDialog = false }) {
                    Text("Stay on Call")
                }
            }
        )
    }
}

@Composable
private fun CallControlActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(
                    if (active) Color.White else Color.White.copy(alpha = 0.16f)
                )
                .border(
                    width = 1.dp,
                    color = if (active) Color.White else Color.White.copy(alpha = 0.25f),
                    shape = CircleShape
                )
                .minimumInteractiveComponentSize()
                .testTag(tag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) SatNavyDark else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun WebRtcVideoRenderer(
    eglContext: EglBase.Context,
    mirror: Boolean,
    onAttach: (SurfaceViewRenderer?) -> Unit,
    modifier: Modifier = Modifier
) {
    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            onAttach(null)
            runCatching { rendererRef?.release() }
            rendererRef = null
        }
    }

    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).also { view ->
                runCatching {
                    view.init(eglContext, null)
                    view.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                    view.setEnableHardwareScaler(true)
                    view.setMirror(mirror)
                }
                rendererRef = view
                onAttach(view)
            }
        },
        update = { view ->
            runCatching { view.setMirror(mirror) }
        },
        modifier = modifier
    )
}

fun formatCallElapsed(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
